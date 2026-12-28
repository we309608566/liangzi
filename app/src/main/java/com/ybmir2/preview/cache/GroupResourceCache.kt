package com.ybmir2.preview.cache

/**
 * Raised when the requested window cannot fit without evicting resources
 * still required by that window. The previous committed window is preserved.
 */
class CacheBudgetExceededException(message: String) : IllegalStateException(message)

/**
 * Owns decoded resources for a sliding window of animation groups.
 *
 * Group membership is supplied by the caller from an authoritative animation
 * configuration. Resource keys may be shared by multiple groups; a resource
 * is acquired and weighed once, then released only after its last group leaves.
 *
 * The optional weight budget is a hard limit over unique retained resources.
 * New resources are acquired transactionally; if their combined weight would
 * exceed the budget, only this attempt's acquisitions are released and the
 * old window remains intact. No resource in the old window is evicted to make
 * room for speculative preloading.
 */
class GroupResourceCache<K : Any, V : Any>(
    private val acquire: (K) -> V,
    private val release: (V) -> Unit,
    private val maxWeight: Long = Long.MAX_VALUE,
    private val weigher: (V) -> Long = { 1L }
) : AutoCloseable {
    private data class Entry<V>(
        val value: V,
        val weight: Long,
        var referenceCount: Int
    )

    init {
        require(maxWeight >= 0L) { "Cache weight limit cannot be negative" }
    }

    private val resources = LinkedHashMap<K, Entry<V>>()
    private var groupKeys: Map<Int, Set<K>> = emptyMap()
    private var retainedWeight = 0L
    private var closed = false

    /** Reconcile resources with the five-group window around [currentGroup]. */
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

        val newlyAcquired = LinkedHashMap<K, Entry<V>>()
        var targetWeight = 0L
        try {
            targetReferences.keys.forEach { key ->
                val existing = resources[key]
                if (existing != null) {
                    targetWeight = checkedAdd(targetWeight, existing.weight)
                } else {
                    val value = acquire(key)
                    try {
                        val weight = weigher(value)
                        require(weight >= 0L) { "Cache entry weight cannot be negative" }
                        val updatedWeight = checkedAdd(targetWeight, weight)
                        newlyAcquired[key] = Entry(value, weight, targetReferences.getValue(key))
                        targetWeight = updatedWeight
                    } catch (error: Throwable) {
                        try {
                            release(value)
                        } catch (cleanupError: Throwable) {
                            if (error !== cleanupError) error.addSuppressed(cleanupError)
                        }
                        throw error
                    }
                }
                if (targetWeight > maxWeight) {
                    throw CacheBudgetExceededException(
                        "Animation frame window requires $targetWeight bytes; cache budget is $maxWeight bytes."
                    )
                }
            }
        } catch (error: Throwable) {
            releaseAll(newlyAcquired.values.map { it.value })?.let { cleanupError ->
                if (error !== cleanupError) error.addSuppressed(cleanupError)
            }
            throw error
        }

        // Commit the new ownership graph before releasing obsolete values.
        val obsoleteValues = resources.keys
            .filter { it !in targetReferences }
            .mapNotNull { key -> resources.remove(key)?.value }
        newlyAcquired.forEach { (key, entry) -> resources[key] = entry }
        targetReferences.forEach { (key, references) ->
            resources[key]?.referenceCount = references
        }
        groupKeys = targetKeys
        retainedWeight = targetWeight
        releaseAll(obsoleteValues)?.let { throw it }
        return targetGroups
    }

    @Synchronized fun get(key: K): V? = resources[key]?.value
    @Synchronized fun referenceCount(key: K): Int = resources[key]?.referenceCount ?: 0
    @Synchronized fun cachedGroups(): Set<Int> = groupKeys.keys.toSet()
    @Synchronized fun cachedKeys(): Set<K> = resources.keys.toSet()
    @Synchronized fun currentWeight(): Long = retainedWeight
    fun budget(): Long = maxWeight

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        val values = resources.values.map { it.value }
        resources.clear()
        groupKeys = emptyMap()
        retainedWeight = 0L
        releaseAll(values)?.let { throw it }
    }

    private fun checkedAdd(left: Long, right: Long): Long {
        if (right > Long.MAX_VALUE - left) {
            throw CacheBudgetExceededException("Animation frame cache weight overflow.")
        }
        return left + right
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
