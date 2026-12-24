package com.datavance.mobile.core

/** Bridge to the statistical engine (C++ in src/android/native, built by the NDK). Texts are UTF-8; see [Engine]. */
internal object NativeCore {
    init {
        System.loadLibrary("datavance")
    }

    /** [options]: key and value of each option, all ended by a zero byte. Returns a JSON document. */
    external fun run(lang: Int, kind: ByteArray, text: ByteArray, options: ByteArray): ByteArray

    /** Bytes of a Word document with the report. */
    external fun docx(lang: Int, report: ByteArray): ByteArray
}
