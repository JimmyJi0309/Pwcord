package com.jimmyji.pwcord.data.ssh

import com.jimmyji.pwcord.data.KnownHostDao
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Logger
import com.jcraft.jsch.Session
import com.jcraft.jsch.UserInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicReference

/**
 * 基于 mwiede/JSch 的 [SshRunner] 默认实现。
 *
 * 每次执行都新建 JSch / Session / ChannelExec 并最终断开：Session 不是线程安全的，
 * 禁止复用与并发共享。所有阻塞调用都跑在 Dispatchers.IO。
 */
class JSchSshRunner(
    private val knownHostDao: KnownHostDao,
) : SshRunner {

    override suspend fun run(request: SshRequest): RunResult = withContext(Dispatchers.IO) {
        val auth = request.auth
        val privateKeyAuth = auth as? SshAuth.PrivateKey
        val hostKeyRepository = DbHostKeyRepository(formatHostPort(request.host, request.port))
        val jsch = JSch().apply {
            setInstanceLogger(NoopLogger)
            setHostKeyRepository(hostKeyRepository)
        }

        var session: Session? = null
        var channel: ChannelExec? = null

        try {
            if (privateKeyAuth != null) {
                try {
                    jsch.addIdentity(
                        "pwcord-${request.snippetId}",
                        privateKeyAuth.keyBytes,
                        null,
                        privateKeyAuth.passphrase,
                    )
                } catch (e: JSchException) {
                    return@withContext RunResult.AuthFailed(
                        "无法读取私钥：格式不受支持或 passphrase 不正确",
                    )
                }
            }

            val newSession = try {
                jsch.getSession(request.username, request.host, request.port).apply {
                    setConfig("PreferredAuthentications", preferredAuthentications(auth))
                    // 主机密钥只信任 known_hosts 中记录的值；绝对禁止 StrictHostKeyChecking=no。
                    setConfig("StrictHostKeyChecking", "yes")
                    if (auth is SshAuth.Password) {
                        // 使用 byte[] 重载（String 重载已废弃），与 JSch 内部的 UTF-8 编码一致。
                        setPassword(auth.password.encodeToByteArray())
                        // 有些服务器只开放 keyboard-interactive；用同一密码应答提示。
                        setUserInfo(PasswordUserInfo(auth.password))
                    }
                }
            } catch (e: JSchException) {
                return@withContext classifyFailure(e, hostKeyRepository, auth)
            }
            session = newSession

            try {
                // connectTimeoutMs 覆盖 DNS + TCP + KEX + 认证的握手阶段。
                newSession.connect(request.connectTimeoutMs)
            } catch (e: JSchException) {
                return@withContext classifyFailure(e, hostKeyRepository, auth)
            }

            val newChannel = try {
                newSession.openChannel("exec") as ChannelExec
            } catch (e: JSchException) {
                return@withContext classifyFailure(e, hostKeyRepository, auth)
            }
            channel = newChannel
            // 统一走 bash 登录 shell，加载与交互式登录一致的 PATH/环境。
            newChannel.setCommand(wrapForLoginShell(request.command))

            val stdout = CappedByteArrayOutputStream(OUTPUT_LIMIT)
            val stderr = CappedByteArrayOutputStream(OUTPUT_LIMIT)
            // stdout 与 stderr 是两条独立流；不显式设置 errStream 会静默丢弃错误信息。
            newChannel.setErrStream(stderr, true)

            try {
                newChannel.connect(request.timeoutMs)
            } catch (e: JSchException) {
                return@withContext if (e.message?.contains("timeout", ignoreCase = true) == true) {
                    RunResult.Timeout
                } else {
                    classifyFailure(e, hostKeyRepository, auth)
                }
            }

            val readerFailure = AtomicReference<Throwable?>(null)
            val reader = Thread({
                try {
                    newChannel.inputStream.use { input -> copyTo(input, stdout) }
                } catch (t: Throwable) {
                    // 超时/取消时主流程会主动断开，读线程抛异常属于预期；结果由主流程决定。
                    readerFailure.compareAndSet(null, t)
                }
            }, "pwcord-ssh-stdout").apply {
                isDaemon = true
                start()
            }

            // 用可取消的轮询等待「读线程结束 + channel 关闭」，而不是阻塞 join：
            // 这样 withTimeoutOrNull 才能真正在超时点返回，随后 finally 断开连接解除阻塞。
            val completed = withTimeoutOrNull(request.timeoutMs.toLong()) {
                while (reader.isAlive || !newChannel.isClosed) {
                    if (!reader.isAlive && readerFailure.get() != null) break
                    delay(POLL_INTERVAL_MS)
                }
                true
            }
            if (completed == null) {
                return@withContext RunResult.Timeout
            }

            reader.join(READER_JOIN_TIMEOUT_MS)
            readerFailure.get()?.let { failure ->
                return@withContext RunResult.NetworkError(
                    networkDetail(failure, "读取输出时连接中断"),
                )
            }
            // 退出码以 channel request 形式到达；必须等 isClosed 为真再读，否则可能是 -1。
            if (!newChannel.isClosed) {
                return@withContext RunResult.NetworkError("连接在读取退出码前中断")
            }
            val exitCode = newChannel.exitStatus
            if (exitCode < 0) {
                return@withContext RunResult.NetworkError("未收到服务器的退出码")
            }

            val stdoutText = stdout.asText()
            val stderrText = stderr.asText()
            if (exitCode == 0) {
                RunResult.Success(stdoutText, stderrText, exitCode)
            } else {
                RunResult.ExitNonZero(stdoutText, stderrText, exitCode)
            }
        } catch (e: JSchException) {
            classifyFailure(e, hostKeyRepository, auth)
        } catch (e: IOException) {
            RunResult.NetworkError(networkDetail(e, "网络错误"))
        } finally {
            // 协程取消不会自动断开阻塞 socket：必须在这里显式断开。
            runCatching { channel?.disconnect() }
            runCatching { session?.disconnect() }
            // 私钥与 passphrase 用后立即零化。
            privateKeyAuth?.keyBytes?.fill(0)
            privateKeyAuth?.passphrase?.fill(0)
        }
    }

    private fun preferredAuthentications(auth: SshAuth): String = when (auth) {
        is SshAuth.Password -> "password,keyboard-interactive"
        is SshAuth.PrivateKey -> "publickey"
    }

    /**
     * 把 JSch 的异常映射为 [RunResult]，绝不吞掉异常，也不把凭据写进文案。
     */
    private fun classifyFailure(
        e: JSchException,
        hostKeyRepository: DbHostKeyRepository,
        auth: SshAuth,
    ): RunResult {
        // 主机密钥校验先行：JSch 在密钥不被接受时抛出异常，需要还原成可交互的结果。
        if (hostKeyRepository.rejectedHostKey) {
            val expected = hostKeyRepository.expectedFingerprint
            return if (expected == null) {
                RunResult.HostKeyUnknown(
                    hostKeyRepository.hostPort,
                    hostKeyRepository.offeredType,
                    hostKeyRepository.offeredFingerprint,
                )
            } else {
                RunResult.HostKeyMismatch(expected, hostKeyRepository.offeredFingerprint)
            }
        }

        val message = e.message.orEmpty()
        val cause = e.cause
        return when {
            message.contains("invalid privatekey", ignoreCase = true) ||
                message.contains("invalid key", ignoreCase = true) ->
                RunResult.AuthFailed("私钥格式不受支持：需要 OpenSSH 或 PEM 格式的私钥")

            // 服务器在多次认证失败后直接断开（MaxAuthTries），仍然属于认证失败。
            message.contains("authentication failures", ignoreCase = true) ->
                RunResult.AuthFailed("认证被拒绝：用户名、密码或密钥不正确（尝试次数过多）")

            message.contains("Auth fail", ignoreCase = true) ||
                message.contains("Auth cancel", ignoreCase = true) ||
                message.contains("userauth fail", ignoreCase = true) ->
                RunResult.AuthFailed(
                    if (auth is SshAuth.PrivateKey) {
                        "认证被拒绝：服务器不接受该私钥"
                    } else {
                        "认证被拒绝：用户名或密码错误"
                    },
                )

            cause is UnknownHostException -> RunResult.NetworkError("无法解析主机名")
            cause is ConnectException -> RunResult.NetworkError("连接被拒绝")
            cause is SocketTimeoutException || message.contains("timeout", ignoreCase = true) ->
                RunResult.NetworkError("连接超时")

            else -> RunResult.NetworkError(networkDetail(e, "SSH 连接失败"))
        }
    }

    private fun networkDetail(error: Throwable, fallback: String): String {
        val message = error.message?.trim().orEmpty()
        return if (message.isEmpty()) fallback else message.take(200)
    }

    private fun copyTo(input: InputStream, sink: OutputStream) {
        val chunk = ByteArray(COPY_BUFFER_SIZE)
        while (true) {
            val read = input.read(chunk)
            if (read < 0) break
            if (read > 0) sink.write(chunk, 0, read)
        }
    }

    /**
     * 自定义 HostKeyRepository：查 known_hosts 表；未知主机暂存本次提供的公钥，
     * 由 Runner 还原成 HostKeyUnknown，交给 UI 决定是否信任（两步 TOFU）。
     */
    private inner class DbHostKeyRepository(
        val hostPort: String,
    ) : HostKeyRepository {

        @Volatile
        var rejectedHostKey: Boolean = false
            private set

        @Volatile
        var offeredType: String = "unknown"
            private set

        @Volatile
        var offeredFingerprint: String = ""
            private set

        @Volatile
        var expectedFingerprint: String? = null
            private set

        override fun check(host: String?, key: ByteArray?): Int {
            if (key == null) return HostKeyRepository.NOT_INCLUDED
            val offered = SshFingerprint.sha256(key)
            offeredType = SshKeyType.fromWireKey(key)
            offeredFingerprint = offered

            val stored = knownHostDao.get(hostPort)
            return when {
                stored == null -> {
                    rejectedHostKey = true
                    HostKeyRepository.NOT_INCLUDED
                }

                stored.fingerprintSha256 == offered -> HostKeyRepository.OK

                else -> {
                    rejectedHostKey = true
                    expectedFingerprint = stored.fingerprintSha256
                    HostKeyRepository.CHANGED
                }
            }
        }

        override fun add(hostkey: HostKey?, userinfo: UserInfo?) = Unit

        override fun remove(host: String?, type: String?) = Unit

        override fun remove(host: String?, type: String?, key: ByteArray?) = Unit

        override fun getKnownHostsRepositoryID(): String = "pwcord-room"

        override fun getHostKey(): Array<HostKey> = emptyArray()

        override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()
    }

    private class PasswordUserInfo(private val password: String) : UserInfo {
        override fun getPassphrase(): String? = null

        override fun getPassword(): String? = password

        override fun promptPassword(message: String?): Boolean = true

        override fun promptPassphrase(message: String?): Boolean = false

        override fun promptYesNo(message: String?): Boolean = false

        override fun showMessage(message: String?) = Unit
    }

    /** 关闭 JSch 内部日志，避免任何协议细节（含主机/用户名等）落到 logcat。 */
    private object NoopLogger : Logger {
        override fun isEnabled(level: Int): Boolean = false
        override fun log(level: Int, message: String) = Unit
        override fun log(level: Int, message: String, cause: Throwable) = Unit
    }

    private class CappedByteArrayOutputStream(private val limit: Int) : OutputStream() {
        private val buffer = ByteArrayOutputStream(minOf(limit, 8192))
        private var remaining = limit

        @Volatile
        var truncated: Boolean = false
            private set

        @Synchronized
        override fun write(b: Int) {
            write(byteArrayOf(b.toByte()), 0, 1)
        }

        @Synchronized
        override fun write(b: ByteArray, off: Int, len: Int) {
            if (len <= 0) return
            val accepted = minOf(len, remaining)
            if (accepted > 0) {
                buffer.write(b, off, accepted)
                remaining -= accepted
            }
            if (accepted < len) truncated = true
        }

        @Synchronized
        fun asText(): String {
            val text = buffer.toByteArray().decodeToString()
            return if (truncated) text + TRUNCATION_MARKER else text
        }
    }

    private companion object {
        const val OUTPUT_LIMIT = 64 * 1024
        const val COPY_BUFFER_SIZE = 8 * 1024
        const val POLL_INTERVAL_MS = 30L
        const val READER_JOIN_TIMEOUT_MS = 2_000L
        const val TRUNCATION_MARKER = "\n（输出已截断）"
    }
}
