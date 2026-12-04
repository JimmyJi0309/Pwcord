package com.jimmyji.pwcord.data

import com.jimmyji.pwcord.data.crypto.Base64Codec
import com.jimmyji.pwcord.data.crypto.CryptoBox
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** 编辑页提交的草稿（明文）。由 Repository 负责加密后入库。 */
data class SnippetInput(
    val name: String,
    val command: String,
    val host: String,
    val port: Int,
    val username: String,
    val authType: AuthType,
    val password: String? = null,
    val privateKeyBytes: ByteArray? = null,
    val passphrase: String? = null,
    val timeoutSeconds: Int = 30,
)

/** 执行时解密出来的凭据；私钥字节由 Runner 用后零化。 */
data class Credentials(
    val authType: AuthType,
    val password: String? = null,
    val privateKeyBytes: ByteArray? = null,
    val passphraseBytes: ByteArray? = null,
)

class SnippetRepository(
    private val dao: SnippetDao,
    private val crypto: CryptoBox,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    fun observeAll(): Flow<List<Snippet>> = dao.observeAll()

    suspend fun getById(id: Long): Snippet? = withContext(io) { dao.getById(id) }

    /**
     * 新建或更新。编辑模式下空密码/空私钥/空 passphrase 表示「保留原密文」；
     * 切换认证方式时清空另一组不再使用的密文，避免残留无关凭据。
     */
    suspend fun save(input: SnippetInput, existing: Snippet?): Long = withContext(io) {
        val passwordEnc = when {
            input.authType != AuthType.PASSWORD -> null
            !input.password.isNullOrEmpty() -> crypto.encryptToBase64(input.password)
            else -> existing?.passwordEnc
        }
        val keyEnc = when {
            input.authType != AuthType.PRIVATE_KEY -> null
            input.privateKeyBytes != null -> Base64Codec.encode(crypto.encrypt(input.privateKeyBytes))
            else -> existing?.keyEnc
        }
        val passphraseEnc = when {
            input.authType != AuthType.PRIVATE_KEY -> null
            !input.passphrase.isNullOrEmpty() -> crypto.encryptToBase64(input.passphrase)
            else -> existing?.passphraseEnc
        }

        val entity = Snippet(
            id = existing?.id ?: 0L,
            name = input.name.trim(),
            command = input.command.trim(),
            host = input.host.trim(),
            port = input.port,
            username = input.username.trim(),
            authType = input.authType,
            passwordEnc = passwordEnc,
            keyEnc = keyEnc,
            passphraseEnc = passphraseEnc,
            timeoutMs = input.timeoutSeconds.coerceIn(1, 600) * 1000,
            connectTimeoutMs = existing?.connectTimeoutMs ?: DEFAULT_CONNECT_TIMEOUT_MS,
            lastRunState = existing?.lastRunState,
            lastRunAt = existing?.lastRunAt,
        )
        dao.upsert(entity)
    }

    suspend fun delete(id: Long) = withContext(io) { dao.deleteById(id) }

    suspend fun updateLastRun(id: Long, state: RunState, at: Long) =
        withContext(io) { dao.updateLastRun(id, state, at) }

    /** 读取并解密凭据，供执行使用。解密结果只交给 Runner，不进入 UI。 */
    suspend fun loadCredentials(snippet: Snippet): Credentials = withContext(io) {
        Credentials(
            authType = snippet.authType,
            password = snippet.passwordEnc?.let(crypto::decryptFromBase64),
            privateKeyBytes = snippet.keyEnc?.let { crypto.decrypt(Base64Codec.decode(it)) },
            passphraseBytes = snippet.passphraseEnc?.let { crypto.decryptFromBase64(it).encodeToByteArray() },
        )
    }

    private companion object {
        const val DEFAULT_CONNECT_TIMEOUT_MS = 10_000
    }
}
