package com.jimmyji.pwcord.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.jimmyji.pwcord.AppContainer
import com.jimmyji.pwcord.PwcordApp
import com.jimmyji.pwcord.data.AuthType
import com.jimmyji.pwcord.data.Credentials
import com.jimmyji.pwcord.data.Snippet
import com.jimmyji.pwcord.data.ssh.RunResult
import com.jimmyji.pwcord.data.ssh.SshAuth
import com.jimmyji.pwcord.data.ssh.SshRequest
import com.jimmyji.pwcord.data.toRunState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 前台服务：一条命令的执行不因用户切走或锁屏而中断。
 *
 * 流程：onStartCommand 立即 startForeground（5 秒内必须）→ 串行执行 → 更新结果为通知
 * → stopForeground(DETACH) 保留结果通知 → stopSelf。
 *
 * 不使用 WorkManager，也不做重试链；HostKeyUnknown 的「信任后重试一次」由 UI 重新启动本服务完成。
 */
class RunCommandService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val runMutex = Mutex()
    private lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = (application as PwcordApp).container
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val snippetId = intent?.getLongExtra(EXTRA_SNIPPET_ID, INVALID_ID) ?: INVALID_ID
        if (snippetId == INVALID_ID) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        // 先进入前台，再加载片段：startForeground 必须在这里立刻调用。
        if (!enterForeground(RunNotifications.preparing(this), startId)) {
            return START_NOT_STICKY
        }

        scope.launch {
            try {
                runMutex.withLock { execute(snippetId) }
            } finally {
                ServiceCompat.stopForeground(this@RunCommandService, ServiceCompat.STOP_FOREGROUND_DETACH)
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun execute(snippetId: Long) {
        val snippet = container.snippetRepository.getById(snippetId) ?: return
        val statusRepository = container.runStatusRepository
        statusRepository.start(snippetId)
        updateNotification(RunNotifications.running(this, snippet.name))

        val result = try {
            val credentials = container.snippetRepository.loadCredentials(snippet)
            val request = snippet.toRequest(credentials)
            if (request == null) {
                RunResult.AuthFailed(getString(com.jimmyji.pwcord.R.string.error_missing_credentials))
            } else {
                container.sshRunner.run(request)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // 不吞异常：统一映射到结果类型，且不打印任何凭据。
            // 捕获 Throwable 是为了让 JSch/加密库在低版本 Android 上的 LinkageError 不至于杀死进程。
            RunResult.NetworkError(e.message ?: getString(com.jimmyji.pwcord.R.string.error_unknown))
        }

        val state = result.toRunState()
        statusRepository.finish(snippetId, state, result)
        if (state != null) {
            container.snippetRepository.updateLastRun(snippetId, state, System.currentTimeMillis())
        }
        updateNotification(RunNotifications.result(this, snippet.name, result))
    }

    private fun Snippet.toRequest(credentials: Credentials): SshRequest? {
        val auth = when (credentials.authType) {
            AuthType.PASSWORD -> credentials.password?.let { SshAuth.Password(it) }
            AuthType.PRIVATE_KEY -> credentials.privateKeyBytes?.let {
                SshAuth.PrivateKey(it, credentials.passphraseBytes)
            }
        } ?: return null

        return SshRequest(
            snippetId = id,
            host = host,
            port = port,
            username = username,
            auth = auth,
            command = command,
            connectTimeoutMs = connectTimeoutMs,
            timeoutMs = timeoutMs,
        )
    }

    private fun enterForeground(notification: Notification, startId: Int): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                RunNotifications.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            // API < 29 不设置 type。
            startForeground(RunNotifications.NOTIFICATION_ID, notification)
        }
        true
    } catch (e: RuntimeException) {
        // 例如权限被系统策略拒绝：不崩溃，直接结束本次服务。
        stopSelf(startId)
        false
    }

    private fun updateNotification(notification: Notification) {
        try {
            NotificationManagerCompat.from(this).notify(RunNotifications.NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS 被拒绝时仍要执行命令，只是没有通知。
        }
    }

    companion object {
        private const val EXTRA_SNIPPET_ID = "com.jimmyji.pwcord.extra.SNIPPET_ID"
        private const val INVALID_ID = -1L

        fun intent(context: Context, snippetId: Long): Intent =
            Intent(context, RunCommandService::class.java)
                .putExtra(EXTRA_SNIPPET_ID, snippetId)
    }
}
