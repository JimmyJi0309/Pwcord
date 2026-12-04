package com.jimmyji.pwcord

import android.security.keystore.KeyProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jimmyji.pwcord.data.crypto.AesGcmCipher
import com.jimmyji.pwcord.data.crypto.Base64Codec
import com.jimmyji.pwcord.data.crypto.CryptoBox
import com.jimmyji.pwcord.data.crypto.KeystoreKeyProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import javax.crypto.AEADBadTagException

/**
 * 真实 AndroidKeyStore 路径的仪器测试（§10 的 CryptoBox 往返在真机上验证）。
 * JVM 单测只覆盖 AesGcmCipher；AndroidKeyStore 只能在设备上访问。
 */
@RunWith(AndroidJUnit4::class)
class KeystoreKeyProviderTest {

    private val alias = "pwcord_androidtest_v1"

    @After
    fun removeTestKey() {
        runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(alias)
        }
    }

    @Test
    fun keystoreKeyIsReusedAcrossProviderInstances() {
        val key = KeystoreKeyProvider(alias).key()
        assertEquals(KeyProperties.KEY_ALGORITHM_AES, key.algorithm)

        // 两个独立 Provider 实例必须拿到同一把 Keystore 密钥：用加密/解密互操作证明。
        val writer = CryptoBox(AesGcmCipher(KeystoreKeyProvider(alias)))
        val reader = CryptoBox(AesGcmCipher(KeystoreKeyProvider(alias)))
        val encrypted = writer.encryptToBase64("persist across providers")
        assertEquals("persist across providers", reader.decryptFromBase64(encrypted))
    }

    @Test
    fun cryptoBoxRoundTripsThroughKeystore() {
        val crypto = CryptoBox(AesGcmCipher(KeystoreKeyProvider(alias)))
        val plain = "重启 nginx：p@ssw0rd 中文"
        val encrypted = crypto.encryptToBase64(plain)

        assertEquals(plain, crypto.decryptFromBase64(encrypted))

        val tampered = Base64Codec.decode(encrypted)
        tampered[tampered.size - 1] = (tampered[tampered.size - 1].toInt() xor 0x01).toByte()
        try {
            crypto.decrypt(tampered)
            fail("tampered ciphertext must not decrypt")
        } catch (_: AEADBadTagException) {
            // 期望
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}
