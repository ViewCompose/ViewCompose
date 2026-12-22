package com.viewcompose.host.android

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.viewcompose.renderer.decoration.ViewDecorationHostLayout
import com.viewcompose.ui.foundation.RenderFailureOperation
import com.viewcompose.ui.foundation.RenderFailureRecovery
import com.viewcompose.ui.foundation.RenderFrameStatus
import com.viewcompose.ui.modifier.Modifier
import com.viewcompose.ui.modifier.zIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class RootHostRecoveryTest {
    @Test
    fun `failed decorated replacement keeps direct roots until retry`() = exercise(false)

    @Test
    fun `failed direct replacement keeps decorated roots until retry`() = exercise(true)

    @Test
    fun `rejected decoration host attachment rolls back even after insertion`() =
        exercise(false, rejectAttachment = true)

    @Test
    fun `a rejected layout write preserves the update failure and restored frame report`() {
        val root = FrameLayout(RuntimeEnvironment.getApplication())
        val layoutError = IllegalStateException("layout")
        val updateError = IllegalStateException("binding")
        val retained = object : View(root.context) {
            var reject = false
            override fun setLayoutParams(params: ViewGroup.LayoutParams?) {
                if (reject) {
                    reject = false
                    throw layoutError
                }
                super.setLayoutParams(params)
            }
        }
        var next = "old"
        val session = renderInto(root) {
            val label = next
            AndroidView(
                key = "item",
                factory = { retained },
                update = {
                    it.tag = label
                    if (label == "fail") {
                        retained.reject = true
                        throw updateError
                    }
                },
            )
        }
        try {
            val layout = retained.layoutParams
            next = "fail"
            session.render()
            val report = checkNotNull(session.lastFrameReport)
            assertEquals(RenderFrameStatus.RolledBack, report.status)
            val failure = report.failures.single()
            assertEquals(RenderFailureOperation.AndroidViewUpdate, failure.operation)
            assertEquals("item", failure.nodeKey)
            assertSame(updateError, failure.cause.cause)
            assertSame(layoutError, failure.cause.suppressed.single())
            assertEquals(RenderFailureRecovery.PreviousFrameRestored, failure.recovery)
            assertSame(retained, root.getChildAt(0))
            assertSame(layout, retained.layoutParams)
            assertEquals("old", retained.tag)
            next = "retry"
            session.render()
            assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
            assertEquals("retry", retained.tag)
        } finally {
            session.dispose()
        }
    }

    private fun exercise(initiallyDecorated: Boolean, rejectAttachment: Boolean = false) {
        var fail = false
        val root = object : FrameLayout(RuntimeEnvironment.getApplication()) {
            override fun addView(child: View?, index: Int, params: ViewGroup.LayoutParams?) {
                super.addView(child, index, params)
                if (fail && rejectAttachment && child is ViewDecorationHostLayout) error("attach")
            }
        }
        val created = mutableListOf<View>()
        val released = mutableListOf<View>()
        val commits = mutableListOf<View>()
        var decorated = initiallyDecorated
        val session = renderInto(root) {
            val label = if (decorated == initiallyDecorated) "original" else "replacement"
            AndroidView(
                key = "root",
                modifier = if (decorated) Modifier.zIndex(1f) else Modifier,
                factory = { View(it).also(created::add) },
                update = {
                    it.tag = label
                    if (fail && !rejectAttachment) error("bind")
                },
                onCommit = { commits += it },
                onRelease = { released += it },
            )
        }
        try {
            val old = commits.single()
            val oldParent = old.parent
            val oldRoot = root.getChildAt(0)
            decorated = !decorated
            fail = true
            session.render()
            assertEquals(RenderFrameStatus.RolledBack, session.lastFrameReport?.status)
            assertEquals(RenderFailureRecovery.PreviousFrameRestored, session.lastRenderFailure?.recovery)
            assertEquals(1, root.childCount)
            assertSame(oldRoot, root.getChildAt(0))
            assertSame(oldParent, old.parent)
            assertEquals("original", old.tag)
            assertSame(old, commits.single())
            assertFalse(old in released)
            assertEquals(created.drop(1), released)

            fail = false
            session.render()
            assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
            val active = commits.last()
            assertEquals("replacement", active.tag)
            assertEquals(1, root.childCount)
            if (decorated) {
                assertTrue(active.parent is ViewDecorationHostLayout)
                assertSame(root.getChildAt(0), active.parent)
            } else {
                assertSame(root.getChildAt(0), active)
            }
            assertFalse(active in released)
            assertEquals(1, released.count { it === old })
            session.render()
            assertSame(active, commits.last())
        } finally {
            session.dispose()
        }
        assertEquals(0, root.childCount)
        assertEquals(created.size, released.size)
        assertEquals(created.toSet(), released.toSet())
    }
}
