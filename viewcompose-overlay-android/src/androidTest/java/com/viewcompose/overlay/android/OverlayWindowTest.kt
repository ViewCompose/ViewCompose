package com.viewcompose.overlay.android

import android.app.Activity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.viewcompose.host.android.AndroidView
import com.viewcompose.host.android.RenderSession
import com.viewcompose.host.android.renderInto
import com.viewcompose.overlay.android.presenter.AndroidDialogOverlayPresenter
import com.viewcompose.overlay.android.presenter.AndroidPopupOverlayPresenter
import com.viewcompose.ui.foundation.Box
import com.viewcompose.ui.foundation.Dialog
import com.viewcompose.ui.foundation.DialogOverlayContent
import com.viewcompose.ui.foundation.DialogOverlayHandle
import com.viewcompose.ui.foundation.DialogOverlayHost
import com.viewcompose.ui.foundation.DialogOverlayPresenter
import com.viewcompose.ui.foundation.DialogOverlaySpec
import com.viewcompose.ui.foundation.OverlayEntryId
import com.viewcompose.ui.foundation.Popup
import com.viewcompose.ui.foundation.PopupOverlayHost
import com.viewcompose.ui.foundation.RenderFailurePhase
import com.viewcompose.ui.modifier.Modifier
import com.viewcompose.ui.modifier.overlayAnchor
import com.viewcompose.ui.modifier.size
import com.viewcompose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

class OverlayWindowActivity : Activity()

@RunWith(AndroidJUnit4::class)
class OverlayWindowTest {
    @Test
    fun omittedWindowsDetachBeforeRootDisposalEvenWhenDialogDismissThrows() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val failure = IllegalStateException("after platform dismissal")
        var dismissals = 0
        val released = mutableListOf<String>()
        var visible = true
        lateinit var session: RenderSession
        lateinit var dialogView: View
        lateinit var popupView: View
        lateinit var dialogRoot: View
        lateinit var popupRoot: View

        ActivityScenario.launch(OverlayWindowActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = FrameLayout(activity)
                activity.setContentView(root)
                val dialogs = AndroidDialogOverlayPresenter(root, 0.dp)
                val failing = object : DialogOverlayPresenter {
                    override fun show(
                        entryId: OverlayEntryId,
                        spec: DialogOverlaySpec,
                        content: DialogOverlayContent,
                    ): DialogOverlayHandle {
                        val handle = dialogs.show(entryId, spec, content)
                        return object : DialogOverlayHandle by handle {
                            override fun dismiss() {
                                dismissals++
                                handle.dismiss()
                                throw failure
                            }
                        }
                    }
                }
                val overlays = CompositeOverlayHost(
                    DialogOverlayHost(failing),
                    PopupOverlayHost(AndroidPopupOverlayPresenter(root)),
                )
                session = renderInto(root, overlayHost = overlays) {
                    Box(modifier = Modifier.size(40.dp, 40.dp).overlayAnchor("anchor")) {}
                    Dialog(visible = visible) {
                        AndroidView(
                            factory = { TextView(it).apply { text = "Dialog" }.also { dialogView = it } },
                            onRelease = { released += "dialog" },
                        )
                    }
                    Popup(visible = visible, anchorId = "anchor", focusable = false) {
                        AndroidView(
                            factory = { TextView(it).apply { text = "Popup" }.also { popupView = it } },
                            onRelease = { released += "popup" },
                        )
                    }
                }
            }
            try {
                instrumentation.waitForIdleSync()
                scenario.onActivity { activity ->
                    assertTrue(dialogView.isAttachedToWindow)
                    assertTrue(popupView.isAttachedToWindow)
                    dialogRoot = dialogView.rootView
                    popupRoot = popupView.rootView
                    assertNotSame(activity.window.decorView, dialogRoot)
                    assertNotSame(activity.window.decorView, popupRoot)
                    assertNotSame(dialogRoot, popupRoot)
                    visible = false
                    session.render()
                    val reported = checkNotNull(session.lastFrameReport).failures.single()
                    assertEquals(RenderFailurePhase.OverlayCommit, reported.phase)
                    assertSame(failure, reported.cause)
                }
                instrumentation.waitForIdleSync()
                scenario.onActivity {
                    assertFalse(dialogRoot.isAttachedToWindow)
                    assertFalse(popupRoot.isAttachedToWindow)
                    assertEquals(listOf("dialog", "popup"), released)
                    session.render()
                    session.dispose()
                    session.dispose()
                    assertEquals(1, dismissals)
                    assertEquals(listOf("dialog", "popup"), released)
                }
            } finally {
                scenario.onActivity { session.dispose() }
            }
        }
    }
}
