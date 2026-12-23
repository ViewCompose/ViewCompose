package com.viewcompose.samples.tutorials

import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.matcher.ViewMatchers.isDisplayingAtLeast
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import com.viewcompose.navigation.NavHostController
import com.viewcompose.navigation.core.NavEntryId
import org.hamcrest.Matcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

// Inspect only the unminified test host. The published tutorial needs no observer or idling hook.
private fun View.descendants(): Sequence<View> = sequence {
    yield(this@descendants)
    if (this@descendants is ViewGroup) {
        for (index in 0 until childCount) yieldAll(getChildAt(index).descendants())
    }
}

private fun Any.field(name: String): Any? =
    javaClass.getDeclaredField(name).apply { isAccessible = true }.get(this)

private fun View.navRuntime(): Any {
    val host = descendants().single { it.javaClass.simpleName == "NavHostView" }
    return checkNotNull(host.field("runtime"))
}

private val Any.navController: NavHostController
    get() = field("controller") as NavHostController

private val Any.transitionRunning: Boolean
    get() = checkNotNull(field("coordinator")).field("activeTransitionRecord") != null

internal fun awaitTutorialPage(details: Boolean, originalHome: NavEntryId? = null): NavEntryId {
    val expected = if (details) listOf("home", "details") else listOf("home")
    val button = if (details) "Back" else "Open details"
    var home: NavEntryId? = null
    onView(isRoot()).perform(object : ViewAction {
        override fun getConstraints(): Matcher<View> = isRoot()
        override fun getDescription() = "Wait for $expected to settle and accept input"

        override fun perform(uiController: UiController, root: View) {
            val deadline = SystemClock.uptimeMillis() + 5_000
            while (true) {
                val runtime = root.navRuntime()
                val entries = runtime.navController.snapshot.entries
                val routes = entries.map { it.route.name }
                val target = root.descendants().filterIsInstance<TextView>().singleOrNull {
                    it.text.toString() == button && isDisplayingAtLeast(90).matches(it)
                }
                val container = generateSequence<View>(target) { it.parent as? View }
                    .firstOrNull { it.javaClass.simpleName == "NavDestinationContainer" }
                val ready = container?.field("acceptsNavigationInput") == true && target?.isEnabled == true
                if (routes == expected && !runtime.transitionRunning && ready) {
                    home = entries.first().id
                    if (originalHome != null) assertEquals(originalHome, home)
                    return
                }
                check(SystemClock.uptimeMillis() < deadline) {
                    "Expected $expected, saw $routes, motion=${runtime.transitionRunning}, $button ready=$ready"
                }
                uiController.loopMainThreadForAtLeast(16)
            }
        }
    })
    return checkNotNull(home)
}

internal fun NavigationTutorialActivity.pressBackDuringPush(home: NavEntryId) {
    val root = window.decorView
    val runtime = root.navRuntime()
    val label = root.descendants().filterIsInstance<TextView>().single { it.text == "Open details" }
    val button = generateSequence<View>(label) { it.parent as? View }.first { it.isClickable }
    assertTrue(button.performClick())
    val controller = runtime.navController
    assertEquals(listOf("home", "details"), controller.snapshot.entries.map { it.route.name })
    assertTrue("Expected an in-flight push", runtime.transitionRunning)
    onBackPressedDispatcher.onBackPressed()
    assertEquals(listOf(home), controller.snapshot.entries.map { it.id })
}
