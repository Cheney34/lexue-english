package com.wordpalace.app.core.datastore

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeTest {

    @Test
    fun `fromKey parses every persisted key`() {
        ThemeMode.entries.forEach { mode ->
            assertEquals(mode, ThemeMode.fromKey(mode.key))
        }
    }

    @Test
    fun `fromKey falls back to SYSTEM for missing or unknown values`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("LIGHT"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("unknown"))
    }

    @Test
    fun `default theme state follows system with dynamic color on`() {
        val state = ThemeState()
        assertEquals(ThemeMode.SYSTEM, state.mode)
        assertEquals(true, state.dynamicColor)
    }
}
