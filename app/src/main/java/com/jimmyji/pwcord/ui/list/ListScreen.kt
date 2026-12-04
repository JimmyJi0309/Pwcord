package com.jimmyji.pwcord.ui.list

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jimmyji.pwcord.PwcordApp
import com.jimmyji.pwcord.R
import com.jimmyji.pwcord.data.RunOutcome
import com.jimmyji.pwcord.data.ssh.RunResult
import com.jimmyji.pwcord.ui.common.copyToClipboard
import com.jimmyji.pwcord.ui.common.relativeTimeText
import com.jimmyji.pwcord.ui.common.statusVisual
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ListScreen(
    onAddSnippet: () -> Unit,
    onEditSnippet: (Long) -> Unit,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as PwcordApp
    val copyCommandLabel = stringResource(R.string.list_menu_copy_command)
    val commandCopiedText = stringResource(R.string.list_command_copied)
    val viewModel: ListViewModel = viewModel(factory = ListViewModel.factory(app.container, app))

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingOutcome by viewModel.pendingOutcome.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var aboutMenuExpanded by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SnippetItem?>(null) }
    var resultSheet by remember { mutableStateOf<RunOutcome?>(null) }
    var hostKeyDialog by remember { mutableStateOf<RunOutcome?>(null) }

    // API 33+ 首次执行前申请通知权限；被拒绝也要执行，只是没有通知。
    var pendingRunId by remember { mutableStateOf<Long?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        pendingRunId?.let(viewModel::run)
        pendingRunId = null
    }

    fun startRun(snippetId: Long) {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingRunId = snippetId
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.run(snippetId)
        }
    }

    LaunchedEffect(pendingOutcome) {
        val outcome = pendingOutcome ?: return@LaunchedEffect
        when (val result = outcome.result) {
            is RunResult.Success, is RunResult.ExitNonZero -> resultSheet = outcome
            is RunResult.HostKeyUnknown, is RunResult.HostKeyMismatch -> hostKeyDialog = outcome
            is RunResult.AuthFailed -> {
                snackbarHostState.showSnackbar(result.detail)
                viewModel.consumeOutcome(outcome)
            }
            // 超时/网络错误已由状态行展示，无需弹窗。
            RunResult.Timeout, is RunResult.NetworkError -> viewModel.consumeOutcome(outcome)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    Box {
                        IconButton(onClick = { aboutMenuExpanded = true }) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.list_more),
                            )
                        }
                        DropdownMenu(
                            expanded = aboutMenuExpanded,
                            onDismissRequest = { aboutMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.list_about)) },
                                onClick = {
                                    aboutMenuExpanded = false
                                    onOpenAbout()
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddSnippet) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.list_add))
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (!state.loaded) {
            Box(modifier = Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }

        if (state.items.isEmpty()) {
            EmptyState(modifier = Modifier.fillMaxSize().padding(padding))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.items, key = { it.snippet.id }) { item ->
                    SnippetCard(
                        item = item,
                        onRun = { startRun(item.snippet.id) },
                        onEdit = { onEditSnippet(item.snippet.id) },
                        onCopyCommand = {
                            copyToClipboard(
                                context = context,
                                label = copyCommandLabel,
                                text = item.snippet.command,
                                sensitive = false,
                            )
                            scope.launch { snackbarHostState.showSnackbar(commandCopiedText) }
                        },
                        onDelete = { deleteTarget = item },
                    )
                }
            }
        }

        deleteTarget?.let { target ->
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                title = { Text(stringResource(R.string.list_delete_title)) },
                text = {
                    Text(
                        stringResource(R.string.list_delete_message, target.snippet.name),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.delete(target.snippet.id)
                            deleteTarget = null
                        },
                    ) {
                        Text(stringResource(R.string.list_delete_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTarget = null }) {
                        Text(stringResource(R.string.list_delete_cancel))
                    }
                },
            )
        }
    }

    resultSheet?.let { outcome ->
        RunResultSheet(
            outcome = outcome,
            onDismiss = {
                resultSheet = null
                viewModel.consumeOutcome(outcome)
            },
        )
    }

    hostKeyDialog?.let { outcome ->
        when (val result = outcome.result) {
            is RunResult.HostKeyUnknown -> HostKeyUnknownDialog(
                result = result,
                onTrust = {
                    hostKeyDialog = null
                    viewModel.trustHostKey(
                        outcome = outcome,
                        hostPort = result.hostPort,
                        keyType = result.keyType,
                        fingerprint = result.fingerprint,
                    )
                },
                onDismiss = {
                    hostKeyDialog = null
                    viewModel.consumeOutcome(outcome)
                },
            )

            is RunResult.HostKeyMismatch -> HostKeyMismatchDialog(
                result = result,
                onDismiss = {
                    hostKeyDialog = null
                    viewModel.consumeOutcome(outcome)
                },
            )

            else -> Unit
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Filled.Terminal,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.list_empty_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = stringResource(R.string.list_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SnippetCard(
    item: SnippetItem,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onCopyCommand: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    enabled = !item.running,
                    onClick = onRun,
                    onLongClick = { menuExpanded = true },
                ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.snippet.name,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = item.snippet.command,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${item.snippet.username}@${item.snippet.host}:${item.snippet.port}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatusRow(item)
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.list_menu_edit)) },
                onClick = {
                    menuExpanded = false
                    onEdit()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.list_menu_copy_command)) },
                onClick = {
                    menuExpanded = false
                    onCopyCommand()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.list_menu_delete)) },
                onClick = {
                    menuExpanded = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun StatusRow(item: SnippetItem) {
    if (item.running) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            Text(
                text = stringResource(R.string.list_status_running),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val state = item.state ?: return
    val visual = statusVisual(state)
    val lastRunAt = item.snippet.lastRunAt
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = visual.icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = visual.color,
        )
        Text(
            text = stringResource(visual.labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (lastRunAt != null) {
            Text(
                text = "·",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = relativeTimeText(lastRunAt),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
