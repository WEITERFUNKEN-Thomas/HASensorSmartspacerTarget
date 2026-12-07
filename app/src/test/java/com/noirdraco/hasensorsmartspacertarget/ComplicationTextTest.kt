package com.noirdraco.hasensorsmartspacertarget

import org.junit.Assert.assertEquals
import org.junit.Test

class ComplicationTextTest {

    @Test
    fun `state and unit are joined`() {
        assertEquals("22.2 °C", ComplicationText.format("22.2", "°C"))
        assertEquals("-12.0 °C", ComplicationText.format("-12.0", "°C"))
    }

    @Test
    fun `value without unit is supported`() {
        assertEquals("home", ComplicationText.format("home", ""))
    }

    @Test
    fun `long values are truncated to 12 characters`() {
        assertEquals("sehr langer ", ComplicationText.format("sehr langer Zustand", ""))
    }

    @Test
    fun `blank unit does not add a trailing space`() {
        assertEquals("42", ComplicationText.format("42", " "))
    }
}
