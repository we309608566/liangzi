package com.ybmir2.preview.logic

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DelphiFireGunTrailEntityTest {
    @After fun cleanup() = DelphiFireGunTrailManager.clear()

    @Test fun managerTicksAndPublishesSixInitialTrailDrawCommands() {
        val entity = DelphiFireGunTrailManager.create(
            createdAtMs = 100L,
            currentRx = 20,
            currentRy = 20,
            casterRx = 20,
            casterRy = 20,
            flyX = 240,
            flyY = 160,
            assetKey = "Magic2",
            effectBase = 930,
            layer = 3
        )

        assertEquals(1, DelphiFireGunTrailManager.size())
        DelphiFireGunTrailManager.tick(151L)

        val commands = DelphiFireGunTrailManager.getRenderCommands()
        assertEquals(2, commands.size) // Delphi DrawEff suppresses repeated consecutive positions.
        assertTrue(commands.all { it.assetKey == "Magic2" && it.layer == 3 })
        assertTrue(commands.all { it.spriteIndex == 930 })
        // Delphi shifts the old zeroed nodes first, then positions only node 0.
        assertEquals(1, commands.count { it.drawX == 240 && it.drawY == 160 })
        assertEquals(1, commands.count { it.drawX == 0 && it.drawY == 0 })
        assertFalse(entity.finished)
    }

    @Test fun updatedPositionIsUsedByNewHeadNodeOnNextTrailStep() {
        val entity = DelphiFireGunTrailManager.create(
            createdAtMs = 0L,
            currentRx = 10,
            currentRy = 10,
            casterRx = 10,
            casterRy = 10,
            flyX = 100,
            flyY = 120
        )
        assertTrue(
            DelphiFireGunTrailManager.updatePosition(
                entity.id, 11, 10, 10, 10, 132, 144, 7, -3
            )
        )
        DelphiFireGunTrailManager.tick(51L)
        val commands = DelphiFireGunTrailManager.getRenderCommands()
        assertEquals(1, commands.count { it.drawX == 125 && it.drawY == 147 })
        assertEquals(5, commands.count { it.drawX == -7 && it.drawY == 3 })

        // A later gameplay-position update that omits camera shift must preserve
        // the previously supplied caster-relative shift, not reset it to zero.
        assertTrue(
            DelphiFireGunTrailManager.updatePosition(
                entity.id, 12, 10, 10, 10, 150, 160
            )
        )
        DelphiFireGunTrailManager.tick(102L)
        val shiftedCommands = DelphiFireGunTrailManager.getRenderCommands()
        assertTrue(shiftedCommands.any { it.drawX == 143 && it.drawY == 163 })
    }

    @Test fun expiredEntityIsRemovedAfterTailDecays() {
        DelphiFireGunTrailManager.create(
            createdAtMs = 0L,
            currentRx = 15,
            currentRy = 10,
            casterRx = 10,
            casterRy = 10,
            flyX = 100,
            flyY = 120
        )
        var now = 51L
        repeat(12) {
            DelphiFireGunTrailManager.tick(now)
            now += 51L
        }
        assertEquals(0, DelphiFireGunTrailManager.size())
        assertTrue(DelphiFireGunTrailManager.getRenderCommands().isEmpty())
    }

    @Test fun casterPixelMovementUsesImmutableCastAnchorAndOriginal48By32Units() {
        val entity = DelphiFireGunTrailManager.create(
            createdAtMs = 0L,
            currentRx = 10,
            currentRy = 10,
            casterRx = 10,
            casterRy = 10,
            flyX = 100,
            flyY = 120,
            casterShiftXAtCast = 2,
            casterShiftYAtCast = -3
        )

        assertTrue(
            DelphiFireGunTrailManager.updateCasterPixelPosition(
                id = entity.id,
                effectRx = 11,
                effectRy = 10,
                casterRx = 11,
                casterRy = 9,
                casterShiftX = -1,
                casterShiftY = 4,
                flyX = 132,
                flyY = 144
            )
        )
        DelphiFireGunTrailManager.tick(51L)
        val commands = DelphiFireGunTrailManager.getRenderCommands()

        // Cast anchor=(482,317); current caster=(527,292), displacement=(45,-25).
        // Delphi DrawEff subtracts that displacement from every node.
        assertEquals(1, commands.count { it.drawX == 87 && it.drawY == 169 })
        assertEquals(1, commands.count { it.drawX == -45 && it.drawY == 25 })
    }

}
