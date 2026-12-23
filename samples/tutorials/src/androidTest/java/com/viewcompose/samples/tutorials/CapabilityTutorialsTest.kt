package com.viewcompose.samples.tutorials

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withTagKey
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.viewcompose.renderer.R as RendererR
import org.hamcrest.Matchers.equalTo
import org.junit.Test
import org.junit.runner.RunWith

// DOCS_REGION_START(renderer-android-espresso-test-tag)
fun assertViewComposeNodeIsDisplayed(tag: String) {
    onView(withTagKey(RendererR.id.viewcompose_test_tag, equalTo(tag)))
        .check(matches(isDisplayed()))
}
// DOCS_REGION_END(renderer-android-espresso-test-tag)

@RunWith(AndroidJUnit4::class)
class CapabilityTutorialsTest {
    @Test
    fun stateTutorialIncrementsTheCounter() {
        ActivityScenario.launch(StateTutorialActivity::class.java).use {
            onView(withText("Count: 0")).check(matches(withText("Count: 0")))
            onView(withText("Increment")).perform(click())
            onView(withText("Count: 1")).check(matches(withText("Count: 1")))
        }
    }

    @Test
    fun navigationTutorialPushesAndPops() {
        ActivityScenario.launch(NavigationTutorialActivity::class.java).use {
            val home = awaitTutorialPage(details = false)
            onView(withText("Open details")).perform(click())
            awaitTutorialPage(details = true, originalHome = home)
            onView(withText("Details")).check(matches(isDisplayed()))
            onView(withText("Back")).perform(click())
            awaitTutorialPage(details = false, originalHome = home)
            onView(withText("Home")).check(matches(isDisplayed()))
        }
    }

    @Test
    fun immediateBackDuringNavigationSettlesAtHome() {
        ActivityScenario.launch(NavigationTutorialActivity::class.java).use { scenario ->
            val home = awaitTutorialPage(details = false)
            scenario.onActivity { it.pressBackDuringPush(home) }
            awaitTutorialPage(details = false, originalHome = home)
            onView(withText("Home")).check(matches(isDisplayed()))
        }
    }
}
