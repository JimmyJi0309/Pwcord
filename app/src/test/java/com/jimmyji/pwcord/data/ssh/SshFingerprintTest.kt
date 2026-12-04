package com.jimmyji.pwcord.data.ssh

import com.jimmyji.pwcord.data.crypto.Base64Codec
import org.junit.Assert.assertEquals
import org.junit.Test

class SshFingerprintTest {

    // 由 ssh-keygen -t ed25519 生成的公钥 wire blob（ssh-ed25519 + 32 字节公钥）。
    // 期望值与 `ssh-keygen -lf key.pub -E sha256` 的输出逐字符一致，作为独立交叉校验。
    private val ed25519WireKeyBase64 =
        "AAAAC3NzaC1lZDI1NTE5AAAAIEyR7lsxK8PvdwsMS+HBpCWZ9fZbWpVuoh0bqOfcJRz0"

    @Test
    fun computesOpensshSha256Fingerprint() {
        val blob = Base64Codec.decode(ed25519WireKeyBase64)
        assertEquals(
            "SHA256:scGBdIBlnXRKD3RnpAj7c+A/CrKmABDuxsRkZPgYCxA",
            SshFingerprint.sha256(blob),
        )
    }

    @Test
    fun parsesEd25519KeyTypeFromWireKey() {
        val blob = Base64Codec.decode(ed25519WireKeyBase64)
        assertEquals("ssh-ed25519", SshKeyType.fromWireKey(blob))
    }

    @Test
    fun unknownKeyTypeWhenBlobIsTooShort() {
        assertEquals("unknown", SshKeyType.fromWireKey(ByteArray(0)))
        assertEquals("unknown", SshKeyType.fromWireKey(byteArrayOf(0, 0, 0, 9)))
    }

    @Test
    fun formatsHostPort() {
        assertEquals("192.168.5.201:22", formatHostPort("192.168.5.201", 22))
        assertEquals("example.com:2222", formatHostPort("example.com", 2222))
        assertEquals("[::1]:22", formatHostPort("::1", 22))
    }
}
