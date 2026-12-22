package com.viewcompose.renderer.view.tree

import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.CompletionInfo
import android.view.inputmethod.CorrectionInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputContentInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.TextAttribute
import androidx.annotation.RequiresApi
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.view.ContentInfoCompat
import androidx.core.view.ViewCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import com.viewcompose.text.InputTransformation
import com.viewcompose.text.ReceiveContentConfiguration
import com.viewcompose.text.ReceivedContent
import com.viewcompose.text.TextFieldState
import com.viewcompose.text.TextFieldValue
import com.viewcompose.text.TextRange
import com.viewcompose.ui.node.TextFieldImeAction
import com.viewcompose.renderer.view.container.PagerPageHostLayout

/**
 * Android EditText host for ViewCompose text input, intercepting selection, IME, read-only, and
 * receive-content events.
 */
internal class ViewComposeEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatEditText(context, attrs) {
    private var initializedController: AndroidTextFieldController? = null
    private var readOnlyMode: Boolean = false
    private var visibilityCoordinator: FocusedEditorVisibilityCoordinator? = null

    internal val textController: AndroidTextFieldController
        get() = checkNotNull(initializedController) {
            "Text controller is unavailable during EditText construction."
        }

    init {
        initializedController = AndroidTextFieldController(this)
    }

    override fun onSelectionChanged(
        selStart: Int,
        selEnd: Int,
    ) {
        super.onSelectionChanged(selStart, selEnd)
        initializedController?.onSelectionChanged()
    }

    override fun onCreateInputConnection(outAttrs: android.view.inputmethod.EditorInfo): InputConnection? {
        initializedController?.closeConnection()
        if (readOnlyMode || !isEnabled) return null
        initializedController?.configureEditorInfo(outAttrs)
        val connection = super.onCreateInputConnection(outAttrs) ?: return null
        val receiveContentConnection = InputConnectionCompat.createWrapper(
            this,
            connection,
            outAttrs,
        )
        return initializedController?.wrapInputConnection(receiveContentConnection)
            ?: receiveContentConnection
    }

    // The listener has already made the insertion decision. Neither AppCompat (through API
    // 30) nor TextView (API 31+) may coerce the remaining unsupported items into editor text.
    override fun onReceiveContent(payload: ContentInfoCompat): ContentInfoCompat = payload

    @RequiresApi(31)
    override fun onReceiveContent(payload: android.view.ContentInfo): android.view.ContentInfo = payload

    override fun onCheckIsTextEditor(): Boolean {
        return !readOnlyMode && super.onCheckIsTextEditor()
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (
            readOnlyMode &&
            (
                event.isPrintingKey ||
                    keyCode == KeyEvent.KEYCODE_DEL ||
                    keyCode == KeyEvent.KEYCODE_FORWARD_DEL
                )
        ) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onTextContextMenuItem(id: Int): Boolean {
        if (
            readOnlyMode &&
            (
                id == android.R.id.cut ||
                    id == android.R.id.paste ||
                    id == android.R.id.pasteAsPlainText
                )
        ) {
            return false
        }
        return super.onTextContextMenuItem(id)
    }

    override fun onFocusChanged(
        focused: Boolean,
        direction: Int,
        previouslyFocusedRect: android.graphics.Rect?,
    ) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect)
        if (focused) {
            visibilityCoordinator = FocusedEditorVisibilityCoordinator.activate(this)
        } else {
            visibilityCoordinator?.deactivate(this)
            visibilityCoordinator = null
        }
        initializedController?.onFocusChanged(focused)
    }

    override fun requestRectangleOnScreen(rectangle: Rect, immediate: Boolean): Boolean {
        val pageBoundary = nearestPagerPageBoundary()
            ?: return super.requestRectangleOnScreen(rectangle, immediate)
        return pageBoundary.requestDescendantRectangleOnScreen(
            descendant = this,
            rectangle = rectangle,
            immediate = immediate,
        )
    }

    private fun nearestPagerPageBoundary(): PagerPageHostLayout? {
        var ancestor = parent
        while (ancestor is View) {
            if (ancestor is PagerPageHostLayout) return ancestor
            ancestor = ancestor.parent
        }
        return null
    }

    override fun onDetachedFromWindow() {
        initializedController?.closeConnection()
        visibilityCoordinator?.deactivate(this)
        visibilityCoordinator = null
        super.onDetachedFromWindow()
    }

    internal fun setReadOnlyMode(readOnly: Boolean) {
        readOnlyMode = readOnly
    }
}

/**
 * Coordinates bidirectional synchronization between TextFieldState and EditText while isolating
 * recursive updates caused by framework callbacks.
 */
internal class AndroidTextFieldController(
    private val view: ViewComposeEditText,
) {
    private var state: TextFieldState? = null
    private var inputTransformation: InputTransformation? = null
    private var onKeyboardAction: ((TextFieldImeAction) -> Boolean)? = null
    private var imeAction: TextFieldImeAction = TextFieldImeAction.Default
    private var onFocusChange: ((Boolean) -> Unit)? = null
    private var receiveContent: ReceiveContentConfiguration =
        ReceiveContentConfiguration.Default
    private var readOnly: Boolean = false
    private var installedMimeTypes: Set<String>? = null
    private var applyingFrameworkValue: Boolean = false
    private var inputMutationDepth: Int = 0
    private var activeConnection: ObservingInputConnection? = null
    private var pendingInputSync: Boolean = false

    private val textWatcher = object : TextWatcher {
        override fun beforeTextChanged(
            s: CharSequence?,
            start: Int,
            count: Int,
            after: Int,
        ) = Unit

        override fun onTextChanged(
            s: CharSequence?,
            start: Int,
            before: Int,
            count: Int,
        ) = Unit

        override fun afterTextChanged(s: Editable?) {
            requestInputSync()
        }
    }

    init {
        view.addTextChangedListener(textWatcher)
        view.setOnEditorActionListener { _, _, _ ->
            onKeyboardAction?.invoke(imeAction) ?: false
        }
    }

    fun bind(spec: InputViewBinder.TextFieldSpec, configure: () -> Unit = {}) {
        val sameOwner = state === spec.state
        val preserveBatch = sameOwner && pendingInputSync && activeConnection?.batchStart == spec.value
        val replacingValue = sameOwner && inBatch && activeConnection?.batchStart != spec.value
        val retire = !sameOwner || spec.readOnly || !spec.enabled
        val finishesComposition = sameOwner && activeConnection != null &&
            spec.value.composition != null && spec.state.value == spec.value && !replacingValue
        if (retire) {
            if (replacingValue) pendingInputSync = false
            closeConnection()
        }
        // A close can publish a newer value than the snapshot that requested read-only mode.
        val value = if (retire && (preserveBatch || finishesComposition)) spec.state.value else spec.value
        applyingFrameworkValue = true
        try {
            configure()
        } finally {
            applyingFrameworkValue = false
        }
        state = spec.state
        inputTransformation = spec.inputTransformation
        onKeyboardAction = spec.onKeyboardAction
        imeAction = spec.imeAction
        onFocusChange = spec.onFocusChange
        receiveContent = spec.receiveContent
        readOnly = spec.readOnly
        installReceiveContentListener(spec.receiveContent)
        // A style-only rebind must not replace an unpublished IME batch with its starting value.
        if (preserveBatch && !retire) return
        if (replacingValue) {
            pendingInputSync = false
            activeConnection?.batchStart = value
        }
        if (InputViewBinder.readTextFieldValue(view) != value) applyFrameworkValue(value)
    }

    fun updateEditorConfiguration(
        inputType: Int,
        editorOptions: Int,
    ) {
        val changed = view.inputType != inputType || view.imeOptions != editorOptions
        if (!changed) return
        val wasApplying = applyingFrameworkValue
        applyingFrameworkValue = true
        try {
            if (view.inputType != inputType) {
                view.inputType = inputType
            }
            if (view.imeOptions != editorOptions) {
                view.imeOptions = editorOptions
            }
        } finally {
            applyingFrameworkValue = wasApplying
        }
        if (view.isFocused) {
            (view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.restartInput(view)
        }
    }

    fun onSelectionChanged() {
        requestInputSync()
    }

    fun onFocusChanged(focused: Boolean) {
        onFocusChange?.invoke(focused)
    }

    fun wrapInputConnection(connection: InputConnection): InputConnection {
        return ObservingInputConnection(
            target = connection,
            controller = this,
        ).also { activeConnection = it }
    }

    fun configureEditorInfo(editorInfo: android.view.inputmethod.EditorInfo) {
        EditorInfoCompat.setContentMimeTypes(
            editorInfo,
            receiveContent.mimeTypes.toTypedArray(),
        )
    }

    fun closeConnection() {
        activeConnection?.closeConnection()
    }

    private val inBatch: Boolean
        get() = activeConnection?.inBatch == true

    private fun requestInputSync() {
        if (applyingFrameworkValue || state == null) return
        if (inputMutationDepth > 0 || inBatch) {
            pendingInputSync = true
            return
        }
        syncFromView()
    }

    private fun syncFromView() {
        val currentState = state ?: return
        pendingInputSync = false
        val proposed = InputViewBinder.readTextFieldValue(view)
        val accepted = currentState.updateFromInput(
            proposedValue = proposed,
            inputTransformation = inputTransformation,
        )
        if (accepted != proposed) {
            applyFrameworkValue(accepted)
        }
    }

    private fun applyFrameworkValue(value: com.viewcompose.text.TextFieldValue) {
        applyingFrameworkValue = true
        try {
            InputViewBinder.applyTextFieldValue(view, value)
        } finally {
            applyingFrameworkValue = false
        }
    }

    private fun installReceiveContentListener(configuration: ReceiveContentConfiguration) {
        if (installedMimeTypes == configuration.mimeTypes) return
        installedMimeTypes = configuration.mimeTypes
        ViewCompat.setOnReceiveContentListener(
            view,
            configuration.mimeTypes.toTypedArray(),
        ) { _, payload ->
            handleReceiveContent(payload)
        }
    }

    private fun handleReceiveContent(payload: ContentInfoCompat): ContentInfoCompat? {
        val currentState = state ?: return payload
        if (readOnly || !view.isEnabled) {
            // Reject insertable items without resolving URIs or invoking application callbacks.
            val handled = (0 until payload.clip.itemCount).filterTo(mutableSetOf()) { index ->
                AndroidTextDocumentAdapter.isInsertable(payload.clip.getItemAt(index))
            }
            return AndroidTextDocumentAdapter.remainingContent(payload, handled)
        }
        val converted = AndroidTextDocumentAdapter.convertContent(
            context = view.context,
            payload = payload,
        )
        val receivedDocument = converted.document ?: return payload
        val transformation = receiveContent.transformation
        val transformed = if (transformation == null) receivedDocument else transformation.transform(
            ReceivedContent(
                document = receivedDocument,
                source = converted.source,
                mimeTypes = converted.mimeTypes,
                platformItemCount = converted.platformItemCount,
            ),
        ) ?: return AndroidTextDocumentAdapter.remainingContent(payload, converted.consumedIndices)
        val current = currentState.value
        val insertionStart = current.selection.min
        val nextDocument = current.document.replace(
            range = current.selection,
            replacement = transformed,
        )
        val proposed = TextFieldValue(
            document = nextDocument,
            selection = TextRange(insertionStart + transformed.text.length),
            composition = null,
        )
        val accepted = currentState.updateFromInput(
            proposedValue = proposed,
            inputTransformation = inputTransformation,
        )
        applyFrameworkValue(accepted)
        return AndroidTextDocumentAdapter.remainingContent(
            payload = payload,
            consumedIndices = converted.consumedIndices,
        )
    }

    private fun flushPendingInput() {
        if (pendingInputSync && inputMutationDepth == 0 && !inBatch) syncFromView()
    }

    private class ObservingInputConnection(
        target: InputConnection,
        private val controller: AndroidTextFieldController,
    ) : InputConnectionWrapper(target, false) {
        private var batchDepth = 0
        var batchStart: TextFieldValue? = null
        val inBatch: Boolean get() = batchDepth > 0
        private val current: Boolean get() = controller.activeConnection === this

        override fun beginBatchEdit(): Boolean {
            if (!current) return false
            if (!inBatch) batchStart = controller.state?.value
            batchDepth++
            var accepted = false
            try {
                accepted = super.beginBatchEdit()
                return accepted
            } finally {
                if (!accepted) finishBatch()
            }
        }

        override fun endBatchEdit(): Boolean {
            if (!current || !inBatch) return false
            return try {
                super.endBatchEdit()
            } finally {
                finishBatch()
            }
        }

        private fun finishBatch() {
            batchDepth--
            if (!inBatch) batchStart = null
            if (current) controller.flushPendingInput()
        }

        override fun closeConnection() {
            if (!current) return
            // The platform finishes composition and unwinds its own nested batches on close.
            // Defer publication until those callbacks have finished, even for an unbalanced IME.
            controller.activeConnection = null
            controller.inputMutationDepth++
            try {
                super.closeConnection()
            } finally {
                controller.inputMutationDepth--
                if (controller.state?.composition != null) controller.pendingInputSync = true
                controller.flushPendingInput()
            }
        }

        private inline fun mutate(block: () -> Boolean): Boolean {
            if (!current) return false
            controller.inputMutationDepth++
            controller.pendingInputSync = true
            return try {
                block()
            } finally {
                controller.inputMutationDepth--
                controller.flushPendingInput()
            }
        }

        @RequiresApi(33)
        override fun commitText(text: CharSequence, newCursorPosition: Int, textAttribute: TextAttribute?) =
            mutate { super.commitText(text, newCursorPosition, textAttribute) }

        @RequiresApi(33)
        override fun setComposingText(text: CharSequence, newCursorPosition: Int, textAttribute: TextAttribute?) =
            mutate { super.setComposingText(text, newCursorPosition, textAttribute) }

        @RequiresApi(33)
        override fun setComposingRegion(start: Int, end: Int, textAttribute: TextAttribute?) =
            mutate { super.setComposingRegion(start, end, textAttribute) }

        @RequiresApi(34)
        override fun replaceText(
            start: Int,
            end: Int,
            text: CharSequence,
            newCursorPosition: Int,
            textAttribute: TextAttribute?,
        ) = mutate { super.replaceText(start, end, text, newCursorPosition, textAttribute) }

        @RequiresApi(25)
        override fun commitContent(inputContentInfo: InputContentInfo, flags: Int, opts: Bundle?): Boolean =
            current && super.commitContent(inputContentInfo, flags, opts)

        override fun performPrivateCommand(action: String?, data: Bundle?): Boolean =
            current && super.performPrivateCommand(action, data)

        override fun performContextMenuAction(id: Int): Boolean = current && super.performContextMenuAction(id)

        override fun performEditorAction(editorAction: Int): Boolean = current && super.performEditorAction(editorAction)

        override fun commitText(
            text: CharSequence?,
            newCursorPosition: Int,
        ): Boolean = mutate {
            super.commitText(text, newCursorPosition)
        }

        override fun setComposingText(
            text: CharSequence?,
            newCursorPosition: Int,
        ): Boolean = mutate {
            super.setComposingText(text, newCursorPosition)
        }

        override fun setComposingRegion(
            start: Int,
            end: Int,
        ): Boolean = mutate {
            super.setComposingRegion(start, end)
        }

        override fun finishComposingText(): Boolean = mutate {
            super.finishComposingText()
        }

        override fun setSelection(
            start: Int,
            end: Int,
        ): Boolean = mutate {
            super.setSelection(start, end)
        }

        override fun deleteSurroundingText(
            beforeLength: Int,
            afterLength: Int,
        ): Boolean = mutate {
            super.deleteSurroundingText(beforeLength, afterLength)
        }

        override fun deleteSurroundingTextInCodePoints(
            beforeLength: Int,
            afterLength: Int,
        ): Boolean = mutate {
            super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
        }

        override fun commitCompletion(text: CompletionInfo?): Boolean = mutate {
            super.commitCompletion(text)
        }

        override fun commitCorrection(correctionInfo: CorrectionInfo): Boolean =
            mutate {
                super.commitCorrection(correctionInfo)
            }

        override fun sendKeyEvent(event: KeyEvent): Boolean = mutate {
            super.sendKeyEvent(event)
        }
    }
}
