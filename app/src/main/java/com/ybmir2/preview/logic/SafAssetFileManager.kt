package com.ybmir2.preview.logic

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.net.Uri
import android.provider.DocumentsContract
import com.ybmir2.preview.resource.ObservedWixIndexReader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.File
import java.io.FileInputStream
import java.util.Locale

/** SAF-backed directory access; supports arbitrary .wil/.wix files without broad storage access. */
class SafAssetFileManager(private val context: Context) {
    private data class DirectoryEntry(val name: String, val documentId: String?, val size: Long?)
    private var directorySnapshotTree: String? = null
    private var directorySnapshot: List<DirectoryEntry>? = null

    var lastScanError: String? = null
        private set
    var lastOpenError: String? = null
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
        val candidates = if (canUseFixedDirectory()) {
            runCatching {
                fixedDirectoryEntries().also {
                    directorySnapshot = it
                    directorySnapshotTree = FIXED_DIRECTORY_KEY
                }.let { WilAssetPairing.pair(it.map { entry -> entry.name }) }
            }.onFailure { lastScanError = it.message ?: it.javaClass.simpleName }
                .getOrDefault(emptyList())
        } else {
            directorySnapshot = null
            directorySnapshotTree = null
            val tree = savedTree() ?: return emptyList()
            if (!hasPersistedReadPermission(tree)) {
                lastScanError = "素材目录读取授权已失效，请重新选择目录"
                return emptyList()
            }
            runCatching {
                readDirectorySnapshot(tree).also {
                    directorySnapshot = it
                    directorySnapshotTree = tree.toString()
                }.let { WilAssetPairing.pair(it.map { entry -> entry.name }) }
            }.onFailure { lastScanError = it.message ?: it.javaClass.simpleName }
                .getOrDefault(emptyList())
        }

        val rejected = mutableListOf<String>()
        val validated = candidates.filter { candidate ->
            if (!candidate.hasWixIndex) {
                rejected += "${candidate.wilName}(missing WIX)"
                false
            } else {
                val result = verifyWixIndex(candidate.wilName)
                if (result == null) {
                    val reason = lastOpenError ?: "invalid WIX"
                    if (reason.contains("WILI", ignoreCase = true)) {
                        android.util.Log.w("Mir2Preview", "[WIX_CHECK] name=${candidate.wilName} variant=WILI status=unsupported; WILI 暂不支持")
                    }
                    rejected += "${candidate.wilName}($reason)"
                    false
                } else {
                    android.util.Log.i(
                        "Mir2Preview",
                        "[WIX_CHECK] name=${candidate.wilName} variant=LEGACY totalEntry=${result.totalEntryCount} validEntry=${result.rawOffsets.size} rejected=${result.rejectedEntryIndices.size} indexMap=rawIndex->validIndex"
                    )
                    true
                }
            }
        }
        if (rejected.isNotEmpty()) {
            android.util.Log.w("Mir2Preview", "[PAIR_SKIP] count=${rejected.size} files=${rejected.joinToString(";")}")
        }
        return validated
    }

    fun listWilFiles(): List<String> = listWilAssets().map { it.wilName }

    /** Opens the selected document through the persisted SAF grant; caller must close the stream. */
    fun openAssetInputStream(fileName: String): InputStream? {
        lastOpenError = null
        if (canUseFixedDirectory()) {
            return try {
                AssetFileName.requireSupported(fileName)
                val matches = fixedDirectoryEntries().filter { it.name.equals(fileName, true) }
                if (matches.size != 1) error("asset missing or ambiguous: $fileName")
                FileInputStream(File(FIXED_DIRECTORY, matches.single().name))
            } catch (error: Exception) {
                lastOpenError = error.message ?: error.javaClass.simpleName
                null
            }
        }
        try {
            AssetFileName.requireSupported(fileName)
        } catch (error: IllegalArgumentException) {
            lastOpenError = error.message ?: "invalid asset file name"
            return null
        }
        val tree = savedTree() ?: run {
            lastOpenError = "未选择素材目录"
            return null
        }
        if (!hasPersistedReadPermission(tree)) {
            lastOpenError = "素材目录读取授权已失效，请重新选择目录"
            return null
        }
        return try {
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            val matchingDocumentIds = mutableListOf<String>()
            var matchingNameCount = 0
            val cursor = context.contentResolver.query(
                children,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null, null, null
            ) ?: error("SAF provider returned no directory listing")
            cursor.use {
                val idCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (it.moveToNext()) {
                    if (it.getString(mimeCol) == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (it.getString(nameCol)?.equals(fileName, ignoreCase = true) == true) {
                        // Count every matching display name, including malformed rows with
                        // missing IDs. Otherwise a duplicate could be silently selected just
                        // because the other provider row had an incomplete document ID.
                        matchingNameCount++
                        it.getString(idCol)?.takeIf { documentId -> documentId.isNotBlank() }
                            ?.let(matchingDocumentIds::add)
                    }
                }
            }
            if (matchingNameCount == 0) error("asset not found: $fileName")
            if (matchingNameCount > 1) error("ambiguous asset name: $fileName")
            val id = matchingDocumentIds.singleOrNull()
                ?: error("SAF provider returned an empty document ID for: $fileName")
            val documentUri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
            context.contentResolver.openInputStream(documentUri)
                ?: error("SAF provider could not open asset: $fileName")
        } catch (error: Exception) {
            lastOpenError = error.message ?: error.javaClass.simpleName
            null
        }
    }

    data class WixVerification(
        val entryCount: Int,
        val wilLength: Long,
        val rawOffsets: LongArray,
        val totalEntryCount: Int = entryCount,
        val rejectedEntryIndices: List<Int> = emptyList(),
        val entries: List<ObservedWixIndexReader.FrameEntry> = emptyList()
    )

    /**
     * Validates the paired WIX index against the provider-reported WIL byte length.
     * Only the small WIX file is buffered; the potentially huge WIL is never loaded.
     */
    fun verifyWixIndex(wilFileName: String): WixVerification? {
        lastOpenError = null
        if (canUseFixedDirectory()) {
            return try {
                AssetFileName.requireSupported(wilFileName)
                require(wilFileName.lowercase(Locale.ROOT).endsWith(".wil")) { "expected a .wil filename: $wilFileName" }
                val entries = fixedDirectoryEntries()
                val wilMatches = entries.filter { it.name.equals(wilFileName, true) }
                val wixName = wilFileName.dropLast(4) + ".wix"
                val wixMatches = entries.filter { it.name.equals(wixName, true) }
                if (wilMatches.size != 1 || wixMatches.size != 1) error("WIL/WIX pair missing or ambiguous: $wilFileName")
                val length = File(FIXED_DIRECTORY, wilMatches.single().name).length()
                val bytes = File(FIXED_DIRECTORY, wixMatches.single().name).inputStream().use {
                    readLimited(it, MAX_WIX_BYTES, wixName)
                }
                val index = ObservedWixIndexReader.read(bytes, length)
                WixVerification(index.rawOffsets.size, length, index.rawOffsets.toLongArray(), index.totalEntries, index.rejectedEntries, index.entries)
            } catch (error: Exception) {
                lastOpenError = error.message ?: error.javaClass.simpleName
                null
            }
        }
        runCatching { AssetFileName.requireSupported(wilFileName) }
            .onFailure { lastOpenError = it.message ?: "invalid asset file name" }
            .onFailure { return null }
        val wilName = wilFileName
        if (!wilName.lowercase(Locale.ROOT).endsWith(".wil")) {
            lastOpenError = "expected a .wil filename: $wilName"
            return null
        }
        val wixName = wilName.dropLast(4) + ".wix"
        val tree = savedTree() ?: run { lastOpenError = "未选择素材目录"; return null }
        if (!hasPersistedReadPermission(tree)) {
            lastOpenError = "素材目录读取授权已失效，请重新选择目录"
            return null
        }
        return try {
            // listWilAssets() snapshots the directory once. Reuse that metadata for
            // every WIX pair instead of issuing one full SAF directory query per WIL.
            val entries = if (directorySnapshotTree == tree.toString()) {
                directorySnapshot
            } else {
                readDirectorySnapshot(tree).also {
                    directorySnapshot = it
                    directorySnapshotTree = tree.toString()
                }
            } ?: error("SAF directory snapshot unavailable")
            val wilMatches = entries.filter { it.name.equals(wilName, ignoreCase = true) }
            val wixMatches = entries.filter { it.name.equals(wixName, ignoreCase = true) }
            if (wilMatches.size != 1 || wixMatches.size != 1) {
                error("WIL/WIX pair is missing or ambiguous: $wilName")
            }
            val wilEntry = wilMatches.single()
            val wixEntry = wixMatches.single()
            val wilDocumentId = wilEntry.documentId
                ?: error("SAF provider returned an empty WIL document ID")
            val wixDocumentId = wixEntry.documentId
                ?: error("SAF provider returned an empty WIX document ID")
            val wilSize = wilEntry.size
            val wilUri = DocumentsContract.buildDocumentUriUsingTree(tree, wilDocumentId)
            val length = wilSize?.takeIf { it > 0L } ?: run {
                val descriptor = context.contentResolver.openAssetFileDescriptor(wilUri, "r")
                    ?: error("SAF provider did not expose WIL metadata or a file descriptor")
                descriptor.use { it.length }.takeIf { it > 0L }
                    ?: error("SAF provider did not report a valid WIL byte length")
            }
            val wixUri = DocumentsContract.buildDocumentUriUsingTree(tree, wixDocumentId)
            val wixStream = context.contentResolver.openInputStream(wixUri)
                ?: error("SAF provider could not open index: $wixName")
            val bytes = wixStream.use { readLimited(it, MAX_WIX_BYTES, wixName) }
            val index = ObservedWixIndexReader.read(bytes, length)
            WixVerification(index.rawOffsets.size, length, index.rawOffsets.toLongArray(), index.totalEntries, index.rejectedEntries, index.entries)
        } catch (error: Exception) {
            lastOpenError = error.message ?: error.javaClass.simpleName
            null
        }
    }


    /**
     * Opens a WIL through the persisted tree grant as a seekable descriptor.
     * Native code duplicates the descriptor before this object is closed.
     */
    fun openWilFileDescriptor(wilFileName: String): ParcelFileDescriptor? {
        lastOpenError = null
        if (canUseFixedDirectory()) {
            return try {
                AssetFileName.requireSupported(wilFileName)
                require(wilFileName.lowercase(Locale.ROOT).endsWith(".wil")) { "expected a .wil filename: $wilFileName" }
                val matches = fixedDirectoryEntries().filter { it.name.equals(wilFileName, true) }
                if (matches.size != 1) error("WIL missing or ambiguous: $wilFileName")
                ParcelFileDescriptor.open(File(FIXED_DIRECTORY, matches.single().name), ParcelFileDescriptor.MODE_READ_ONLY)
            } catch (error: Exception) {
                lastOpenError = error.message ?: error.javaClass.simpleName
                null
            }
        }
        return try {
            AssetFileName.requireSupported(wilFileName)
            require(wilFileName.lowercase(Locale.ROOT).endsWith(".wil")) {
                "expected a .wil filename: $wilFileName"
            }
            val tree = savedTree() ?: error("未选择素材目录")
            if (!hasPersistedReadPermission(tree)) error("素材目录读取授权已失效，请重新选择目录")
            val entries = if (directorySnapshotTree == tree.toString()) {
                directorySnapshot
            } else {
                readDirectorySnapshot(tree).also {
                    directorySnapshot = it
                    directorySnapshotTree = tree.toString()
                }
            } ?: error("SAF directory snapshot unavailable")
            val matches = entries.filter { it.name.equals(wilFileName, ignoreCase = true) }
            if (matches.size != 1) error("WIL name is missing or ambiguous: $wilFileName")
            val id = matches.single().documentId ?: error("SAF provider returned an empty WIL document ID")
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
            context.contentResolver.openFileDescriptor(uri, "r")
                ?: error("SAF provider could not open WIL descriptor: $wilFileName")
        } catch (error: Exception) {
            lastOpenError = error.message ?: error.javaClass.simpleName
            null
        }
    }

    /** Reads an optional same-basename .pal (exactly 768 RGB bytes); null means absent. */
    fun readOptionalPalette(wilFileName: String): ByteArray? {
        lastOpenError = null
        return try {
            require(wilFileName.lowercase(Locale.ROOT).endsWith(".wil")) { "expected a .wil filename" }
            val palName = wilFileName.dropLast(4) + ".pal"
            val bytes = if (canUseFixedDirectory()) {
                val matches = fixedDirectoryEntries().filter { it.name.equals(palName, true) }
                if (matches.isEmpty()) return null
                if (matches.size != 1) error("PAL name is ambiguous: $palName")
                File(FIXED_DIRECTORY, matches.single().name).inputStream().use {
                    readLimited(it, 769, palName)
                }
            } else {
                val tree = savedTree() ?: return null
                if (!hasPersistedReadPermission(tree)) return null
                val entries = if (directorySnapshotTree == tree.toString()) directorySnapshot
                    else readDirectorySnapshot(tree).also {
                        directorySnapshot = it
                        directorySnapshotTree = tree.toString()
                    }
                val matches = entries.orEmpty().filter { it.name.equals(palName, true) }
                if (matches.isEmpty()) return null
                if (matches.size != 1) error("PAL name is ambiguous: $palName")
                val id = matches.single().documentId ?: error("SAF provider returned an empty PAL document ID")
                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                val input = context.contentResolver.openInputStream(uri) ?: error("Could not open PAL: $palName")
                input.use { readLimited(it, 769, palName) }
            }
            require(bytes.size == 768) { "PAL must contain exactly 768 RGB bytes; got ${bytes.size}" }
            bytes
        } catch (error: Exception) {
            lastOpenError = error.message ?: error.javaClass.simpleName
            android.util.Log.w("Mir2Preview", "[PAL_FALLBACK] name=$wilFileName reason=$lastOpenError")
            null
        }
    }

    private fun canUseFixedDirectory(): Boolean {
        val directory = File(FIXED_DIRECTORY)
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            context.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        return permission && directory.isDirectory && directory.canRead()
    }

    private fun fixedDirectoryEntries(): List<DirectoryEntry> {
        val directory = File(FIXED_DIRECTORY)
        require(directory.isDirectory && directory.canRead()) {
            "固定素材目录不可读：$FIXED_DIRECTORY；请确认目录存在并已授权"
        }
        val files = directory.listFiles() ?: error("无法列出固定素材目录：$FIXED_DIRECTORY")
        return files.filter { it.isFile }.map { DirectoryEntry(it.name, it.name, it.length()) }
    }

    private fun readDirectorySnapshot(tree: Uri): List<DirectoryEntry> {
        val treeId = DocumentsContract.getTreeDocumentId(tree)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
        val cursor = context.contentResolver.query(
            children,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE
            ), null, null, DocumentsContract.Document.COLUMN_DISPLAY_NAME + " COLLATE NOCASE"
        ) ?: error("SAF provider returned no directory listing")
        return cursor.use {
            val idCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            // COLUMN_SIZE and COLUMN_DOCUMENT_ID can be absent on non-standard providers.
            val sizeCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            buildList {
                while (it.moveToNext()) {
                    if (it.getString(mimeCol) == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    val name = it.getString(nameCol) ?: continue
                    val id = if (idCol >= 0 && !it.isNull(idCol)) {
                        it.getString(idCol)?.takeIf(String::isNotBlank)
                    } else null
                    val size = if (sizeCol >= 0 && !it.isNull(sizeCol)) {
                        it.getLong(sizeCol).takeIf { value -> value >= 0L }
                    } else null
                    add(DirectoryEntry(name, id, size))
                }
            }
        }
    }

    private fun readLimited(input: InputStream, limit: Int, label: String): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size().toLong() + count > limit.toLong()) {
                error("$label exceeds safety limit of $limit bytes")
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    /**
     * Reads optional user-supplied anim_group.csv through SAF with a strict size limit.
     * Duplicate case-insensitive names are rejected rather than choosing an arbitrary file.
     */
    fun readAnimGroupCsv(): String? {
        lastOpenError = null
        if (canUseFixedDirectory()) {
            return try {
                val matches = fixedDirectoryEntries().filter { it.name.equals("anim_group.csv", true) }
                if (matches.isEmpty()) return null
                if (matches.size != 1) error("anim_group.csv is ambiguous")
                val bytes = File(FIXED_DIRECTORY, matches.single().name).inputStream().use {
                    readLimited(it, MAX_CSV_BYTES, "anim_group.csv")
                }
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
            } catch (error: Exception) {
                lastOpenError = error.message ?: error.javaClass.simpleName
                null
            }
        }
        val tree = savedTree() ?: return null
        if (!hasPersistedReadPermission(tree)) {
            lastOpenError = "素材目录读取授权已失效，请重新选择目录"
            return null
        }
        return try {
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            val ids = mutableListOf<String>()
            var matchingNameCount = 0
            val cursor = context.contentResolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, null
            ) ?: error("SAF provider returned no directory listing")
            cursor.use {
                val idCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (it.moveToNext()) {
                    if (it.getString(mimeCol) == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (it.getString(nameCol)?.equals("anim_group.csv", ignoreCase = true) == true) {
                        // Count every matching display name, even rows with missing IDs;
                        // otherwise a duplicate could be silently selected.
                        matchingNameCount++
                        it.getString(idCol)?.takeIf(String::isNotBlank)?.let(ids::add)
                    }
                }
            }
            if (matchingNameCount == 0) return null
            if (matchingNameCount > 1) error("anim_group.csv is ambiguous (case-insensitive duplicate)")
            val documentId = ids.singleOrNull()
                ?: error("SAF provider returned an empty document ID for anim_group.csv")
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, documentId)
            val input = context.contentResolver.openInputStream(uri)
                ?: error("SAF provider could not open anim_group.csv")
            val bytes = input.use { readLimited(it, MAX_CSV_BYTES, "anim_group.csv") }
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        } catch (error: Exception) {
            lastOpenError = error.message ?: error.javaClass.simpleName
            null
        }
    }


    /** Reads the optional explicit multi-layer composition catalog. */
    fun readAnimLayerSetCsv(): String? {
        lastOpenError = null
        if (canUseFixedDirectory()) {
            return try {
                val matches = fixedDirectoryEntries().filter { it.name.equals("anim_layer_set.csv", true) }
                if (matches.isEmpty()) return null
                if (matches.size != 1) error("anim_layer_set.csv is ambiguous")
                val bytes = File(FIXED_DIRECTORY, matches.single().name).inputStream().use {
                    readLimited(it, MAX_CSV_BYTES, "anim_layer_set.csv")
                }
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
            } catch (error: Exception) {
                lastOpenError = error.message ?: error.javaClass.simpleName
                null
            }
        }
        val tree = savedTree() ?: return null
        if (!hasPersistedReadPermission(tree)) {
            lastOpenError = "素材目录读取授权已失效，请重新选择目录"
            return null
        }
        return try {
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            val ids = mutableListOf<String>()
            var matchingNameCount = 0
            val cursor = context.contentResolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, null
            ) ?: error("SAF provider returned no directory listing")
            cursor.use {
                val idCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (it.moveToNext()) {
                    if (it.getString(mimeCol) == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (it.getString(nameCol)?.equals("anim_layer_set.csv", ignoreCase = true) == true) {
                        // Count every matching display name, even rows with missing IDs;
                        // otherwise a duplicate could be silently selected.
                        matchingNameCount++
                        it.getString(idCol)?.takeIf(String::isNotBlank)?.let(ids::add)
                    }
                }
            }
            if (matchingNameCount == 0) return null
            if (matchingNameCount > 1) error("anim_layer_set.csv is ambiguous (case-insensitive duplicate)")
            val documentId = ids.singleOrNull()
                ?: error("SAF provider returned an empty document ID for anim_layer_set.csv")
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, documentId)
            val input = context.contentResolver.openInputStream(uri)
                ?: error("SAF provider could not open anim_layer_set.csv")
            val bytes = input.use { readLimited(it, MAX_CSV_BYTES, "anim_layer_set.csv") }
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        } catch (error: Exception) {
            lastOpenError = error.message ?: error.javaClass.simpleName
            null
        }
    }

    /**
     * Verifies that SAF can open a WIL stream and read its first byte.
     * This is only an I/O check; it does not validate the WIL binary format.
     */
    fun probeAssetReadable(fileName: String): Boolean {
        val stream = openAssetInputStream(fileName) ?: return false
        return try {
            stream.use {
                if (it.read() < 0) error("asset is empty: $fileName")
            }
            true
        } catch (error: Exception) {
            lastOpenError = error.message ?: error.javaClass.simpleName
            false
        }
    }

    private fun hasPersistedReadPermission(tree: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any {
            it.uri == tree && it.isReadPermission
        }

    fun displayLocation(): String {
        if (canUseFixedDirectory()) return FIXED_DIRECTORY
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
        private const val FIXED_DIRECTORY = "/storage/emulated/0/mir2/Data"
        private const val FIXED_DIRECTORY_KEY = "fixed:/storage/emulated/0/mir2/Data"
        private const val PREFS = "asset_tree"
        private const val KEY_TREE_URI = "tree_uri"
        private const val MAX_WIX_BYTES = 8 * 1024 * 1024
        private const val MAX_CSV_BYTES = 256 * 1024
    }
}
