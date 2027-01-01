package com.mir2.preview

import java.util.LinkedHashMap

/**
 * Access-order cache with a hard byte budget and optional idle expiration.
 * The original WIL cache scans every 10s and frees surfaces idle for >5min;
 * this cache keeps those intervals while also enforcing a decoded-byte ceiling.
 */
internal class ByteBudgetLruCache<K, V>(
    val maxBytes: Long,
    private val weightOf: (V) -> Long,
    private val onEvict: (V) -> Unit = {},
    private val expireAfterAccessMs: Long? = null,
    private val scanIntervalMs: Long = 10_000L,
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L }
) : AutoCloseable {
    private data class Entry<V>(val value: V, var lastAccessMs: Long)

    private val entries = object : LinkedHashMap<K, Entry<V>>(16, 0.75f, true) {}
    private var retainedBytes = 0L
    private var lastExpiryScanMs = Long.MIN_VALUE

    init {
        require(maxBytes > 0L)
        require(expireAfterAccessMs == null || expireAfterAccessMs > 0L)
        require(scanIntervalMs > 0L)
    }

    @Synchronized
    fun get(key: K): V? {
        val now = nowMs()
        scanExpiredIfDue(now)
        val entry = entries[key] ?: return null
        entry.lastAccessMs = now
        return entry.value
    }

    @Synchronized
    fun put(key: K, value: V): Boolean {
        val now = nowMs()
        scanExpiredIfDue(now)
        val weight = weightOf(value)
        require(weight >= 0L) { "Cache value weight must not be negative" }
        if (weight > maxBytes) return false

        entries.remove(key)?.let { old ->
            retainedBytes -= weightOf(old.value)
            onEvict(old.value)
        }
        entries[key] = Entry(value, now)
        retainedBytes += weight

        val iterator = entries.entries.iterator()
        while (retainedBytes > maxBytes && iterator.hasNext()) {
            val eldest = iterator.next().value
            iterator.remove()
            retainedBytes -= weightOf(eldest.value)
            onEvict(eldest.value)
        }
        return true
    }

    private fun scanExpiredIfDue(now: Long) {
        val ttl = expireAfterAccessMs ?: return
        if (lastExpiryScanMs != Long.MIN_VALUE && now - lastExpiryScanMs <= scanIntervalMs) return
        lastExpiryScanMs = now
        val iterator = entries.values.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now >= entry.lastAccessMs && now - entry.lastAccessMs > ttl) {
                iterator.remove()
                retainedBytes -= weightOf(entry.value)
                onEvict(entry.value)
            }
        }
    }

    @Synchronized
    fun bytesUsed(): Long {
        scanExpiredIfDue(nowMs())
        return retainedBytes
    }

    @Synchronized
    fun size(): Int {
        scanExpiredIfDue(nowMs())
        return entries.size
    }

    @Synchronized
    override fun close() {
        entries.values.forEach { onEvict(it.value) }
        entries.clear()
        retainedBytes = 0L
    }
}
