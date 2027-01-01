package com.mir2.preview

import com.khubla.pdxreader.api.PDXTableListener
import com.khubla.pdxreader.db.DBTableFile
import com.khubla.pdxreader.db.DBTableHeader
import com.khubla.pdxreader.db.DBTableValue
import java.io.File

/** Read-only Paradox .DB table inspector backed by BSD-3-Clause paradoxReader core. */
object ParadoxDbReader {
    fun inspect(file: File): String {
        var header: DBTableHeader? = null
        var firstRecord: List<String>? = null
        val listener = object : PDXTableListener {
            override fun start(filename: String) = Unit

            override fun header(pdxTableHeader: DBTableHeader) {
                header = pdxTableHeader
            }

            override fun record(values: List<DBTableValue>) {
                if (firstRecord == null) {
                    firstRecord = values.take(12).map { value ->
                        value.value.orEmpty().replace('\n', ' ').replace('\r', ' ').take(80)
                    }
                }
            }

            override fun finish() = Unit
        }

        DBTableFile().read(file, listener)
        val parsedHeader = header ?: error("Paradox reader did not return a table header")
        val fieldNames = parsedHeader.fields.orEmpty().take(16).joinToString(", ") { it.name }
        val sample = firstRecord?.joinToString(" | ") ?: "no records"
        return "Paradox v${parsedHeader.fileVersion}; rows=${parsedHeader.numberRecords}; fields=${parsedHeader.numberFields}; schema=$fieldNames; first=$sample"
    }
}
