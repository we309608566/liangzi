package com.ybmir2.preview.logic

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class HumLibraryRegistryTest {
    private fun lib(name: String, parent: String = "Data") =
        WilLibrary(name, File("/mir2/$parent/$name.wil"), File("/mir2/$parent/$name.wix"))

    @Test fun resolvesOnlyTheThreeDelphiSharedDataLibraries() {
        val result = HumLibraryRegistry.resolve(
            listOf(lib("Hum"), lib("Hair"), lib("Weapon"), lib("Magic", "Data"), lib("Hum", "Graphics"))
        )
        assertNotNull(result)
        assertEquals(listOf("WHumImg", "WHairImg", "WWeapon"), result!!.map { it.key })
        assertEquals(listOf(1, 2, 3), result.map { it.nativeId })
    }

    @Test fun rejectsMissingOrAmbiguousBaseLibraries() {
        assertNull(HumLibraryRegistry.resolve(listOf(lib("Hum"), lib("Hair"))))
        assertNull(HumLibraryRegistry.resolve(listOf(lib("Hum"), lib("Hair"), lib("Weapon"), lib("Hum"))))
    }

    @Test fun dataDirectoryMatchingIsCaseInsensitive() {
        assertNotNull(HumLibraryRegistry.resolve(
            listOf(lib("Hum", "data"), lib("Hair", "DATA"), lib("Weapon", "Data"))
        ))
    }
}
