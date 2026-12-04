package com.jimmyji.pwcord.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * TOFU 信任的主机密钥记录。主键是 "host:port"（IPv6 用 "[addr]:port"）。
 * 只存指纹与密钥类型，不存原始密钥；不随片段删除级联。
 */
@Entity(tableName = "known_hosts")
data class KnownHost(
    @PrimaryKey val hostPort: String,
    val keyType: String,
    val fingerprintSha256: String,
    val addedAt: Long,
)
