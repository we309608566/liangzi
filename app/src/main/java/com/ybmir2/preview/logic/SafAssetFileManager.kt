package com.ybmir2.preview.logic

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.util.Locale

/** SAF-backed directory access; works with arbitrary .wil/.wix files without broad storage access. */
class SafAssetFileManager(private val context: Context) {
    fun rememberTree(uri: Uri) {
        val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
            android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(uri, flags and
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TREE_URI, uri.toString()).apply()
    }

    fun savedTree(): Uri? = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_TREE_URI, null)?.let(Uri::parse)

    fun listWilFiles(): List<String> {
        val tree = savedTree() ?: return emptyList()
        return runCatching {
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            val result = mutableListOf<String>()
            context.contentResolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, DocumentsContract.Document.COLUMN_DISPLAY_NAME + " COLLATE NOCASE"
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val typeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol) ?: continue
                    if (name.substringAfterLast('.', "").lowercase(Locale.ROOT) == "wil") {
                        result += name
                    }
                }
            }
            result.sorted()
        }.getOrDefault(emptyList())
    }

    fun displayLocation(): String = savedTree()?.lastPathSegment ?: "未选择素材目录"

    companion object {
        private const val PREFS = "asset_tree"
        private const val KEY_TREE_URI = "tree_uri"
    }
}
