package com.ybmir2.preview.logic
import java.io.File
import java.util.Locale
/** Lists visible top-level .wil files; does not request broad storage access or parse files. */
class AssetFileManager {
 fun listWilFiles(root: String = DEFAULT_ROOT): List<String> {
  val dir = File(root)
  if (!dir.isDirectory || !dir.canRead()) return emptyList()
  return dir.listFiles()?.asSequence()?.filter { it.isFile && it.extension.lowercase(Locale.ROOT) == "wil" }
   ?.map { it.absolutePath }?.sorted()?.toList() ?: emptyList()
 }
 companion object { const val DEFAULT_ROOT = "/storage/emulated/0/mir2/" }
}
