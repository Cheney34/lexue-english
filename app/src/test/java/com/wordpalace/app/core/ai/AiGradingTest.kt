package com.wordpalace.app.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiGradingTest {

    @Test
    fun `endpoint normalization handles base v1 and full url`() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            AiConfig.endpointFor("https://api.openai.com/v1"),
        )
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            AiConfig.endpointFor("https://api.openai.com/v1/"),
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            AiConfig.endpointFor("https://api.deepseek.com"),
        )
        assertEquals(
            "https://example.com/v1/chat/completions",
            AiConfig.endpointFor(" https://example.com/v1/ "),
        )
        assertEquals(
            "https://proxy.example.com/openai/v1/chat/completions",
            AiConfig.endpointFor("https://proxy.example.com/openai/v1/chat/completions"),
        )
        assertEquals("", AiConfig.endpointFor("   "))
    }

    @Test
    fun `transcription endpoint is derived from the same base url`() {
        assertEquals(
            "https://api.openai.com/v1/audio/transcriptions",
            AiConfig.transcriptionEndpointFor("https://api.openai.com/v1"),
        )
        assertEquals(
            "https://api.deepseek.com/v1/audio/transcriptions",
            AiConfig.transcriptionEndpointFor("https://api.deepseek.com"),
        )
        assertEquals(
            "https://proxy.example.com/openai/audio/transcriptions",
            AiConfig.transcriptionEndpointFor("https://proxy.example.com/openai/chat/completions"),
        )
        assertEquals("", AiConfig.transcriptionEndpointFor("   "))
    }

    @Test
    fun `transcription requires api key base url and stt model`() {
        assertTrue(AiConfig(apiKey = "sk-x").isTranscriptionConfigured)
        assertTrue(!AiConfig(apiKey = "sk-x", sttModel = "").isTranscriptionConfigured)
        assertTrue(!AiConfig(apiKey = "", sttModel = "whisper-1").isTranscriptionConfigured)
    }

    @Test
    fun `config is configured only when key base and model are present`() {
        assertTrue(AiConfig(apiKey = "sk-x").isConfigured)
        assertTrue(!AiConfig(apiKey = "").isConfigured)
        assertTrue(!AiConfig(baseUrl = "").isConfigured)
        assertTrue(!AiConfig(model = "").isConfigured)
    }

    @Test
    fun `parse feedback json inside code fences`() {
        val raw = """
            ```json
            {"score": 88, "corrected": "I have a dream.", "comment": "语法正确\n表达自然", "tips": ["多用具体动词", "注意时态"]}
            ```
        """.trimIndent()
        val fb = AiGrading.parseFeedback(raw)
        assertEquals(88, fb.score)
        assertEquals("I have a dream.", fb.corrected)
        assertEquals("语法正确\n表达自然", fb.comment)
        assertEquals(listOf("多用具体动词", "注意时态"), fb.tips)
        assertEquals("不错，小改一下更自然", fb.verdict)
    }

    @Test
    fun `parse feedback clamps score range`() {
        val fb = AiGrading.parseFeedback("""{"score": 150, "corrected": "x", "comment": "c", "tips": []}""")
        assertEquals(100, fb.score)
        val low = AiGrading.parseFeedback("""{"score": -3, "corrected": "x", "comment": "c"}""")
        assertEquals(0, low.score)
    }

    @Test
    fun `non json reply is shown as comment without invented score`() {
        val fb = AiGrading.parseFeedback("这句话整体不错，但主谓一致需要检查。")
        assertEquals(0, fb.score)
        assertEquals("", fb.corrected)
        assertEquals("这句话整体不错，但主谓一致需要检查。", fb.comment)
        assertTrue(fb.tips.isEmpty())
    }

    @Test
    fun `prompts mention target word and sentence`() {
        val sp = AiGrading.sentencePrompt("apple", "I like apple.")
        assertTrue(sp.contains("apple") && sp.contains("I like apple.") && sp.contains("\"score\""))
        assertTrue(AiGrading.wordPrompt("apple").contains("apple"))
        val lp = AiGrading.libraryPrompt("Unit 1 notes apple")
        assertTrue(lp.contains("Unit 1 notes apple") && lp.contains("标题：") && lp.contains("生词表"))
        val tp = AiGrading.translationPrompt("Hello world")
        assertTrue(tp.contains("Hello world") && tp.contains("简体中文"))
    }

    @Test
    fun `mask key hides middle characters`() {
        assertEquals("sk-a…1234", AiConfigStore.maskKey("sk-abcdef1234"))
        assertEquals("未设置", AiConfigStore.maskKey("  "))
    }
}