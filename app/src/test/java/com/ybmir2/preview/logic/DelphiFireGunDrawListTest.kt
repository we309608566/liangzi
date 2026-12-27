package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DelphiFireGunDrawListTest {
    @Test fun mapsEachVisibleTrailNodeToItsDelphiSpriteAndPosition() {
        val snapshot = DelphiFireGunTrailSnapshot(
            nodes = listOf(
                DelphiFireGunNode(100, 200, 1),
                DelphiFireGunNode(90, 190, 2),
                DelphiFireGunNode(80, 180, 6),
                DelphiFireGunNode(70, 170, 7),
                DelphiFireGunNode(0, 0, 0),
                DelphiFireGunNode(60, 160, 3)
            ),
            outOfOil = true,
            finished = false
        )
        val commands = DelphiFireGunDrawList.build(snapshot, effectBase = 930, layer = 4)
        assertEquals(listOf(930, 931, 935, 932), commands.map { it.spriteIndex })
        assertEquals(listOf(100, 90, 80, 60), commands.map { it.drawX })
        assertTrue(commands.all { it.assetKey == "Magic" && it.layer == 4 })
    }

    @Test fun appliesCasterDisplacementWithoutDuplicatingSceneHalfCell() {
        val snapshot = DelphiFireGunTrailSnapshot(
            nodes = listOf(DelphiFireGunNode(100, 200, 1)),
            outOfOil = false,
            finished = false
        )
        val command = DelphiFireGunDrawList.build(
            snapshot,
            casterDisplacementX = 12,
            casterDisplacementY = -4
        ).single()
        assertEquals(88, command.drawX) // 100 - 12; shared half-cell is applied once by scene renderer
        assertEquals(204, command.drawY) // 200 - (-4); shared half-cell is applied once by scene renderer
    }

    @Test fun supportsMagic2LibraryWithoutChangingNodeFrameNumber() {
        val snapshot = DelphiFireGunTrailSnapshot(
            nodes = listOf(DelphiFireGunNode(12, 34, 2)),
            outOfOil = false,
            finished = false
        )
        val command = DelphiFireGunDrawList.build(snapshot, assetKey = "Magic2", effectBase = 140).single()
        assertEquals("Magic2", command.assetKey)
        assertEquals(141, command.spriteIndex)
    }

    @Test fun suppressesOnlyConsecutiveIdenticalDrawPositionsLikeDelphiPrxPry() {
        val snapshot = DelphiFireGunTrailSnapshot(
            nodes = listOf(
                DelphiFireGunNode(100, 200, 1),
                DelphiFireGunNode(100, 200, 1),
                DelphiFireGunNode(90, 190, 2),
                DelphiFireGunNode(100, 200, 1)
            ),
            outOfOil = false,
            finished = false
        )

        val commands = DelphiFireGunDrawList.build(snapshot)
        assertEquals(listOf(930, 931, 930), commands.map { it.spriteIndex })
        assertEquals(listOf(100, 90, 100), commands.map { it.drawX })
    }

}
