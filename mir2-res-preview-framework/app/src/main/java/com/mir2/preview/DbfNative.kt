package com.mir2.preview

/** Read-only dBASE metadata inspection backed by the vendored libdbf static library. */
object DbfNative {
    init {
        System.loadLibrary("mir2preview")
    }

    external fun inspect(path: String): String

    /** Returns DBF1 TSV with base64-encoded field bytes; no text encoding is guessed in JNI. */
    external fun readTable(path: String): String
}
