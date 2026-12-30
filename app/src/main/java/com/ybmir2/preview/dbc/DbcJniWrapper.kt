package com.ybmir2.preview.dbc

import org.json.JSONObject

data class DbcRow(
    val id: Int,
    val name: String,
    val rawFields: Map<String, String>
) {
    fun intField(vararg aliases: String): Int? {
        for (alias in aliases) {
            val value = rawFields.entries.firstOrNull { it.key.equals(alias, true) }?.value
            value?.trim()?.toIntOrNull()?.let { return it }
        }
        return null
    }
}

data class DbcTableResult(
    val rows: List<DbcRow>,
    val error: String?
)

object DbcJniWrapper {
    init { System.loadLibrary("ybmir2native") }

    private external fun nativeLoadDbf(path: String, kind: Int): String

    fun loadMonster(path: String): DbcTableResult = parse(nativeLoadDbf(path, 0))
    fun loadMagic(path: String): DbcTableResult = parse(nativeLoadDbf(path, 1))

    private fun parse(json: String): DbcTableResult {
        val root = JSONObject(json)
        val error = root.optString("error").takeIf { it.isNotBlank() }
        val array = root.optJSONArray("rows")
        val rows = buildList {
            if (array != null) for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val fieldsJson = item.optJSONObject("fields") ?: JSONObject()
                val fields = buildMap {
                    val keys = fieldsJson.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        put(key, fieldsJson.optString(key))
                    }
                }
                add(DbcRow(item.optInt("id"), item.optString("name"), fields))
            }
        }
        return DbcTableResult(rows, error)
    }
}
