package com.jimmyji.pwcord.data.crypto

/**
 * 凭据加密的对外唯一入口。
 *
 * 生产实现固定使用 AndroidKeystore 密钥；[AesGcmCipher] 本身不依赖 Android，
 * 因此 JVM 单测可以直接验证 GCM 往返、IV 唯一性与篡改检测。
 */
class CryptoBox(
    private val cipher: AesGcmCipher = AesGcmCipher(KeystoreKeyProvider()),
) {

    fun encrypt(plain: ByteArray): ByteArray = cipher.encrypt(plain)

    fun decrypt(blob: ByteArray): ByteArray = cipher.decrypt(blob)

    /** 加密文本并返回无 padding 的 Base64，用于写入 Room 的 TEXT 列。 */
    fun encryptToBase64(plain: String): String =
        Base64Codec.encode(encrypt(plain.encodeToByteArray()))

    /** 解密 Room 中的 Base64 密文；密文被篡改时抛 [javax.crypto.AEADBadTagException]。 */
    fun decryptFromBase64(encoded: String): String =
        decrypt(Base64Codec.decode(encoded)).decodeToString()
}
