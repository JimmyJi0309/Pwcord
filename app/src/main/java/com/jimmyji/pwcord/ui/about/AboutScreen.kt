package com.jimmyji.pwcord.ui.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jimmyji.pwcord.BuildConfig
import com.jimmyji.pwcord.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    var showLicense by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    val githubUrl = stringResource(R.string.about_url_github)
    val androidxUrl = stringResource(R.string.about_url_androidx)
    val kotlinUrl = stringResource(R.string.about_url_kotlin)
    val jschUrl = stringResource(R.string.about_url_jsch)

    fun openUrl(url: String) {
        // 没有可用浏览器时不要崩溃，保持页面可用。
        runCatching { uriHandler.openUri(url) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.about_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.about_description),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            HorizontalDivider()

            Section(title = stringResource(R.string.about_license)) {
                LinkText(
                    text = stringResource(R.string.about_gpl_link),
                    onClick = { showLicense = true },
                )
            }

            Section(title = stringResource(R.string.about_source_title)) {
                LinkText(
                    text = stringResource(R.string.about_source_link),
                    onClick = { openUrl(githubUrl) },
                )
            }

            Section(title = stringResource(R.string.about_privacy_title)) {
                Text(
                    text = stringResource(R.string.about_privacy),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Section(title = stringResource(R.string.about_third_party_title)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    LinkText(
                        text = stringResource(R.string.about_third_party_androidx),
                        onClick = { openUrl(androidxUrl) },
                    )
                    LinkText(
                        text = stringResource(R.string.about_third_party_kotlin),
                        onClick = { openUrl(kotlinUrl) },
                    )
                    LinkText(
                        text = stringResource(R.string.about_third_party_jsch),
                        onClick = { openUrl(jschUrl) },
                    )
                }
            }
        }
    }

    if (showLicense) {
        LicenseDialog(onDismiss = { showLicense = false })
    }
}

/** 小标题统一大一号（titleMedium），使用正文颜色而不是蓝色。 */
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        content()
    }
}

/** 只有可跳转的链接才使用主色（蓝色），并且整行可点击。 */
@Composable
private fun LinkText(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    )
}

/** 本地 LICENSE 查看入口：读取 res/raw 中的 GPL-3.0 全文，不新增第 4 个导航屏幕。 */
@Composable
private fun LicenseDialog(onDismiss: () -> Unit) {
    val resources = LocalResources.current
    val licenseText = remember {
        resources.openRawResource(R.raw.gpl_3_0)
            .bufferedReader()
            .use { it.readText() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 3.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, top = 12.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.about_license_dialog_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.about_close),
                        )
                    }
                }
                HorizontalDivider()
                SelectionContainer {
                    Text(
                        text = licenseText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    )
                }
            }
        }
    }
}
