package com.wordpalace.app.feature.library

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.ai.AiClient
import com.wordpalace.app.core.ai.AiConfigStore
import com.wordpalace.app.core.ai.AiGrading
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.DuoPurple
import com.wordpalace.app.core.design.DuoPurpleShadow
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.library.LibraryStore
import com.wordpalace.app.core.ocr.OcrEngine
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 笔记 OCR（2.3）：选图 → Tesseract 离线英文 OCR → 可编辑文本 →（可选）AI 整理草稿 → 确认保存到个人文库。
 */
@Composable
fun OcrScreen(
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenAiSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aiConfig by AiConfigStore.config.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var ocrLoading by remember { mutableStateOf(false) }
    var ocrError by remember { mutableStateOf<String?>(null) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiDraft by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var usedAi by remember { mutableStateOf(false) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var aiOcrLoading by remember { mutableStateOf(false) }
    var aiOcrError by remember { mutableStateOf<String?>(null) }

    fun runOcr(uri: Uri) {
        ocrLoading = true
        ocrError = null
        aiDraft = null
        aiError = null
        scope.launch {
            val res = withContext(Dispatchers.IO) { OcrEngine.recognize(context, uri) }
            ocrLoading = false
            res.fold(
                onSuccess = { text ->
                    content = text
                    if (title.isBlank()) {
                        title = "OCR 笔记 " + SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date())
                    }
                    if (text.isBlank()) ocrError = "没有识别到文字，换一张更清晰、光线更好的图片试试"
                },
                onFailure = { ocrError = it.message ?: "OCR 识别失败" },
            )
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pickedUri = uri
            aiOcrError = null
            usedAi = false
            runOcr(uri)
        }
    }

    fun runAiVision() {
        val uri = pickedUri ?: return
        if (aiOcrLoading) return
        val cfg = AiConfigStore.config.value
        if (!cfg.isConfigured) {
            aiOcrError = "尚未配置 AI API：需要配置支持图片（视觉）的模型，如 gpt-4o、qwen-vl-max、glm-4v 等"
            return
        }
        aiOcrLoading = true
        aiOcrError = null
        scope.launch {
            val bytes = withContext(Dispatchers.IO) { compressForAi(context, uri) }
            if (bytes == null) {
                aiOcrLoading = false
                aiOcrError = "读取图片失败，请换一张图片"
                return@launch
            }
            val prompt = "请把这张图片里的所有手写或印刷文字完整识别出来，保持原有的换行与分段；只输出识别到的文字本身，不要解释，也不要增删内容。"
            val res = AiClient.chatVision(config = cfg, prompt = prompt, imageBytes = bytes, mime = "image/jpeg", maxTokens = 1500)
            aiOcrLoading = false
            res.fold(
                onSuccess = { text ->
                    val cleaned = text.trim()
                    if (cleaned.isEmpty()) {
                        aiOcrError = "AI 没有识别到文字，换一张更清晰的图片试试"
                    } else {
                        content = cleaned
                        usedAi = true
                        aiDraft = null
                        aiError = null
                        if (title.isBlank()) title = "AI 识图笔记 " + SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date())
                    }
                },
                onFailure = { aiOcrError = it.message ?: "AI 识图失败" },
            )
        }
    }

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
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(text = "笔记 OCR 识别", style = MaterialTheme.typography.headlineSmall)
        }

        SectionCard(title = "1. 选择笔记图片") {
            Text(
                text = "离线 Tesseract（eng + chi_sim 模型）识别中文 / 英文 / 数字印刷体，不需要联网；选图后自动识别。手写、歪斜或花体字请用下面的「AI 识图」。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (pickedUri != null) {
                OutlinedButton(
                    onClick = { runAiVision() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !aiOcrLoading,
                ) { Text(if (aiOcrLoading) "AI 正在识图…" else "🤖 AI 识图（手写 / 复杂排版）") }
                aiOcrError?.let {
                    Text(text = "⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Text(
                    text = "AI 识图会把图片发给你配置的视觉模型（如 gpt-4o / qwen-vl / glm-4v），可识别手写文字，按服务商计费；离线 Tesseract 不支持手写。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PushButton(
                text = if (ocrLoading) "正在识别图片…" else "📷 选择图片并识别",
                onClick = { picker.launch("image/*") },
                modifier = Modifier.fillMaxWidth(),
                containerColor = DuoBlue,
                shadowColor = DuoBlueShadow,
                enabled = !ocrLoading,
                height = 48.dp,
            )
            if (ocrLoading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(text = "OCR 识别中，首次会释放英文模型…", style = MaterialTheme.typography.bodySmall)
                }
            }
            ocrError?.let {
                Text(text = "⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

        if (content.isNotBlank() || ocrLoading || ocrError != null) {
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
                label = { Text("OCR 结果（可手动修改）") },
                minLines = 8,
                shape = MaterialTheme.shapes.large,
            )
        }

        SectionCard(title = "2. AI 整理（可选）") {
            if (!aiConfig.isConfigured) {
                Text(
                    text = "配置个人 AI API 后，可以让 AI 修正 OCR 错字、提炼要点、整理生词表，生成清晰笔记草稿（确认后才会入库）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onOpenAiSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("去配置 AI API")
                }
            } else {
                PushButton(
                    text = if (aiLoading) "AI 整理中…" else "🤖 AI 整理成笔记",
                    onClick = { runAiOrganize() },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DuoPurple,
                    shadowColor = DuoPurpleShadow,
                    enabled = !aiLoading && content.isNotBlank(),
                    height = 46.dp,
                )
                aiError?.let {
                    Text(text = "⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                aiDraft?.let { draft ->
                    Text(
                        text = "AI 整理稿（确认后才会采用）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = draft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(spacing.md))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        PushButton(
                            text = "采用为正文",
                            onClick = {
                                content = draft
                                if (title.isBlank() || title.startsWith("OCR 笔记")) title = extractTitle(draft)
                                usedAi = true
                                aiDraft = null
                            },
                            modifier = Modifier.weight(1f),
                            containerColor = DuoGreen,
                            shadowColor = DuoGreenShadow,
                            height = 44.dp,
                        )
                        OutlinedButton(onClick = { aiDraft = null }, modifier = Modifier.weight(1f)) { Text("放弃") }
                    }
                }
            }
        }

        PushButton(
            text = if (saving) "保存中…" else "💾 保存到个人文库",
            onClick = {
                if (!saving && content.isNotBlank()) {
                    saving = true
                    scope.launch {
                        val n = LibraryStore.saveNote(
                            title = title,
                            content = content,
                            source = if (usedAi) "ai" else "ocr",
                        )
                        saving = false
                        onOpenNote(n.id)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            containerColor = DuoGreen,
            shadowColor = DuoGreenShadow,
            enabled = !saving && content.isNotBlank(),
        )
    }
}

/** 压缩图片到最长边 1600px 的 JPEG（85%），用于 AI 视觉识图 */
private fun compressForAi(context: android.content.Context, uri: Uri): ByteArray? {
    return try {
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        val maxSide = maxOf(bmp.width, bmp.height)
        val scaled = if (maxSide > 1600) {
            val ratio = 1600f / maxSide
            Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt().coerceAtLeast(1), (bmp.height * ratio).toInt().coerceAtLeast(1), true)
        } else bmp
        val out = java.io.ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        out.toByteArray()
    } catch (_: Exception) {
        null
    }
}
