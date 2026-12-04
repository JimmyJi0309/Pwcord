package com.jimmyji.pwcord.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jimmyji.pwcord.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 相对时间文案：「刚刚」「3 分钟前」「2 小时前」「4 天前」，超过 7 天显示日期。
 * 用固定文案而不是 DateUtils，保证「刚刚」等中文表述符合设计。
 */
@Composable
fun relativeTimeText(epochMillis: Long): String {
    val diff = (System.currentTimeMillis() - epochMillis).coerceAtLeast(0L)
    return when {
        diff < TimeUnit.MINUTES.toMillis(1) ->
            stringResource(R.string.time_just_now)

        diff < TimeUnit.HOURS.toMillis(1) ->
            stringResource(R.string.time_minutes_ago, (diff / TimeUnit.MINUTES.toMillis(1)).toInt())

        diff < TimeUnit.DAYS.toMillis(1) ->
            stringResource(R.string.time_hours_ago, (diff / TimeUnit.HOURS.toMillis(1)).toInt())

        diff < TimeUnit.DAYS.toMillis(7) ->
            stringResource(R.string.time_days_ago, (diff / TimeUnit.DAYS.toMillis(1)).toInt())

        else -> SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            .format(Date(epochMillis))
    }
}
