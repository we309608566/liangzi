package expo.modules.qencryptstorage

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class QencryptStorageModule : Module() {
  private data class Control(val paused: AtomicBoolean = AtomicBoolean(false), val stopped: AtomicBoolean = AtomicBoolean(false))
  private val controls = ConcurrentHashMap<String, Control>()
  @Volatile private var cancelSearch = false

  override fun definition() = ModuleDefinition {
    Name("QencryptStorage")
    Events("onTransformProgress")

    AsyncFunction("hasAllFilesAccess") { hasAccess() }
    AsyncFunction("requestAllFilesAccess") {
      val context = appContext.reactContext ?: throw Exception("Android context unavailable")
      if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
      }
      hasAccess()
    }
    AsyncFunction("primaryStorageRoot") { Environment.getExternalStorageDirectory().absolutePath }
    AsyncFunction("listDirectory") { path: String -> listDirectory(path) }
    AsyncFunction("getFileInfo") { path: String -> entry(asFile(path)) }
    AsyncFunction("searchFiles") { root: String, extension: String -> searchFiles(root, extension) }
    AsyncFunction("cancelSearch") { cancelSearch = true }
    AsyncFunction("privateDirectories") { privateDirectories() }
    AsyncFunction("listPrivateDirectory") { name: String -> listDirectory(privateDirectory(name).absolutePath) }
    AsyncFunction("rewriteToPrivate") { source: String, bucket: String, name: String, overwrite: Boolean ->
      copyFile(asFile(source), File(privateDirectory(bucket), safeName(name)), overwrite)
    }
    AsyncFunction("rewriteToDirectory") { source: String, directory: String, name: String, overwrite: Boolean ->
      copyFile(asFile(source), File(asFile(directory), safeName(name)), overwrite)
    }
    AsyncFunction("deleteFile") { path: String -> asFile(path).delete() }
    AsyncFunction("transformFile") { source: String, directory: String, name: String, password: String, taskId: String ->
      transform(source, directory, name, password, taskId)
    }
    AsyncFunction("pauseTransform") { taskId: String -> controls[taskId]?.paused?.set(true); controls.containsKey(taskId) }
    AsyncFunction("resumeTransform") { taskId: String -> controls[taskId]?.paused?.set(false); controls.containsKey(taskId) }
    AsyncFunction("stopTransform") { taskId: String -> controls[taskId]?.stopped?.set(true); controls.containsKey(taskId) }
  }

  private fun hasAccess(): Boolean = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager() else true

  // Accept both absolute filesystem paths and file:// URIs from the JS layer.
  private fun asFile(value: String): File {
    val uri = Uri.parse(value)
    return if (uri.scheme == "file") File(uri.path ?: throw Exception("Invalid file URI")) else File(value)
  }

  private fun privateDirectory(name: String): File {
    val folder = when (name) { "data" -> "data"; "video" -> "video"; "pic" -> "pic"; else -> throw Exception("Unknown private directory") }
    val base = File(appContext.reactContext!!.getExternalFilesDir(null) ?: appContext.reactContext!!.filesDir, folder)
    if (!base.exists() && !base.mkdirs()) throw Exception("Cannot create private directory")
    return base
  }

  private fun privateDirectories(): Map<String, String> = mapOf(
    "data" to privateDirectory("data").absolutePath,
    "video" to privateDirectory("video").absolutePath,
    "pic" to privateDirectory("pic").absolutePath
  )

  private fun safeName(name: String): String {
    val clean = name.replace("/", "_").replace("\\", "_").trim()
    if (clean.isBlank() || clean == "." || clean == "..") throw Exception("Invalid output filename")
    return clean
  }

  private fun copyFile(source: File, target: File, overwrite: Boolean): Map<String, Any> {
    if (!source.isFile || !source.canRead()) throw Exception("Source file is not readable")
    target.parentFile?.let { if (!it.exists() && !it.mkdirs()) throw Exception("Cannot create destination directory") }
    if (target.exists() && !overwrite) throw Exception("Target already exists")
    val temp = File(target.parentFile, ".${target.name}.${System.nanoTime()}.partial")
    try {
      source.inputStream().buffered().use { input -> temp.outputStream().buffered().use { output -> input.copyTo(output) } }
      if (target.exists() && !target.delete()) throw Exception("Cannot replace destination")
      if (!temp.renameTo(target)) throw Exception("Cannot finalize copied file")
      return entry(target)
    } finally { if (temp.exists()) temp.delete() }
  }

  private fun listDirectory(path: String): List<Map<String, Any>> {
    val dir = asFile(path)
    if (!dir.isDirectory || !dir.canRead()) throw Exception("Directory is not readable: $path")
    return (dir.listFiles()?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() })) ?: emptyList()).map { entry(it) }
  }

  private fun searchFiles(root: String, extension: String): List<Map<String, Any>> {
    cancelSearch = false
    val suffix = if (extension.startsWith(".")) extension.lowercase() else ".$extension".lowercase()
    val results = mutableListOf<Map<String, Any>>()
    fun visit(dir: File) {
      if (cancelSearch || results.size >= 100000) return
      val children = try { dir.listFiles() } catch (_: Exception) { null } ?: return
      for (child in children) {
        if (cancelSearch) return
        if (child.isDirectory) {
          if (child.name != "Android") visit(child)
        } else if (child.isFile && child.name.lowercase().endsWith(suffix)) {
          try { results.add(entry(child)) } catch (_: Exception) { }
        }
      }
    }
    visit(asFile(root))
    return results
  }

  private fun entry(file: File): Map<String, Any> {
    val isDir = file.isDirectory
    val name = file.name.ifBlank { file.absolutePath }
    val ext = name.substringAfterLast('.', "").lowercase()
    val kind = when {
      isDir -> "folder"
      ext in listOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic") -> "image"
      ext in listOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp") -> "video"
      else -> "document"
    }
    val bytes = if (isDir) 0L else file.length()
    return mapOf(
      "id" to file.absolutePath, "name" to name, "path" to file.absolutePath,
      "uri" to Uri.fromFile(file).toString(), "kind" to kind, "isDirectory" to isDir,
      "sizeBytes" to bytes, "size" to formatSize(bytes), "modified" to file.lastModified().toString(),
      "canRead" to file.canRead(), "canWrite" to file.canWrite(),
      "encrypted" to name.lowercase().endsWith(".vmp")
    )
  }

  private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
  }

  private fun transform(sourcePath: String, directory: String, outputName: String, password: String, taskId: String): Map<String, Any> {
    if (password.isEmpty()) throw Exception("Password cannot be empty")
    if (taskId.isBlank()) throw Exception("Task ID cannot be empty")
    val source = asFile(sourcePath)
    if (!source.isFile || !source.canRead()) throw Exception("Source file is not readable")
    val outDir = asFile(directory)
    if (!outDir.exists() && !outDir.mkdirs()) throw Exception("Cannot create output directory")
    val target = File(outDir, safeName(outputName))
    if (target.exists()) throw Exception("Target already exists")
    val temp = File(outDir, ".${target.name}.${System.nanoTime()}.partial")
    val digest = MessageDigest.getInstance("SHA-256").digest(password.toByteArray(Charsets.UTF_8))
    var seed = 0L
    for (i in 0 until 8) seed = (seed shl 8) or (digest[i].toLong() and 0xffL)
    val random = Random(seed)
    val control = Control()
    if (controls.putIfAbsent(taskId, control) != null) throw Exception("Duplicate task ID")
    val total = source.length()
    var processed = 0L
    val buffer = ByteArray(8192)
    try {
      FileInputStream(source).use { input ->
        FileOutputStream(temp).use { output ->
          while (true) {
            if (control.stopped.get()) throw InterruptedException("Task stopped")
            while (control.paused.get() && !control.stopped.get()) Thread.sleep(100)
            if (control.stopped.get()) throw InterruptedException("Task stopped")
            val count = input.read(buffer)
            if (count < 0) break
            val mask = ByteArray(count)
            random.nextBytes(mask)
            for (i in 0 until count) buffer[i] = (buffer[i].toInt() xor mask[i].toInt()).toByte()
            output.write(buffer, 0, count)
            processed += count
            sendEvent("onTransformProgress", mapOf("taskId" to taskId, "progress" to if (total == 0L) 100.0 else processed * 100.0 / total, "processedBytes" to processed, "totalBytes" to total))
          }
          output.fd.sync()
        }
      }
      if (total == 0L) {
        sendEvent("onTransformProgress", mapOf("taskId" to taskId, "progress" to 100.0, "processedBytes" to 0L, "totalBytes" to 0L))
      }
      if (!temp.renameTo(target)) throw Exception("Cannot finalize transformed file")
      return entry(target)
    } catch (e: Exception) {
      temp.delete()
      if (e is InterruptedException) throw Exception("Task stopped")
      throw e
    } finally {
      controls.remove(taskId)
    }
  }
}
