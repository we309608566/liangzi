package com.ybmir2.preview.cache

/**
 * Owns decoded resources for a sliding window of animation groups.
 *
 * Group membership is supplied by the caller from an authoritative animation
 * configuration. Resource keys may be shared by multiple groups; a resource is
 * acquired once and released only after the last group referencing it leaves
 * the window. This class deliberately knows nothing about WIX index adjacency.
 */
class GroupResourceCache<K : Any, V : Any>(
    private val acquire: (K) -> V,
    private val release: (V) -> Unit
) : AutoCloseable {
    private data class Entry<V>(val value: V, var referenceCount: Int)

    private val resources = LinkedHashMap<K, Entry<V>>()
    private var groupKeys: Map<Int, Set<K>> = emptyMap()
    private var closed = false

    /**
     * Reconcile cached resources with the five-group window around [currentGroup].
     * [keysForGroup] must return the exact resource keys declared for that group.
     *
     * New resources are acquired before the current window is mutated. If an
     * acquisition fails, newly acquired resources are released and the old
     * window remains intact.
     */
    @Synchronized
    fun moveTo(
        currentGroup: Int,
        groupCount: Int,
        keysForGroup: (Int) -> Iterable<K>
    ): List<Int> {
        check(!closed) { "Group resource cache is closed" }
        val targetGroups = GroupWindow.around(currentGroup, groupCount)
        val targetKeys = LinkedHashMap<Int, Set<K>>()
        for (group in targetGroups) targetKeys[group] = keysForGroup(group).toSet()

        val targetReferences = LinkedHashMap<K, Int>()
        targetKeys.values.forEach { keys ->
            keys.forEach { key -> targetReferences[key] = (targetReferences[key] ?: 0) + 1 }
        }

        val newlyAcquired = LinkedHashMap<K, V>()
        try {
            targetReferences.keys.forEach { key ->
                if (key !in resources) newlyAcquired[key] = acquire(key)
            }
        } catch (error: Throwable) {
            releaseAll(newlyAcquired.values)?.let { cleanupError ->
                if (error !== cleanupError) error.addSuppressed(cleanupError)
            }
            throw error
        }

        // Commit the new ownership graph before releasing obsolete values.
        // A faulty release callback must never leave reference counts and group
        // membership half-mutated or prevent later obsolete values being freed.
        val obsoleteValues = resources.keys
            .filter { it !in targetReferences }
            .mapNotNull { key -> resources.remove(key)?.value }
        newlyAcquired.forEach { (key, value) ->
            resources[key] = Entry(value, targetReferences.getValue(key))
        }
        targetReferences.forEach { (key, references) ->
            resources[key]?.referenceCount = references
        }
        groupKeys = targetKeys
        releaseAll(obsoleteValues)?.let { throw it }
        return targetGroups
    }

    @Synchronized
    fun get(key: K): V? = resources[key]?.value

    @Synchronized
    fun referenceCount(key: K): Int = resources[key]?.referenceCount ?: 0

    @Synchronized
    fun cachedGroups(): Set<Int> = groupKeys.keys.toSet()

    @Synchronized
    fun cachedKeys(): Set<K> = resources.keys.toSet()

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        val values = resources.values.map { it.value }
        resources.clear()
        groupKeys = emptyMap()
        releaseAll(values)?.let { throw it }
    }

    /** Attempts every release and returns the first failure with later ones suppressed. */
    private fun releaseAll(values: Iterable<V>): Throwable? {
        var failure: Throwable? = null
        values.forEach { value ->
            try {
                release(value)
            } catch (error: Throwable) {
                if (failure == null) failure = error
                else if (failure !== error) failure!!.addSuppressed(error)
            }
        }
        return failure
    }
}
