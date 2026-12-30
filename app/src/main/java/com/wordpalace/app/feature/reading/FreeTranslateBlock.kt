package com.wordpalace.app.feature.reading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.translate.FreeTranslate
import kotlinx.coroutines.launch

/**
 * 免费翻译区块（2.6）：不需要任何 API Key，点击后依次尝试 微软翻译 → 有道翻译 → MyMemory → Google 翻译，
 * 成功后显示译文并标注实际生效的翻译源。
 */
@Composable
fun FreeTranslateBlock(
    sourceText: String,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf<String?>(null) }
    var provider by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        OutlinedButton(
            onClick = {
                if (!loading) {
                    loading = true
                    error = null
                    text = null
                    provider = ""
                    scope.launch {
                        val res = FreeTranslate.translate(sourceText)
                        loading = false
                        res.fold(
                            onSuccess = {
                                text = it.text
                                provider = it.provider
                            },
                            onFailure = { error = it.message ?: "免费翻译失败" },
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !loading && sourceText.isNotBlank(),
        ) {
            Text(if (loading) "免费翻译中…" else "🌐 免费翻译（微软 / 有道 / MyMemory）")
        }
        error?.let {
            Text(text = "⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        text?.let {
            Text(
                text = "免费译文 · $provider",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
            Text(text = it, style = MaterialTheme.typography.bodyMedium)
        }
    }
}