package com.viewcompose.renderer.view.tree

import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.viewcompose.renderer.view.container.DeclarativeNavigationBarLayout
import com.viewcompose.ui.environment.UiEnvironmentValues
import com.viewcompose.ui.node.ImageSource
import com.viewcompose.ui.node.NavigationBarItem
import com.viewcompose.ui.node.NodeType
import com.viewcompose.ui.node.UiStateLayerColors
import com.viewcompose.ui.node.VNode
import com.viewcompose.ui.node.spec.NavigationBarNodeProps
import com.viewcompose.ui.unit.UiDensity
import com.viewcompose.ui.unit.dp
import com.viewcompose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 35], qualifiers = "mdpi", manifest = Config.NONE)
class NavigationDensityTest {
    @Test
    fun `captured scale owns initial geometry and subsequent keyed updates`() {
        val root = FrameLayout(RuntimeEnvironment.getApplication())
        val initial = ViewTreeRenderer.renderInto(root, emptyList(), listOf(node(2f)))
        val bar = initial.mountedNodes.single().view as DeclarativeNavigationBarLayout
        val item = bar.getChildAt(0) as LinearLayout
        checkDimensions(item, 2)

        val next = ViewTreeRenderer.renderInto(root, initial.mountedNodes, listOf(node(1f)))
        assertSame(bar, next.mountedNodes.single().view)
        assertSame(item, bar.getChildAt(0))
        checkDimensions(item, 1)

        val dot = ViewTreeRenderer.renderInto(root, next.mountedNodes, listOf(node(2f, badge = 0)))
        assertSame(item, bar.getChildAt(0))
        val badge = (item.getChildAt(0) as FrameLayout).getChildAt(2) as TextView
        assertEquals(12, badge.layoutParams.width)
        assertEquals(12, badge.layoutParams.height)
        ViewTreeRenderer.renderInto(root, dot.mountedNodes, listOf(node(1f, badge = 0)))
        assertEquals(6, badge.layoutParams.width)
        assertEquals(6, badge.layoutParams.height)
    }

    @Test
    fun `font scale updates a retained badge when its content is unchanged`() {
        val root = FrameLayout(RuntimeEnvironment.getApplication())
        val initial = ViewTreeRenderer.renderInto(root, emptyList(), listOf(node(1f)))
        val bar = initial.mountedNodes.single().view as DeclarativeNavigationBarLayout
        val item = bar.getChildAt(0) as LinearLayout
        val badge = (item.getChildAt(0) as FrameLayout).getChildAt(2) as TextView
        assertEquals(10f, badge.textSize, 0.01f)
        ViewTreeRenderer.renderInto(root, initial.mountedNodes, listOf(node(1f, fontScale = 1.5f)))
        assertSame(item, bar.getChildAt(0))
        assertEquals(15f, badge.textSize, 0.01f)
        assertEquals(16, badge.layoutParams.height)
    }

    private fun checkDimensions(item: LinearLayout, scale: Int) {
        val icons = item.getChildAt(0) as FrameLayout
        val indicator = icons.getChildAt(0)
        val badge = icons.getChildAt(2) as TextView
        assertEquals(24 * scale, icons.getChildAt(1).layoutParams.width)
        assertEquals(64 * scale, icons.layoutParams.width)
        assertEquals(32 * scale, icons.layoutParams.height)
        assertEquals(64 * scale, indicator.layoutParams.width)
        assertEquals(32 * scale, indicator.layoutParams.height)
        assertEquals(16f * scale, (indicator.background as GradientDrawable).cornerRadius, 0.01f)
        assertEquals(12 * scale, item.paddingTop)
        assertEquals(16 * scale, item.paddingBottom)
        assertEquals(4 * scale, (item.getChildAt(1).layoutParams as LinearLayout.LayoutParams).topMargin)
        assertEquals(32 * scale, (badge.layoutParams as FrameLayout.LayoutParams).marginStart)
        assertEquals(16 * scale, badge.layoutParams.height)
        assertEquals(4 * scale, badge.paddingLeft)
        assertEquals(10f * scale, badge.textSize, 0.01f)
    }

    private fun node(density: Float, fontScale: Float = 1f, badge: Int = 2): VNode {
        val layers = UiStateLayerColors(0x22000000, 0x22000000, 0x22000000)
        return VNode(
            type = NodeType.NavigationBar,
            key = "bar",
            spec = NavigationBarNodeProps(
                items = listOf(NavigationBarItem("first", "First", ImageSource.Resource(android.R.drawable.ic_menu_add), badgeCount = badge)),
                selectedIndex = 0,
                onItemSelected = null,
                containerColor = -1,
                selectedIconColor = 0xff000000.toInt(),
                unselectedIconColor = 0xff777777.toInt(),
                selectedLabelColor = 0xff000000.toInt(),
                unselectedLabelColor = 0xff777777.toInt(),
                indicatorColor = 0xffeeeeee.toInt(),
                unselectedStateLayerColors = layers,
                selectedStateLayerColors = layers,
                iconSize = 24.dp,
                labelSizeSp = 12.sp,
                badgeColor = 0xffff0000.toInt(),
                badgeTextColor = -1,
            ),
            environment = UiEnvironmentValues(density = UiDensity(density, fontScale)),
        )
    }
}
