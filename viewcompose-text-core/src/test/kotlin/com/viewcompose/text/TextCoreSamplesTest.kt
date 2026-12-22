package com.viewcompose.text

import com.viewcompose.text.samples.inputTransformationSample
import com.viewcompose.text.samples.richTextDocumentSample
import com.viewcompose.text.samples.textDocumentSaveCodecSample
import com.viewcompose.text.samples.textFieldStateSample
import org.junit.Assert.assertTrue
import org.junit.Test

class TextCoreSamplesTest {
    @Test
    fun `documented examples compile and run with the test suite`() {
        assertTrue(richTextDocumentSample().text.startsWith("ViewCompose text"))
        textFieldStateSample()
        inputTransformationSample()
        textDocumentSaveCodecSample()
    }
}
