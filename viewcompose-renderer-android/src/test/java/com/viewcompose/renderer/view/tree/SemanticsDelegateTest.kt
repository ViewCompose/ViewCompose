package com.viewcompose.renderer.view.tree

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.accessibility.AccessibilityNodeProviderCompat
import com.viewcompose.ui.modifier.SemanticsConfiguration
import com.viewcompose.ui.modifier.SemanticsRole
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
@Config(sdk = [28, 35])
@Suppress("DEPRECATION")
class SemanticsDelegateTest {
    private val host = FrameLayout(RuntimeEnvironment.getApplication())
    private val child = View(host.context)
    private val calls = mutableListOf<String>()
    private val provider = object : AccessibilityNodeProviderCompat() {
        override fun createAccessibilityNodeInfo(virtualViewId: Int) =
            AccessibilityNodeInfoCompat.obtain().apply { text = "Item $virtualViewId" }

        override fun performAction(virtualViewId: Int, action: Int, arguments: Bundle?) =
            virtualViewId == 17 && action == 71
    }
    private val original = object : AccessibilityDelegateCompat() {
        override fun getAccessibilityNodeProvider(host: View) = provider

        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
            info.className = "Native"
            info.text = "custom"
        }

        override fun performAccessibilityAction(host: View, action: Int, args: Bundle?) = action == 71

        override fun sendAccessibilityEvent(host: View, eventType: Int) {
            calls += "send $eventType"
        }

        override fun sendAccessibilityEventUnchecked(host: View, event: AccessibilityEvent) {
            calls += "unchecked"
        }

        override fun dispatchPopulateAccessibilityEvent(host: View, event: AccessibilityEvent): Boolean {
            calls += "dispatch"
            return true
        }

        override fun onPopulateAccessibilityEvent(host: View, event: AccessibilityEvent) {
            calls += "populate"
        }

        override fun onInitializeAccessibilityEvent(host: View, event: AccessibilityEvent) {
            calls += "initialize"
        }

        override fun onRequestSendAccessibilityEvent(host: ViewGroup, child: View, event: AccessibilityEvent): Boolean {
            calls += "request"
            return false
        }
    }

    @Test
    fun `role changes preserve the native provider virtual actions and node customization`() {
        ViewCompat.setAccessibilityDelegate(host, original)
        val native = requireNotNull(host.accessibilityNodeProvider)
        for (role in listOf(SemanticsRole.Button, SemanticsRole.Image, null)) {
            ModifierSemanticsApplier.apply(host, SemanticsConfiguration(role = role))
            assertSame(native, host.accessibilityNodeProvider)
            assertEquals("Item 17", requireNotNull(native.createAccessibilityNodeInfo(17)).text)
            assertTrue(native.performAction(17, 71, null))
            assertFalse(native.performAction(18, 71, null))
            assertTrue(host.performAccessibilityAction(71, null))
            assertFalse(host.performAccessibilityAction(72, null))
            val info = AccessibilityNodeInfoCompat.obtain()
            requireNotNull(ViewCompat.getAccessibilityDelegate(host)).onInitializeAccessibilityNodeInfo(host, info)
            assertEquals("custom", info.text.toString())
            val expected = when (role) {
                SemanticsRole.Button -> "android.widget.Button"
                SemanticsRole.Image -> "android.widget.ImageView"
                else -> "Native"
            }
            assertEquals(expected, info.className.toString())
        }
        assertSame(original, ViewCompat.getAccessibilityDelegate(host))
    }

    @Test
    fun `every delegate event reaches the original once and preserves a veto`() {
        ViewCompat.setAccessibilityDelegate(host, original)
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_FOCUSED)
        for (role in listOf(null, SemanticsRole.Button, SemanticsRole.Tab, null)) {
            ModifierSemanticsApplier.apply(host, SemanticsConfiguration(role = role))
            calls.clear()
            val delegate = requireNotNull(ViewCompat.getAccessibilityDelegate(host))
            delegate.sendAccessibilityEvent(host, 42)
            delegate.sendAccessibilityEventUnchecked(host, event)
            assertTrue(delegate.dispatchPopulateAccessibilityEvent(host, event))
            delegate.onPopulateAccessibilityEvent(host, event)
            delegate.onInitializeAccessibilityEvent(host, event)
            assertFalse(delegate.onRequestSendAccessibilityEvent(host, child, event))
            assertEquals(listOf("send 42", "unchecked", "dispatch", "populate", "initialize", "request"), calls)
        }
    }
}
