package com.jimmyji.pwcord.data

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * 单数据库、两张表。v1 无迁移；不写 TypeConverter（枚举走 Room 内置转换）。
 */
@Database(
    entities = [Snippet::class, KnownHost::class],
    version = 1,
    exportSchema = false,
)
abstract class PwcordDatabase : RoomDatabase() {
    abstract fun snippetDao(): SnippetDao
    abstract fun knownHostDao(): KnownHostDao
}
