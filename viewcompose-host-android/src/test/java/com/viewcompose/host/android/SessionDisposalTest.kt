package com.viewcompose.host.android

import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import com.viewcompose.runtime.composition.RememberObserver
import com.viewcompose.runtime.mutableStateOf
import com.viewcompose.ui.foundation.DisposableEffect
import com.viewcompose.ui.foundation.OverlayHost
import com.viewcompose.ui.foundation.OverlayRequest
import com.viewcompose.ui.foundation.OverlaySessionId
import com.viewcompose.ui.foundation.RenderFailureRecovery
import com.viewcompose.ui.foundation.SideEffect
import com.viewcompose.ui.foundation.remember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class SessionDisposalTest {
    private enum class CloseAt { Update, Replace, SideEffect, NativeCommit, Overlay, Setup, Cleanup }

    @Test
    fun `close during binding drains the retained tree`() = exercise(CloseAt.Update)

    @Test
    fun `close during replacement releases old and candidate views once`() = exercise(CloseAt.Replace)

    @Test
    fun `close in a side effect cancels later effects and native commits`() = exercise(CloseAt.SideEffect)

    @Test
    fun `close in the first native commit prevents later acquisition`() = exercise(CloseAt.NativeCommit)

    @Test
    fun `close inside overlay commit clears its newly acquired entry`() = exercise(CloseAt.Overlay)

    @Test
    fun `close in an incoming setup abandons later observers`() = exercise(CloseAt.Setup)

    @Test
    fun `throwing outgoing cleanup can close before a replacement starts`() = exercise(CloseAt.Cleanup)

    private fun exercise(site: CloseAt) {
        val root = FrameLayout(RuntimeEnvironment.getApplication())
        val active = mutableSetOf<View>()
        val released = mutableListOf<View>()
        val created = mutableListOf<View>()
        val events = mutableListOf<String>()
        var second = false
        var overlayActive = false
        lateinit var session: RenderSession
        fun close(at: CloseAt) {
            if (second && site == at) {
                session.dispose()
                events += "closed"
                assertThrows(IllegalStateException::class.java, session::render)
            }
        }
        val overlays = object : OverlayHost {
            override fun commit(sessionId: OverlaySessionId, requests: List<OverlayRequest>) {
                events += "activate overlay"
                close(CloseAt.Overlay)
                overlayActive = true
            }

            override fun clear(sessionId: OverlaySessionId) {
                events += "clear"
                overlayActive = false
            }
        }
        session = renderInto(root, overlayHost = overlays) {
            DisposableEffect(Unit) {
                events += "start"
                onDispose { events += "stop" }
            }
            DisposableEffect(second) {
                events += "activate setup"
                close(CloseAt.Setup)
                onDispose {
                    close(CloseAt.Cleanup)
                    if (site == CloseAt.Cleanup) error("cleanup")
                }
            }
            if (second) {
                remember {
                    object : RememberObserver {
                        override fun onRemembered() { events += "activate observer" }
                        override fun onForgotten() { events += "forget" }
                        override fun onAbandoned() { events += "abandon" }
                    }
                }
            }
            SideEffect { close(CloseAt.SideEffect) }
            SideEffect { events += "activate side" }
            SideEffect(second) { events += "activate keyed" }
            for (key in listOf("a", "b")) {
                AndroidView(
                    key = key,
                    constructionKey = second && site == CloseAt.Replace,
                    factory = { View(it).also(created::add) },
                    update = {
                        if (key == "a") {
                            close(CloseAt.Update)
                            close(CloseAt.Replace)
                        }
                    },
                    onCommit = {
                        events += "activate native"
                        active += it
                        if (key == "a") close(CloseAt.NativeCommit)
                    },
                    onRelease = {
                        released += it
                        active -= it
                        if (key == "a" && site == CloseAt.NativeCommit) error("release")
                    },
                )
            }
        }
        assertEquals(2, active.size)
        second = true
        session.render()
        session.dispose()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(events.toString(), 1, events.count { it == "closed" })
        assertTrue(events.toString(), events.drop(events.indexOf("closed")).none { it.startsWith("activate") })
        assertEquals(1, events.count { it == "stop" })
        assertEquals(1, events.count { it == "clear" })
        assertTrue(!overlayActive)
        assertEquals(0, root.childCount)
        assertTrue(active.isEmpty())
        assertEquals(created.size, released.size)
        assertEquals(created.toSet(), released.toSet())
        assertEquals(1, events.count { it == "abandon" || it == "forget" })
        if (site == CloseAt.NativeCommit) {
            assertEquals(RenderFailureRecovery.SessionDisposed, session.lastRenderFailure?.recovery)
        }
    }

    @Test
    fun `ordinary repeated disposal drains each scheduled frame exactly once`() {
        val root = FrameLayout(RuntimeEnvironment.getApplication())
        val state = mutableStateOf(0)
        var stops = 0
        var releases = 0
        var commits = 0
        repeat(50) { index ->
            val session = renderInto(root) {
                val value = state.value
                DisposableEffect(Unit) { onDispose { stops++ } }
                AndroidView(
                    factory = { View(it) },
                    update = { it.tag = value },
                    onRelease = { releases++ },
                    onCommit = { commits++ },
                )
            }
            session.render()
            state.value = index + 1
            session.dispose()
            session.dispose()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(0, root.childCount)
            assertEquals(index + 1, stops)
            assertEquals(index + 1, releases)
            assertEquals(2 * (index + 1), commits)
        }
    }
}
