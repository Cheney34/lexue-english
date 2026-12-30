package com.wordpalace.app.feature.ai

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.ai.AiClient
import com.wordpalace.app.core.ai.AiConfig
import com.wordpalace.app.core.ai.AiConfigStore
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/**
 * AI 设置（个人 AI API）：
 * - 任意 OpenAI 兼容接口（/chat/completions），可自定义 Base URL / API Key / 模型
 * - Key 仅存本机私有 SharedPreferences("lexue_ai")，不写日志、不进源码/Git、不参与备份导出
 * - 「测试连接」发一条最小对话验证配置
 */
@Composable
fun AiSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by AiConfigStore.config.collectAsStateWithLifecycle()

    var baseUrl by remember { mutableStateOf(saved.baseUrl) }
    var apiKey by remember { mutableStateOf(saved.apiKey) }
    var model by remember { mutableStateOf(saved.model) }
    var sttModel by remember { mutableStateOf(saved.sttModel) }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageOk by remember { mutableStateOf(true) }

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
            Text(text = "AI 设置", style = MaterialTheme.typography.headlineSmall)
        }

        SectionCard(title = "AI 接口（OpenAI 兼容）") {
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Base URL") },
                supportingText = { Text("例如 https://api.openai.com/v1 、https://api.deepseek.com/v1；也支持完整 …/chat/completions 地址") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("API Key") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "隐藏" else "显示") }
                },
                shape = MaterialTheme.shapes.large,
            )
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("模型名称") },
                supportingText = { Text("例如 gpt-4o-mini 、deepseek-chat 、qwen-plus 等接口支持的模型 ID") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            OutlinedTextField(
                value = sttModel,
                onValueChange = { sttModel = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("语音转文字模型（可选）") },
                supportingText = { Text("用于「语音识别引擎 → AI」，需服务商支持 /audio/transcriptions，如 whisper-1") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            Text(
                text = "对话地址：${AiConfig.endpointFor(baseUrl).ifEmpty { "（未填写）" }}\n语音识别地址：${AiConfig.transcriptionEndpointFor(baseUrl).ifEmpty { "（未填写）" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PushButton(
                text = "保存配置",
                onClick = {
                    AiConfigStore.save(AiConfig(baseUrl = baseUrl, apiKey = apiKey, model = model, sttModel = sttModel))
                    message = "已保存：${AiConfigStore.maskKey(apiKey)} · ${AiConfigStore.config.value.model}"
                    messageOk = true
                },
                modifier = Modifier.fillMaxWidth(),
                containerColor = DuoGreen,
                shadowColor = DuoGreenShadow,
            )
            OutlinedButton(
                onClick = {
                    if (!testing) {
                        testing = true
                        message = null
                        val cfg = AiConfig(baseUrl = baseUrl, apiKey = apiKey, model = model, sttModel = sttModel)
                        AiConfigStore.save(cfg)
                        scope.launch {
                            val r = AiClient.chat(
                                config = cfg,
                                messages = listOf(AiClient.Message("user", "请只回复两个字：成功")),
                                maxTokens = 16,
                                temperature = 0.0,
                            )
                            testing = false
                            r.fold(
                                onSuccess = {
                                    message = "连接成功，模型回复：${it.take(40)}"
                                    messageOk = true
                                },
                                onFailure = {
                                    message = it.message ?: "连接失败"
                                    messageOk = false
                                },
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !testing && apiKey.isNotBlank() && model.isNotBlank() && baseUrl.isNotBlank(),
            ) { Text(if (testing) "正在测试…" else "测试连接") }
            message?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (messageOk) DuoGreen else DuoRed,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        SectionCard(title = "说明") {
            Text(
                text = "• 支持任何 OpenAI 兼容的 /chat/completions 对话接口，不绑定特定厂商。\n" +
                    "• API Key 只保存在本机私有存储，不写入日志、源码或 Git，也不会随数据备份导出。\n" +
                    "• 当前 AI 用途：单词扩展讲解（词条详情页）、造句批改（拼写 / 读写评练习）、AI 语音转文字（/audio/transcriptions，需服务商支持）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}