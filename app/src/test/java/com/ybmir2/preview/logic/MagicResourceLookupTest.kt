package com.ybmir2.preview.logic

import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class MagicResourceLookupTest {
    @After fun cleanup() = MagicResourceLookup.clear()

    private fun def(id: Int, key: String = "Magic") = MagicDef(
        magicId = id,
        name = "verified-$id",
        wilAssetKey = key,
        startIndex = 20,
        frameCount = 3,
        frameTimeMs = 90,
        loop = false,
        layer = 2
    )

    @Test(expected = UnsupportedOperationException::class)
    fun oneArgumentIniLoaderDoesNotGuessUnknownGrammar() {
        val ini = File.createTempFile("Magic", ".ini")
        try {
            ini.writeText("[Magic]\n51=sample")
            MagicResourceLookup.loadFromIni(ini.absolutePath)
        } finally {
            ini.delete()
        }
    }

    @Test fun verifiedParserOverloadLoadsAllRecordsAndReplacesRegistry() {
        MagicResourceLookup.registerTestDef(def(1))
        val ini = File.createTempFile("Magic", ".ini")
        try {
            ini.writeText("; comment\n51=Magic\n52=Magic2\n")
            MagicResourceLookup.loadFromIni(ini.absolutePath) { line ->
                val id = line.substringBefore('=').toInt()
                val key = line.substringAfter('=')
                def(id, key)
            }
            assertEquals(listOf(51, 52), MagicResourceLookup.listAll().map { it.magicId })
            assertEquals("Magic2", MagicResourceLookup.getMagicDef(52).wilAssetKey)
        } finally {
            ini.delete()
        }
    }
}
