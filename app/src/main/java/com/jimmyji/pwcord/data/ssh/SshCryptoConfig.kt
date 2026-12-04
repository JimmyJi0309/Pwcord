package com.jimmyji.pwcord.data.ssh

import com.jcraft.jsch.JSch
import com.jimmyji.pwcord.data.ssh.crypto.Ed25519Signature

/**
 * 启动时把纯 JVM 的 Ed25519 实现注册给 JSch。
 *
 * 背景：JSch 的 Ed25519 依赖 JDK15+ 的 EdDSA（multi-release JAR），Android 运行时不可用；
 * 规格又禁止引入 BouncyCastle，因此用项目内的 RFC 8032 实现补齐签名与验签。
 * 这是库级静态配置，不是应用状态，只允许在 Application 启动时调用一次。
 */
object SshCryptoConfig {

    fun install() {
        JSch.setConfig(SSH_NAME_ED25519, Ed25519Signature::class.java.name)
    }

    private const val SSH_NAME_ED25519 = "ssh-ed25519"
}
