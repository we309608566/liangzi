package com.mir2.preview

/** Read-only dBASE metadata inspection backed by the vendored libdbf static library. */
object DbfNative {
    init {
        System.loadLibrary("mir2preview")
    }

    external fun inspect(path: String): String
}
