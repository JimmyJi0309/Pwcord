package com.jimmyji.pwcord.ui.list

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jimmyji.pwcord.R
import com.jimmyji.pwcord.data.ssh.RunResult

/**
 * 未知主机密钥：展示 SHA256 指纹，用户核对后信任并自动重试一次（两步 TOFU）。
 */
@Composable
fun HostKeyUnknownDialog(
    result: RunResult.HostKeyUnknown,
    onTrust: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.host_key_unknown_title)) },
        text = {
            Text(
                stringResource(
                    R.string.host_key_unknown_message,
                    result.hostPort,
                    result.keyType,
                    result.fingerprint,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = onTrust) {
                Text(stringResource(R.string.host_key_trust))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.host_key_cancel))
            }
        },
    )
}

/**
 * 已信任的主机密钥发生变更：只说明风险并阻止连接，不提供任何「忽略」按钮。
 */
@Composable
fun HostKeyMismatchDialog(
    result: RunResult.HostKeyMismatch,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.host_key_mismatch_title)) },
        text = {
            Text(
                stringResource(
                    R.string.host_key_mismatch_message,
                    result.expected,
                    result.actual,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.host_key_mismatch_confirm))
            }
        },
    )
}
