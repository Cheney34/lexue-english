package com.wordpalace.app.core.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class TtsEngineTest {

    @Test
    fun `default tts engine is natural piper voice`() {
        assertEquals(TtsEngine.NATURAL, TtsEngine.fromKey(null))
        assertEquals(TtsEngine.NATURAL, TtsEngine.fromKey(""))
        assertEquals(TtsEngine.NATURAL, TtsEngine.fromKey("unknown"))
    }

    @Test
    fun `tts engine keys round trip`() {
        TtsEngine.entries.forEach { e ->
            assertEquals(e, TtsEngine.fromKey(e.key))
        }
    }
}