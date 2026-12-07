package com.noirdraco.hasensorsmartspacertarget

/**
 * Text einer Complication. Smartspacer kürzt Complication-Inhalte auf 12 Zeichen
 * (`ComplicationTemplate.SUBTITLE_MAX_LENGTH`); längere Werte werden deshalb hier gekürzt.
 *
 * Frei von Android-Ressourcen, damit die Regel als reiner Unit-Test läuft (wie [ShowRule]).
 */
object ComplicationText {

    const val MAX_LENGTH = 12

    /** z. B. `format("22.2", "°C")` → `"22.2 °C"`. */
    fun format(state: String, unit: String): String = listOf(state, unit)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .take(MAX_LENGTH)
}
