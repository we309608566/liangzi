package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class MagicAnimationCatalogTest {
    @Test
    fun resolvesFixedExplosionMappingsFromEffectPair() {
        val cases = listOf(
            Triple(23, 21, "Magic" to (1660 to (20 to 80))),
            Triple(29, 27, "Magic" to (1800 to (10 to 80))),
            Triple(33, 31, "Magic" to (3850 to (20 to 80))),
            Triple(47, 45, "Magic2" to (920 to (20 to 100))),
            Triple(51, 47, "Magic2" to (1010 to (20 to 100))),
            Triple(60, 40, "Magic2" to (620 to (20 to 100))),
            Triple(61, 48, "Magic2" to (1060 to (40 to 50))),
            Triple(62, 49, "Magic2" to (1110 to (10 to 100)))
        )

        cases.forEach { (magicId, effectNumber, expected) ->
            val mapping = MagicAnimationCatalog.resolve(
                ServerMagicRecord(
                    magicId = magicId,
                    name = "skill-$magicId",
                    effectType = 2,
                    effectNumber = effectNumber,
                    delayMs = 999
                )
            )
            assertNotNull("missing mapping for MagID=$magicId", mapping)
            assertEquals(expected.first, mapping!!.wilAssetKey)
            assertEquals(expected.second.first, mapping.startIndex)
            assertEquals(expected.second.second.first, mapping.frameCount)
            assertEquals(expected.second.second.second, mapping.frameTimeMs)
            assertEquals(false, mapping.loop)
        }
    }

    @Test
    fun resolvesThunderAliasesByEffectPairAndUsesMagic2() {
        val records = listOf(
            ServerMagicRecord(11, "雷电术", 7, 9, 100),
            ServerMagicRecord(37, "群体雷电术", 7, 9, 500),
            ServerMagicRecord(202, "雷电术", 7, 9, 900)
        )

        val mappings = records.map { MagicAnimationCatalog.resolve(it) }
        assertTrue(mappings.all { it != null })
        assertEquals(mappings.first(), mappings[1])
        assertEquals(mappings.first(), mappings[2])

        val mapping = mappings.first()!!
        assertEquals("Magic2", mapping.wilAssetKey)
        assertEquals(10, mapping.startIndex)
        assertEquals(6, mapping.frameCount)
        assertEquals(50, mapping.frameTimeMs)
        assertEquals(false, mapping.loop)
    }

    @Test
    fun differentServerSkillsCanShareOneAnimationMapping() {
        val normal = ServerMagicRecord(29, "群体治疗术", 2, 27, 40)
        val variant = ServerMagicRecord(38, "群体施毒术", 2, 27, 40)

        assertEquals(
            MagicAnimationCatalog.resolve(normal),
            MagicAnimationCatalog.resolve(variant)
        )
    }

    @Test
    fun serverDelayDoesNotChangeAnimationFrameTime() {
        val quick = MagicAnimationCatalog.resolve(
            ServerMagicRecord(23, "爆裂火焰", 2, 21, 60)
        )
        val slow = MagicAnimationCatalog.resolve(
            ServerMagicRecord(23, "爆裂火焰", 2, 21, 5000)
        )

        assertEquals(quick, slow)
        assertEquals(80, quick!!.frameTimeMs)
    }

    @Test
    fun excludesTargetFollowingAndUnmappedEffectTypes() {
        assertNull(
            MagicAnimationCatalog.resolve(
                ServerMagicRecord(20, "诱惑之光", 2, 18, 60)
            )
        )
        assertNull(
            MagicAnimationCatalog.resolve(
                ServerMagicRecord(10, "疾光电影", 6, 8, 100)
            )
        )
        assertNull(
            MagicAnimationCatalog.resolve(
                ServerMagicRecord(1, "火球术", 1, 1, 60)
            )
        )
    }

    @Test
    fun convertsOnlyVerifiedRowsIntoPreviewDefinitions() {
        val def = MagicAnimationCatalog.toPreviewDef(
            ServerMagicRecord(23, "爆裂火焰", 2, 21, 9999)
        )
        assertNotNull(def)
        assertEquals(23, def!!.magicId)
        assertEquals("Magic", def.wilAssetKey)
        assertEquals(1660, def.startIndex)
        assertEquals(20, def.frameCount)
        assertEquals(80, def.frameTimeMs)
        assertEquals(0, def.layer) // isolated-canvas neutral sort key
        assertNull(MagicAnimationCatalog.toPreviewDef(
            ServerMagicRecord(20, "诱惑之光", 2, 18, 60)
        ))
        assertNull(
            MagicAnimationCatalog.resolve(
                ServerMagicRecord(63, "未知特效", 2, 50, 60)
            )
        )
    }

    @Test
    fun registryImportsVerifiedRowsAndRejectsAmbiguousDuplicateIdsAtomically() {
        MagicResourceLookup.clear()
        try {
            val imported = MagicResourceLookup.replaceFromServerRecords(
                listOf(
                    ServerMagicRecord(23, "爆裂火焰", 2, 21, 60),
                    ServerMagicRecord(11, "雷电术", 7, 9, 60),
                    ServerMagicRecord(1, "火球术", 1, 1, 60)
                )
            )
            assertEquals(2, imported)
            assertEquals(listOf(23, 11), MagicResourceLookup.listAll().map { it.magicId })

            var rejected = false
            try {
                MagicResourceLookup.replaceFromServerRecords(
                    listOf(
                        ServerMagicRecord(23, "爆裂火焰", 2, 21, 60),
                        ServerMagicRecord(23, "雷电术别名", 7, 9, 60)
                    )
                )
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(listOf(23, 11), MagicResourceLookup.listAll().map { it.magicId })
        } finally {
            MagicResourceLookup.clear()
        }
    }

    @Test
    fun invalidServerIdentityDoesNotResolve() {
        assertNull(MagicAnimationCatalog.resolve(ServerMagicRecord(0, "bad", 2, 21, 60)))
        assertNull(MagicAnimationCatalog.resolve(ServerMagicRecord(23, "", 2, 21, 60)))
    }
    @Test
    fun preservesEveryActiveDelphiFrameBaseAndHitBase() {
        val expectedEffectBases = listOf(
            0, 200, 400, 600, 0, 900, 920, 940, 20, 940,
            940, 940, 0, 1380, 1500, 1520, 940, 1560, 1590, 1620,
            1650, 1680, 0, 0, 0, 3960, 1790, 0, 3880, 3920,
            3840, 0, 40, 130, 160, 190, 0, 210, 400, 600,
            1500, 650, 710, 740, 910, 940, 990, 1040, 1110
        )
        val expectedHitBases = listOf(800, 1410, 1700, 3480, 3390, 40, 220, 740)

        expectedEffectBases.forEachIndexed { index, expected ->
            assertEquals("EffectBase[$index]", expected, DelphiMagicEffectMap.effectBaseAt(index))
        }
        expectedHitBases.forEachIndexed { index, expected ->
            assertEquals("HitEffectBase[$index]", expected, DelphiMagicEffectMap.hitEffectBaseAt(index))
        }
        assertNull(DelphiMagicEffectMap.effectBaseAt(49))
        assertNull(DelphiMagicEffectMap.hitEffectBaseAt(8))
    }

    @Test
    fun resolvesCoordinateDependentDragonFrameBases() {
        assertEquals(
            DelphiMagicResourceSelection("Dragon", 130, true),
            DelphiMagicEffectMap.resolve(80, 0, worldX = 84)
        )
        assertEquals(
            DelphiMagicResourceSelection("Dragon", 140, true),
            DelphiMagicEffectMap.resolve(80, 0, worldX = 83)
        )
        assertEquals(
            DelphiMagicResourceSelection("Dragon", 150, true),
            DelphiMagicEffectMap.resolve(81, 0, worldX = 78, worldY = 48)
        )
        assertEquals(
            DelphiMagicResourceSelection("Dragon", 160, true),
            DelphiMagicEffectMap.resolve(81, 0, worldX = 78, worldY = 47)
        )
        assertEquals(
            DelphiMagicResourceSelection("Dragon", 180, true),
            DelphiMagicEffectMap.resolve(82, 0)
        )
        assertEquals(
            DelphiMagicResourceSelection("Dragon", 350),
            DelphiMagicEffectMap.resolve(89, 0)
        )
    }

    @Test
    fun mirrorsDelphiGetEffectBaseLibrarySelection() {
        // PlayScn.NewMagic passes Effect - 1 to GetEffectBase(mag, 0, ...).
        assertEquals("Magic", DelphiMagicLibrarySelector.select(20, 0))
        assertEquals("Magic", DelphiMagicLibrarySelector.select(26, 0))
        assertEquals("Magic", DelphiMagicLibrarySelector.select(30, 0))
        assertEquals("Magic2", DelphiMagicLibrarySelector.select(44, 0))
        assertEquals("Magic2", DelphiMagicLibrarySelector.select(46, 0))
        assertEquals("Magic", DelphiMagicLibrarySelector.select(4, 1))
        assertEquals("Magic2", DelphiMagicLibrarySelector.select(5, 1))
        assertNull(DelphiMagicLibrarySelector.select(4, 7))
        assertNull(DelphiMagicLibrarySelector.select(-1, 0))

        // All catalog explosion libraries must agree with the Delphi selector.
        MagicAnimationCatalog.all().filter { it.effectType == 2 }.forEach { mapping ->
            assertEquals(
                DelphiMagicLibrarySelector.select(mapping.effectNumber - 1, 0),
                mapping.wilAssetKey
            )
        }
    }

}
