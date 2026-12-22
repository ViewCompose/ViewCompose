package com.viewcompose.overlay.android

import com.viewcompose.ui.foundation.OverlayEntryId
import com.viewcompose.ui.foundation.OverlayHost
import com.viewcompose.ui.foundation.OverlayRequest
import com.viewcompose.ui.foundation.OverlaySessionId
import com.viewcompose.ui.foundation.OverlayType
import com.viewcompose.ui.foundation.SessionBoundSurfaceOverlayHost
import org.junit.Assert.*
import org.junit.Test

class CompositeOverlayCleanupTest {
    @Test
    fun `omission forgets every type once and preserves failures in delegate order`() {
        val first = IllegalStateException("dialog")
        val second = IllegalStateException("popup")
        val calls = mutableListOf<String>()
        fun surface(type: OverlayType, failure: Throwable) =
            object : SessionBoundSurfaceOverlayHost<String, String, String>(type, { "spec" to "content" }) {
                override fun onShow(entryId: OverlayEntryId, spec: String, content: String) = entryId.requestKey
                override fun onUpdate(handle: String, spec: String, content: String) = Unit
                override fun onDismiss(handle: String) {
                    calls += handle
                    if (handle != "other") throw failure
                }
            }
        val host = CompositeOverlayHost(
            surface(OverlayType.Dialog, first),
            surface(OverlayType.Popup, second),
            surface(OverlayType.ModalBottomSheet, first),
        )
        val owner = OverlaySessionId("owner")
        val other = OverlaySessionId("other")
        host.commit(other, listOf(OverlayRequest("other", OverlayType.Popup)))
        host.commit(owner, listOf(
            OverlayRequest("dialog", OverlayType.Dialog),
            OverlayRequest("popup", OverlayType.Popup),
            OverlayRequest("sheet", OverlayType.ModalBottomSheet),
        ))
        assertSame(first, runCatching { host.commit(owner, emptyList()) }.exceptionOrNull())
        assertEquals(listOf(second), first.suppressed.toList())
        assertEquals(listOf("dialog", "popup", "sheet"), calls)
        host.commit(owner, emptyList())
        host.clear(owner)
        host.clear(other)
        assertEquals(listOf("dialog", "popup", "sheet", "other"), calls)
    }

    @Test fun `all delegate types receive cleanup when the first and last fail`() {
        val calls = mutableListOf<Int>()
        val first = IllegalStateException("first")
        val last = IllegalArgumentException("last")
        fun delegate(id: Int, failure: Throwable? = null) = object : OverlayHost {
            override fun commit(sessionId: OverlaySessionId, requests: List<OverlayRequest>) = Unit
            override fun clear(sessionId: OverlaySessionId) {
                calls += id
                failure?.let { throw it }
            }
        }
        val host = CompositeOverlayHost(delegate(1, first), delegate(2), delegate(3, last))
        assertSame(first, runCatching { host.clear(OverlaySessionId("test")) }.exceptionOrNull())
        assertEquals(listOf(1, 2, 3), calls)
        assertEquals(listOf(last), first.suppressed.toList())
    }
}
