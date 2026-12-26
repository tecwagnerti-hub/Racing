package com.example.combatroad.gl

import android.graphics.Bitmap
import android.util.LruCache
import com.example.combatroad.model.CarSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.LinkedHashMap

/**
 * Thread-safe cache and queue for real offscreen OpenGL ES 3D studio photos of every
 * in-game car model with any chosen color palette.
 *
 * UI composables call [getOrRequest] to receive the crisp rendered Bitmap immediately once ready
 * (observing [version]), while [CombatRoadRenderer] drains up to 2 pending snapshots per frame
 * directly on the existing GL thread using the real [CarBuilder] meshes, shaders, and clearcoat.
 */
object CarSnapshotCache {

    data class SnapshotRequest(
        val key: String,
        val carSpec: CarSpec,
        val angleDeg: Float = 36f
    )

    private const val MAX_CACHE_ENTRIES = 72
    private val lock = Any()
    private val cache = LruCache<String, Bitmap>(MAX_CACHE_ENTRIES)
    private val pending = LinkedHashMap<String, SnapshotRequest>()
    private val inFlight = HashSet<String>()

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    fun keyFor(carSpec: CarSpec, angleDeg: Float = 36f): String {
        val a = angleDeg.toInt()
        return "${carSpec.id}_${carSpec.primaryHex}_${carSpec.secondaryHex}_${carSpec.accentHex}_$a"
    }

    fun get(key: String): Bitmap? = synchronized(lock) {
        val bmp = cache.get(key)
        if (bmp != null && !bmp.isRecycled) bmp else null
    }

    fun getOrRequest(carSpec: CarSpec, angleDeg: Float = 36f): Bitmap? {
        val key = keyFor(carSpec, angleDeg)
        synchronized(lock) {
            val existing = cache.get(key)
            if (existing != null && !existing.isRecycled) return existing
            if (!pending.containsKey(key) && !inFlight.contains(key)) {
                pending[key] = SnapshotRequest(key, carSpec, angleDeg)
            }
        }
        return null
    }

    fun request(carSpec: CarSpec, angleDeg: Float = 36f) {
        getOrRequest(carSpec, angleDeg)
    }

    fun hasPending(): Boolean = synchronized(lock) { pending.isNotEmpty() }

    fun pollBatch(maxCount: Int = 2): List<SnapshotRequest> = synchronized(lock) {
        if (pending.isEmpty() || maxCount <= 0) return emptyList()
        val out = ArrayList<SnapshotRequest>(maxCount)
        val it = pending.entries.iterator()
        while (it.hasNext() && out.size < maxCount) {
            val entry = it.next()
            out.add(entry.value)
            inFlight.add(entry.key)
            it.remove()
        }
        out
    }

    fun complete(key: String, bitmap: Bitmap?) {
        var added = false
        synchronized(lock) {
            inFlight.remove(key)
            if (bitmap != null && !bitmap.isRecycled) {
                cache.put(key, bitmap)
                added = true
            }
        }
        if (added) {
            _version.value = _version.value + 1
        }
    }

    fun clear() {
        synchronized(lock) {
            cache.evictAll()
            pending.clear()
            inFlight.clear()
        }
        _version.value = _version.value + 1
    }
}
