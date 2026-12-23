package com.viewcompose

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.viewcompose.navigation.NavResult
import com.viewcompose.navigation.core.NavEntryId
import com.viewcompose.navigation.core.NavRoute
import com.viewcompose.navigation.core.NavStackId
import com.viewcompose.navigation.core.NavStackSelectionMode
import com.viewcompose.navigation.core.NavValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class SystemNavigationDemoDeviceTest {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Test
    fun independentStacksAndPreviousStackBackAreVisibleThroughTheDemo() {
        launchDemoScenarioActivity(
            SystemNavigationActivity::class.java,
            "navigation.system",
        ).use { scenario ->
            awaitNavigation()

            var initialSharedBoundsHeight = 0
            var initialSharedElementX = 0f
            scenario.onActivity { activity ->
                initialSharedBoundsHeight = activity.requireViewsByTestTagVisible(
                    DemoSystemNavigationTestTags.SYSTEM_NAV_SHARED_BOUNDS,
                ).maxOf { view -> view.height }
                initialSharedElementX = activity.requireViewsByTestTagVisible(
                    DemoSystemNavigationTestTags.SYSTEM_NAV_SHARED_ELEMENT,
                ).maxOf { view -> view.x }
                activity.clickScenarioViewById(R.id.demo_navigation_system_primary_action)
            }
            awaitNavigation()

            scenario.onActivity { activity ->
                assertTrue(
                    activity.requireViewsByTestTagVisible(
                        DemoSystemNavigationTestTags.SYSTEM_NAV_SHARED_BOUNDS,
                    ).maxOf { view -> view.height } > initialSharedBoundsHeight,
                )
                assertTrue(
                    activity.requireViewsByTestTagVisible(
                        DemoSystemNavigationTestTags.SYSTEM_NAV_SHARED_ELEMENT,
                    ).maxOf { view -> view.x } > initialSharedElementX,
                )
                val controller = activity.controllerForTest()
                controller.selectStack(
                    stackId = SystemNavigationDemoModel.DiscoverStack,
                    selectionMode = NavStackSelectionMode.Preserve,
                )
                controller.navigate(NavRoute(SystemNavigationDemoModel.SearchResultRoute))
                controller.selectStack(
                    stackId = SystemNavigationDemoModel.AccountStack,
                    selectionMode = NavStackSelectionMode.Preserve,
                )
                controller.navigate(NavRoute(SystemNavigationDemoModel.SettingsRoute))
                controller.selectStack(
                    stackId = SystemNavigationDemoModel.HomeStack,
                    selectionMode = NavStackSelectionMode.Preserve,
                )

                val state = activity.navigationSnapshot()
                assertEquals(
                    listOf(
                        SystemNavigationDemoModel.HomeRoute,
                        SystemNavigationDemoModel.HomeDetailRoute,
                    ),
                    state[SystemNavigationDemoModel.HomeStack]!!.entries.map { it.route.name },
                )
                assertEquals(
                    listOf(
                        SystemNavigationDemoModel.DiscoverRoute,
                        SystemNavigationDemoModel.SearchResultRoute,
                    ),
                    state[SystemNavigationDemoModel.DiscoverStack]!!.entries.map { it.route.name },
                )
                assertEquals(
                    listOf(
                        SystemNavigationDemoModel.ProfileRoute,
                        SystemNavigationDemoModel.SettingsRoute,
                    ),
                    state[SystemNavigationDemoModel.AccountStack]!!.entries.map { it.route.name },
                )
            }
            awaitNavigation()

            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
            }
            awaitNavigation()
            scenario.onActivity { activity ->
                assertEquals(
                    SystemNavigationDemoModel.HomeRoute,
                    activity.navigationSnapshot().activeStack.top.route.name,
                )
                activity.onBackPressedDispatcher.onBackPressed()
            }
            awaitNavigation()
            scenario.onActivity { activity ->
                assertEquals(
                    SystemNavigationDemoModel.AccountStack,
                    activity.navigationSnapshot().activeStackId,
                )
                assertEquals(
                    SystemNavigationDemoModel.SettingsRoute,
                    activity.navigationSnapshot().activeStack.top.route.name,
                )
            }

            scenario.onActivity { activity ->
                activity.clickByTestTag(DemoSystemNavigationTestTags.SYSTEM_NAV_SEED_ADAPTIVE)
            }
            awaitNavigation()
            scenario.onActivity { activity ->
                assertEquals(
                    listOf(
                        SystemNavigationDemoModel.ProfileRoute,
                        SystemNavigationDemoModel.SecurityRoute,
                        SystemNavigationDemoModel.SettingsRoute,
                    ),
                    activity.navigationSnapshot().activeStack.entries.map { it.route.name },
                )
            }
        }
    }

    @Test
    fun strictDeepLinksCoverExternalIntentAcceptedRejectedAndNoMatchPaths() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(SystemNavigationDemoModel.SecurityDeepLink),
            context,
            SystemNavigationActivity::class.java,
        ).putExtra(
            com.viewcompose.demo.contract.EXTRA_DEMO_SCENARIO_ID,
            "navigation.system",
        )
        launchDemoActivity<SystemNavigationActivity>(intent).use { scenario ->
            awaitNavigation()

            scenario.onActivity { activity ->
                val state = activity.navigationSnapshot()
                assertEquals(SystemNavigationDemoModel.AccountStack, state.activeStackId)
                assertEquals(SystemNavigationDemoModel.SecurityRoute, state.activeStack.top.route.name)
                assertEquals(
                    NavValue.LongValue(42L),
                    state.activeStack.top.route[SystemNavigationDemoModel.UserIdArgument],
                )
                assertTrue(
                    activity.externalDeepLinkOutcomeForTest() is
                        SystemNavigationDeepLinkOutcome.Navigated,
                )

                activity.controllerForTest().selectStack(
                    stackId = SystemNavigationDemoModel.DiscoverStack,
                    selectionMode = NavStackSelectionMode.Preserve,
                )
            }
            awaitNavigation()

            scenario.onActivity { activity ->
                val before = activity.navigationSnapshot()
                    .activeStack
                    .entries
                    .map { it.id }
                activity.clickByTestTag(DemoSystemNavigationTestTags.SYSTEM_NAV_DEEP_LINK_INVALID)
                assertEquals(
                    before,
                    activity.navigationSnapshot().activeStack.entries.map { it.id },
                )
            }
            awaitNavigation()
            scenario.onActivity { activity ->
                val before = activity.navigationSnapshot()
                    .activeStack
                    .entries
                    .map { it.id }
                activity.clickByTestTag(DemoSystemNavigationTestTags.SYSTEM_NAV_DEEP_LINK_NO_MATCH)
                assertEquals(
                    before,
                    activity.navigationSnapshot().activeStack.entries.map { it.id },
                )
            }
            awaitNavigation()
            scenario.onActivity { activity ->
                activity.clickByTestTag(DemoSystemNavigationTestTags.SYSTEM_NAV_DEEP_LINK_VALID)
            }
            awaitNavigation()
            scenario.onActivity { activity ->
                val state = activity.navigationSnapshot()
                assertEquals(SystemNavigationDemoModel.DiscoverStack, state.activeStackId)
                assertEquals(
                    SystemNavigationDemoModel.SearchResultRoute,
                    state.activeStack.top.route.name,
                )
                assertEquals(
                    NavValue.IntValue(2),
                    state.activeStack.top.route[SystemNavigationDemoModel.PageArgument],
                )
            }
        }
    }

    @Test
    fun actionAndMimeIntentUsesTheStructuredDeepLinkMatcherOnDevice() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val intent = Intent(
            Intent.ACTION_SEND,
            null,
            context,
            NavigationDeepLinkTestActivity::class.java,
        ).setType("image/png")

        launchDemoActivity<NavigationDeepLinkTestActivity>(intent).use { scenario ->
            awaitNavigation()

            scenario.onActivity { activity ->
                val state = activity.navigationSnapshotForTest()
                assertEquals("navigated", activity.deepLinkOutcomeForTest())
                assertEquals(NavStackId("deep-link-account"), state.activeStackId)
                assertEquals("profile", state.activeStack.top.route.name)
            }
        }
    }

    @Test
    fun entryAndGraphOwnedStateSurviveActivityRecreation() {
        launchDemoScenarioActivity(
            SystemNavigationActivity::class.java,
            "navigation.system",
        ).use { scenario ->
            scenario.awaitSettledDestination()

            scenario.onActivity { activity ->
                activity.clickByTestTag(DemoSystemNavigationTestTags.SYSTEM_NAV_SAVEABLE_INCREMENT)
                activity.clickByTestTag(DemoSystemNavigationTestTags.SYSTEM_NAV_HANDLE_INCREMENT)
                activity.clickByTestTag(DemoSystemNavigationTestTags.SYSTEM_NAV_VIEW_MODEL_INCREMENT)
                activity.clickByTestTag(DemoSystemNavigationTestTags.SYSTEM_NAV_GRAPH_INCREMENT)
            }
            scenario.awaitSettledDestination()

            lateinit var before: RetainedModels
            scenario.onActivity { activity ->
                before = activity.models()
                activity.assertCounters(before, 1)
            }
            scenario.recreate()
            scenario.awaitSettledDestination()
            scenario.onActivity { activity ->
                val restored = activity.models()
                assertEquals(before.entryId, restored.entryId)
                assertEquals(before.graphIds, restored.graphIds)
                assertSame(before.entry, restored.entry)
                assertSame(before.graph, restored.graph)
                activity.assertCounters(restored, 1)
            }

            // The checkout graph has exactly one reference here. Popping it must also clear its
            // graph model, while the root graph and original entry keep their existing values.
            fun openCheckout(): RetainedModels {
                scenario.onActivity { activity ->
                    assertTrue(
                        activity.controllerForTest().navigate(NavRoute(SystemNavigationDemoModel.CheckoutGraphRoute))
                            is NavResult.Committed,
                    )
                }
                scenario.awaitSettledDestination()
                lateinit var result: RetainedModels
                scenario.onActivity { activity ->
                    val entry = activity.navigationSnapshot().activeStack.top
                    assertEquals(SystemNavigationDemoModel.CartRoute, entry.route.name)
                    assertEquals(SystemNavigationDemoModel.CheckoutGraphRoute, entry.graphEntries.last().route.name)
                    result = activity.models()
                    activity.assertCounters(result, 0)
                }
                return result
            }

            val checkout = openCheckout()
            val entryCleared = AtomicBoolean()
            val graphCleared = AtomicBoolean()
            scenario.onActivity { activity ->
                checkout.entry.addCloseable(AutoCloseable { entryCleared.set(true) })
                checkout.graph.addCloseable(AutoCloseable { graphCleared.set(true) })
                assertFalse(entryCleared.get())
                assertFalse(graphCleared.get())
                assertTrue(activity.controllerForTest().popBackStack() is NavResult.Committed)
            }
            scenario.awaitSettledDestination()
            scenario.onActivity { activity ->
                val owners = activity.controllerForTest().retainedOwners()
                assertFalse(checkout.entryId in owners)
                assertFalse(checkout.graphIds.last() in owners)
                assertTrue(entryCleared.get())
                assertTrue(graphCleared.get())
                assertEquals(before, activity.models())
                activity.assertCounters(before, 1)
            }
            val replacement = openCheckout()
            assertNotEquals(checkout.entryId, replacement.entryId)
            assertNotEquals(checkout.graphIds.last(), replacement.graphIds.last())
            assertNotSame(checkout.entry, replacement.entry)
            assertNotSame(checkout.graph, replacement.graph)
        }
    }

    private fun ActivityScenario<SystemNavigationActivity>.awaitSettledDestination() {
        val deadline = SystemClock.uptimeMillis() + 5_000
        do {
            waitForUiIdle()
            var ready = false
            onActivity { activity ->
                val controller = activity.controllerForTest()
                val top = controller.snapshot.top
                ready = activity.hasWindowFocus() &&
                    controller.retainedOwners()[top.id]?.lifecycle?.currentState == Lifecycle.State.RESUMED
            }
            if (ready) return
        } while (SystemClock.uptimeMillis() < deadline)
        throw AssertionError("Navigation did not promote the committed destination to RESUMED")
    }

    private data class RetainedModels(
        val entryId: NavEntryId,
        val graphIds: List<NavEntryId>,
        val entry: SystemNavigationEntryViewModel,
        val graph: SystemNavigationGraphViewModel,
    )

    private fun SystemNavigationActivity.models(): RetainedModels {
        val entry = navigationSnapshot().activeStack.top
        // The graph model belongs to a lazy section. Mount it through the same path as a reader.
        requireTextViewByTestTagVisible(DemoSystemNavigationTestTags.SYSTEM_NAV_GRAPH_STATUS)
        val owners = controllerForTest().retainedOwners()
        val graphIds = entry.graphEntries.map { it.id }
        // Fail if the page did not bind its models. A test must never create the missing instance.
        fun provider(id: NavEntryId) = ViewModelProvider(
            owners.getValue(id).retainedStore,
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    error("No existing ${modelClass.name} for $id")
            },
        )
        return RetainedModels(
            entry.id,
            graphIds,
            provider(entry.id)[SystemNavigationEntryViewModel::class.java],
            provider(graphIds.last())[SystemNavigationGraphViewModel::class.java],
        )
    }

    private fun SystemNavigationActivity.assertCounters(models: RetainedModels, expected: Int) {
        assertEquals(expected, models.entry.handleCounter.value)
        assertEquals(expected, models.entry.counter.value)
        assertEquals(expected, models.graph.counter.value)
        val graph = navigationSnapshot().activeStack.top.graphEntries.last()
        assertEquals(
            getString(R.string.demo_system_nav_counter_state, expected, expected, models.entry.instanceId, expected),
            requireTextViewByTestTagVisible(DemoSystemNavigationTestTags.SYSTEM_NAV_COUNTER_STATUS).text.toString(),
        )
        assertEquals(
            getString(R.string.demo_system_nav_graph_state, graph.route.name, graph.id.value.take(6), expected),
            requireTextViewByTestTagVisible(DemoSystemNavigationTestTags.SYSTEM_NAV_GRAPH_STATUS).text.toString(),
        )
    }

    private fun awaitNavigation() {
        SystemClock.sleep(450L)
        waitForUiIdle()
    }

}
