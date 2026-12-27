package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.nav.onNavKey
import com.mikepenz.uisdk.compose.nav.toNavEvent
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.list.InlineEditReason
import com.mikepenz.uisdk.core.list.InlineEditSelection
import com.mikepenz.uisdk.core.list.InlineEditState
import com.mikepenz.uisdk.core.list.createInlineEdit

/**
 * Compose binding of `createInlineEdit`: whether an key is being edited and its draft text, as snapshot state.
 * Create it with [rememberInlineEdit], make the displayed value an [inlineEditTrigger] and the editor (any text
 * field) an [inlineEditInput].
 */
@Stable
public class InlineEditHandle<K : Any> internal constructor() {
    private var editingState by mutableStateOf<K?>(null)
    private var textState by mutableStateOf("")
    private var selectionState by mutableStateOf(InlineEditSelection.SelectAll)

    internal lateinit var core: InlineEditState<K>

    /** The core state machine. Prefer the handle's functions, which keep the snapshot values in sync. */
    public val state: InlineEditState<K> get() = core

    /** The key being edited, or `null` when idle. */
    public val editing: K? get() = editingState

    /** The draft text while editing. */
    public val text: String get() = textState

    /** Whether [key] is the one being edited. */
    public fun isEditing(key: K): Boolean = editingState == key

    internal fun sync() {
        editingState = core.editing
        textState = core.text
        selectionState = core.selection
    }

    /** Updates the draft (the editor's input changed). */
    public fun setText(newText: String) {
        core.setText(newText)
        sync()
    }

    /** Starts editing [key] (Enter/F2 on the value, double-click or code); [startText] replaces the value. */
    public fun start(key: K, startText: String? = null): Boolean = core.start(key, startText).also { sync() }

    /** Saves and ends the edit; returns whether it saved (a refused commit keeps the editor open). */
    public fun end(reason: InlineEditReason = InlineEditReason.Imperative): Boolean = core.end(reason).also { sync() }

    /** Ends the edit without saving. */
    public fun cancel() {
        core.cancel()
        sync()
    }

    /** Keys typed on the displayed value of [key]: Enter/F2 start, a typed character starts with that character. */
    public fun keydown(event: NavEvent, key: K): Boolean = core.keydown(event, key).also { sync() }

    /** Keys typed in the editor: Enter/Tab save, Escape cancels; returns `true` when consumed. */
    public fun inputKeydown(event: NavEvent): Boolean = core.inputKeydown(event).also { sync() }

    /**
     * The selection the editor opens with: the whole draft (opened by Enter/F2/double-click) or the caret after the
     * typed character that started the edit. Seed `rememberTextFieldState(handle.text, handle.initialSelection)`.
     */
    public val initialSelection: TextRange
        get() = if (selectionState == InlineEditSelection.SelectAll) TextRange(0, textState.length) else TextRange(textState.length)
}

/**
 * Creates an [InlineEditHandle]. [value] returns the text an key shows now; [commit] saves and returns whether it
 * went through (returning `false` or canceling the details keeps the editor open); [disabled] ids cannot be edited;
 * with [multiline] Shift+Enter is left to the text field.
 */
@Composable
public fun <K : Any> rememberInlineEdit(
    value: (K) -> String,
    commit: (K, String, ChangeDetails<InlineEditReason>) -> Boolean,
    disabled: (K) -> Boolean = { false },
    multiline: Boolean = false,
    onEditingChange: ((K?) -> Unit)? = null,
): InlineEditHandle<K> {
    val valueNow by rememberUpdatedState(value)
    val commitNow by rememberUpdatedState(commit)
    val disabledNow by rememberUpdatedState(disabled)
    val editingNow by rememberUpdatedState(onEditingChange)
    val reporter = rememberChangeReporter()
    return remember(multiline) {
        val controller = InlineEditHandle<K>()
        controller.core = createInlineEdit(
            value = { valueNow(it) },
            commit = { key, text, details ->
                val previous = valueNow(key)
                commitNow(key, text, details).also { saved ->
                    if (saved) {
                        reporter.report(text, previous, details, item = key) { restored ->
                            val again = ChangeDetails(InlineEditReason.Imperative, ChangeSource.Programmatic)
                            commitNow(key, restored as String, again) && !again.canceled
                        }
                    }
                }
            },
            disabled = { disabledNow(it) },
            multiline = multiline,
            onEditingChange = {
                controller.sync()
                editingNow?.invoke(it)
            },
        )
        controller
    }
}

/**
 * Makes the displayed value of [key] start an edit: Enter or F2 select the whole text, a typed character replaces it,
 * a double tap/click opens it. The element must be focusable (put it after your own `focusable()`/roving item).
 */
public fun <K : Any> Modifier.inlineEditTrigger(handle: InlineEditHandle<K>, key: K): Modifier = this
    .onNavKey { handle.keydown(it, key) }
    .pointerInput(handle, key) {
        detectTapGestures(onDoubleTap = { handle.start(key) })
    }

/**
 * Marks the editor of the edit in progress: it takes focus when it appears, Enter and Tab save, Escape cancels
 * (consumed so it does not close an enclosing popup) and losing focus saves (reverting when the commit is refused).
 * An editor only ends the edit it was opened for, so replacing it with the editor of another key is safe. Use a
 * single-line field unless the handle was created with `multiline`. The text field keeps its own value: seed it with [InlineEditHandle.text] and [InlineEditHandle.initialSelection] and report changes through
 * [InlineEditHandle.setText].
 */
@Composable
public fun <K : Any> Modifier.inlineEditInput(handle: InlineEditHandle<K>): Modifier {
    val requester = remember { FocusRequester() }
    val owner = remember { handle.editing }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(requester) {
        repeat(FOCUS_ATTEMPTS) {
            withFrameNanos { }
            try {
                requester.requestFocus()
                return@LaunchedEffect
            } catch (_: IllegalStateException) {
                // The editor is not attached yet; try again on the next frame.
            }
        }
    }
    return this
        .focusRequester(requester)
        .onFocusChanged {
            if (it.isFocused) {
                seen = true
            } else if (seen && owner != null && handle.editing == owner) {
                seen = false
                if (!handle.end(InlineEditReason.FocusOut)) handle.cancel()
            }
        }
        // D-pad center stays with the text field, which opens the on-screen keyboard with it.
        .onPreviewKeyEvent { event -> event.key != Key.DirectionCenter && event.toNavEvent()?.let(handle::inputKeydown) == true }
}

private const val FOCUS_ATTEMPTS = 5
