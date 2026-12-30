package com.ybmir2.preview.index

data class ProtoAnimResult(
    val wilName: String,
    val startRawIdx: Int,
    val frameCount: Int,
    val blendMode: Int,
    val loop: Boolean,
    val frameDelayMs: Int
) {
    companion object {
        internal fun parseNative(value: String?): ProtoAnimResult? {
            if (value.isNullOrBlank()) return null
            val fields = value.split('\t')
            if (fields.size != 6) return null
            val start = fields[1].toIntOrNull() ?: return null
            val count = fields[2].toIntOrNull() ?: return null
            val blend = fields[3].toIntOrNull() ?: return null
            val loop = fields[4].toBooleanStrictOrNull() ?: return null
            val delay = fields[5].toIntOrNull() ?: return null
            if (fields[0].isBlank() || start < 0 || count <= 0 || blend !in 0..1 || delay !in 1..10000) return null
            return ProtoAnimResult(fields[0], start, count, blend, loop, delay)
        }
    }
}
