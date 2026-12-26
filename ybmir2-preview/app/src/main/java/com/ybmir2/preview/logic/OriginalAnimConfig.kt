package com.ybmir2.preview.logic

/**
 * Transcribed without changing the frame ranges and loop flags in the existing
 * user-approved OriginalAnimConfig. Unlisted libraries remain unconfigured.
 */
object OriginalAnimConfig {
    private const val FRAME_TIME_MS = 100L

    private fun group(lib: String, name: String, start: Int, count: Int, loop: Boolean) =
        AnimGroupDef(lib, name, start, count, FRAME_TIME_MS, loop)

    fun buildAllAnimGroups(): List<AnimGroupDef> = buildList {
        val hum = "Hum.wil"
        for (dir in 0..7) {
            val start = dir * 6
            add(group(hum, "人物 方向$dir 行走", start, 6, true))
        }
        add(group(hum, "刺杀攻击", 48, 5, false))
        add(group(hum, "普通攻击", 55, 4, false))
        add(group(hum, "受击", 60, 3, false))
        add(group(hum, "死亡", 65, 8, false))

        val m001 = "m001.wil"
        add(group(m001, "稻草人 待机", 0, 4, true))
        add(group(m001, "稻草人 行走", 4, 6, true))
        add(group(m001, "稻草人 攻击", 10, 5, false))
        add(group(m001, "稻草人 受击", 15, 3, false))
        add(group(m001, "稻草人 死亡", 18, 6, false))

        val m002 = "m002.wil"
        add(group(m002, "多钩猫 待机", 0, 4, true))
        add(group(m002, "多钩猫 行走", 4, 6, true))
        add(group(m002, "多钩猫 攻击", 10, 5, false))
        add(group(m002, "多钩猫 受击", 15, 3, false))
        add(group(m002, "多钩猫 死亡", 18, 6, false))

        val m003 = "m003.wil"
        add(group(m003, "钉耙猫 待机", 0, 4, true))
        add(group(m003, "钉耙猫 行走", 4, 6, true))
        add(group(m003, "钉耙猫 攻击", 10, 5, false))
        add(group(m003, "钉耙猫 受击", 15, 3, false))
        add(group(m003, "钉耙猫 死亡", 18, 6, false))

        val m004 = "m004.wil"
        add(group(m004, "半兽人 待机", 0, 4, true))
        add(group(m004, "半兽人 行走", 4, 6, true))
        add(group(m004, "半兽人 攻击", 10, 6, false))
        add(group(m004, "半兽人 受击", 16, 3, false))
        add(group(m004, "半兽人 死亡", 19, 7, false))

        val m005 = "m005.wil"
        add(group(m005, "森林雪人 待机", 0, 4, true))
        add(group(m005, "森林雪人 行走", 4, 6, true))
        add(group(m005, "森林雪人 攻击", 10, 5, false))
        add(group(m005, "森林雪人 受击", 15, 3, false))
        add(group(m005, "森林雪人 死亡", 18, 6, false))

        val m006 = "m006.wil"
        add(group(m006, "骷髅 待机", 0, 4, true))
        add(group(m006, "骷髅 行走", 4, 6, true))
        add(group(m006, "骷髅 攻击", 10, 5, false))
        add(group(m006, "骷髅 受击", 15, 3, false))
        add(group(m006, "骷髅 死亡", 18, 6, false))

        val m007 = "m007.wil"
        add(group(m007, "骷髅战士 待机", 0, 4, true))
        add(group(m007, "骷髅战士 行走", 4, 6, true))
        add(group(m007, "骷髅战士 攻击", 10, 6, false))
        add(group(m007, "骷髅战士 受击", 16, 3, false))
        add(group(m007, "骷髅战士 死亡", 19, 7, false))

        val m010 = "m010.wil"
        add(group(m010, "僵尸 待机", 0, 4, true))
        add(group(m010, "僵尸 行走", 4, 6, true))
        add(group(m010, "僵尸 攻击", 10, 5, false))
        add(group(m010, "僵尸 受击", 15, 3, false))
        add(group(m010, "僵尸 死亡", 18, 6, false))

        val m012 = "m012.wil"
        add(group(m012, "蛆虫 待机", 0, 4, true))
        add(group(m012, "蛆虫 行走", 4, 5, true))
        add(group(m012, "蛆虫 攻击", 9, 4, false))
        add(group(m012, "蛆虫 受击", 13, 2, false))
        add(group(m012, "蛆虫 死亡", 15, 5, false))

        val prguse = "Prguse.wil"
        add(group(prguse, "刺杀剑术特效", 0, 8, false))
        add(group(prguse, "烈火剑法", 8, 12, false))
        add(group(prguse, "半月弯刀", 20, 10, false))
        add(group(prguse, "野蛮冲撞特效", 30, 6, false))
        add(group(prguse, "火球术", 36, 7, false))
        add(group(prguse, "抗拒火环", 43, 9, false))
        add(group(prguse, "雷电术", 52, 10, false))
        add(group(prguse, "冰咆哮", 62, 12, false))
        add(group(prguse, "治愈术", 74, 8, false))
        add(group(prguse, "施毒术-绿毒", 82, 6, false))
        add(group(prguse, "施毒术-红毒", 88, 6, false))
        add(group(prguse, "灵魂火符", 94, 7, false))
        add(group(prguse, "隐身术光环", 101, 10, true))
        add(group(prguse, "集体隐身光环", 111, 10, true))
        add(group(prguse, "神圣战甲术", 121, 9, false))
        add(group(prguse, "幽灵盾", 130, 9, false))
    }

    fun groupsForLibrary(libraryName: String): List<AnimGroupDef> =
        buildAllAnimGroups().filter { it.libraryName.equals(libraryName, ignoreCase = true) }
}
