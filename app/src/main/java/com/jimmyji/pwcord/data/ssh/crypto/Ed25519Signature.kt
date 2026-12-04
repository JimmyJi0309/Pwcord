package com.jimmyji.pwcord.data.ssh.crypto

import com.jcraft.jsch.SignatureEdDSA
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/**
 * JSch 的 Ed25519 签名提供者（注册到 `JSch.setConfig("ssh-ed25519", ...)`）。
 *
 * - `sign()` 返回 RFC 8032 的 64 字节裸签名（JSch 会自己包上算法名字符串）；
 * - `verify()` 接收 SSH 签名 blob（string 算法名 + string 裸签名），与 JSch 内置实现一致；
 * - 私钥是 OpenSSH 格式解析出来的 32 字节 seed。
 */
class Ed25519Signature : SignatureEdDSA {

    private var privateKey: ByteArray? = null
    private var publicKey: ByteArray? = null
    private val message = ByteArrayOutputStream()

    override fun init() {
        message.reset()
    }

    override fun setPrvKey(key: ByteArray) {
        privateKey = key.copyOf()
    }

    override fun setPubKey(key: ByteArray) {
        publicKey = key.copyOf()
    }

    override fun update(data: ByteArray) {
        message.write(data)
    }

    override fun sign(): ByteArray {
        val key = privateKey ?: error("Ed25519 private key not set")
        return Ed25519.sign(key, message.toByteArray())
    }

    override fun verify(signature: ByteArray): Boolean {
        val (algorithm, offset) = readSshString(signature, 0) ?: return false
        if (String(algorithm, StandardCharsets.US_ASCII) != SSH_NAME) return false
        val (rawSignature, _) = readSshString(signature, offset) ?: return false
        val key = publicKey ?: return false
        return Ed25519.verify(key, message.toByteArray(), rawSignature)
    }

    /** 读取 RFC 4251 的 string（4 字节大端长度 + 内容）。 */
    private fun readSshString(source: ByteArray, offset: Int): Pair<ByteArray, Int>? {
        if (offset + 4 > source.size) return null
        val length = ((source[offset].toInt() and 0xFF) shl 24) or
            ((source[offset + 1].toInt() and 0xFF) shl 16) or
            ((source[offset + 2].toInt() and 0xFF) shl 8) or
            (source[offset + 3].toInt() and 0xFF)
        val start = offset + 4
        if (length < 0 || start + length > source.size) return null
        return source.copyOfRange(start, start + length) to (start + length)
    }

    private companion object {
        const val SSH_NAME = "ssh-ed25519"
    }
}
