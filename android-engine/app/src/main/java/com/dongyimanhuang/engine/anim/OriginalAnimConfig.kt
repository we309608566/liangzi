package com.dongyimanhuang.engine.anim

object OriginalAnimConfig {
    fun buildAllAnimGroups(): List<AnimGroup> {
        val result = mutableListOf<AnimGroup>()
        val humLib = "Hum.wil"
        for (dir in 0..7) {
            val start = dir * 6
            result.add(AnimGroup(humLib, "人物 方向$dir 行走", start, 6, true))
        }
        result.add(AnimGroup(humLib, "刺杀攻击", 48, 5, false))
        result.add(AnimGroup(humLib, "普通攻击", 55, 4, false))
        result.add(AnimGroup(humLib, "受击", 60, 3, false))
        result.add(AnimGroup(humLib, "死亡", 65, 8, false))

        val m001 = "m001.wil"
        result.add(AnimGroup(m001, "稻草人 待机", 0, 4, true))
        result.add(AnimGroup(m001, "稻草人 行走", 4, 6, true))
        result.add(AnimGroup(m001, "稻草人 攻击", 10, 5, false))
        result.add(AnimGroup(m001, "稻草人 受击", 15, 3, false))
        result.add(AnimGroup(m001, "稻草人 死亡", 18, 6, false))

        val m002 = "m002.wil"
        result.add(AnimGroup(m002, "多钩猫 待机", 0, 4, true))
        result.add(AnimGroup(m002, "多钩猫 行走", 4, 6, true))
        result.add(AnimGroup(m002, "多钩猫 攻击", 10, 5, false))
        result.add(AnimGroup(m002, "多钩猫 受击", 15, 3, false))
        result.add(AnimGroup(m002, "多钩猫 死亡", 18, 6, false))

        val m003 = "m003.wil"
        result.add(AnimGroup(m003, "钉耙猫 待机", 0, 4, true))
        result.add(AnimGroup(m003, "钉耙猫 行走", 4, 6, true))
        result.add(AnimGroup(m003, "钉耙猫 攻击", 10, 5, false))
        result.add(AnimGroup(m003, "钉耙猫 受击", 15, 3, false))
        result.add(AnimGroup(m003, "钉耙猫 死亡", 18, 6, false))

        val m004 = "m004.wil"
        result.add(AnimGroup(m004, "半兽人 待机", 0, 4, true))
        result.add(AnimGroup(m004, "半兽人 行走", 4, 6, true))
        result.add(AnimGroup(m004, "半兽人 攻击", 10, 6, false))
        result.add(AnimGroup(m004, "半兽人 受击", 16, 3, false))
        result.add(AnimGroup(m004, "半兽人 死亡", 19, 7, false))

        val m005 = "m005.wil"
        result.add(AnimGroup(m005, "森林雪人 待机", 0, 4, true))
        result.add(AnimGroup(m005, "森林雪人 行走", 4, 6, true))
        result.add(AnimGroup(m005, "森林雪人 攻击", 10, 5, false))
        result.add(AnimGroup(m005, "森林雪人 受击", 15, 3, false))
        result.add(AnimGroup(m005, "森林雪人 死亡", 18, 6, false))

        val m006 = "m006.wil"
        result.add(AnimGroup(m006, "骷髅 待机", 0, 4, true))
        result.add(AnimGroup(m006, "骷髅 行走", 4, 6, true))
        result.add(AnimGroup(m006, "骷髅 攻击", 10, 5, false))
        result.add(AnimGroup(m006, "骷髅 受击", 15, 3, false))
        result.add(AnimGroup(m006, "骷髅 死亡", 18, 6, false))

        val m007 = "m007.wil"
        result.add(AnimGroup(m007, "骷髅战士 待机", 0, 4, true))
        result.add(AnimGroup(m007, "骷髅战士 行走", 4, 6, true))
        result.add(AnimGroup(m007, "骷髅战士 攻击", 10, 6, false))
        result.add(AnimGroup(m007, "骷髅战士 受击", 16, 3, false))
        result.add(AnimGroup(m007, "骷髅战士 死亡", 19, 7, false))

        val m010 = "m010.wil"
        result.add(AnimGroup(m010, "僵尸 待机", 0, 4, true))
        result.add(AnimGroup(m010, "僵尸 行走", 4, 6, true))
        result.add(AnimGroup(m010, "僵尸 攻击", 10, 5, false))
        result.add(AnimGroup(m010, "僵尸 受击", 15, 3, false))
        result.add(AnimGroup(m010, "僵尸 死亡", 18, 6, false))

        val m012 = "m012.wil"
        result.add(AnimGroup(m012, "蛆虫 待机", 0, 4, true))
        result.add(AnimGroup(m012, "蛆虫 行走", 4, 5, true))
        result.add(AnimGroup(m012, "蛆虫 攻击", 9, 4, false))
        result.add(AnimGroup(m012, "蛆虫 受击", 13, 2, false))
        result.add(AnimGroup(m012, "蛆虫 死亡", 15, 5, false))

        val prguse = "Prguse.wil"
        result.add(AnimGroup(prguse, "刺杀剑术特效", 0, 8, false))
        result.add(AnimGroup(prguse, "烈火剑法", 8, 12, false))
        result.add(AnimGroup(prguse, "半月弯刀", 20, 10, false))
        result.add(AnimGroup(prguse, "野蛮冲撞特效", 30, 6, false))
        result.add(AnimGroup(prguse, "火球术", 36, 7, false))
        result.add(AnimGroup(prguse, "抗拒火环", 43, 9, false))
        result.add(AnimGroup(prguse, "雷电术", 52, 10, false))
        result.add(AnimGroup(prguse, "冰咆哮", 62, 12, false))
        result.add(AnimGroup(prguse, "治愈术", 74, 8, false))
        result.add(AnimGroup(prguse, "施毒术-绿毒", 82, 6, false))
        result.add(AnimGroup(prguse, "施毒术-红毒", 88, 6, false))
        result.add(AnimGroup(prguse, "灵魂火符", 94, 7, false))
        result.add(AnimGroup(prguse, "隐身术光环", 101, 10, true))
        result.add(AnimGroup(prguse, "集体隐身光环", 111, 10, true))
        result.add(AnimGroup(prguse, "神圣战甲术", 121, 9, false))
        result.add(AnimGroup(prguse, "幽灵盾", 130, 9, false))
        return result
    }
}
