package com.viewcompose.runtime

import com.viewcompose.runtime.composition.ComposerLite
import com.viewcompose.runtime.observation.RuntimeObservation
import com.viewcompose.runtime.state.SnapshotStateObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DerivedSnapshotIsolationTest {
    private val alternate = mutableStateOf(false)
    private val left = mutableStateOf(1)
    private val right = mutableStateOf(2)
    private val selected = derivedStateOf { if (alternate.value) right.value else left.value }

    @Test
    fun `abandoned branch cannot redirect composition or subscribe its inactive source`() {
        val composer = ComposerLite()
        try {
            assertEquals(1, composer.composeRoot { selected.value })
            Snapshot.takeMutableSnapshot().use { candidate ->
                candidate.enter {
                    alternate.value = true
                    assertEquals(2, selected.value)
                }
            }
            right.value = 4
            assertFalse(composer.hasPendingInvalidations())
            left.value = 3
            assertTrue(composer.hasPendingInvalidations())
            assertEquals(3, composer.composeRoot { selected.value })
        } finally {
            composer.dispose()
        }
        assertDetached()
    }

    @Test
    fun `historical and live readers observe only their respective branches`() {
        alternate.value = true
        Snapshot.takeSnapshot().use { pinned ->
            alternate.value = false
            var liveCalls = 0
            var oldCalls = 0
            val live = RuntimeObservation.observeReads({ liveCalls++ }) { selected.value }.second
            val old = pinned.enter {
                RuntimeObservation.observeReads({ oldCalls++ }) { selected.value }.second
            }
            try {
                left.value = 3
                assertEquals(1 to 0, liveCalls to oldCalls)
                assertEquals(3, selected.value)
                assertEquals(2, pinned.enter { selected.value })
                right.value = 4
                assertEquals(1 to 1, liveCalls to oldCalls)
                assertEquals(2, pinned.enter { selected.value })
                old.dispose()
                assertTrue((right as SnapshotStateObject).snapshotObservers().isEmpty())
                left.value = 5
                assertEquals(2 to 1, liveCalls to oldCalls)
            } finally {
                old.dispose()
                live.dispose()
            }
        }
        assertDetached()
    }

    @Test
    fun `nested derived reads in a frozen child cannot replace shared live dependencies`() {
        var calls = 0
        var calculations = 0
        val twice = derivedStateOf {
            calculations++
            selected.value * 2
        }
        val a = RuntimeObservation.observeReads({ calls++ }) { twice.value }.second
        val b = RuntimeObservation.observeReads({ calls++ }) { twice.value }.second
        try {
            Snapshot.takeMutableSnapshot().use { parent ->
                parent.enter {
                    alternate.value = true
                    Snapshot.takeSnapshot().use { frozen ->
                        alternate.value = false
                        frozen.enter {
                            assertEquals(4, twice.value)
                            assertEquals(4, twice.value)
                        }
                    }
                }
            }
            assertEquals(2, twice.value)
            assertEquals(2, calculations)
            right.value = 4
            assertEquals(0, calls)
            left.value = 3
            assertEquals(2, calls)
            a.dispose()
            alternate.value = true
            assertEquals(3, calls)
            assertEquals(8, twice.value)
            left.value = 5
            assertEquals(3, calls)
            right.value = 6
            assertEquals(4, calls)
            assertEquals(12, twice.value)
        } finally {
            a.dispose()
            b.dispose()
        }
        assertDetached()
    }

    @Test
    fun `aborting a prepared speculative replacement drops only its own dependencies`() {
        var calls = 0
        val live = RuntimeObservation.observeReads({ calls++ }) { selected.value }.second
        try {
            Snapshot.takeMutableSnapshot().use { candidate ->
                candidate.enter {
                    alternate.value = true
                    val (result, replacement) = RuntimeObservation.prepareReplacement(live) { selected.value }
                    assertEquals(2, result)
                    Snapshot.takeMutableSnapshot().use { other ->
                        other.enter {
                            right.value = 12
                            assertEquals(12, selected.value)
                        }
                    }
                    replacement.abort()
                }
            }
            right.value = 4
            assertEquals(0, calls)
            left.value = 3
            assertEquals(1, calls)
        } finally {
            live.dispose()
        }
        assertDetached()
    }

    @Test
    fun `throwing speculative calculation releases temporary reads and keeps live dependencies`() {
        var calls = 0
        val checked = derivedStateOf { selected.value.also { check(it != 2) } }
        val live = RuntimeObservation.observeReads({ calls++ }) { checked.value }.second
        try {
            Snapshot.takeMutableSnapshot().use { candidate ->
                candidate.enter {
                    alternate.value = true
                    assertThrows(IllegalStateException::class.java) { checked.value }
                }
            }
            right.value = 4
            assertEquals(0, calls)
            left.value = 3
            assertEquals(1, calls)
            assertEquals(3, checked.value)
        } finally {
            live.dispose()
        }
        assertDetached()
    }

    private fun assertDetached() {
        for (source in listOf(alternate, left, right)) {
            assertTrue((source as SnapshotStateObject).snapshotObservers().isEmpty())
        }
    }
}
