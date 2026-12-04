package com.jimmyji.pwcord.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.jimmyji.pwcord.MainActivity
import com.jimmyji.pwcord.R
import com.jimmyji.pwcord.data.ssh.RunResult

/**
 * 执行通知的渠道与文案。渠道在 Application 中创建一次，IMPORTANCE_LOW。
 * 通知文案只根据 [RunResult] 生成，绝不包含密码、私钥或 passphrase。
 */
object RunNotifications {

    const val CHANNEL_ID = "run_status"
    const val NOTIFICATION_ID = 1001

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun preparing(context: Context): Notification = running(context, context.getString(R.string.notification_preparing))

    fun running(context: Context, snippetName: String): Notification =
        base(context)
            .setContentTitle(context.getString(R.string.notification_running_title, snippetName))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(0, 0, true)
            .build()

    fun result(context: Context, snippetName: String, result: RunResult): Notification {
        val (title, text) = when (result) {
            is RunResult.Success -> context.getString(R.string.notification_success) to excerpt(result.stdout, result.stderr)
            is RunResult.ExitNonZero -> context.getString(
                R.string.notification_exit_non_zero,
                result.exitCode,
            ) to excerpt(result.stdout, result.stderr)

            RunResult.Timeout -> context.getString(R.string.notification_timeout) to emptyExcerpt(context)
            is RunResult.AuthFailed -> context.getString(R.string.notification_auth_failed) to result.detail
            is RunResult.HostKeyUnknown -> context.getString(R.string.notification_host_key_unknown) to
                context.getString(R.string.notification_host_key_unknown_detail)

            is RunResult.HostKeyMismatch -> context.getString(R.string.notification_host_key_mismatch) to
                context.getString(R.string.notification_host_key_mismatch_detail)

            is RunResult.NetworkError -> context.getString(R.string.notification_network_error) to result.detail
        }
        return base(context)
            .setContentTitle(context.getString(R.string.notification_result_title, snippetName))
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$title：$text"))
            .setOngoing(false)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setProgress(0, 0, false)
            .build()
    }

    private fun base(context: Context): NotificationCompat.Builder {
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_run)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openApp)
    }

    private fun excerpt(stdout: String, stderr: String): String {
        val raw = stdout.ifBlank { stderr }
        if (raw.isBlank()) return EMPTY_OUTPUT
        return raw.replace(WHITESPACE, " ").trim().take(MAX_EXCERPT_LENGTH)
    }

    private fun emptyExcerpt(context: Context): String = context.getString(R.string.notification_no_output)

    private val WHITESPACE = Regex("\\s+")
    private const val MAX_EXCERPT_LENGTH = 200
    private const val EMPTY_OUTPUT = "（无输出）"
}
