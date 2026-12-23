package com.viewcompose

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Rect
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.viewcompose.navigation.core.NavEntryId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.floor

/**
 * 自适应导航窗格在真机上的生命周期和布局验证。
 * Real-device lifecycle and layout validation for adaptive navigation panes.
 */
@RunWith(AndroidJUnit4::class)
class NavigationAdaptivePaneDeviceTest {
    @Test
    fun rotation_reuses_entry_owners_and_adapts_native_panes_to_available_width() {
        ActivityScenario.launch(NavigationAdaptivePaneTestActivity::class.java).use { scenario ->
            awaitProjection(scenario, Routes)
            lateinit var original: Map<String, Identity>
            scenario.onActivity { original = it.identities() }
            var landscapeRoutes = emptyList<String>()
            for (orientation in listOf(
                Configuration.ORIENTATION_LANDSCAPE,
                Configuration.ORIENTATION_PORTRAIT,
                Configuration.ORIENTATION_LANDSCAPE,
            )) {
                scenario.onActivity { activity ->
                    activity.requestedOrientation = if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                }
                awaitProjection(scenario, Routes, orientation)
                scenario.onActivity { activity ->
                    assertEquals(original, activity.identities())
                    val visible = activity.visibleRouteNames()
                    if (orientation == Configuration.ORIENTATION_PORTRAIT) {
                        assertTrue(visible.size <= landscapeRoutes.size)
                    } else if (landscapeRoutes.isEmpty()) {
                        landscapeRoutes = visible
                    } else {
                        assertEquals(landscapeRoutes, visible)
                    }
                }
            }

            lateinit var popped: LifecycleOwner
            val removedId = original.getValue(CONFIRMATION_ROUTE).id
            scenario.onActivity { activity ->
                popped = activity.navController.retainedOwners().getValue(removedId)
                assertTrue(activity.pop())
            }
            awaitProjection(scenario, Routes.dropLast(1), Configuration.ORIENTATION_LANDSCAPE)
            scenario.onActivity { activity ->
                assertEquals(original - CONFIRMATION_ROUTE, activity.identities())
                assertFalse(removedId in activity.navController.retainedOwners())
                assertEquals(Lifecycle.State.DESTROYED, popped.lifecycle.currentState)
            }
        }
    }

    // Activity recreation replaces LifecycleOwners. Logical IDs and their leased stores survive.
    private data class Identity(val id: NavEntryId, val store: ViewModelStore)

    private fun NavigationAdaptivePaneTestActivity.identities(): Map<String, Identity> {
        val owners = navController.retainedOwners()
        return navController.snapshot.entries.associate { entry ->
            entry.route.name to Identity(entry.id, owners.getValue(entry.id).retainedStore)
        }
    }

    private fun awaitProjection(
        scenario: ActivityScenario<NavigationAdaptivePaneTestActivity>,
        routes: List<String>,
        orientation: Int? = null,
    ) {
        awaitState(scenario) { activity ->
            if (!activity.hasWindowFocus() || activity.routeNames() != routes ||
                (orientation != null && activity.resources.configuration.orientation != orientation)
            ) return@awaitState false
            val visible = activity.visibleRouteNames()
            val owners = activity.navController.retainedOwners()
            visible.isNotEmpty() && visible == activity.expectedVisibleRoutes(routes) &&
                visible.all { activity.destinationBounds(it)?.isEmpty == false } &&
                activity.navController.snapshot.entries.all { entry ->
                    val state = if (entry.route.name in visible) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
                    owners[entry.id]?.lifecycle?.currentState == state
                }
        }
        scenario.onActivity { activity ->
            val visible = activity.visibleRouteNames()
            assertOrderedNonOverlapping(visible.map { checkNotNull(activity.destinationBounds(it)) })
            Log.i("PaneProjection", "routes=$routes visible=$visible states=${activity.states()}")
        }
    }

    private fun NavigationAdaptivePaneTestActivity.states(): Map<String, Lifecycle.State?> {
        val owners = navController.retainedOwners()
        return navController.snapshot.entries.associate { it.route.name to owners[it.id]?.lifecycle?.currentState }
    }

    private fun NavigationAdaptivePaneTestActivity.expectedVisibleRoutes(
        activeRoutes: List<String>,
    ): List<String> {
        val widthPixels = findViewById<android.view.View>(android.R.id.content).width
        if (widthPixels <= 0) return emptyList()
        val density = resources.displayMetrics.density
        val widthDp = widthPixels / density
        val paneCount = floor(
            (widthDp + NavigationAdaptivePaneTestActivity.PANE_SPACING_DP) /
                (NavigationAdaptivePaneTestActivity.MIN_PANE_WIDTH_DP +
                    NavigationAdaptivePaneTestActivity.PANE_SPACING_DP),
        ).toInt().coerceIn(1, NavigationAdaptivePaneTestActivity.MAX_PANE_COUNT)
        return activeRoutes.takeLast(paneCount.coerceAtMost(activeRoutes.size))
    }

    /**
     * 轮询 Activity 状态，等待异步导航和旋转布局都完成。
     * Polls Activity state until asynchronous navigation and rotation layout settle.
     */
    private fun awaitState(
        scenario: ActivityScenario<NavigationAdaptivePaneTestActivity>,
        predicate: (NavigationAdaptivePaneTestActivity) -> Boolean,
    ) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        repeat(120) {
            instrumentation.waitForIdleSync()
            var matched = false
            scenario.onActivity { activity ->
                matched = predicate(activity)
            }
            if (matched) {
                return
            }
            Thread.sleep(50)
        }
        scenario.onActivity { activity ->
            throw AssertionError(
                "Timed out waiting for adaptive pane state. " +
                    "routes=${activity.routeNames()}, " +
                    "visible=${activity.visibleRouteNames()}, " +
                    "lifecycles=${activity.states()}",
            )
        }
    }

    /**
     * 断言当前可见窗格从左到右排列且互不重叠。
     * Asserts that the visible panes are ordered left-to-right without overlap.
     */
    private fun assertOrderedNonOverlapping(bounds: List<Rect>) {
        assertTrue(bounds.isNotEmpty())
        bounds.zipWithNext().forEach { (left, right) ->
            assertTrue(left.width() > 0)
            assertTrue(right.width() > 0)
            assertTrue(left.right < right.left)
            assertEquals(left.top, right.top)
            assertEquals(left.bottom, right.bottom)
        }
    }

    private companion object {
        const val HOME_ROUTE = "adaptive-home"
        const val DETAILS_ROUTE = "adaptive-details"
        const val CONFIRMATION_ROUTE = "adaptive-confirmation"
        val Routes = listOf(
            HOME_ROUTE,
            DETAILS_ROUTE,
            CONFIRMATION_ROUTE,
        )
    }
}
