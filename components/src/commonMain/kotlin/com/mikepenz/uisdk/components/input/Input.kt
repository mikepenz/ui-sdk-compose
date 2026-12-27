package com.mikepenz.uisdk.components.input

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.then
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartElement
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.UiTextBinding
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.LocalForm
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.components.form.tryFocus
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.isPrimaryModifier
import com.mikepenz.uisdk.compose.platform.LocalIsApple
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.token.SubmitShortcut

/** State of an [Input]: [filled] (has text), the flags and the pointer/keyboard [interaction] state. */
public data class InputState(
    val filled: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val invalid: Boolean,
    val interaction: InteractionState,
)

/** State of an [InputGroup], taken from its [Input]; all `false` without one. */
public data class InputGroupState(val filled: Boolean, val disabled: Boolean, val readOnly: Boolean)

/** Imperative API of an [Input] (ui-sdk `createInputController`). Write methods return `false` when canceled. */
@Stable
public class InputApi internal constructor(private val entry: TextEntry, private val focus: FocusRequester) {
    /** The current text. */
    public val value: String get() = entry.text

    /** Replaces the text, reporting [reason]. */
    public fun setValue(value: String, reason: InputReason = InputReason.Imperative): Boolean = entry.set(value, reason)

    /** Empties the field, reporting [reason]. */
    public fun clear(reason: InputReason = InputReason.Imperative): Boolean = entry.set("", reason)

    /** Focuses the field. */
    public fun focus() {
        try {
            focus.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }
}

/** Creates the controller handed to an [Input]. */
@Composable
public fun rememberInputController(): Controller<InputApi> = rememberController()

@Stable
internal class InputGroupContext {
    var entry: TextEntry? by mutableStateOf(null)
    var requester: FocusRequester? = null
    var state: InputState? by mutableStateOf(null)
}

internal val LocalInputGroup: ProvidableCompositionLocal<InputGroupContext?> = staticCompositionLocalOf { null }

/** Parts of an [InputGroup]. */
@UiPartScope
public class InputGroupScope internal constructor(private val context: InputGroupContext) {
    /**
     * `InputClear`: a button that empties the group's [Input] (reason `ClearPress`) and keeps focus in it. Its state is
     * the input's. Composed only while there is text to clear: not while the input is empty, disabled or read-only.
     */
    @Composable
    public fun InputClear(
        modifier: Modifier = Modifier,
        render: PartRender<InputState>? = null,
        content: @Composable (InputState) -> Unit,
    ) {
        val state = context.state ?: InputState(false, false, false, false, false, InteractionState())
        if (!state.filled || state.disabled || state.readOnly) return
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("input-clear")
                .uiPress(enabled = true) {
                    context.entry?.clear()
                    context.requester?.let { r ->
                        try {
                            r.requestFocus()
                        } catch (_: IllegalStateException) {
                            // Not composed.
                        }
                    }
                }
                .semantics { role = Role.Button },
            content = { content(state) },
        )
    }
}

/**
 * ui-sdk `InputGroup`: wraps an [Input] with text and buttons around it; pressing the group's own area focuses the
 * input. [render] draws the group's element.
 */
@Composable
public fun InputGroup(
    modifier: Modifier = Modifier,
    render: PartRender<InputGroupState>? = null,
    content: @Composable InputGroupScope.(InputGroupState) -> Unit,
) {
    val context = remember { InputGroupContext() }
    val scope = remember(context) { InputGroupScope(context) }
    val input = context.state
    val groupState = InputGroupState(input?.filled == true, input?.disabled == true, input?.readOnly == true)
    CompositionLocalProvider(LocalInputGroup provides context) {
        PartElement(
            render = render,
            state = groupState,
            library = modifier,
            wiring = Modifier
                .uiSlot("input-group")
                .pointerInput(context) {
                    detectTapGestures {
                        context.requester?.let {
                            try {
                                it.requestFocus()
                            } catch (_: IllegalStateException) {
                                // Not composed.
                            }
                        }
                    }
                },
            content = { scope.content(groupState) },
        )
    }
}

/**
 * Shared implementation of the text-entry parts ([Input], password and search fields): a `BasicTextField` over [entry] with
 * interaction tracking, field wiring, group registration and Escape-to-clear. [modifier] is the caller's, [wiring]
 * what a part built on this adds in front of the field's own; [render] draws the field instead.
 */
@Composable
internal fun TextEntryField(
    slot: String,
    entry: TextEntry,
    modifier: Modifier,
    disabled: Boolean,
    readOnly: Boolean,
    required: Boolean,
    invalid: Boolean,
    lineLimits: TextFieldLineLimits,
    keyboardOptions: KeyboardOptions,
    onKeyboardAction: KeyboardActionHandler?,
    outputTransformation: OutputTransformation?,
    inputTransformation: InputTransformation?,
    textStyle: TextStyle,
    cursorBrush: Brush,
    clearOnEscape: Boolean,
    controller: Controller<InputApi>?,
    extraKeys: Modifier = Modifier,
    name: String? = null,
    defaultValue: String = "",
    onFormSubmit: () -> Unit = {},
    onFormReset: () -> Unit = {},
    wiring: Modifier = Modifier,
    render: TextPartRender? = null,
    decorationBox: @Composable (inner: @Composable () -> Unit, state: InputState) -> Unit,
) {
    val off = fieldDisabled(disabled)
    val isInvalid = fieldInvalid(invalid)
    val requester = remember { FocusRequester() }
    val interaction = rememberInteractionState(disabled = off, isTextInput = true)
    val state = InputState(entry.filled, off, readOnly, required, isInvalid, interaction.value)
    controller?.AttachEffect(remember(entry, requester) { InputApi(entry, requester) })
    FormControlEffect(
        values = { listOf(entry.text) },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            resetTarget(entry.controlled, defaultValue, "")?.let { entry.set(it, InputReason.Reset) }
            onFormReset()
        },
        onRestore = { entry.set(it.joinToString(), InputReason.Restore) },
        onSubmit = onFormSubmit,
        focus = { requester.tryFocus() },
    )
    val group = LocalInputGroup.current
    if (group != null) {
        group.entry = entry
        group.requester = requester
        // After composition: a write to state made in the same pass as its creation invalidates nobody.
        SideEffect { group.state = state }
    }
    // The caller's filter runs first: the owner is told the text the field shows, never one the filter refuses.
    val combined = inputTransformation?.then(entry.transformation) ?: entry.transformation
    val field = UiTextBinding(
        state = entry.state,
        disabled = off,
        readOnly = readOnly,
        inputTransformation = combined,
        outputTransformation = outputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = lineLimits,
    )
    TextPartElement(
        render = render,
        field = field,
        library = modifier,
        wiring = wiring
            .uiSlot(slot)
            .interactionTracking(interaction, isTextInput = true, focusable = false)
            .focusRequester(requester)
            .fieldControl(disabled = off, required = required, invalid = isInvalid)
            .onPreviewKeyEvent { event ->
                if (clearOnEscape && event.type == KeyEventType.KeyDown && event.key == Key.Escape && entry.filled && !off && !readOnly) {
                    entry.clear()
                    true
                } else {
                    false
                }
            }
            .then(extraKeys),
    ) { wired ->
        BasicTextField(
            state = field.state,
            modifier = wired,
            enabled = !field.disabled,
            readOnly = field.readOnly,
            inputTransformation = field.inputTransformation,
            textStyle = textStyle,
            keyboardOptions = field.keyboardOptions,
            onKeyboardAction = field.onKeyboardAction,
            lineLimits = field.lineLimits,
            cursorBrush = cursorBrush,
            outputTransformation = field.outputTransformation,
            decorator = TextFieldDecorator { inner -> decorationBox(inner, state) },
        )
    }
}

/** Calls [onSubmit] when Enter is pressed (the hardware-keyboard equivalent of the IME action). */
internal fun Modifier.submitOnEnter(onSubmit: (() -> Unit)?): Modifier =
    if (onSubmit == null) {
        this
    } else {
        onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                onSubmit()
                true
            } else {
                false
            }
        }
    }

/**
 * ui-sdk `Input` and, with [multiline], `Textarea`: a text field on `BasicTextField`. [value] makes it controlled,
 * [defaultValue] seeds it; [onValueChange] reports `(text, details)` with an [InputReason] (callback first, cancelable).
 * [inputTransformation] runs on typed text before [onValueChange], which reports what it let through. [decorationBox]
 * wraps the inner text field with the app's design; the default draws only the text field itself. [render] draws the
 * whole field as an element of the app (see [TextPartRender]); [textStyle], [cursorBrush] and [decorationBox] are not
 * used then.
 *
 * One line (the default): Escape empties a filled field (`ClearPress`); [onSubmit] runs on the keyboard action (Enter),
 * and without it Enter submits a surrounding `Form`.
 *
 * [multiline]: [rows] is the visible line count; with [autoResize] the field grows up to [maxRows] with its content.
 * With [submitShortcut] `Enter`, Enter calls [onSubmit] and Shift+Enter inserts a newline; with `ModEnter`, Cmd/Ctrl+Enter
 * (Cmd on Apple platforms, see `LocalIsApple`) submits and Enter inserts a newline. Without [onSubmit] the shortcut
 * submits a surrounding `Form`; with neither, or without a [submitShortcut], Enter always inserts a newline and Escape
 * keeps the text. [rows], [autoResize], [maxRows] and [submitShortcut] apply to a multiline field only.
 *
 * For agents it declares the named actions `setValue(text)` (one line of at most 2000 characters; when [multiline], lines
 * and tabs, at most 10000) and `clear`, off until the app's policy lists them (`input.setValue`). They are refused while
 * it is disabled or read-only, and where [inputTransformation] would not let the text be typed as it is; changes report
 * [InputReason.Imperative] and `ChangeSource.Agent`.
 *
 * With a password keyboard type (`Password`, `NumberPassword`) it is a password field: it has the `password` semantics,
 * its text is redacted for agents, what a [render] draws included, and in observed changes, and it declares no actions.
 */
@Composable
public fun Input(
    modifier: Modifier = Modifier,
    value: String? = null,
    defaultValue: String = "",
    onValueChange: ((String, ChangeDetails<InputReason>) -> Unit)? = null,
    multiline: Boolean = false,
    rows: Int = 3,
    autoResize: Boolean = false,
    maxRows: Int? = null,
    submitShortcut: SubmitShortcut? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onSubmit: ((String) -> Unit)? = null,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    textStyle: TextStyle = TextStyle.Default,
    cursorBrush: Brush = SolidColor(Color.Black),
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<InputApi>? = null,
    name: String? = null,
    render: TextPartRender? = null,
    decorationBox: @Composable (inner: @Composable () -> Unit, state: InputState) -> Unit = { inner, _ -> inner() },
) {
    val secret = keyboardOptions.keyboardType == KeyboardType.Password || keyboardOptions.keyboardType == KeyboardType.NumberPassword
    val entry = rememberObservedTextEntry(value, defaultValue, onValueChange, redacted = secret)
    entry.reporter.editable = { !disabled && !readOnly }
    // Inside a Form, Enter in a field without its own handler submits the form (implicit submission).
    val form = LocalForm.current
    val submit: (() -> Unit)? = onSubmit?.let { callback -> { callback(entry.text) } } ?: form?.let { f -> { val _ = f.submit() } }
    val isApple = LocalIsApple.current
    val gate = rememberAgentActionGate(disabled = fieldDisabled(disabled), readOnly = readOnly)
    val filter by rememberUpdatedState(inputTransformation)
    val actions = remember(entry, gate, multiline) {
        val arg = if (multiline) agentTextArg("text", maxLength = 10_000) else agentLineArg("text", maxLength = 2000)
        textActions(gate, entry, arg) { filter }
    }
    TextEntryField(
        slot = "input",
        entry = entry,
        modifier = modifier,
        disabled = disabled,
        readOnly = readOnly,
        required = required,
        invalid = invalid,
        lineLimits = if (multiline) {
            TextFieldLineLimits.MultiLine(
                minHeightInLines = rows,
                maxHeightInLines = if (autoResize) (maxRows ?: Int.MAX_VALUE).coerceAtLeast(rows) else rows,
            )
        } else {
            TextFieldLineLimits.SingleLine
        },
        keyboardOptions = keyboardOptions,
        onKeyboardAction = submit?.takeUnless { multiline }?.let { handler -> KeyboardActionHandler { handler() } },
        outputTransformation = outputTransformation,
        inputTransformation = inputTransformation,
        textStyle = textStyle,
        cursorBrush = cursorBrush,
        clearOnEscape = !multiline,
        controller = controller,
        extraKeys = if (multiline) {
            Modifier.submitOnShortcut(submitShortcut, isApple, composing = { entry.state.composition != null }, submit)
        } else {
            Modifier.submitOnEnter(submit)
        },
        name = name,
        defaultValue = defaultValue,
        // A password: an agent is not told its text and gets no action. The keyboard type alone does not say so.
        wiring = if (secret) Modifier.semantics { password() } else Modifier.agentActions(actions),
        render = render?.let { own -> { wiring, field -> AgentScope(secret = secret) { own(wiring, field) } } },
        decorationBox = decorationBox,
    )
}

/** The submit keys of a multiline field. */
private fun Modifier.submitOnShortcut(
    shortcut: SubmitShortcut?,
    isApple: Boolean,
    composing: () -> Boolean,
    onSubmit: (() -> Unit)?,
): Modifier =
    if (shortcut == null || onSubmit == null) {
        this
    } else {
        onPreviewKeyEvent { event ->
            // Enter while an input method composes belongs to the input method (`isComposing`).
            if (composing()) return@onPreviewKeyEvent false
            if (event.type != KeyEventType.KeyDown || (event.key != Key.Enter && event.key != Key.NumPadEnter)) return@onPreviewKeyEvent false
            val submits = when (shortcut) {
                SubmitShortcut.Enter -> !event.isShiftPressed && !event.isPrimaryModifier(isApple)
                SubmitShortcut.ModEnter -> event.isPrimaryModifier(isApple)
            }
            if (submits) onSubmit()
            submits
        }
    }
