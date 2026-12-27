package com.mikepenz.uisdk.components.tokeninput

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.requestFocus
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.ControlledEcho
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.agentItemValue
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.platformSoftKeyboard
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.reportRequest
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItems
import com.mikepenz.uisdk.components.controlsupport.ClipboardAccess
import com.mikepenz.uisdk.components.controlsupport.rememberClipboardAccess
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.FormHandle
import com.mikepenz.uisdk.components.form.LocalForm
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.components.input.agentTextArg
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.compose.change.Revision
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.toKeyChord
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.agentValue
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.token.EnterAction
import com.mikepenz.uisdk.core.token.SubmitShortcut
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenChange
import com.mikepenz.uisdk.core.token.TokenCodec
import com.mikepenz.uisdk.core.token.TokenCopy
import com.mikepenz.uisdk.core.token.TokenDeletion
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputMachine
import com.mikepenz.uisdk.core.token.TokenInputReason
import com.mikepenz.uisdk.core.token.TokenInputValue
import com.mikepenz.uisdk.core.token.TokenStatus
import com.mikepenz.uisdk.core.token.createTokenInput
import com.mikepenz.uisdk.core.token.fromText
import com.mikepenz.uisdk.core.token.toLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import androidx.compose.runtime.key as composeKey

/** State of the [TokenInput] root: the [value], its [text] (labels), [empty] and the flags. */
public data class TokenInputState(
    val value: TokenInputValue,
    val text: String,
    val empty: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val focused: Boolean,
    val invalid: Boolean = false,
)

/**
 * A run of plain text in the editor. [startCell] is the cell index of its first character; [caret] is the caret's
 * offset inside the run (`null` when the caret is elsewhere), [selection] the selected character range inside it.
 * A run may be empty: the caret between two tokens (or at an end next to a token) lives in an empty run.
 */
public data class TokenTextRun(
    val text: String,
    val startCell: Int,
    val caret: Int?,
    val selection: IntRange?,
    val focused: Boolean,
    /** The whole editor is empty (no text, no tokens): show the [placeholder]. */
    val editorEmpty: Boolean,
    val placeholder: String?,
    /** Text an input method is still composing at the caret (`ime = true`): show it at the caret, underlined say. */
    val composing: String? = null,
)

/** State of a token ([token], [selected] = exactly selected, [pending], [unresolved]). */
public data class TokenInputTokenState(
    val token: Token,
    val cell: Int,
    val selected: Boolean,
    val pending: Boolean,
    val unresolved: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
)

/** Where [TokenInputApi] inserts or puts the caret, in cells (a character or a whole token). */
public sealed interface TokenPosition {
    /** The current selection. */
    public data object Caret : TokenPosition

    /** Before everything. */
    public data object Start : TokenPosition

    /** After everything. */
    public data object End : TokenPosition

    /** The cells `[start, end)`. */
    public data class Range(val start: Int, val end: Int) : TokenPosition
}

/** Imperative API of a [TokenInput] (ui-sdk `createTokenInputController`). Write methods return `false` when refused. */
@Stable
public class TokenInputApi internal constructor(private val runtime: TokenRuntime) {
    /** The current value (text runs and tokens). */
    public val value: TokenInputValue get() = runtime.core.value

    /** The value as codec text. */
    public val text: String get() = runtime.core.text()

    /** The value as text written by [codec]. */
    public fun text(codec: TokenCodec): String = runtime.core.text(codec)

    /** The value as people read it. */
    public val label: String get() = runtime.core.label()

    /** Replaces the whole value (one undoable step), reporting [reason]. */
    public fun setValue(value: TokenInputValue, reason: TokenInputReason = TokenInputReason.Imperative): Boolean =
        runtime.mutate { it.setValue(value, reason) }

    /** Inserts text and tokens at [at] (one undoable step), reporting [reason]. */
    public fun insert(content: TokenInputValue, at: TokenPosition = TokenPosition.Caret, reason: TokenInputReason = TokenInputReason.Imperative): Boolean =
        runtime.mutate {
            it.select(at)
            it.insert(content, reason)
        }

    /**
     * Inserts [token] at [at] (with a trailing space; default the selection), reporting [reason]. With [resolve] (ui-sdk's promise) the token is pending until it
     * returns: its result replaces the token, and the token is removed when it throws. Returns the inserted token,
     * `null` when refused.
     */
    public fun insertToken(
        token: Token,
        at: TokenPosition = TokenPosition.Caret,
        reason: TokenInputReason = TokenInputReason.Imperative,
        resolve: (suspend (Token) -> Token)? = null,
    ): Token? {
        val inserted = runtime.mutate {
            it.select(at)
            it.insertToken(if (resolve == null) token else token.copy(status = TokenStatus.Pending), reason)
        } ?: return null
        if (resolve != null) {
            runtime.scope?.launch {
                val resolved = try {
                    resolve(inserted.copy(status = token.status))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                runtime.settle { it.resolveToken(inserted.key, resolved) }
            }
        }
        return inserted
    }

    /** Text dropped at the selection (reason `Drop`; codec text becomes tokens). */
    public fun drop(text: String): Boolean = runtime.mutate { it.drop(text) }

    /** Removes the token with [id], reporting [reason]. */
    public fun removeToken(key: String, reason: TokenInputReason = TokenInputReason.Imperative): Boolean =
        runtime.mutate { it.removeToken(key, reason) }

    /** Changes the status, label or data of a token (not undoable). */
    public fun updateToken(key: String, status: TokenStatus? = null, label: String? = null, data: Any? = null): Boolean =
        runtime.settle { it.updateToken(key, status, label, data) }

    /** Settles a pending token with [resolved] (or removes it when `null`); not undoable. */
    public fun resolveToken(key: String, resolved: Token?): Boolean = runtime.settle { it.resolveToken(key, resolved) }

    /** Pastes [text] at the selection (codec text becomes tokens). */
    public fun paste(text: String): Boolean = runtime.mutate { it.paste(text) }

    /** Empties the editor (one undoable step), reporting [reason]. */
    public fun clear(reason: TokenInputReason = TokenInputReason.Imperative): Boolean = runtime.mutate { it.clear(reason) }

    /** Undo. */
    public fun undo(): Boolean = runtime.mutate { it.undo() }

    /** Redo. */
    public fun redo(): Boolean = runtime.mutate { it.redo() }

    /** Whether undo has a step. */
    public val canUndo: Boolean get() = runtime.core.canUndo()

    /** Whether redo has a step. */
    public val canRedo: Boolean get() = runtime.core.canRedo()

    /** Focuses the editor, putting the caret (or selection) at [at] first. */
    public fun focus(at: TokenPosition = TokenPosition.Caret) {
        if (at != TokenPosition.Caret) runtime.mutate { it.select(at) }
        runtime.focusEditor()
    }
}

private fun TokenInputMachine.select(at: TokenPosition) {
    when (at) {
        TokenPosition.Caret -> Unit
        TokenPosition.Start -> setSelection(0)
        TokenPosition.End -> setSelection(cellCount)
        is TokenPosition.Range -> setSelection(at.start, at.end)
    }
}

/** Creates the controller handed to a [TokenInput]. */
@Composable
public fun rememberTokenInputController(): Controller<TokenInputApi> = rememberController()

@Stable
internal class TokenRuntime {
    val revision: Revision = Revision()
    lateinit var core: TokenInputMachine
    var config: Any? = null
    var silent: Boolean = false
    var reporter: ChangeReporter? = null
    var focused: Boolean = false
    var menuOpen: Boolean = false
    var syncedInput: TokenInputValue? = null
    val echo: ControlledEcho<TokenInputValue> = ControlledEcho()
    var onChange: ((TokenInputValue, TokenChange, ChangeDetails<TokenInputReason>) -> Unit)? = null
    var onSubmit: ((TokenInputValue) -> Unit)? = null
    val requester: FocusRequester = FocusRequester()
    var controlled: Boolean = false
    var scope: CoroutineScope? = null
    var keyboard: SoftwareKeyboardController? = null
    var submit: () -> Unit = {}
    val api: TokenInputApi = TokenInputApi(this)
    var composing: String? by mutableStateOf(null)
    private val clock = TimeSource.Monotonic.markNow()

    fun nowMs(): Long = clock.elapsedNow().inWholeMilliseconds

    fun <T> mutate(block: (TokenInputMachine) -> T): T {
        syncedInput = null
        val result = block(core)
        revision.bump()
        return result
    }

    /**
     * A token update or resolution changes the value without a callback; a controlled owner has to hear of it, or it
     * writes the old value back.
     */
    fun <T> settle(block: (TokenInputMachine) -> T): T {
        val before = core.value
        val result = mutate(block)
        if (controlled && core.value != before) {
            val details = ChangeDetails(TokenInputReason.Imperative, ChangeSource.Programmatic)
            onChange?.invoke(core.value, TokenChange(inputType = "insertReplacementText"), details)
            if (!details.canceled) echo.report(core.value)
        }
        return result
    }

    /** Shows the owner's [value] (controlled), once: the core may store it in another shape. */
    fun sync(value: TokenInputValue) {
        if (core.value == value || syncedInput == value) return
        silent = true
        try {
            core.setValue(value, TokenInputReason.Restore)
        } finally {
            silent = false
        }
        syncedInput = value
        revision.bump()
    }

    fun focusEditor() {
        try {
            requester.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }
}

/** Parts of the editor's `renderToken`: the token wrapper and its remove button. */
@UiPartScope
public class TokenScope internal constructor(private val runtime: TokenRuntime, private val info: TokenInputTokenState, private val description: String?) {
    /** The imperative API of this input, the one its `controller` gets. */
    public val api: TokenInputApi get() = runtime.api

    /**
     * `TokenInputToken`: the token's content. Pressing it selects the token (reason none: selection only); the token
     * is announced with its label and the optional description.
     */
    @Composable
    public fun TokenInputToken(
        modifier: Modifier = Modifier,
        render: PartRender<TokenInputTokenState>? = null,
        content: @Composable (TokenInputTokenState) -> Unit,
    ) {
        PartElement(
            render = render,
            state = info,
            library = modifier,
            wiring = Modifier
                .uiSlot("token-input-token")
                // What `token-input.removeToken` names it by; content without text is called by the token's label.
                .agentPart(value = agentItemValue(info.token.key), fallbackName = info.token.label)
                .agentOption(runtime, info.token.key)
                .pointerInput(runtime, info.cell, info.disabled) {
                    detectTapGestures {
                        if (!info.disabled) {
                            runtime.mutate { it.setSelection(info.cell, info.cell + 1) }
                            runtime.focusEditor()
                        }
                    }
                }
                .semantics {
                    contentDescription = listOfNotNull(info.token.label, description).joinToString(", ")
                    selected = info.selected
                },
            content = { content(info) },
        )
    }

    /** `TokenInputTokenRemove`: removes the token (reason `RemovePress`) and keeps focus in the editor. */
    @Composable
    public fun TokenInputTokenRemove(
        modifier: Modifier = Modifier,
        render: PartRender<TokenInputTokenState>? = null,
        content: @Composable (TokenInputTokenState) -> Unit,
    ) {
        val off = info.disabled || info.readOnly
        PartElement(
            render = render,
            state = info,
            library = modifier,
            wiring = Modifier
                .uiSlot("token-input-token-remove")
                .uiPress(enabled = !off, focusEnabled = false) {
                    runtime.mutate { core -> core.removeToken(info.token.key) }
                    runtime.focusEditor()
                }
                .clearAndSetSemantics { uiSlot = "token-input-token-remove" },
            content = { content(info) },
        )
    }
}

/** Parts of a [TokenInput]. */
@UiPartScope
public class TokenInputScope internal constructor(
    private val runtime: TokenRuntime,
    private val disabled: Boolean,
    private val readOnly: Boolean,
    private val required: Boolean,
    private val clipboard: ClipboardAccess,
    private val insideForm: Boolean,
    private val form: FormHandle?,
    private val ime: Boolean,
    private val dropText: ((DragAndDropEvent) -> String?)?,
    private val getTokenDescription: ((Token) -> String?)?,
) {
    /** The imperative API of this input, the one its `controller` gets. */
    public val api: TokenInputApi get() = runtime.api

    /**
     * `TokenInputEditor`: the editable area. It is a focusable node handling typing, deletion, caret movement,
     * selection, undo/redo, clipboard and Enter itself (a token is one caret step). [renderText] draws each text run
     * (use [TokenTextRun.caret]/[TokenTextRun.selection] to show the caret and [TokenTextRun.placeholder] while the editor is empty), [renderToken] draws each token with the
     * [TokenScope] parts. Pressing a text run puts the caret at its end; pressing elsewhere focuses the editor.
     *
     * Text arrives from hardware/virtual key events. Soft keyboards and input method composition (CJK, dictation,
     * autocorrect) need `TokenInput(ime = true)`, the default on Android and iOS.
     */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    public fun TokenInputEditor(
        modifier: Modifier = Modifier,
        placeholder: String? = null,
        renderText: @Composable (TokenTextRun) -> Unit,
        renderToken: @Composable TokenScope.(TokenInputTokenState) -> Unit,
    ) {
        runtime.revision.read()
        val core = runtime.core
        val interaction = rememberInteractionState(disabled = disabled, isTextInput = true)
        val selStart = core.selectionStart
        val selEnd = core.selectionEnd
        val items = core.value
        val label = core.label()
        Box(
            modifier
                .uiSlot("token-input-editor")
                .focusRequester(runtime.requester)
                .onFocusChanged {
                    runtime.focused = it.hasFocus
                    runtime.revision.bump()
                }
                .interactionTracking(interaction, isTextInput = true, focusable = !disabled && !ime)
                .fieldControl(disabled = disabled, required = required)
                .onPreviewKeyEvent { event -> !disabled && handleKey(event) }
                .then(textDrop())
                .pointerInput(runtime, disabled) {
                    detectTapGestures {
                        if (!disabled) {
                            runtime.mutate { it.setSelection(it.cellCount) }
                            runtime.focusEditor()
                            if (!readOnly) runtime.keyboard?.show()
                        }
                    }
                }
                .semantics {
                    editableText = AnnotatedString(label)
                    if (placeholder != null) this[SemanticsProperties.ContentDescription] = listOf(placeholder)
                    // The focus is the input method field's, inside: the editor reports it as its own.
                    if (ime && !disabled) {
                        focused = runtime.focused
                        requestFocus {
                            runtime.focusEditor()
                            true
                        }
                    }
                    if (disabled) disabled()
                },
        ) {
            FlowRow {
                var cell = 0
                var index = 0
                val segments = ArrayList<TokenInputItem>()
                // Normalize to Text, Chip, Text, ..., Text so every caret position has a text run.
                var previousWasText = false
                for (item in items) {
                    if (item is TokenInputItem.Chip && !previousWasText) segments += TokenInputItem.Text("")
                    segments += item
                    previousWasText = item is TokenInputItem.Text
                }
                if (!previousWasText) segments += TokenInputItem.Text("")
                for (item in segments) {
                    when (item) {
                        is TokenInputItem.Text -> {
                            val start = cell
                            val end = start + item.text.length
                            val caret = if (selStart == selEnd && selStart in start..end && runtime.focused) selStart - start else null
                            val selection = if (selStart != selEnd && selEnd > start && selStart < end) {
                                (maxOf(selStart, start) - start) until (minOf(selEnd, end) - start)
                            } else {
                                null
                            }
                            val composing = if (caret != null) runtime.composing else null
                            val run = TokenTextRun(
                                item.text,
                                start,
                                caret,
                                selection,
                                runtime.focused,
                                core.empty,
                                placeholder,
                                composing,
                            )
                            composeKey(index) {
                                Box(
                                    Modifier
                                        .uiSlot("token-input-text")
                                        .pointerInput(runtime, start, end, disabled) {
                                            detectTapGestures {
                                                if (!disabled) {
                                                    runtime.mutate { it.setSelection(end) }
                                                    runtime.focusEditor()
                                                }
                                            }
                                        },
                                ) { renderText(run) }
                            }
                            cell = end
                        }
                        is TokenInputItem.Chip -> {
                            val token = item.token
                            val info = TokenInputTokenState(
                                token = token,
                                cell = cell,
                                selected = selEnd - selStart == 1 && selStart == cell,
                                pending = token.status == TokenStatus.Pending,
                                unresolved = token.status == TokenStatus.Unresolved,
                                disabled = disabled,
                                readOnly = readOnly,
                            )
                            val tokenScope = remember(runtime, info, getTokenDescription) {
                                TokenScope(runtime, info, getTokenDescription?.invoke(token))
                            }
                            composeKey(index) { tokenScope.renderToken(info) }
                            cell += 1
                        }
                    }
                    index++
                }
            }
            if (ime && !disabled) ImeInput()
        }
    }

    /**
     * The invisible text field that lets the platform's input method type into the editor: it holds a zero-width
     * sentinel, hands every committed addition to the editor and reads the sentinel's removal as Backspace.
     */
    @Composable
    private fun ImeInput() {
        val state = rememberTextFieldState(IME_SENTINEL)
        LaunchedEffect(state) {
            snapshotFlow { state.text.toString() to (state.composition != null) }.collect {
                val text = state.text.toString()
                if (state.composition != null) {
                    runtime.composing = text.removePrefix(IME_SENTINEL).ifEmpty { null }
                    runtime.revision.bump()
                    return@collect
                }
                if (runtime.composing != null) {
                    runtime.composing = null
                    runtime.revision.bump()
                }
                if (text == IME_SENTINEL) return@collect
                state.setTextAndPlaceCursorAtEnd(IME_SENTINEL)
                if (!text.startsWith(IME_SENTINEL)) runtime.mutate { it.backspace() }
                commit(text.removePrefix(IME_SENTINEL))
            }
        }
        BasicTextField(
            state = state,
            modifier = Modifier.uiSlot("token-input-ime").agentHidden().size(1.dp).alpha(0f),
            readOnly = readOnly,
        )
    }

    /** Committed input method text: newlines act as Enter. */
    private fun commit(text: String) {
        text.split('\n').forEachIndexed { i, line ->
            if (i > 0) {
                val _ = enter(shift = false, mod = false)
            }
            if (line.isNotEmpty()) runtime.mutate { it.typeText(line, runtime.nowMs()) }
        }
    }

    @Composable
    private fun textDrop(): Modifier {
        if (dropText == null) return Modifier
        val read by rememberUpdatedState(dropText)
        val target = remember(runtime) {
            object : DragAndDropTarget {
                override fun onDrop(event: DragAndDropEvent): Boolean {
                    val text = read(event) ?: return false
                    runtime.focusEditor()
                    return runtime.mutate { it.drop(text) }
                }
            }
        }
        return Modifier.dragAndDropTarget(shouldStartDragAndDrop = { !disabled && !readOnly }, target = target)
    }

    private fun handleKey(event: KeyEvent): Boolean {
        // While an input method composes, its keys (Enter, Backspace, arrows) are its own.
        if (event.type != KeyEventType.KeyDown || runtime.composing != null) return false
        val core = runtime.core
        val mod = event.isCtrlPressed || event.isMetaPressed
        val shift = event.isShiftPressed
        if (mod) {
            return when (event.key) {
                Key.Z -> {
                    runtime.mutate { if (shift) it.redo() else it.undo() }
                    true
                }
                Key.Y -> {
                    runtime.mutate { it.redo() }
                    true
                }
                Key.A -> {
                    runtime.mutate { it.selectAll() }
                    true
                }
                Key.C -> {
                    core.copy().takeIf { it.isNotEmpty() }?.let(clipboard.write)
                    true
                }
                Key.X -> {
                    runtime.mutate { it.cut() }.takeIf { it.isNotEmpty() }?.let(clipboard.write)
                    true
                }
                Key.V -> {
                    clipboard.read()?.let { text -> runtime.mutate { it.paste(text) } }
                    true
                }
                Key.Enter, Key.NumPadEnter -> enter(shift, mod = true)
                Key.Backspace -> {
                    runtime.mutate { it.deleteWordBackward() }
                    true
                }
                Key.Delete -> {
                    runtime.mutate { it.deleteWordForward() }
                    true
                }
                else -> false
            }
        }
        return when (event.key) {
            Key.Backspace -> {
                if (event.isAltPressed) runtime.mutate { it.deleteWordBackward() } else runtime.mutate { it.backspace() }
                true
            }
            Key.Delete -> {
                if (event.isAltPressed) runtime.mutate { it.deleteWordForward() } else runtime.mutate { it.delete() }
                true
            }
            Key.DirectionLeft -> {
                runtime.mutate { it.moveCaret(-1, extend = shift) }
                true
            }
            Key.DirectionRight -> {
                runtime.mutate { it.moveCaret(1, extend = shift) }
                true
            }
            Key.MoveHome -> {
                runtime.mutate { if (shift) it.setSelection(it.selectionEnd, 0) else it.setSelection(0) }
                true
            }
            Key.MoveEnd -> {
                runtime.mutate { if (shift) it.setSelection(it.selectionStart, it.cellCount) else it.setSelection(it.cellCount) }
                true
            }
            Key.Enter, Key.NumPadEnter -> enter(shift, mod = false)
            else -> {
                // With an input method the characters arrive through its text field.
                if (ime || readOnly || event.isAltPressed) return false
                val ch = event.toKeyChord().key.singleOrNull() ?: return false
                runtime.mutate { it.typeText(ch.toString(), runtime.nowMs()) }
                true
            }
        }
    }

    private fun enter(shift: Boolean, mod: Boolean): Boolean {
        val action = runtime.mutate {
            it.onEnter(shift = shift, mod = mod, composing = false, menuOpen = runtime.menuOpen, insideForm = insideForm || form != null)
        }
        if (action == EnterAction.SubmitForm && form != null) {
            val _ = form.submit()
            return true
        }
        return action != EnterAction.SubmitForm && action != EnterAction.Ignored
    }
}

/** The tokens that are hidden from the agent: nothing it does here removes one. */
private fun TokenRuntime.hiddenTokens(): TokenInputValue = core.value.filter { it is TokenInputItem.Chip && agentHides(this, it.token.key) }

/** Replaces the value with text in [codec] syntax, so that an agent can write tokens too. */
private fun TokenRuntime.agentSet(values: List<String>, codec: TokenCodec): String? {
    val next = fromText(values.joinToString(", "), codec)
    if (next == core.value) return null
    // Replacing the text would drop a hidden token, which has no place in the new one.
    if (hiddenTokens().isNotEmpty()) return AgentRefusal.UNAVAILABLE
    return if (mutate { it.setValue(next) }) null else "refused"
}

/** What a text argument holds at most. */
private const val MAX_AGENT_TEXT = 10_000

/** The named actions of a token input. Text is read in the codec's syntax, as a paste is, so it may write tokens. */
private fun tokenActions(gate: AgentActionGate, runtime: TokenRuntime, codec: TokenCodec): List<AgentAction> {
    fun read(text: String): TokenInputValue = fromText(text, codec)
    fun replace(next: TokenInputValue): String? =
        agentChange(runtime.core.value == next) { runtime.mutate { it.setValue(next, TokenInputReason.Imperative) } }
    return listOf(
        // Replacing the text would drop a hidden token, which has no place in the new one.
        gate.action("setValue", agentTextArg("text", MAX_AGENT_TEXT), unnamedItems = true) {
            if (runtime.hiddenTokens().isEmpty()) replace(read(it.single())) else AgentRefusal.UNAVAILABLE
        },
        gate.action("insert", agentTextArg("text", MAX_AGENT_TEXT)) { values ->
            val text = values.single()
            if (text.isEmpty()) return@action AgentRefusal.ARGUMENTS
            // A selection may hold a hidden token, which the text would take the place of.
            if (runtime.core.selectionStart != runtime.core.selectionEnd && runtime.hiddenTokens().isNotEmpty()) return@action AgentRefusal.UNAVAILABLE
            // At the caret, in place of the selection.
            agentChange(isThere = false) { runtime.mutate { it.insert(read(text), TokenInputReason.Imperative) } }
        },
        gate.action("removeToken", AgentArg("item", item = true, rest = true)) { values ->
            val ids = runtime.core.value.mapNotNull { (it as? TokenInputItem.Chip)?.token?.key }
            withAgentItems(values, ids, disabled = { agentHides(runtime, it) }, multiple = true) { chosen ->
                // One change for each, as a person removes them: every one is reported with the token it takes.
                val all = chosen.all { id -> runtime.mutate { it.removeToken(id, TokenInputReason.Imperative) } }
                if (all) null else AgentRefusal.CANCELED
            }
        },
        gate.action("clear", unnamedItems = true) { replace(runtime.hiddenTokens()) },
    )
}

private const val IME_SENTINEL = "\u200B"

private data class TokenConfig(
    val deletion: TokenDeletion,
    val submitShortcut: SubmitShortcut,
    val copy: TokenCopy,
    val codec: TokenCodec,
    val historyLimit: Int,
    val groupDelay: Duration,
    val disabled: Boolean,
    val readOnly: Boolean,
    val hasSubmit: Boolean,
)

/** Details of a [TokenInput] change. */
public class TokenInputChangeDetails(
    reason: TokenInputReason,
    source: ChangeSource,
    /** What was inserted or removed. */
    public val change: TokenChange,
) : ChangeDetails<TokenInputReason>(reason, source)

/**
 * ui-sdk `TokenInput`: a rich text editor mixing plain text with atomic tokens (mentions, files...). The caret never
 * rests inside a token; Backspace/Delete follow [tokenDeletion] (`Whole`, `Select` then remove, `Revert` to text);
 * Enter submits (or inserts a newline per [submitShortcut]); Ctrl/Cmd+Z undoes, Shift+Ctrl/Cmd+Z or Ctrl+Y redoes;
 * copy/paste round-trip through [codec].
 *
 * [value] (controlled) / [defaultValue]; [onValueChange] reports `(value, change, details)` with a [TokenInputReason]
 * (callback first, cancelable); [onSubmit] runs on the submit shortcut; without it the shortcut submits a surrounding
 * `Form`. [menuOpen] lets an external suggestion menu claim Enter; [editorAdapter] connects a `TriggerMenu`.
 *
 * [ime] adds an invisible text field so soft keyboards and input methods can type; it is on by default on Android and
 * iOS, which need it. Without it text comes from key events only. [dropText] reads dragged text off a platform drag event and enables dropping it
 * into the editor (reason `Drop`).
 *
 * The root and every part that emits an element take a `render` that draws it with an element of the app (see
 * [PartRender]), and the part scopes carry the
 * [TokenInputApi] of this instance as `api`, for parts the app writes on them. The editor is behavior and is not
 * replaced; its tokens are.
 *
 * For agents the root declares the named actions `setValue(text)`, `insert(text)` (at the caret), `removeToken(item…)` and
 * `clear`, off until the app's policy lists them (`token-input.insert`). Text is read in [codec] syntax. The tokens that
 * can be removed by name are those drawn with `TokenInputToken`. The actions are refused while it is disabled or
 * read-only; changes report [TokenInputReason.Imperative] and `ChangeSource.Agent`. No action removes a token whose
 * `TokenInputToken` is hidden from the agent: `clear` keeps it, and `setValue`, which replaces everything, is refused.
 * The text an agent is told leaves such a token out.
 */
@Composable
public fun TokenInput(
    modifier: Modifier = Modifier,
    value: TokenInputValue? = null,
    defaultValue: TokenInputValue = emptyList(),
    onValueChange: ((TokenInputValue, TokenInputChangeDetails) -> Unit)? = null,
    onSubmit: ((TokenInputValue) -> Unit)? = null,
    submitShortcut: SubmitShortcut = SubmitShortcut.Enter,
    tokenDeletion: TokenDeletion = TokenDeletion.Whole,
    copy: TokenCopy = TokenCopy.Codec,
    codec: TokenCodec = TokenCodec.Default,
    historyLimit: Int = 100,
    historyGroupDelay: Duration = 500.milliseconds,
    getTokenDescription: ((Token) -> String?)? = null,
    menuOpen: Boolean = false,
    insideForm: Boolean = false,
    ime: Boolean = platformSoftKeyboard,
    dropText: ((DragAndDropEvent) -> String?)? = null,
    editorAdapter: TokenInputEditorAdapter? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<TokenInputApi>? = null,
    name: String? = null,
    render: PartRender<TokenInputState>? = null,
    content: @Composable TokenInputScope.(TokenInputState) -> Unit,
) {
    val runtime = remember { TokenRuntime() }
    runtime.reporter = rememberChangeReporter()
    val off = fieldDisabled(disabled)
    val isInvalid = fieldInvalid(invalid)
    runtime.reporter?.editable = { !off && !readOnly }
    val config = TokenConfig(tokenDeletion, submitShortcut, copy, codec, historyLimit, historyGroupDelay, off, readOnly, onSubmit != null)
    runtime.onChange = onValueChange?.let { callback ->
        { next, change, details ->
            val out = TokenInputChangeDetails(details.reason, details.source, change)
            callback(next, out)
            if (out.canceled) details.cancel()
        }
    }
    runtime.onSubmit = onSubmit
    runtime.menuOpen = menuOpen
    runtime.controlled = value != null
    runtime.scope = rememberCoroutineScope()
    runtime.keyboard = LocalSoftwareKeyboardController.current
    if (runtime.config != config) {
        val initial = if (runtime.config != null) runtime.core.value else value ?: defaultValue
        runtime.core = createTokenInput(
            initialValue = initial,
            tokenDeletion = tokenDeletion,
            submitShortcut = submitShortcut,
            copyMode = copy,
            codec = codec,
            historyLimit = historyLimit,
            groupDelay = historyGroupDelay,
            disabled = off,
            readOnly = readOnly,
            onSubmit = if (onSubmit != null) { v -> runtime.onSubmit?.invoke(v) } else null,
            onValueChange = { v, change, d ->
                if (!runtime.silent) {
                    val previous = runtime.core.value
                    runtime.onChange?.invoke(v, change, d)
                    if (!d.canceled) runtime.echo.report(v)
                    runtime.reporter?.reportRequest(v, previous, d, current = { runtime.core.value }, apply = { t -> runtime.mutate { it.restore(t) } })
                }
            },
        )
        runtime.config = config
    }
    if (value == null) {
        runtime.echo.release()
    } else if (runtime.echo.takes(value, runtime.core.value, restore = true)) {
        runtime.sync(value)
    }
    runtime.echo.Settle(runtime::sync)
    runtime.revision.read()
    controller?.AttachEffect(runtime.api)
    val form = LocalForm.current
    runtime.submit = { onSubmit?.invoke(runtime.core.value) ?: form?.let { val _ = it.submit() } }
    if (editorAdapter != null) {
        DisposableEffect(editorAdapter, runtime) {
            editorAdapter.runtime = runtime
            onDispose { if (editorAdapter.runtime === runtime) editorAdapter.runtime = null }
        }
    }
    FormControlEffect(
        values = {
            runtime.revision.read()
            listOf(runtime.core.text())
        },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            resetTarget(value != null, defaultValue, emptyList())?.let { d -> runtime.mutate { it.reset(d) } }
        },
        onRestore = { values ->
            val text = values.joinToString("")
            runtime.mutate { it.restore(fromText(text, codec)) }
        },
        focus = { runtime.focusEditor() },
    )
    val clipboard = rememberClipboardAccess()
    val scope = remember(runtime, off, readOnly, required, clipboard, insideForm, form, ime, dropText != null, getTokenDescription) {
        TokenInputScope(runtime, off, readOnly, required, clipboard, insideForm, form, ime, dropText, getTokenDescription)
    }
    val core = runtime.core
    val info = TokenInputState(core.value, core.label(), core.empty, off, readOnly, required, runtime.focused, isInvalid)
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    val actions = remember(runtime, gate, codec) { tokenActions(gate, runtime, codec) }
    PartElement(
        render = render,
        state = info,
        library = modifier,
        wiring = Modifier
            .uiSlot("token-input")
            .agentPart(set = { values -> runtime.agentSet(values, codec) })
            .agentValue { toLabel(info.value - runtime.hiddenTokens().toSet()) }
            .agentActions(actions),
        content = { scope.content(info) },
    )
}
