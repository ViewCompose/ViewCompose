package com.viewcompose.runtime

import com.viewcompose.runtime.state.DerivedStateCache
import com.viewcompose.runtime.state.DerivedStateImpl

/**
 * A local write or disposal detaches this entire read view from its snapshot. An observation
 * that outlives the view retains its own cache and subscriptions until replacement or disposal.
 */
internal class SnapshotDerivedReads {
    private val entries = mutableMapOf<DerivedStateImpl<*>, DerivedStateCache<*>>()

    fun <T> cacheFor(state: DerivedStateImpl<T>): DerivedStateCache<T> {
        // Only the state itself supplies a value type for its cache.
        @Suppress("UNCHECKED_CAST")
        return entries.getOrPut(state) { DerivedStateCache<T>() } as DerivedStateCache<T>
    }
}
