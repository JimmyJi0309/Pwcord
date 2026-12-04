package com.jimmyji.pwcord.data.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class Base64CodecTest {

    @Test
    fun roundTripAsciiAndUnicodeAndEmpty() {
        val samples = listOf("", "hello", "重启 nginx", "p@ss w0rd!#$%^&*()", "a\nb\tc")
        for (sample in samples) {
            val bytes = sample.encodeToByteArray()
            assertArrayEquals(bytes, Base64Codec.decode(Base64Codec.encode(bytes)))
        }
    }

    @Test
    fun encodingHasNoPaddingAndNoLineBreaks() {
        // "hello" 的标准 Base64 是 aGVsbG8=（带 padding），这里必须去掉。
        assertEquals("aGVsbG8", Base64Codec.encode("hello".encodeToByteArray()))
        val longBytes = ByteArray(200) { (it * 7).toByte() }
        val encoded = Base64Codec.encode(longBytes)
        assertFalse(encoded.contains("="))
        assertFalse(encoded.contains("\n"))
        assertFalse(encoded.contains("\r"))
    }

    @Test
    fun decodesUnpaddedInput() {
        assertEquals("hello", Base64Codec.decode("aGVsbG8").decodeToString())
    }
}
