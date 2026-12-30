package com.wordpalace.app.feature.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.backup.BackupManager
import com.wordpalace.app.core.backup.WebDavClient
import com.wordpalace.app.core.backup.WebDavConfig
import com.wordpalace.app.core.backup.WebDavStore
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 备份与恢复（2.5）：本地导出/导入（SAF）+ WebDAV 上传/下载恢复。
 * 恢复前都必须二次确认（会覆盖当前学习数据、文库、阅读状态与相关设置）。
 */
@Composable
fun BackupScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by WebDavStore.config.collectAsStateWithLifecycle()

    var baseUrl by remember { mutableStateOf(saved.baseUrl) }
    var username by remember { mutableStateOf(saved.username) }
    var password by remember { mutableStateOf(saved.password) }
    var fileName by remember { mutableStateOf(saved.fileName) }
    var showPass by remember { mutableStateOf(false) }

    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageOk by remember { mutableStateOf(true) }
    var pendingLocalUri by remember { mutableStateOf<Uri?>(null) }
    var pendingWebDavJson by remember { mutableStateOf<String?>(null) }

    fun report(text: String, ok: Boolean) {
        message = text
        messageOk = ok
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val res = BackupManager.exportToUri(context, uri)
                busy = false
                res.fold({ report("✅ $it", true) }, { report("⚠ ${it.message}", false) })
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingLocalUri = uri
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(text = "备份与恢复", style = MaterialTheme.typography.headlineSmall)
        }

        // ---------- 本地备份 ----------
        SectionCard(title = "本地备份文件") {
            Text(
                text = "备份内容：单词卡与学习进度、打卡积分、个人文库笔记、短文已读/收藏、语音与提醒设置。不包含 AI API Key。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PushButton(
                text = if (busy) "处理中…" else "📤 导出备份到本地文件",
                onClick = {
                    val name = "lexue-backup-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".json"
                    exportLauncher.launch(name)
                },
                modifier = Modifier.fillMaxWidth(),
                containerColor = DuoGreen,
                shadowColor = DuoGreenShadow,
                enabled = !busy,
                height = 48.dp,
            )
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            ) { Text("📥 从本地备份文件恢复") }
        }

        // ---------- WebDAV ----------
        SectionCard(title = "WebDAV 云备份") {
            Text(
                text = "支持坚果云、Nextcloud、ownCloud 等 WebDAV 服务。填目录地址（以 / 结尾可不填），App 会在目录下读写备份文件。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("WebDAV 目录地址") },
                placeholder = { Text("https://dav.jianguoyun.com/dav/lexue/") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("用户名 / 邮箱") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("密码 / 应用专用密码") },
                singleLine = true,
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { TextButton(onClick = { showPass = !showPass }) { Text(if (showPass) "隐藏" else "显示") } },
                shape = MaterialTheme.shapes.large,
            )
            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("文件名") },
                supportingText = { Text("默认 lexue-backup.json") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            Text(
                text = "实际地址：${WebDavConfig(baseUrl, username, password, fileName).fileUrl.ifEmpty { "（未填写）" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = { WebDavStore.save(WebDavConfig(baseUrl, username, password, fileName)); report("WebDAV 设置已保存（密码仅存本机）", true) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("保存 WebDAV 设置") }
            PushButton(
                text = if (busy) "处理中…" else "☁️ 上传备份到 WebDAV",
                onClick = {
                    if (!busy) {
                        val cfg = WebDavConfig(baseUrl, username, password, fileName)
                        WebDavStore.save(cfg)
                        if (!cfg.isConfigured) {
                            report("请先填写 WebDAV 地址、用户名和密码", false)
                        } else {
                            busy = true
                            scope.launch {
                                val json = BackupManager.buildJson(context)
                                val res = WebDavClient.upload(cfg, json)
                                busy = false
                                res.fold({ report("✅ $it", true) }, { report("⚠ ${it.message}", false) })
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                height = 48.dp,
            )
            OutlinedButton(
                onClick = {
                    if (!busy) {
                        val cfg = WebDavConfig(baseUrl, username, password, fileName)
                        WebDavStore.save(cfg)
                        if (!cfg.isConfigured) {
                            report("请先填写 WebDAV 地址、用户名和密码", false)
                        } else {
                            busy = true
                            scope.launch {
                                val res = WebDavClient.download(cfg)
                                busy = false
                                res.fold(
                                    onSuccess = { pendingWebDavJson = it },
                                    onFailure = { report("⚠ ${it.message}", false) },
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            ) { Text("☁️ 从 WebDAV 下载并恢复") }
        }

        message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = if (messageOk) DuoGreen else MaterialTheme.colorScheme.error,
            )
        }
    }

    val pendingLocal = pendingLocalUri
    if (pendingLocal != null || pendingWebDavJson != null) {
        AlertDialog(
            onDismissRequest = {
                pendingLocalUri = null
                pendingWebDavJson = null
            },
            title = { Text("确认从备份恢复？") },
            text = { Text("恢复会覆盖当前设备上的单词卡、学习进度、打卡积分、文库笔记、短文已读状态和部分设置（不影响 AI API Key）。此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingLocal
                    val json = pendingWebDavJson
                    pendingLocalUri = null
                    pendingWebDavJson = null
                    busy = true
                    scope.launch {
                        val res = if (uri != null) {
                            BackupManager.importFromUri(context, uri)
                        } else {
                            BackupManager.restore(context, json.orEmpty())
                        }
                        busy = false
                        res.fold({ report("✅ $it", true) }, { report("⚠ ${it.message}", false) })
                    }
                }) { Text("确认恢复") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingLocalUri = null
                    pendingWebDavJson = null
                }) { Text("取消") }
            },
        )
    }
}