package com.mir2.preview

import java.util.LinkedHashMap

/** Access-order cache whose retained values never exceed the configured byte budget. */
internal class ByteBudgetLruCache<K, V>(
    val maxBytes: Long,
    private val weightOf: (V) -> Long,
    private val onEvict: (V) -> Unit = {}
) : AutoCloseable {
    private val entries = object : LinkedHashMap<K, V>(16, 0.75f, true) {}
    private var retainedBytes = 0L

    init { require(maxBytes > 0L) }

    @Synchronized
    fun get(key: K): V? = entries[key]

    @Synchronized
    fun put(key: K, value: V): Boolean {
        val weight = weightOf(value)
        require(weight >= 0L) { "Cache value weight must not be negative" }
        if (weight > maxBytes) return false

        entries.remove(key)?.let { old ->
            retainedBytes -= weightOf(old)
            onEvict(old)
        }
        entries[key] = value
        retainedBytes += weight

        val iterator = entries.entries.iterator()
        while (retainedBytes > maxBytes && iterator.hasNext()) {
            val eldest = iterator.next().value
            iterator.remove()
            retainedBytes -= weightOf(eldest)
            onEvict(eldest)
        }
        return true
    }

    @Synchronized
    fun bytesUsed(): Long = retainedBytes

    @Synchronized
    fun size(): Int = entries.size

    @Synchronized
    override fun close() {
        entries.values.forEach(onEvict)
        entries.clear()
        retainedBytes = 0L
    }
}
