package com.wordpalace.app.core.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechEngineTest {

    @Test
    fun `default engine is offline vosk`() {
        assertEquals(SpeechEngine.OFFLINE, SpeechEngine.fromKey(null))
        assertEquals(SpeechEngine.OFFLINE, SpeechEngine.fromKey(""))
        assertEquals(SpeechEngine.OFFLINE, SpeechEngine.fromKey("google-unknown"))
    }

    @Test
    fun `engine keys round trip`() {
        SpeechEngine.entries.forEach { e ->
            assertEquals(e, SpeechEngine.fromKey(e.key))
        }
    }

    @Test
    fun `offline selection falls back to ai or system for chinese voice notes`() {
        // 测试进程里 SpeechEngineStore 默认就是 OFFLINE（未 init 时不改设置）
        assertEquals(SpeechEngine.AI, SpeechSessionFactory.effectiveEngine("zh-CN", aiConfigured = true))
        assertEquals(SpeechEngine.SYSTEM, SpeechSessionFactory.effectiveEngine("zh-CN", aiConfigured = false))
        assertEquals(SpeechEngine.OFFLINE, SpeechSessionFactory.effectiveEngine("en-US", aiConfigured = false))
    }

    @Test
    fun `wav bytes have 44 byte header and correct sizes`() {
        val pcm = ByteArray(3200) { 1 }
        val wav = AiSpeechSession.wavBytes(pcm, 16000)
        assertEquals(44 + 3200, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
        fun le32(off: Int): Int =
            (wav[off].toInt() and 0xFF) or
                ((wav[off + 1].toInt() and 0xFF) shl 8) or
                ((wav[off + 2].toInt() and 0xFF) shl 16) or
                ((wav[off + 3].toInt() and 0xFF) shl 24)
        fun le16(off: Int): Int = (wav[off].toInt() and 0xFF) or ((wav[off + 1].toInt() and 0xFF) shl 8)
        assertEquals(36 + 3200, le32(4))
        assertEquals(1, le16(20))       // PCM
        assertEquals(1, le16(22))       // mono
        assertEquals(16000, le32(24))   // sample rate
        assertEquals(32000, le32(28))   // byte rate
        assertEquals(16, le16(34))      // bits per sample
        assertEquals(3200, le32(40))    // data size
    }
}