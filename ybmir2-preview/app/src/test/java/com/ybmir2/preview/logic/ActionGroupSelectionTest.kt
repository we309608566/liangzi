package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActionGroupSelectionTest {
    @Test fun actionListCollapsesEightDirectionsIntoOneAction() {
        val groups = HumanActionTable.buildAnimGroups()
        val names = ActionGroupSelection.actionNames(groups)
        assertEquals(14, names.size)
        assertEquals("站立", names.first())
        assertEquals("死亡", names.last())
    }

    @Test fun actionAndDirectionResolveTheMatchingPlayableGroup() {
        val groups = HumanActionTable.buildAnimGroups()
        val selected = ActionGroupSelection.findGroup(groups, "行走", 7)
        assertEquals("行走 方向7", selected?.name)
        assertEquals(7, selected?.direction)
        assertEquals(120, selected?.startIndex)
        assertNull(ActionGroupSelection.findGroup(groups, "不存在", 0))
    }

    @Test fun autoNextAdvancesActionWithoutAdvancingDirectionEntries() {
        val groups = HumanActionTable.buildAnimGroups()
        val names = ActionGroupSelection.actionNames(groups)
        val current = groups.first { it.name == "行走 方向5" }
        assertEquals(names.indexOf("跑步"), ActionGroupSelection.nextActionIndex(names, current, true))
        assertEquals(0, ActionGroupSelection.nextActionIndex(listOf("only"), current, true))
        assertNull(ActionGroupSelection.nextActionIndex(emptyList(), current, true))
    }

    @Test fun nonDirectionalGroupsKeepTheirOriginalNames() {
        val groups = listOf(
            AnimGroupDef("Mon.wil", "稻草人 站立", 0, 4, 100L, true),
            AnimGroupDef("Mon.wil", "稻草人 行走", 4, 4, 100L, true)
        )
        assertEquals(listOf("稻草人 站立", "稻草人 行走"), ActionGroupSelection.actionNames(groups))
        assertEquals("稻草人 行走", ActionGroupSelection.findGroup(groups, "稻草人 行走", null)?.name)
    }
}
