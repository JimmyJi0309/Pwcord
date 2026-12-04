package com.jimmyji.pwcord.data.ssh.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 用 RFC 8032 §7.1 的官方测试向量验证纯 JVM Ed25519 实现。
 * 这些向量同时覆盖：公钥派生、签名、验签、篡改拒绝。
 */
class Ed25519Test {

    private fun hex(value: String): ByteArray =
        value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    // RFC 8032 §7.1 TEST 1：空消息
    private val seed1 = hex("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60")
    private val pub1 = hex("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a")
    private val sig1 = hex(
        "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e06522490155" +
            "5fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b",
    )

    // RFC 8032 §7.1 TEST 2：单字节消息 0x72
    private val seed2 = hex("4ccd089b28ff96da9db6c346ec114e0f5b8a319f35aba624da8cf6ed4fb8a6fb")
    private val pub2 = hex("3d4017c3e843895a92b70aa74d1b7ebc9c982ccf2ec4968cc0cd55f12af4660c")
    private val msg2 = hex("72")
    private val sig2 = hex(
        "92a009a9f0d4cab8720e820b5f642540a2b27b5416503f8fb3762223ebdb69da" +
            "085ac1e43e15996e458f3613d0f11d8c387b2eaeb4302aeeb00d291612bb0c00",
    )

    @Test
    fun derivesPublicKeyFromSeed() {
        assertArrayEquals(pub1, Ed25519.publicKey(seed1))
        assertArrayEquals(pub2, Ed25519.publicKey(seed2))
    }

    @Test
    fun signsRfc8032Vectors() {
        assertArrayEquals(sig1, Ed25519.sign(seed1, ByteArray(0)))
        assertArrayEquals(sig2, Ed25519.sign(seed2, msg2))
    }

    @Test
    fun verifiesRfc8032Vectors() {
        assertTrue(Ed25519.verify(pub1, ByteArray(0), sig1))
        assertTrue(Ed25519.verify(pub2, msg2, sig2))
    }

    @Test
    fun rejectsTamperedMessage() {
        assertFalse(Ed25519.verify(pub1, byteArrayOf(0x00), sig1))
        assertFalse(Ed25519.verify(pub2, byteArrayOf(0x73), sig2))
    }

    @Test
    fun rejectsTamperedSignature() {
        val tampered = sig1.copyOf()
        tampered[0] = (tampered[0].toInt() xor 0x01).toByte()
        assertFalse(Ed25519.verify(pub1, ByteArray(0), tampered))

        val malformed = ByteArray(63)
        assertFalse(Ed25519.verify(pub1, ByteArray(0), malformed))
    }

    @Test
    fun jschAdapterSignsRawSignature() {
        val signer = Ed25519Signature().apply {
            init()
            setPrvKey(seed1)
            update(ByteArray(0))
        }
        assertArrayEquals(sig1, signer.sign())
    }

    @Test
    fun jschAdapterVerifiesSshSignatureBlob() {
        val blob = sshString("ssh-ed25519".encodeToByteArray()) + sshString(sig1)
        val verifier = Ed25519Signature().apply {
            init()
            setPubKey(pub1)
            update(ByteArray(0))
        }
        assertTrue(verifier.verify(blob))

        val wrongAlgorithm = sshString("ssh-rsa".encodeToByteArray()) + sshString(sig1)
        val verifier2 = Ed25519Signature().apply {
            init()
            setPubKey(pub1)
            update(ByteArray(0))
        }
        assertFalse(verifier2.verify(wrongAlgorithm))
    }

    private fun sshString(value: ByteArray): ByteArray {
        val length = value.size
        return byteArrayOf(
            ((length ushr 24) and 0xFF).toByte(),
            ((length ushr 16) and 0xFF).toByte(),
            ((length ushr 8) and 0xFF).toByte(),
            (length and 0xFF).toByte(),
        ) + value
    }
}
