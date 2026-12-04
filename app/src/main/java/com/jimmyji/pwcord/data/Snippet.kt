package com.jimmyji.pwcord.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 认证方式：密码 或 私钥（私钥可带 passphrase）。 */
enum class AuthType { PASSWORD, PRIVATE_KEY }

/** 一次执行结束后的终态，用于列表状态行展示。 */
enum class RunState { SUCCESS, EXIT_NON_ZERO, TIMEOUT, AUTH_FAILED, HOST_KEY_MISMATCH, NETWORK_ERROR }

/**
 * 片段：连接信息与凭据内联，不建 servers 表，也不做「服务器别名」。
 *
 * 凭据字段一律是 Base64 文本（[Base64Codec]），不使用 ByteArray：
 * ByteArray 没重写 equals，会让 data class 相等性退化为引用比较，进而破坏
 * Flow 的 distinctUntilChanged 与 Compose 稳定性。枚举由 Room 内置转换器存 name()，
 * 本项目不写任何 TypeConverter。
 */
@Entity(tableName = "snippets")
data class Snippet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val command: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val authType: AuthType,
    val passwordEnc: String? = null,
    val keyEnc: String? = null,
    val passphraseEnc: String? = null,
    /** 命令执行超时（毫秒）。 */
    val timeoutMs: Int = 30_000,
    /** 握手与认证超时（毫秒）。 */
    val connectTimeoutMs: Int = 10_000,
    val lastRunState: RunState? = null,
    val lastRunAt: Long? = null,
)
