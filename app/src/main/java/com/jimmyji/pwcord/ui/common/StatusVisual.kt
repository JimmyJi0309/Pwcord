package com.jimmyji.pwcord.ui.common

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.jimmyji.pwcord.R
import com.jimmyji.pwcord.data.RunState
import com.jimmyji.pwcord.ui.theme.StatusSuccess
import com.jimmyji.pwcord.ui.theme.StatusSuccessDark
import com.jimmyji.pwcord.ui.theme.StatusTimeout
import com.jimmyji.pwcord.ui.theme.StatusTimeoutDark

/** 状态 → 图标/文案/颜色，列表状态行与结果页共用。 */
data class StatusVisual(
    val icon: ImageVector,
    val labelRes: Int,
    val color: Color,
)

@Composable
fun statusVisual(state: RunState): StatusVisual {
    val dark = isSystemInDarkTheme()
    val errorColor = MaterialTheme.colorScheme.error
    return when (state) {
        RunState.SUCCESS -> StatusVisual(
            Icons.Filled.CheckCircle,
            R.string.list_status_success,
            if (dark) StatusSuccessDark else StatusSuccess,
        )

        RunState.EXIT_NON_ZERO -> StatusVisual(
            Icons.Filled.Error,
            R.string.list_status_exit_non_zero,
            errorColor,
        )

        RunState.TIMEOUT -> StatusVisual(
            Icons.Filled.Schedule,
            R.string.list_status_timeout,
            if (dark) StatusTimeoutDark else StatusTimeout,
        )

        RunState.AUTH_FAILED -> StatusVisual(
            Icons.Filled.Lock,
            R.string.list_status_auth_failed,
            errorColor,
        )

        RunState.HOST_KEY_MISMATCH -> StatusVisual(
            Icons.Filled.Warning,
            R.string.list_status_host_key_mismatch,
            errorColor,
        )

        RunState.NETWORK_ERROR -> StatusVisual(
            Icons.Filled.CloudOff,
            R.string.list_status_network_error,
            errorColor,
        )
    }
}
