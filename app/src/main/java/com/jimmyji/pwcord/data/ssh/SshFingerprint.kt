package com.jimmyji.pwcord.data.ssh

import com.jimmyji.pwcord.data.crypto.Base64Codec
import java.security.MessageDigest

/**
 * OpenSSH 风格指纹：SHA256(完整主机密钥 wire blob) 的 Base64（无 padding），前缀 "SHA256:"。
 *
 * JSch 的 HostKeyRepository.check(host, key) 传入的 key 就是 RFC 4253 的完整
 * K_S（4 字节长度 + 算法名 + 4 字节长度 + 公钥），与 ssh-keygen 计算指纹的输入一致，
 * 因此可以直接对这个 blob 取 SHA-256，无需再拼接算法名。
 */
object SshFingerprint {
    fun sha256(wireKey: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(wireKey)
        return "SHA256:" + Base64Codec.encode(digest)
    }
}
