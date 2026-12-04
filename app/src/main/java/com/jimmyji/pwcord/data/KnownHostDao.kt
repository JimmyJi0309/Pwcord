package com.jimmyji.pwcord.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface KnownHostDao {

    /**
     * 同步查询：SSH 线程（Dispatchers.IO）里校验主机密钥时使用，
     * 不能在主线程调用。
     */
    @Query("SELECT * FROM known_hosts WHERE hostPort = :hostPort LIMIT 1")
    fun get(hostPort: String): KnownHost?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(knownHost: KnownHost)

    @Query("DELETE FROM known_hosts WHERE hostPort = :hostPort")
    suspend fun delete(hostPort: String)
}
