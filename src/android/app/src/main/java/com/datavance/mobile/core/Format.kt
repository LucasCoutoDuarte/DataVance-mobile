package com.datavance.mobile.core

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/** Numbers of the charts, with the decimal separator of the chosen language. */
object Fmt {
    private val symbols get() = DecimalFormatSymbols(Locale.forLanguageTag(tr("pt-BR", "en-US", "es-ES")))

    fun num(v: Double, decimals: Int): String {
        if (v.isNaN() || v.isInfinite()) return "–"
        if (v != 0.0 && (abs(v) >= 1e7 || abs(v) < 1e-4)) return DecimalFormat("0.###E0", symbols).format(v)
        val text = DecimalFormat(if (decimals <= 0) "0" else "0." + "0".repeat(decimals), symbols).format(v)
        return if (text.any { it in '1'..'9' }) text else text.removePrefix("-")
    }
}
