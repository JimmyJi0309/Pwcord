package com.jimmyji.pwcord

import androidx.room.Room
import com.jimmyji.pwcord.data.KnownHostRepository
import com.jimmyji.pwcord.data.PwcordDatabase
import com.jimmyji.pwcord.data.RunStatusRepository
import com.jimmyji.pwcord.data.SnippetRepository
import com.jimmyji.pwcord.data.crypto.CryptoBox
import com.jimmyji.pwcord.data.ssh.JSchSshRunner
import com.jimmyji.pwcord.data.ssh.SshRunner

/**
 * 手写依赖注入容器（不引入 Hilt）。由 [PwcordApp] 创建并持有，是唯一的全局对象来源。
 */
class AppContainer(app: PwcordApp) {

    private val database: PwcordDatabase = Room.databaseBuilder(
        app,
        PwcordDatabase::class.java,
        "pwcord.db",
    ).build()

    val cryptoBox: CryptoBox = CryptoBox()

    val snippetRepository: SnippetRepository =
        SnippetRepository(database.snippetDao(), cryptoBox)

    val knownHostRepository: KnownHostRepository =
        KnownHostRepository(database.knownHostDao())

    val runStatusRepository: RunStatusRepository = RunStatusRepository()

    /** 默认 SSH 实现；接口保留，将来可替换协议栈。 */
    val sshRunner: SshRunner = JSchSshRunner(database.knownHostDao())
}
