package com.ybmir2.preview.logic

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetFileManagerTest {
 @Test fun listsOnlyTopLevelWilFilesCaseInsensitivelyAndSorted() {
  val root = createTempDir(prefix = "mir2-assets-")
  try {
   File(root, "zeta.wil").writeBytes(byteArrayOf())
   File(root, "Alpha.WIL").writeBytes(byteArrayOf())
   File(root, "ignored.wix").writeBytes(byteArrayOf())
   File(root, "nested").mkdir()
   File(root, "nested/child.wil").writeBytes(byteArrayOf())

   val files = AssetFileManager().listWilFiles(root.absolutePath)
   assertEquals(listOf("Alpha.WIL", "zeta.wil"), files.map { File(it).name })
  } finally {
   root.deleteRecursively()
  }
 }

 @Test fun missingDirectoryReturnsEmptyList() {
  val root = File(createTempDir(prefix = "mir2-missing-"), "does-not-exist")
  assertTrue(AssetFileManager().listWilFiles(root.absolutePath).isEmpty())
  root.parentFile?.deleteRecursively()
 }
}
