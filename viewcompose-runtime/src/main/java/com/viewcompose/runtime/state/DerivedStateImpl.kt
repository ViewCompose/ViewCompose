package com.viewcompose.runtime.state

import com.viewcompose.runtime.SnapshotDerivedReads
import com.viewcompose.runtime.SnapshotRuntime
import com.viewcompose.runtime.State
import com.viewcompose.runtime.observation.ObservableState
import com.viewcompose.runtime.observation.Observation
import com.viewcompose.runtime.observation.ObservationInvalidations
import com.viewcompose.runtime.observation.RuntimeObservation

/**
 * Derived state that caches its result and observes state dependencies read by [block].
 *
 * Dependency invalidation only marks the cached value dirty. Recalculation remains lazy and happens
 * on the next read.
 */
internal class DerivedStateImpl<T>(
    private val block: () -> T,
) : State<T> {
    private val live = DerivedStateCache<T>()

    override val value: T
        get() {
            val snapshot = SnapshotRuntime.currentReadSnapshot()
            val globalId = SnapshotRuntime.currentGlobalId()
            // A read-only composition at the current version shares the live computation.
            // Older pins and snapshots with pending writes must never replace its dependencies.
            if (snapshot != null && snapshot.tokenId != globalId) {
                val reads = snapshot.derivedReads ?: SnapshotDerivedReads().also { snapshot.derivedReads = it }
                return reads.cacheFor(this).read(snapshot.tokenId, block)
            }
            return live.read(globalId, block)
        }
}

/** Each read view keeps its cached value and the upstream observation that produced it together. */
internal class DerivedStateCache<T> : ObservableState {
    private val observers = LinkedHashSet<Observation>()

    private var dependencyObservation: Observation? = null
    private var cachedValue: Any? = Uninitialized
    private var dirty: Boolean = true
    private var lastReadId: Int = 0

    fun read(readId: Int, block: () -> T): T {
        RuntimeObservation.recordRead(this)
        if (dirty || lastReadId != readId) {
            recompute(block)
            lastReadId = readId
        }
        @Suppress("UNCHECKED_CAST")
        return cachedValue as T
    }

    override fun addObserver(observer: Observation) {
        if (observers.isEmpty()) dirty = true
        observers += observer
    }

    override fun removeObserver(observer: Observation) {
        observers -= observer
        if (observers.isEmpty()) {
            dependencyObservation?.dispose()
            dependencyObservation = null
        }
    }

    private fun recompute(block: () -> T) {
        val previous = dependencyObservation
        val nextValue: T
        if (previous == null) {
            val (value, observation) = RuntimeObservation.observeReads(onInvalidated = ::invalidate, block = block)
            nextValue = value
            if (observers.isEmpty()) observation.dispose() else dependencyObservation = observation
        } else {
            val (value, replacement) = RuntimeObservation.prepareReplacement(previous, block)
            replacement.commit()
            nextValue = value
        }
        cachedValue = nextValue
        dirty = false
    }

    private fun invalidate() {
        dirty = true
        ObservationInvalidations.enqueue(observers.toList())
    }

    private object Uninitialized
}
