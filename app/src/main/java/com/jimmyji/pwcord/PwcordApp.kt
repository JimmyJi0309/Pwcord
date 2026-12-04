package com.jimmyji.pwcord

import android.app.Application
import com.jimmyji.pwcord.data.ssh.SshCryptoConfig
import com.jimmyji.pwcord.service.RunNotifications

/**
 * 进程入口。创建 [AppContainer] 与通知渠道；除此之外没有全局可变单例。
 */
class PwcordApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // 必须早于任何 JSch Session：把纯 JVM 的 Ed25519 实现注册给 JSch。
        SshCryptoConfig.install()
        container = AppContainer(this)
        RunNotifications.createChannel(this)
    }
}
