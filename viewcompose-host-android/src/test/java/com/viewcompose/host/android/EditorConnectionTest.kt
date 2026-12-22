package com.viewcompose.host.android

import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import com.viewcompose.text.TextFieldState
import com.viewcompose.text.TextFieldValue
import com.viewcompose.ui.foundation.TextField
import com.viewcompose.ui.foundation.textFieldStateSaver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 35])
class EditorConnectionTest {
    @Test
    fun `interrupted input reaches the live editor and the actual saveable document`() {
        val root = FrameLayout(RuntimeEnvironment.getApplication())
        val state = TextFieldState()
        val saver = textFieldStateSaver()
        val session = renderInto(root) { TextField(state = state) }
        try {
            val editor = requireNotNull(root.findEditor())
            val first = requireNotNull(editor.onCreateInputConnection(EditorInfo()))
            assertTrue(first.beginBatchEdit())
            assertTrue(first.commitText("文", 1))
            first.closeConnection()
            assertEquals(TextFieldValue("文"), saver.restore(saver.save(state)).value)
            val second = requireNotNull(editor.onCreateInputConnection(EditorInfo()))
            assertTrue(second.beginBatchEdit())
            assertTrue(second.commitText("字", 1))
            assertFalse(first.endBatchEdit())
            assertEquals("文", state.text)
            second.endBatchEdit()
            val restored = saver.restore(saver.save(state))
            assertEquals(TextFieldValue("文字"), restored.value)
            assertFalse(restored.canUndo)
            assertEquals(restored.value, state.value)
            assertEquals(state.text, editor.text.toString())
            assertTrue(state.undo())
            session.render()
            assertEquals("文", editor.text.toString())
            assertEquals(TextFieldValue("文"), saver.restore(saver.save(state)).value)
        } finally {
            session.dispose()
        }
    }

    private fun View.findEditor(): EditText? {
        if (this is EditText) return this
        if (this is ViewGroup) {
            for (i in 0 until childCount) getChildAt(i).findEditor()?.let { return it }
        }
        return null
    }
}
