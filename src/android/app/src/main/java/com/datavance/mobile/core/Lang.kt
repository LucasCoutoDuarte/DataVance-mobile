package com.datavance.mobile.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Language of the interface and of the reports: 0 pt-BR, 1 en, 2 es. Screens that read it are redrawn when it changes. */
object Lang {
    val names = listOf("Português", "English", "Español")
    var index by mutableIntStateOf(0)

    fun fromLocale(language: String) = when (language) {
        "en" -> 1
        "es" -> 2
        else -> 0
    }
}

/** The text in the chosen language. */
fun tr(pt: String, en: String, es: String): String = when (Lang.index) {
    1 -> en
    2 -> es
    else -> pt
}
