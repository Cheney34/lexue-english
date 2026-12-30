package com.wordpalace.app.feature.library

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.ai.AiClient
import com.wordpalace.app.core.ai.AiConfigStore
import com.wordpalace.app.core.ai.AiGrading
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.library.LibraryStore
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/** 文库笔记详情（2.3）：编辑标题/正文、保存、删除、AI 整理（草稿确认后才替换正文） */
@Composable
fun NoteDetailScreen(
    noteId: String,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val scope = rememberCoroutineScope()
    val notes by LibraryStore.notes.collectAsStateWithLifecycle()
    val note = notes.firstOrNull { it.id == noteId }
    val aiConfig by AiConfigStore.config.collectAsStateWithLifecycle()

    var title by remember(noteId) { mutableStateOf(note?.title.orEmpty()) }
    var content by remember(noteId) { mutableStateOf(note?.content.orEmpty()) }
    var seeded by remember(noteId) { mutableStateOf(note != null) }
    var saving by remember { mutableStateOf(false) }
    var savedHint by remember { mutableStateOf<String?>(null) }
    var showDelete by remember { mutableStateOf(false) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiDraft by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(note?.id) {
        if (!seeded && note != null) {
            title = note.title
            content = note.content
            seeded = true
        }
    }

    fun save(extraHint: String? = null) {
        if (saving || note == null) return
        saving = true
        savedHint = null
        scope.launch {
            LibraryStore.saveNote(noteId, title, content, note.source)
            saving = false
            savedHint = extraHint ?: "已保存"
        }
    }

    // 2.5：空白笔记（从未写入正文）返回时自动删除，不在文库留垃圾
    fun leave() {
        if (note != null && note.content.isBlank() && content.isBlank()) {
            scope.launch {
                LibraryStore.deleteNote(noteId)
                onBack()
            }
        } else {
            onBack()
        }
    }
    BackHandler { leave() }

    fun runAiOrganize() {
        if (aiLoading || content.isBlank()) return
        val cfg = AiConfigStore.config.value
        if (!cfg.isConfigured) {
            aiError = "尚未配置 AI API"
            return
        }
        aiLoading = true
        aiError = null
        aiDraft = null
        scope.launch {
            val res = AiClient.chat(
                config = cfg,
                messages = listOf(
                    AiClient.Message("system", AiGrading.SYSTEM_TEACHER),
                    AiClient.Message("user", AiGrading.libraryPrompt(content)),
                ),
                maxTokens = 1200,
                temperature = 0.3,
            )
            res.fold(
                onSuccess = { aiDraft = it },
                onFailure = { aiError = it.message ?: "AI 整理失败" },
            )
            aiLoading = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { leave() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(text = "笔记", style = MaterialTheme.typography.headlineSmall)
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("标题") },
            singleLine = true,
            shape = MaterialTheme.shapes.large,
        )
        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("正文（Markdown / 纯文本）") },
            minLines = 10,
            shape = MaterialTheme.shapes.large,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            PushButton(
                text = if (saving) "保存中…" else "💾 保存",
                onClick = { save() },
                modifier = Modifier.weight(1f),
                containerColor = DuoGreen,
                shadowColor = DuoGreenShadow,
                enabled = !saving && note != null && content.isNotBlank(),
                height = 48.dp,
            )
            OutlinedButton(
                onClick = { showDelete = true },
                modifier = Modifier.weight(1f),
                enabled = note != null,
            ) { Text("删除笔记") }
        }
        savedHint?.let {
            Text(text = "✅ $it", style = MaterialTheme.typography.bodySmall, color = DuoGreen)
        }

        SectionCard(title = "AI 整理") {
            if (!aiConfig.isConfigured) {
                Text(
                    text = "配置个人 AI API 后，可以让 AI 修正 OCR 错字、提炼要点并整理成复习笔记；整理稿需要你确认后才会替换正文。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onOpenAiSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("去配置 AI API")
                }
            } else {
                PushButton(
                    text = if (aiLoading) "AI 整理中…" else "🤖 AI 整理正文",
                    onClick = { runAiOrganize() },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DuoBlue,
                    shadowColor = DuoBlueShadow,
                    enabled = !aiLoading && content.isNotBlank(),
                    height = 46.dp,
                )
                aiError?.let {
                    Text(text = "⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                aiDraft?.let { draft ->
                    Text(
                        text = "AI 整理稿（确认后才会替换正文）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = draft,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(spacing.md),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        PushButton(
                            text = "采用为正文",
                            onClick = {
                                content = draft
                                if (title.isBlank()) title = extractTitle(draft)
                                aiDraft = null
                            },
                            modifier = Modifier.weight(1f),
                            containerColor = DuoGreen,
                            shadowColor = DuoGreenShadow,
                            height = 44.dp,
                        )
                        OutlinedButton(
                            onClick = { aiDraft = null },
                            modifier = Modifier.weight(1f),
                        ) { Text("放弃") }
                    }
                }
            }
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("删除这篇笔记？") },
            text = { Text("删除后无法恢复（本地保存，没有云端副本）。") },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    scope.launch {
                        LibraryStore.deleteNote(noteId)
                        onBack()
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("取消") }
            },
        )
    }
}

/** 从 AI 整理稿的第一行「标题：xxx」提取标题（没有则用第一行非空文本） */
internal fun extractTitle(draft: String): String {
    val lines = draft.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    val first = lines.firstOrNull().orEmpty()
    val title = if (first.startsWith("标题：") || first.startsWith("标题:")) {
        first.substringAfter("标题：").substringAfter("标题:").trim()
    } else {
        first.trimStart('#', ' ', '　')
    }
    return title.take(30).ifBlank { "AI 整理笔记" }
}