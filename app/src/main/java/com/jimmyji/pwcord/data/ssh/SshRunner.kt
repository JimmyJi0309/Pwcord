package com.jimmyji.pwcord.data.ssh

/** 一次 SSH 执行的输入。凭据只在这里以 ByteArray/Char 形式短暂存在，用后零化私钥。 */
data class SshRequest(
    val snippetId: Long,
    val host: String,
    val port: Int,
    val username: String,
    val auth: SshAuth,
    val command: String,
    val connectTimeoutMs: Int,
    val timeoutMs: Int,
)

sealed interface SshAuth {
    data class Password(val password: String) : SshAuth

    data class PrivateKey(
        val keyBytes: ByteArray,
        val passphrase: ByteArray?,
    ) : SshAuth
}

/** 抽象出接口，JSch 只是默认实现，为将来替换协议栈保留扩展点。 */
interface SshRunner {
    suspend fun run(request: SshRequest): RunResult
}
