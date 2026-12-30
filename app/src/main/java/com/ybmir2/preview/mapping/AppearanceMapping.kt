package com.ybmir2.preview.mapping

import android.content.Context
import com.ybmir2.preview.version.VersionManager
import org.json.JSONObject
import java.io.File

data class FrameGroupRule(
    val wil: String,
    val startFrame: Int,
    val frameCount: Int,
    val blendMode: Int,
    val loop: Boolean,
    val delayMs: Int
) {
}

class AppearanceMapping(
    context: Context,
    private val versionManager: VersionManager
) {
    private val appContext = context.applicationContext
    private val baselineMonster by lazy { readAsset("mon_appr_map.json") }
    private val baselineMagic by lazy { readAsset("magic_effect_map.json") }

    fun lookupMonster(appr: Int): FrameGroupRule? =
        lookup("appr", appr, baselineMonster)

    fun lookupMagic(effectId: Int): FrameGroupRule? =
        lookup("effect", effectId, baselineMagic)

    fun resolveMonster(appr: Int): com.ybmir2.preview.index.ProtoAnimResult? =
        lookupMonster(appr)?.let { MirProtocolJni.feedMonster(appr, it) }

    fun resolveMagic(effectId: Int): com.ybmir2.preview.index.ProtoAnimResult? =
        lookupMagic(effectId)?.let { MirProtocolJni.feedMagic(effectId, it) }

    private fun lookup(section: String, id: Int, baseline: JSONObject): FrameGroupRule? {
        val override = versionManager.getOverrideMappingFile()?.let(::readOverride)
        val overrideRule = override?.let { parse(it.optJSONObject(section)?.optJSONObject(id.toString())) }
        if (overrideRule != null) return overrideRule
        return parse(baseline.optJSONObject(section)?.optJSONObject(id.toString()))
    }

    private fun readAsset(name: String): JSONObject = runCatching {
        appContext.assets.open(name).bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
    }.getOrDefault(JSONObject())

    private fun readOverride(file: File): JSONObject? = runCatching {
        if (!file.isFile || !file.canRead()) null else JSONObject(file.readText(Charsets.UTF_8))
    }.getOrNull()

    private fun parse(value: JSONObject?): FrameGroupRule? {
        if (value == null) return null
        return runCatching {
            val wil = value.getString("wil").trim()
            val start = value.getInt("startFrame")
            val count = value.getInt("frameCount")
            val blend = value.getInt("blendMode")
            val delay = value.getInt("delayMs")
            val loop = value.getBoolean("loop")
            require(wil.isNotEmpty() && start >= 0 && count > 0 && blend in 0..1 && delay in 1..10000)
            FrameGroupRule(wil, start, count, blend, loop, delay)
        }.getOrNull()
    }
}
