package com.viewcompose.host.android

import android.app.Activity
import android.app.UiAutomation
import android.content.ClipData
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.ContentInfoCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.viewcompose.text.ReceiveContentConfiguration
import com.viewcompose.text.TextFieldState
import com.viewcompose.text.TextFieldValue
import com.viewcompose.ui.environment.UiEnvironmentValues
import com.viewcompose.ui.foundation.BasicTextField
import com.viewcompose.ui.foundation.BasicTextFieldStyle
import com.viewcompose.ui.foundation.NavigationBar
import com.viewcompose.ui.foundation.SegmentedControl
import com.viewcompose.ui.foundation.TextField
import com.viewcompose.ui.foundation.UiEnvironment
import com.viewcompose.ui.foundation.UiTextStyle
import com.viewcompose.ui.foundation.textFieldStateSaver
import com.viewcompose.ui.modifier.Modifier
import com.viewcompose.ui.modifier.SemanticsRole
import com.viewcompose.ui.modifier.semantics
import com.viewcompose.ui.modifier.size
import com.viewcompose.ui.node.ImageSource
import com.viewcompose.ui.node.SegmentedControlItem
import com.viewcompose.ui.node.TextFieldAutofillHint
import com.viewcompose.ui.shape.UiShape
import com.viewcompose.ui.unit.UiDensity
import com.viewcompose.ui.unit.dp
import com.viewcompose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

class AndroidInputWindowActivity : Activity()

@RunWith(AndroidJUnit4::class)
class AndroidInputWindowTest {
    @Test
    fun closedBatchAndRejectedContentStayConsistentInTheWindow() {
        ActivityScenario.launch(AndroidInputWindowActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = FrameLayout(activity)
                activity.setContentView(root)
                val state = TextFieldState()
                val saver = textFieldStateSaver()
                val policy = ReceiveContentConfiguration(transformation = { null })
                var readOnly = false
                val session = renderInto(root) {
                    TextField(state = state, receiveContent = policy, readOnly = readOnly)
                }
                try {
                    val editor = requireNotNull(root.findEditor())
                    val old = requireNotNull(editor.onCreateInputConnection(EditorInfo()))
                    assertTrue(old.beginBatchEdit())
                    assertTrue(old.commitText("文", 1))
                    old.closeConnection()
                    assertEquals(TextFieldValue("文"), saver.restore(saver.save(state)).value)
                    val next = requireNotNull(editor.onCreateInputConnection(EditorInfo()))
                    assertTrue(next.beginBatchEdit())
                    assertTrue(next.commitText("字", 1))
                    assertFalse(old.endBatchEdit())
                    assertEquals("文", state.text)
                    next.endBatchEdit()
                    assertEquals(TextFieldValue("文字"), saver.restore(saver.save(state)).value)
                    for (source in listOf(
                        ContentInfoCompat.SOURCE_CLIPBOARD,
                        ContentInfoCompat.SOURCE_DRAG_AND_DROP,
                        ContentInfoCompat.SOURCE_INPUT_METHOD,
                    )) {
                        val payload = ContentInfoCompat.Builder(ClipData.newPlainText("test", "X"), source).build()
                        assertEquals(null, ViewCompat.performReceiveContent(editor, payload))
                        assertEquals("文字", editor.text.toString())
                        assertEquals("文字", state.text)
                    }
                    session.render()
                    assertTrue(state.undo())
                    assertEquals("文", state.text)
                    assertTrue(state.undo())
                    assertFalse(state.canUndo)
                    session.render()
                    assertEquals("", editor.text.toString())
                    assertTrue(next.setComposingText("かな", 1))
                    assertTrue(state.composition != null)
                    readOnly = true
                    session.render()
                    assertEquals(TextFieldValue("かな"), state.value)
                    assertEquals(-1, android.view.inputmethod.BaseInputConnection.getComposingSpanStart(editor.text))
                    assertFalse(next.commitText("old", 1))
                } finally {
                    session.dispose()
                }
            }
        }
    }

    @Test
    fun retainedItemsUseTheNewDensityAndCopiedInputs() {
        ActivityScenario.launch(AndroidInputWindowActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = FrameLayout(activity)
                activity.setContentView(root)
                val state = TextFieldState()
                val hints = mutableSetOf(TextFieldAutofillHint.Username)
                val choices = mutableListOf(SegmentedControlItem("a", "A"), SegmentedControlItem("b", "B"))
                val style = BasicTextFieldStyle(
                    cursorColor = 1, textColor = 2, textStyle = UiTextStyle(fontSizeSp = 16.sp),
                    placeholderColor = 3, containerColor = 4, borderWidth = 0.dp, borderColor = 5,
                    shape = UiShape.rounded(4.dp), minimumHeight = 48.dp,
                    horizontalPadding = 12.dp, verticalPadding = 8.dp,
                )
                var scale = 1f
                val session = renderInto(root) {
                    UiEnvironment(UiEnvironmentValues(density = UiDensity(scale, 1f))) {
                        NavigationBar(0, {}, key = "bar") {
                            Item("tab", "Tab", ImageSource.Resource(android.R.drawable.ic_menu_add), badgeCount = 3)
                        }
                    }
                    SegmentedControl(choices, 0, {}, key = "choices")
                    BasicTextField(state, style, autofillHints = hints, key = "editor")
                }
                try {
                    val bar = root.getChildAt(0) as ViewGroup
                    val tab = bar.getChildAt(0) as ViewGroup
                    val icons = tab.getChildAt(0) as ViewGroup
                    val options = root.getChildAt(1) as ViewGroup
                    val first = options.getChildAt(0) as TextView
                    val editor = requireNotNull(root.findEditor())
                    assertEquals(64, icons.getChildAt(0).layoutParams.width)
                    assertEquals(12, tab.paddingTop)
                    assertEquals("A", first.text.toString())
                    if (android.os.Build.VERSION.SDK_INT >= 26) {
                        assertEquals(listOf(View.AUTOFILL_HINT_USERNAME), editor.autofillHints?.toList())
                    }
                    choices[0] = SegmentedControlItem("a", "Updated")
                    hints.clear()
                    hints += TextFieldAutofillHint.Password
                    scale = 2f
                    session.render()
                    assertSame(tab, bar.getChildAt(0))
                    assertSame(bar, root.getChildAt(0))
                    assertSame(editor, root.findEditor())
                    assertSame(first, options.getChildAt(0))
                    assertEquals(128, icons.getChildAt(0).layoutParams.width)
                    assertEquals(24, tab.paddingTop)
                    assertEquals(32, icons.getChildAt(2).layoutParams.height)
                    assertEquals("Updated", first.text.toString())
                    if (android.os.Build.VERSION.SDK_INT >= 26) {
                        assertEquals(listOf(View.AUTOFILL_HINT_PASSWORD), editor.autofillHints?.toList())
                        hints.clear()
                        session.render()
                        assertTrue(editor.autofillHints.isNullOrEmpty())
                    }
                } finally {
                    session.dispose()
                }
            }
        }
    }

    @Test
    fun systemCanDiscoverAndActivateVirtualChildBeforeDuringAndAfterRole() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val clicks = AtomicInteger()
        lateinit var session: RenderSession
        lateinit var host: View
        lateinit var helper: VirtualItem
        var decorated = false
        ActivityScenario.launch(AndroidInputWindowActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = FrameLayout(activity)
                activity.setContentView(root)
                session = renderInto(root) {
                    val size = Modifier.size(128.dp, 128.dp)
                    AndroidView(
                        key = "virtual",
                        factory = { context ->
                            View(context).also {
                                host = it
                                helper = VirtualItem(it, clicks)
                                ViewCompat.setAccessibilityDelegate(it, helper)
                            }
                        },
                        modifier = if (decorated) size.semantics { role = SemanticsRole.Button } else size,
                    )
                }
            }
            try {
                for ((index, enabled) in listOf(false, true, false).withIndex()) {
                    scenario.onActivity {
                        decorated = enabled
                        session.render()
                        assertSame(helper.getAccessibilityNodeProvider(host)?.provider, host.accessibilityNodeProvider)
                        helper.invalidateRoot()
                    }
                    instrumentation.waitForIdleSync()
                    val child = requireNotNull(findVirtualItem(automation)) { "No virtual child at step $index" }
                    assertTrue(child.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                    instrumentation.waitForIdleSync()
                    assertEquals(index + 1, clicks.get())
                }
            } finally {
                scenario.onActivity { session.dispose() }
            }
        }
    }

    private fun findVirtualItem(automation: UiAutomation): AccessibilityNodeInfo? {
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (SystemClock.uptimeMillis() < deadline) {
            val root = automation.rootInActiveWindow
            if (root?.packageName == "com.viewcompose.host.android.test") {
                root.findItem()?.let { return it }
            }
            SystemClock.sleep(100)
        }
        return null
    }

    private fun AccessibilityNodeInfo.findItem(): AccessibilityNodeInfo? {
        if (text == ITEM_LABEL) return this
        for (index in 0 until childCount) getChild(index)?.findItem()?.let { return it }
        return null
    }

    private fun View.findEditor(): EditText? {
        if (this is EditText) return this
        if (this is ViewGroup) {
            for (i in 0 until childCount) getChildAt(i).findEditor()?.let { return it }
        }
        return null
    }

    private class VirtualItem(host: View, private val clicks: AtomicInteger) : ExploreByTouchHelper(host) {
        override fun getVirtualViewAt(x: Float, y: Float) = 17
        override fun getVisibleVirtualViews(ids: MutableList<Int>) { ids += 17 }

        @Suppress("DEPRECATION")
        override fun onPopulateNodeForVirtualView(id: Int, node: AccessibilityNodeInfoCompat) {
            node.text = ITEM_LABEL
            node.setBoundsInParent(Rect(0, 0, 100, 100))
            node.isClickable = true
            node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
        }

        override fun onPerformActionForVirtualView(id: Int, action: Int, arguments: Bundle?): Boolean {
            if (id != 17 || action != AccessibilityNodeInfo.ACTION_CLICK) return false
            clicks.incrementAndGet()
            sendEventForVirtualView(id, AccessibilityEvent.TYPE_VIEW_CLICKED)
            return true
        }
    }

    private companion object {
        const val ITEM_LABEL = "ViewCompose virtual item"
    }
}
