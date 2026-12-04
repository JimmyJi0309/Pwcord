package com.jimmyji.pwcord.ui.list

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.jimmyji.pwcord.R
import com.jimmyji.pwcord.data.RunOutcome
import com.jimmyji.pwcord.data.ssh.RunResult
import com.jimmyji.pwcord.ui.common.copyToClipboard

/**
 * 执行结果结果页：等宽 stdout、弱化但可见的 stderr、退出码与复制输出。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunResultSheet(
    outcome: RunOutcome,
    onDismiss: () -> Unit,
) {
    val (stdout, stderr, exitCode) = when (val result = outcome.result) {
        is RunResult.Success -> Triple(result.stdout, result.stderr, result.exitCode)
        is RunResult.ExitNonZero -> Triple(result.stdout, result.stderr, result.exitCode)
        else -> return
    }
    val context = LocalContext.current
    val resultTitle = stringResource(R.string.result_title)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.result_title),
                style = MaterialTheme.typography.titleLarge,
            )

            if (stdout.isBlank()) {
                Text(
                    text = stringResource(R.string.result_no_output),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = stdout,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                )
            }

            if (stderr.isNotBlank()) {
                Text(
                    text = stringResource(R.string.result_stderr_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stderr,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp)
                        .verticalScroll(rememberScrollState()),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.result_exit_code, exitCode),
                    style = MaterialTheme.typography.labelLarge,
                )
                Button(
                    onClick = {
                        val textToCopy = buildString {
                            append(stdout)
                            if (stderr.isNotBlank()) {
                                if (isNotEmpty()) append('\n')
                                append(stderr)
                            }
                        }
                        copyToClipboard(
                            context = context,
                            label = resultTitle,
                            text = textToCopy,
                            sensitive = true,
                        )
                        Toast.makeText(context, R.string.result_copied, Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Text(stringResource(R.string.result_copy))
                }
            }
        }
    }
}
