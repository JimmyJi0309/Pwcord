package com.jimmyji.pwcord.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** known_hosts 的读写。信任动作由 UI 在用户确认指纹后触发。 */
class KnownHostRepository(
    private val dao: KnownHostDao,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    fun find(hostPort: String): KnownHost? = dao.get(hostPort)

    suspend fun trust(hostPort: String, keyType: String, fingerprintSha256: String) =
        withContext(io) {
            dao.upsert(
                KnownHost(
                    hostPort = hostPort,
                    keyType = keyType,
                    fingerprintSha256 = fingerprintSha256,
                    addedAt = System.currentTimeMillis(),
                ),
            )
        }
}
