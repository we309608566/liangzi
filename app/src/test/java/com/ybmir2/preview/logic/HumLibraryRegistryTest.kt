package com.ybmir2.preview.logic

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class HumLibraryRegistryTest {
    private fun lib(name: String, parent: String = "Data") =
        WilLibrary(name, File("/mir2/$parent/$name.wil"), File("/mir2/$parent/$name.wix"))

    @Test fun resolvesDelphiSharedLibrariesWithStableNativeIds() {
        val result = HumLibraryRegistry.resolve(
            listOf(lib("Hum"), lib("Hair"), lib("Weapon"), lib("Magic"), lib("Magic2"),
                lib("HumEffect"), lib("Effect"), lib("Hum", "Graphics"))
        )
        assertNotNull(result)
        assertEquals(
            listOf("WHumImg", "WHairImg", "WWeapon", "WMagicImages", "WMagic2Images", "WHumWingImages", "WEffectImg"),
            result!!.map { it.key }
        )
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), result.map { it.nativeId })
    }

    @Test fun resolvesOptionalDragonAndMonsterSpellLibraries() {
        val result = HumLibraryRegistry.resolve(
            listOf(lib("Hum"), lib("Mon21"), lib("Mon22"), lib("Dragon"))
        )!!
        assertEquals(
            listOf("WHumImg", "WMon21Img", "WMon22Img", "WDragonImg"),
            result.map { it.key }
        )
        assertEquals(listOf(1, 8, 9, 10), result.map { it.nativeId })
    }

    @Test fun onlyTheBodyLibraryIsRequiredForBaseActorPreview() {
        val result = HumLibraryRegistry.resolve(listOf(lib("Hum")))
        assertNotNull(result)
        assertEquals(listOf("WHumImg"), result!!.map { it.key })
    }

    @Test fun rejectsMissingOrAmbiguousBodyLibrary() {
        assertNull(HumLibraryRegistry.resolve(listOf(lib("Hair"), lib("Weapon"))))
        assertNull(HumLibraryRegistry.resolve(listOf(lib("Hum"), lib("Hum"))))
    }

    @Test fun optionalHairWeaponAndMagicLibrariesResolveIndependently() {
        val all = HumLibraryRegistry.resolve(
            listOf(lib("Hum"), lib("Hair"), lib("Weapon"), lib("Magic"), lib("Magic2"), lib("HumEffect"), lib("Effect"))
        )!!
        assertEquals(
            listOf("WHumImg", "WHairImg", "WWeapon", "WMagicImages", "WMagic2Images", "WHumWingImages", "WEffectImg"),
            all.map { it.key }
        )
        val oneMagic = HumLibraryRegistry.resolve(listOf(lib("Hum"), lib("Magic")))!!
        assertEquals(listOf("WHumImg", "WMagicImages"), oneMagic.map { it.key })
        val bodyAndHair = HumLibraryRegistry.resolve(listOf(lib("Hum"), lib("Hair")))
        assertEquals(listOf("WHumImg", "WHairImg"), bodyAndHair!!.map { it.key })
        val wingsOnly = HumLibraryRegistry.resolve(listOf(lib("Hum"), lib("HumEffect")))
        assertEquals(listOf("WHumImg", "WHumWingImages"), wingsOnly!!.map { it.key })
        val effectsOnly = HumLibraryRegistry.resolve(listOf(lib("Hum"), lib("Effect")))
        assertEquals(listOf("WHumImg", "WEffectImg"), effectsOnly!!.map { it.key })
    }

    @Test fun ambiguousOptionalMagicLibraryIsNotSelected() {
        val result = HumLibraryRegistry.resolve(listOf(lib("Hum"), lib("Magic"), lib("Magic", "data")))
        assertEquals(listOf("WHumImg"), result!!.map { it.key })
    }

    @Test fun externalHumanAndWeaponLibrariesRequireExactGraphicsSubfolders() {
        val human = lib("50", "Graphics/Human")
        val weapon = lib("100", "Graphics/Weapon")
        val wrong = lib("50", "Data")
        val humanBinding = HumLibraryRegistry.resolveExternal(listOf(human, weapon, wrong), "HumExternal:50")
        val weaponBinding = HumLibraryRegistry.resolveExternal(listOf(human, weapon, wrong), "WeaponExternal:100")
        assertEquals(10_050, humanBinding?.nativeId)
        assertEquals(human.wil.absolutePath, humanBinding?.library?.wil?.absolutePath)
        assertEquals(20_100, weaponBinding?.nativeId)
        assertNull(HumLibraryRegistry.resolveExternal(listOf(wrong), "HumExternal:50"))
        assertNull(HumLibraryRegistry.resolveExternal(listOf(human), "WeaponExternal:50"))
    }

    @Test fun externalFileIndexOnlyAcceptsGraphicsHumanOrWeapon() {
        assertEquals(50, HumLibraryRegistry.externalFileIndex(lib("50", "Graphics/Human"), "Human"))
        assertEquals(100, HumLibraryRegistry.externalFileIndex(lib("100", "Graphics/Weapon"), "Weapon"))
        assertNull(HumLibraryRegistry.externalFileIndex(lib("50", "Data"), "Human"))
    }

    @Test fun rejectsMagicLibrariesWithNoReadableFrames() {
        assertFalse(HumLibraryRegistry.isUsableMagicImageCount(0))
        assertFalse(HumLibraryRegistry.isUsableMagicImageCount(-1))
        assertTrue(HumLibraryRegistry.isUsableMagicImageCount(1))
        assertTrue(HumLibraryRegistry.isUsableMagicImageCount(4096))
    }

    @Test fun validatesMagicFrameIndicesAgainstActualLibraryImageCount() {
        assertFalse(HumLibraryRegistry.isMagicFrameIndexInRange(-1, 100))
        assertTrue(HumLibraryRegistry.isMagicFrameIndexInRange(0, 1))
        assertTrue(HumLibraryRegistry.isMagicFrameIndexInRange(99, 100))
        assertFalse(HumLibraryRegistry.isMagicFrameIndexInRange(100, 100))
        assertFalse(HumLibraryRegistry.isMagicFrameIndexInRange(0, 0))
        assertFalse(HumLibraryRegistry.isMagicFrameIndexInRange(1, -1))
    }

    @Test fun reportsMissingMagicLibrariesBeforePlayback() {
        assertEquals("缺少或尚未打开 Data/Magic.wil + Magic.wix", HumLibraryRegistry.magicAssetStatus("Magic"))
        assertEquals("缺少或尚未打开 Data/Magic2.wil + Magic2.wix", HumLibraryRegistry.magicAssetStatus("Magic2"))
        assertTrue(HumLibraryRegistry.magicAssetStatus("Unknown").contains("不支持"))
    }

    @Test fun dataDirectoryMatchingIsCaseInsensitive() {
        assertNotNull(HumLibraryRegistry.resolve(
            listOf(lib("Hum", "data"), lib("Hair", "DATA"), lib("Weapon", "Data"))
        ))
    }
    @Test fun magicLibrariesResolveWithoutTheHumActorLibrary() {
        val magicOnly = HumLibraryRegistry.resolveMagicLibraries(listOf(lib("Magic"), lib("Magic2")))
        assertEquals(listOf("WMagicImages", "WMagic2Images"), magicOnly.map { it.key })
        assertEquals(listOf(4, 5), magicOnly.map { it.nativeId })

        val oneMagic = HumLibraryRegistry.resolveMagicLibraries(listOf(lib("Magic")))
        assertEquals(listOf("WMagicImages"), oneMagic.map { it.key })
        assertTrue(HumLibraryRegistry.resolveMagicLibraries(listOf(lib("Hum"))).isEmpty())
    }

}
