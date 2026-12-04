package com.jimmyji.pwcord.data.ssh

/**
 * 从主机密钥 wire blob 解析算法名（RFC 4251 string：4 字节大端长度 + ASCII 内容）。
 * 例如 "ssh-ed25519"、"rsa-sha2-256"。
 */
object SshKeyType {

    fun fromWireKey(blob: ByteArray): String {
        if (blob.size < 4) return UNKNOWN
        val length = ((blob[0].toInt() and 0xFF) shl 24) or
            ((blob[1].toInt() and 0xFF) shl 16) or
            ((blob[2].toInt() and 0xFF) shl 8) or
            (blob[3].toInt() and 0xFF)
        if (length <= 0 || length > MAX_ALGORITHM_NAME_LENGTH || 4 + length > blob.size) {
            return UNKNOWN
        }
        return String(blob, 4, length, Charsets.US_ASCII)
    }

    private const val UNKNOWN = "unknown"
    private const val MAX_ALGORITHM_NAME_LENGTH = 64
}
