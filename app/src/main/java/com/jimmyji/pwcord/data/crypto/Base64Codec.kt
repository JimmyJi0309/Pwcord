package com.jimmyji.pwcord.data.crypto

import java.util.Base64

/**
 * 统一使用 java.util.Base64（minSdk 26 可用）。
 *
 * 不用 android.util.Base64：它在 JVM 单测中是 stub，会直接抛异常。
 * 编码不补 padding、不换行，便于直接作为 TEXT 列存储。
 */
object Base64Codec {
    private val encoder = Base64.getEncoder().withoutPadding()
    private val decoder = Base64.getDecoder()

    fun encode(bytes: ByteArray): String = encoder.encodeToString(bytes)

    fun decode(text: String): ByteArray = decoder.decode(text)
}
