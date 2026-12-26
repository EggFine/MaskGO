package com.eggfine.maskgo.hook

/**
 * A disabled API may consult an enabled default while computing its original
 * result. Delegate only those nested reads to Android, on the calling thread.
 * Unlike taking a snapshot, this follows later locale and zone changes.
 */
internal class ReadBoundary {
    private val inside = ThreadLocal<Boolean>()
    val active: Boolean get() = inside.get() == true

    fun <T> original(block: () -> T): T {
        if (active) return block()
        inside.set(true)
        return try {
            block()
        } finally {
            inside.remove()
        }
    }
}
