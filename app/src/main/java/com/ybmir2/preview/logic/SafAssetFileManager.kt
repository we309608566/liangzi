package com.ybmir2.preview.logic

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.InputStream
import java.util.Locale

data class WilAsset(val wilName: String, val hasWixIndex: Boolean)

/** SAF-backed directory access; supports arbitrary .wil/.wix files without broad storage access. */
class SafAssetFileManager(private val context: Context) {
    fun rememberTree(uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TREE_URI, uri.toString()).apply()
    }

    fun savedTree(): Uri? = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_TREE_URI, null)?.let(Uri::parse)

    fun listWilAssets(): List<WilAsset> {
        val tree = savedTree() ?: return emptyList()
        return runCatching {
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            val files = linkedMapOf<String, Pair<String, String>>()
            context.contentResolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, DocumentsContract.Document.COLUMN_DISPLAY_NAME + " COLLATE NOCASE"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getString(idCol) ?: continue
                    val name = cursor.getString(nameCol) ?: continue
                    files[name.lowercase(Locale.ROOT)] = name to id
                }
            }
            files.keys.asSequence()
                .filter { it.endsWith(".wil") }
                .map { wilLower ->
                    val displayName = files.getValue(wilLower).first
                    WilAsset(displayName, files.containsKey(wilLower.removeSuffix(".wil") + ".wix"))
                }
                .sortedBy { it.wilName.lowercase(Locale.ROOT) }
                .toList()
        }.getOrDefault(emptyList())
    }

    fun listWilFiles(): List<String> = listWilAssets().map { it.wilName }

    /** Opens the selected document through the persisted SAF grant; caller must close the stream. */
    fun openAssetInputStream(fileName: String): InputStream? {
        require(fileName == fileName.substringAfterLast('/') && fileName == fileName.substringAfterLast('\\'))
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        require(ext == "wil" || ext == "wix")
        val tree = savedTree() ?: return null
        return runCatching {
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            var documentId: String? = null
            context.contentResolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameCol)?.equals(fileName, ignoreCase = true) == true) {
                        documentId = cursor.getString(idCol)
                        break
                    }
                }
            }
            val id = documentId ?: return null
            val documentUri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
            context.contentResolver.openInputStream(documentUri)
        }.getOrNull()
    }

    fun displayLocation(): String = savedTree()?.lastPathSegment ?: "未选择素材目录"

    companion object {
        private const val PREFS = "asset_tree"
        private const val KEY_TREE_URI = "tree_uri"
    }
}
