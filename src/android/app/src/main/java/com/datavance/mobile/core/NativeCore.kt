package com.datavance.mobile.core

/**
 * Bridge to the DataVance statistical core (C++ in src/core, built by the NDK).
 * Every call returns a UTF-8 JSON document; [Results] turns it into Kotlin objects.
 */
object NativeCore {
    init {
        System.loadLibrary("datavance")
    }

    external fun anova(
        design: String,
        data: Array<DoubleArray>,
        names: Array<String>,
        test: Int,
        alpha: Double,
        control: Int,
    ): ByteArray

    external fun latin(data: Array<DoubleArray>, treatments: Array<IntArray>, names: Array<String>, test: Int, alpha: Double): ByteArray

    external fun factorial(
        cells: Array<DoubleArray>,
        blocks: Boolean,
        factorA: String,
        factorB: String,
        levelsA: Array<String>,
        levelsB: Array<String>,
        test: Int,
        alpha: Double,
    ): ByteArray

    external fun descriptive(values: DoubleArray, name: String): ByteArray

    external fun regression(x: DoubleArray, y: DoubleArray, degree: Int): ByteArray

    external fun demos(): ByteArray
}

internal fun ByteArray.utf8(): String = toString(Charsets.UTF_8)
