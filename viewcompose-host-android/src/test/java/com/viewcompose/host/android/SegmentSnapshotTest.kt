package com.viewcompose.host.android

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.viewcompose.ui.foundation.SegmentedControl
import com.viewcompose.ui.modifier.SemanticsModifierElement
import com.viewcompose.ui.node.SegmentedControlItem
import com.viewcompose.ui.node.spec.SegmentedControlNodeProps
import com.viewcompose.ui.foundation.RenderFrameStatus
import com.viewcompose.ui.foundation.buildVNodeTree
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
class SegmentSnapshotTest {
    private val items = mutableListOf(SegmentedControlItem("a", "A"), SegmentedControlItem("b", "B"))

    @Test
    fun `the validated selection and collection semantics describe one frozen list`() {
        val node = buildVNodeTree {
            SegmentedControl(items, selectedIndex = 1, onSelectionChange = {})
        }.single()
        items[0] = SegmentedControlItem("c", "C")
        items.removeAt(1)
        val spec = node.spec as SegmentedControlNodeProps
        val semantics = node.modifier.elements.filterIsInstance<SemanticsModifierElement>().single()
        assertEquals(listOf("A", "B"), spec.items.map { it.label })
        assertEquals("b", spec.items[spec.selectedIndex].key)
        assertEquals(spec.items.size, semantics.configuration.collectionInfo?.columnCount)
    }

    @Test
    fun `caller changes survive failed sibling rollback retry selection reorder and removal`() {
        val root = FrameLayout(RuntimeEnvironment.getApplication())
        var selected = 1
        var clicked = -1
        val click: (Int) -> Unit = { clicked = it }
        var reject = false
        val session = renderInto(root) {
            val fail = reject
            SegmentedControl(items, selected, click, key = "segments")
            AndroidView(factory = { View(it) }, key = "guard", update = { check(!fail) })
        }
        try {
            val control = root.getChildAt(0) as ViewGroup
            val a = control.getChildAt(0) as TextView
            val b = control.getChildAt(1) as TextView
            items[0] = SegmentedControlItem("a", "Renamed")
            reject = true
            session.render()
            assertEquals(RenderFrameStatus.RolledBack, session.lastFrameReport?.status)
            assertEquals("A", a.text.toString())
            assertTrue(b.isSelected)
            reject = false
            session.render()
            assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
            assertSame(a, control.getChildAt(0))
            assertEquals("Renamed", a.text.toString())
            items.reverse()
            selected = 0
            session.render()
            assertSame(b, control.getChildAt(0))
            assertSame(a, control.getChildAt(1))
            assertTrue(b.isSelected)
            assertFalse(a.isSelected)
            a.performClick()
            assertEquals(1, clicked)
            items.removeAt(0)
            session.render()
            assertEquals(1, control.childCount)
            assertSame(a, control.getChildAt(0))
            assertTrue(a.isSelected)
            items[0] = SegmentedControlItem("new", "New")
            session.render()
            assertEquals("New", (control.getChildAt(0) as TextView).text.toString())
            assertEquals(null, a.parent)
        } finally {
            session.dispose()
        }
    }
}
