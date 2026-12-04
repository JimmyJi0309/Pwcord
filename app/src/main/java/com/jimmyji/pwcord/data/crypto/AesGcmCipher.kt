package com.jimmyji.pwcord.data.crypto

import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

/**
 * 纯 JVM 的 AES-GCM 实现：不 import 任何 android.*，不含日志调用，便于 JVM 单测直接覆盖。
 *
 * 输出格式：[12 字节随机 IV][密文 + 16 字节 GCM tag]。
 * 每次加密由 Cipher 生成新的随机 IV，禁止复用。
 */
class AesGcmCipher(private val keyProvider: SecretKeyProvider) {

    fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider.key())
        val ciphertext = cipher.doFinal(plain)
        return ByteBuffer.allocate(IV_SIZE + ciphertext.size)
            .put(cipher.iv)
            .put(ciphertext)
            .array()
    }

    fun decrypt(blob: ByteArray): ByteArray {
        require(blob.size >= IV_SIZE + TAG_SIZE) { "ciphertext too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            keyProvider.key(),
            GCMParameterSpec(TAG_BITS, blob, 0, IV_SIZE),
        )
        return cipher.doFinal(blob, IV_SIZE, blob.size - IV_SIZE)
    }

    companion object {
        const val IV_SIZE = 12
        const val TAG_SIZE = 16
        private const val TAG_BITS = 128
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
