package com.viewcompose.host.android

import android.view.View
import android.widget.FrameLayout
import com.viewcompose.text.TextFieldState
import com.viewcompose.ui.foundation.BasicTextField
import com.viewcompose.ui.foundation.BasicTextFieldStyle
import com.viewcompose.ui.foundation.UiTextStyle
import com.viewcompose.ui.node.TextFieldAutofillHint
import com.viewcompose.ui.node.spec.TextFieldNodeProps
import com.viewcompose.ui.shape.UiShape
import com.viewcompose.ui.unit.dp
import com.viewcompose.ui.unit.sp
import com.viewcompose.ui.foundation.RenderFrameStatus
import com.viewcompose.ui.foundation.buildVNodeTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 35])
class AutofillSnapshotTest {
    private val hints = mutableSetOf(TextFieldAutofillHint.Username)
    private val state = TextFieldState()
    private val style = BasicTextFieldStyle(
        cursorColor = 1, textColor = 2, textStyle = UiTextStyle(fontSizeSp = 16.sp),
        placeholderColor = 3, containerColor = 4, borderWidth = 0.dp, borderColor = 5,
        shape = UiShape.rounded(4.dp), minimumHeight = 48.dp,
        horizontalPadding = 12.dp, verticalPadding = 8.dp,
    )

    @Test
    fun `old categories cannot be changed through a caller set`() {
        val node = buildVNodeTree {
            BasicTextField(state, style, autofillHints = hints)
        }.single()
        hints.clear()
        hints += TextFieldAutofillHint.Password
        assertEquals(setOf(TextFieldAutofillHint.Username), (node.spec as TextFieldNodeProps).autofillHints)
    }

    @Test
    fun `native categories roll back with the old owner and can be retried and removed`() {
        val root = FrameLayout(RuntimeEnvironment.getApplication())
        var reject = false
        val session = renderInto(root) {
            val fail = reject
            BasicTextField(state, style, autofillHints = hints, key = "field")
            AndroidView(factory = { View(it) }, key = "guard", update = { check(!fail) })
        }
        try {
            val editor = root.getChildAt(0)
            assertEquals(listOf(View.AUTOFILL_HINT_USERNAME), editor.autofillHints?.toList())
            hints.clear()
            hints += TextFieldAutofillHint.Password
            reject = true
            session.render()
            assertEquals(RenderFrameStatus.RolledBack, session.lastFrameReport?.status)
            assertEquals(listOf(View.AUTOFILL_HINT_USERNAME), editor.autofillHints?.toList())
            reject = false
            session.render()
            assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
            assertSame(editor, root.getChildAt(0))
            assertEquals(listOf(View.AUTOFILL_HINT_PASSWORD), editor.autofillHints?.toList())
            hints.clear()
            session.render()
            assertSame(editor, root.getChildAt(0))
            assertEquals(emptyList<String>(), editor.autofillHints.orEmpty().toList())
        } finally {
            session.dispose()
        }
    }
}
