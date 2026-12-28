package com.ybmir2.preview.logic

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.InputStream
import java.util.Locale

/** SAF-backed directory access; supports arbitrary .wil/.wix files without broad storage access. */
class SafAssetFileManager(private val context: Context) {
    var lastScanError: String? = null
        private set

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
        lastScanError = null
        val tree = savedTree() ?: return emptyList()
        return runCatching {
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            val names = mutableListOf<String>()
            val cursor = context.contentResolver.query(
                children,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null, null, DocumentsContract.Document.COLUMN_DISPLAY_NAME + " COLLATE NOCASE"
            ) ?: error("SAF provider returned no directory listing")
            cursor.use {
                val nameCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (it.moveToNext()) {
                    if (it.getString(mimeCol) == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    val name = it.getString(nameCol) ?: continue
                    names += name
                }
            }
            WilAssetPairing.pair(names)
        }.onFailure {
            lastScanError = it.message ?: it.javaClass.simpleName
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
            val matchingDocumentIds = mutableListOf<String>()
            context.contentResolver.query(
                children,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null, null, null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    if (cursor.getString(mimeCol) == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (cursor.getString(nameCol)?.equals(fileName, ignoreCase = true) == true) {
                        matchingDocumentIds += cursor.getString(idCol)
                    }
                }
            }
            // Do not open an arbitrary document when a provider exposes case-colliding names.
            val id = matchingDocumentIds.singleOrNull() ?: return null
            val documentUri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
            context.contentResolver.openInputStream(documentUri)
        }.getOrNull()
    }

    fun displayLocation(): String {
        val tree = savedTree() ?: return "未选择素材目录"
        return runCatching {
            val documentId = DocumentsContract.getTreeDocumentId(tree)
            val separator = documentId.indexOf(':')
            if (separator >= 0) {
                documentId.substring(separator + 1).ifBlank { documentId }
            } else {
                documentId
            }
        }.getOrElse { tree.lastPathSegment ?: "已授权目录" }
    }

    companion object {
        private const val PREFS = "asset_tree"
        private const val KEY_TREE_URI = "tree_uri"
    }
}
