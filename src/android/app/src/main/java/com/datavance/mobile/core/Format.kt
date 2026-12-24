package com.datavance.mobile.core

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/** Number formatting in pt-BR (decimal comma), as in the desktop reports. */
object Fmt {
    private val symbols = DecimalFormatSymbols(Locale.forLanguageTag("pt-BR"))

    fun num(v: Double?, decimals: Int = 4): String {
        if (v == null || v.isNaN()) return "–"
        if (v.isInfinite()) return if (v > 0) "∞" else "-∞"
        if (v != 0.0 && (abs(v) >= 1e7 || abs(v) < 1e-4)) return DecimalFormat("0.###E0", symbols).format(v)
        val pattern = if (decimals <= 0) "#,##0" else "#,##0." + "0".repeat(decimals)
        return DecimalFormat(pattern, symbols).format(v)
    }

    fun p(v: Double?): String = when {
        v == null || v.isNaN() -> "–"
        v < 0.0001 -> "< 0,0001"
        else -> num(v, 4)
    }

    fun pct(v: Double?): String = num(v, 2) + " %"
}
