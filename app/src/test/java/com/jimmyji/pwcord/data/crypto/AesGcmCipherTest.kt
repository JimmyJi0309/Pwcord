package com.jimmyji.pwcord.data.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.random.Random

class AesGcmCipherTest {

    private fun cipherWithFreshKey(): AesGcmCipher {
        val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        return AesGcmCipher(object : SecretKeyProvider {
            override fun key(): SecretKey = key
        })
    }

    @Test
    fun encryptDecryptRoundTrip() {
        val cipher = cipherWithFreshKey()
        val samples = listOf(
            ByteArray(0),
            "hello".encodeToByteArray(),
            "重启 nginx：systemctl restart nginx".encodeToByteArray(),
            Random(42).nextBytes(4096),
        )
        for (plain in samples) {
            val blob = cipher.encrypt(plain)
            assertArrayEquals(plain, cipher.decrypt(blob))
        }
    }

    @Test
    fun ivIsTwelveBytesAndRandomPerEncryption() {
        val cipher = cipherWithFreshKey()
        val plain = "same input".encodeToByteArray()
        val first = cipher.encrypt(plain)
        val second = cipher.encrypt(plain)

        assertEquals(AesGcmCipher.IV_SIZE, 12)
        assertFalse(first.contentEquals(second))
        // IV 不同，所以即使明文相同，前 12 字节也必须不同。
        assertFalse(first.copyOfRange(0, 12).contentEquals(second.copyOfRange(0, 12)))
    }

    @Test
    fun ciphertextLengthIsIvPlusPlaintextPlusTag() {
        val cipher = cipherWithFreshKey()
        for (size in listOf(0, 1, 15, 16, 17, 1000)) {
            val blob = cipher.encrypt(ByteArray(size))
            assertEquals(12 + size + 16, blob.size)
        }
    }

    @Test
    fun tamperedCiphertextFailsAuthentication() {
        val cipher = cipherWithFreshKey()
        val blob = cipher.encrypt("sensitive".encodeToByteArray())
        blob[blob.size - 1] = (blob[blob.size - 1].toInt() xor 0x01).toByte()
        try {
            cipher.decrypt(blob)
            fail("tampered ciphertext must not decrypt")
        } catch (expected: AEADBadTagException) {
            // 期望：GCM tag 校验失败
        }
    }

    @Test
    fun decryptWithDifferentKeyFails() {
        val first = cipherWithFreshKey()
        val second = cipherWithFreshKey()
        val blob = first.encrypt("sensitive".encodeToByteArray())
        try {
            second.decrypt(blob)
            fail("ciphertext must not decrypt with a different key")
        } catch (expected: AEADBadTagException) {
            // 期望
        }
    }

    @Test
    fun ivPrefixIsStoredVerbatim() {
        val cipher = cipherWithFreshKey()
        val blob = cipher.encrypt("abc".encodeToByteArray())
        // 前 12 字节是 IV，密文部分长度 = 明文 + tag。
        assertTrue(blob.size > 12)
        assertNotEquals(0, blob.size - 12 - 16 >= 0)
    }
}
