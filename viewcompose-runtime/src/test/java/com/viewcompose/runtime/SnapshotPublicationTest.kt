package com.viewcompose.runtime

import com.viewcompose.runtime.observation.RuntimeObservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class SnapshotPublicationTest {
    @Test
    fun `throwing final comparison leaves global history unchanged in either order`() {
        for (reversed in listOf(false, true)) {
            checkRejectedApply(parent = null, reversed = reversed)
        }
    }

    @Test
    fun `throwing final comparison leaves parent values and write identities unchanged in either order`() {
        for (reversed in listOf(false, true)) {
            Snapshot.takeMutableSnapshot().use { parent ->
                checkRejectedApply(parent, reversed)
            }
        }
    }

    private fun checkRejectedApply(parent: MutableSnapshot?, reversed: Boolean) {
        val first = mutableStateOf(0)
        val rejected = mutableStateOf(0, RejectMergedValue)
        val notifications = mutableListOf<Pair<Int, Int>>()
        val observation = RuntimeObservation.observeReads({
            notifications += first.value to rejected.value
        }) { first.value }.second
        try {
            val candidate = parent?.enter { Snapshot.takeMutableSnapshot() } ?: Snapshot.takeMutableSnapshot()
            candidate.use {
                it.enter {
                    if (reversed) rejected.value = 2
                    first.value = 1
                    if (!reversed) rejected.value = 2
                }
                if (parent == null) rejected.value = 3 else parent.enter { rejected.value = 3 }
                val globalId = Snapshot.currentGlobalId()
                val parentVersion = parent?.localWriteVersion
                val error = assertThrows(IllegalStateException::class.java) { it.apply() }
                assertEquals("Rejected merged value", error.message)
                assertEquals(globalId, Snapshot.currentGlobalId())
                assertEquals(parentVersion, parent?.localWriteVersion)
                assertEquals(0, parent?.enter { first.value } ?: first.value)
            }
            if (parent != null) assertSame(SnapshotApplyResult.Success, parent.apply())
            // Advancing the global read ID would expose a record left by a failed commit.
            val unrelated = mutableStateOf(0)
            unrelated.value = 1
            assertEquals(0, first.value)
            assertEquals(3, rejected.value)
            assertEquals(emptyList<Pair<Int, Int>>(), notifications)
            Snapshot.withMutableSnapshot {
                first.value = 4
                rejected.value = 5
            }
            assertEquals(listOf(4 to 5), notifications)
        } finally {
            observation.dispose()
        }
    }

    @Test
    fun `a failed candidate can be adjusted and retried as one write set`() {
        val first = mutableStateOf(0)
        val second = mutableStateOf(0, RejectMergedValue)
        Snapshot.takeMutableSnapshot().use { candidate ->
            candidate.enter {
                first.value = 1
                second.value = 2
            }
            second.value = 3
            assertThrows(IllegalStateException::class.java) { candidate.apply() }
            candidate.enter { second.value = 4 }
            assertSame(SnapshotApplyResult.Success, candidate.apply())
            assertEquals(1 to 4, first.value to second.value)
        }
    }

    @Test
    fun `all equivalent final values leave the global version unchanged`() {
        val state = mutableStateOf(0)
        val id = Snapshot.currentGlobalId()
        Snapshot.withMutableSnapshot {
            state.value = 1
            state.value = 0
        }
        assertEquals(id, Snapshot.currentGlobalId())
    }

    private object RejectMergedValue : SnapshotMutationPolicy<Int> {
        override fun equivalent(a: Int, b: Int): Boolean {
            check(b != 42) { "Rejected merged value" }
            return a == b
        }

        override fun merge(previous: Int, current: Int, applied: Int): Int =
            if (current == 2) 42 else current
    }
}
