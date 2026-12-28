package com.ybmir2.preview.playback

/**
 * Strict text importer for user-authored animation group definitions.
 *
 * Format per non-comment line:
 * group-id|frame-duration-ms|loop-true-or-false|comma-separated-WIL-frame-indices
 *
 * This is only a transport format. It does not contain built-in game mappings
 * and never infers timing, loop flags, or frame membership.
 */
object AnimationGroupConfigParser {
    const val MAX_CONFIG_CHARS = 1_048_576
    const val MAX_GROUPS = 4_096
    const val MAX_FRAMES_PER_GROUP = 16_384

    fun parse(text: String, frameIndexCount: Int): AnimationGroupCatalog {
        require(text.length <= MAX_CONFIG_CHARS) {
            "Animation config exceeds the 1 MiB text limit."
        }
        val groups = ArrayList<AnimationGroupDefinition>()
        text.lineSequence().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            require(groups.size < MAX_GROUPS) {
                "Animation config exceeds the $MAX_GROUPS group limit."
            }
            val fields = line.split('|')
            require(fields.size == 4) {
                "Line ${index + 1}: expected 4 fields separated by '|'."
            }
            val id = fields[0].trim()
            val duration = fields[1].trim().toLongOrNull()
                ?: throw IllegalArgumentException("Line ${index + 1}: invalid frame duration.")
            val loopText = fields[2].trim().lowercase()
            val loop = when (loopText) {
                "true" -> true
                "false" -> false
                else -> throw IllegalArgumentException("Line ${index + 1}: loop must be true or false.")
            }
            val frameField = fields[3].trim()
            require(frameField.isNotEmpty()) { "Line ${index + 1}: frame index list is empty." }
            val frameTokens = frameField.split(',')
            require(frameTokens.size <= MAX_FRAMES_PER_GROUP) {
                "Line ${index + 1}: frame group exceeds the $MAX_FRAMES_PER_GROUP frame limit."
            }
            val indices = frameTokens.map { token ->
                token.trim().toIntOrNull()
                    ?: throw IllegalArgumentException("Line ${index + 1}: invalid frame index '$token'.")
            }
            try {
                groups += AnimationGroupDefinition(id, indices, duration, loop)
            } catch (error: IllegalArgumentException) {
                throw IllegalArgumentException("Line ${index + 1}: ${error.message}", error)
            }
        }
        try {
            return AnimationGroupCatalog(groups, frameIndexCount)
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("Animation config: ${error.message}", error)
        }
    }
}
