package com.mir2.preview

import com.khubla.pdxreader.api.PDXTableListener
import com.khubla.pdxreader.db.DBTableFile
import com.khubla.pdxreader.db.DBTableHeader
import com.khubla.pdxreader.db.DBTableValue
import java.io.File
import java.util.LinkedHashMap

data class ParadoxTable(
    val fileVersion: Int,
    val codePage: Int,
    val charsetName: String,
    val declaredRecordCount: Long,
    val fieldNames: List<String>,
    val rows: List<Map<String, String?>>
)

/** Read-only Paradox .DB table reader backed by BSD-3-Clause paradoxReader core. */
object ParadoxDbReader {
    fun read(file: File): ParadoxTable {
        var header: DBTableHeader? = null
        val rows = ArrayList<Map<String, String?>>()
        val encoding = ParadoxCodePage.detect(file)
        val listener = object : PDXTableListener {
            override fun start(filename: String) = Unit

            override fun header(pdxTableHeader: DBTableHeader) {
                header = pdxTableHeader
            }

            override fun record(values: List<DBTableValue>) {
                val fields = header?.fields.orEmpty()
                val row = LinkedHashMap<String, String?>()
                fields.forEachIndexed { index, field ->
                    val value = values.getOrNull(index)
                    val rawValue = value?.value
                    row[field.name] = if (value?.type?.name == "A" && rawValue != null) {
                        ParadoxCodePage.decodeLegacyReaderString(rawValue, encoding.charset)
                    } else rawValue
                }
                rows.add(row)
            }

            override fun finish() = Unit
        }

        DBTableFile().read(file, listener)
        val parsedHeader = header ?: error("Paradox reader did not return a table header")
        return ParadoxTable(
            fileVersion = parsedHeader.fileVersion,
            codePage = encoding.codePage,
            charsetName = encoding.charset.name(),
            declaredRecordCount = parsedHeader.numberRecords,
            fieldNames = parsedHeader.fields.orEmpty().map { it.name },
            rows = rows
        )
    }

    fun inspect(file: File): String {
        val table = read(file)
        val schema = table.fieldNames.take(16).joinToString(", ")
        val first = table.rows.firstOrNull()?.entries?.take(12)
            ?.joinToString(" | ") { (key, value) -> "$key=${value.orEmpty().replace('\n', ' ').replace('\r', ' ').take(80)}" }
            ?: "no records"
        return "Paradox v${table.fileVersion}; codePage=${table.codePage}/${table.charsetName}; rows=${table.declaredRecordCount}; fields=${table.fieldNames.size}; schema=$schema; first=$first"
    }
}
