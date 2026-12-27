package com.mikepenz.uisdk.components.otpinput

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import com.mikepenz.uisdk.components.common.ControlledEcho
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.oneTimeCodeImeOptions
import com.mikepenz.uisdk.components.common.reportRequest
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.LocalForm
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.components.form.tryFocus
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.compose.change.Revision
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.otp.OtpInputMachine
import com.mikepenz.uisdk.core.otp.OtpInputReason
import com.mikepenz.uisdk.core.otp.OtpPattern
import com.mikepenz.uisdk.core.otp.OtpSlot
import com.mikepenz.uisdk.core.otp.createOtpInput

/** State of the [OtpInput] root and its group: the [value], the [slots], [focused], [complete] and [disabled]. */
public data class OtpInputState(
    val value: String,
    val slots: List<OtpSlot>,
    val focused: Boolean,
    val complete: Boolean,
    val disabled: Boolean,
    val invalid: Boolean = false,
) {
    /** At least one character was entered (`data-filled`). */
    val filled: Boolean get() = value.isNotEmpty()
}

/** State of one [OtpInputScope.OtpInputSlot]: its [slot] (`char`, `active`, `hasFakeCaret`) and the flags. */
public data class OtpInputSlotState(val slot: OtpSlot, val focused: Boolean, val disabled: Boolean) {
    /** The slot holds a character (`data-filled`). */
    val filled: Boolean get() = slot.char != null
}

/** Imperative API of an [OtpInput] (ui-sdk `createOTPInputController`). Write methods return `false` when canceled. */
@Stable
public class OtpInputApi internal constructor(private val runtime: OtpRuntime) {
    /** The current code. */
    public val value: String get() = runtime.core.value

    /** Sets the code (filtered and truncated like typing), reporting [reason]; fires the commit when full. */
    public fun setValue(value: String, reason: OtpInputReason = OtpInputReason.Imperative): Boolean =
        runtime.mutate { it.setValue(value, reason) }

    /** Empties the code, reporting [reason]. */
    public fun clear(reason: OtpInputReason = OtpInputReason.Imperative): Boolean = runtime.mutate { it.clear(reason) }

    /** Focuses the input. */
    public fun focus() {
        try {
            runtime.requester.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }
}

/** Creates the controller handed to an [OtpInput]. */
@Composable
public fun rememberOtpInputController(): Controller<OtpInputApi> = rememberController()

@Stable
internal class OtpRuntime {
    var invalid: Boolean = false
    val revision: Revision = Revision()
    lateinit var core: OtpInputMachine
    var config: Any? = null
    val text: TextFieldState = TextFieldState()
    val guard: BooleanArray = BooleanArray(1)
    val requester: FocusRequester = FocusRequester()
    var reporter: ChangeReporter? = null
    val echo: ControlledEcho<String> = ControlledEcho()
    var onChange: ((String, ChangeDetails<OtpInputReason>) -> Unit)? = null
    var onCommit: ((String, ChangeDetails<OtpInputReason>) -> Unit)? = null
    val api: OtpInputApi = OtpInputApi(this)

    fun <T> mutate(block: (OtpInputMachine) -> T): T {
        val result = block(core)
        pushText()
        revision.bump()
        return result
    }

    /** Shows the owner's code (controlled), already filtered. */
    fun sync(value: String) {
        if (core.value == value) return
        core.syncValue(value)
        revision.bump()
    }

    /** Makes the hidden text field show the core's code and selection. */
    fun pushText() {
        guard[0] = true
        try {
            if (text.text.toString() != core.value) {
                text.edit { replace(0, length, core.value) }
            }
            val wanted = TextRange(core.selectionStart, core.selectionEnd)
            if (text.selection != wanted) text.edit { selection = wanted }
        } finally {
            guard[0] = false
        }
    }
}

/** Parts of an [OtpInput]. */
@UiPartScope
public class OtpInputScope internal constructor(private val runtime: OtpRuntime, private val disabled: Boolean) {
    /** The imperative API of this input, the one its `controller` gets. */
    public val api: OtpInputApi get() = runtime.api

    /** `OtpInputGroup`: lays out a run of slots; presentation only (hidden from assistive technology). */
    @Composable
    public fun OtpInputGroup(
        modifier: Modifier = Modifier,
        render: PartRender<OtpInputState>? = null,
        content: @Composable (OtpInputState) -> Unit,
    ) {
        runtime.revision.read()
        val info = runtime.info(disabled)
        PartElement(
            render = withheld(render),
            state = info,
            library = modifier,
            wiring = Modifier.uiSlot("otp-input-group").clearAndSetSemantics { uiSlot = "otp-input-group" },
            content = { content(info) },
        )
    }

    /**
     * `OtpInputSlot` number [index]: displays one character. Pressing a filled slot selects it so typing replaces it;
     * an empty slot puts the caret at the end of the code.
     */
    @Composable
    public fun OtpInputSlot(
        index: Int,
        modifier: Modifier = Modifier,
        render: PartRender<OtpInputSlotState>? = null,
        content: @Composable (OtpInputSlotState) -> Unit,
    ) {
        runtime.revision.read()
        val slot = runtime.core.slots.getOrElse(index) { OtpSlot(index, null, false, false) }
        val info = OtpInputSlotState(slot, runtime.core.focused, disabled)
        PartElement(
            render = withheld(render),
            state = info,
            library = modifier,
            wiring = Modifier
                .uiSlot("otp-input-slot")
                .pointerInput(runtime, disabled) {
                    detectTapGestures {
                        if (disabled) return@detectTapGestures
                        runtime.mutate { it.selectSlot(index) }
                        try {
                            runtime.requester.requestFocus()
                        } catch (_: IllegalStateException) {
                            // Not composed.
                        }
                    }
                }
                .clearAndSetSemantics { uiSlot = "otp-input-slot" },
            content = { content(info) },
        )
    }

    /** `OtpInputSeparator`: a visual divider between groups; hidden from assistive technology. */
    @Composable
    public fun OtpInputSeparator(
        modifier: Modifier = Modifier,
        render: PartRender<OtpInputState>? = null,
        content: @Composable (OtpInputState) -> Unit = {},
    ) {
        runtime.revision.read()
        val info = runtime.info(disabled)
        PartElement(
            render = render,
            state = info,
            library = modifier,
            wiring = Modifier.uiSlot("otp-input-separator").clearAndSetSemantics { uiSlot = "otp-input-separator" },
            content = { content(info) },
        )
    }
}

/** The code is drawn by the app's element here: whatever it draws is withheld from an agent. */
private fun <S> withheld(render: PartRender<S>?): PartRender<S>? =
    render?.let { own -> { wiring, state, content -> AgentScope(secret = true) { own(wiring, state, content) } } }

private fun OtpRuntime.info(disabled: Boolean): OtpInputState =
    OtpInputState(core.value, core.slots, core.focused, core.complete, disabled, invalid)

private data class OtpConfig(val maxLength: Int, val pattern: OtpPattern, val disabled: Boolean, val readOnly: Boolean)

/**
 * ui-sdk `OTPInput`: a one-time-code field. A single text field (focusable, one a11y node holding the whole code)
 * with [maxLength] visual slots. The field asks for one-time-code autofill (`ContentType.SmsOtpCode`; on iOS also the
 * keyboard's content type). Characters outside [pattern] are dropped when typed, pasted or autofilled; pasted
 * separators vanish (`123-456` fills six slots); typing into a full code is ignored; undo/redo work.
 * [onValueChange] reports `(code, details)` with an [OtpInputReason] (callback first, cancelable); [onValueCommit] fires
 * when a change fills every slot (not on deletes, undo, redo).
 *
 * @param value controlled code, otherwise [defaultValue] seeds it.
 *
 * The root and every part that emits an element take a `render` that draws it with an element of the app (see
 * [PartRender]), and the part scope carries the
 * [OtpInputApi] of this instance as `api`. What a `render` of [OtpInputScope.OtpInputGroup] or
 * [OtpInputScope.OtpInputSlot] draws is withheld from an agent. A `render` of the root calls `content`: the field the
 * code is typed into is part of it.
 */
@Composable
public fun OtpInput(
    modifier: Modifier = Modifier,
    value: String? = null,
    defaultValue: String = "",
    onValueChange: ((String, ChangeDetails<OtpInputReason>) -> Unit)? = null,
    onValueCommit: ((String, ChangeDetails<OtpInputReason>) -> Unit)? = null,
    maxLength: Int = 6,
    pattern: OtpPattern = OtpPattern.Digits,
    keyboardType: KeyboardType = KeyboardType.NumberPassword,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<OtpInputApi>? = null,
    name: String? = null,
    render: PartRender<OtpInputState>? = null,
    content: @Composable OtpInputScope.(OtpInputState) -> Unit,
) {
    val runtime = remember { OtpRuntime() }
    runtime.invalid = fieldInvalid(invalid)
    // A one-time code is a secret.
    runtime.reporter = rememberChangeReporter(redacted = true)
    val off = fieldDisabled(disabled)
    runtime.reporter?.editable = { !off && !readOnly }
    val config = OtpConfig(maxLength, pattern, off, readOnly)
    runtime.onChange = onValueChange
    runtime.onCommit = onValueCommit
    if (runtime.config != config) {
        val initial = if (runtime.config != null) runtime.core.value else value ?: defaultValue
        runtime.core = createOtpInput(
            maxLength = maxLength,
            pattern = pattern,
            initialValue = initial,
            disabled = off,
            readOnly = readOnly,
            onValueChange = { v, d ->
                val previous = runtime.core.value
                runtime.onChange?.invoke(v, d)
                if (!d.canceled) runtime.echo.report(v)
                runtime.reporter?.reportRequest(v, previous, d, current = { runtime.core.value }, apply = { t -> runtime.mutate { it.restore(t) } })
            },
            onValueCommit = { v, d -> runtime.onCommit?.invoke(v, d) },
        )
        runtime.config = config
        runtime.pushText()
    }
    if (value == null) {
        runtime.echo.release()
    } else {
        val owned = runtime.core.filter(value)
        if (runtime.echo.takes(owned, runtime.core.value, restore = true)) runtime.sync(owned)
    }
    runtime.echo.Settle(runtime::sync)
    runtime.revision.read()
    SideEffect { runtime.pushText() }
    controller?.AttachEffect(runtime.api)
    val form = LocalForm.current
    FormControlEffect(
        values = {
            runtime.revision.read()
            listOf(runtime.core.value)
        },
        name = name,
        disabled = off,
        required = required,
        // A code that is not complete is no code.
        missing = {
            runtime.revision.read()
            !runtime.core.complete
        },
        onReset = { resetTarget(value != null, defaultValue, "")?.let { d -> runtime.mutate { it.reset(d) } } },
        onRestore = { values -> runtime.mutate { it.restore(values.joinToString("")) } },
        focus = { runtime.requester.tryFocus() },
    )
    val scope = remember(runtime, off) { OtpInputScope(runtime, off) }
    val interaction = rememberInteractionState(disabled = off, isTextInput = true)
    val transformation = remember(runtime) {
        InputTransformation {
            if (runtime.guard[0]) return@InputTransformation
            val before = originalText.toString()
            val after = asCharSequence().toString()
            if (before == after) {
                runtime.core.select(selection.start, selection.end)
                runtime.revision.bump()
                return@InputTransformation
            }
            var prefix = 0
            while (prefix < before.length && prefix < after.length && before[prefix] == after[prefix]) prefix++
            var suffix = 0
            while (suffix < before.length - prefix &&
                suffix < after.length - prefix &&
                before[before.length - 1 - suffix] == after[after.length - 1 - suffix]
            ) {
                suffix++
            }
            val removedEnd = before.length - suffix
            val inserted = after.substring(prefix, after.length - suffix)
            runtime.core.select(prefix, removedEnd)
            val core = runtime.core
            when {
                inserted.isEmpty() -> core.input(after)
                inserted.length == 1 -> core.type(inserted)
                prefix == 0 && removedEnd == before.length && before.isNotEmpty() -> core.input(after)
                else -> core.paste(inserted)
            }
            replace(0, length, core.value)
            selection = TextRange(core.selectionStart, core.selectionEnd)
            runtime.revision.bump()
        }
    }
    val info = runtime.info(off)
    // The hidden field takes the size of what the parts draw.
    val inner: @Composable BoxScope.() -> Unit = {
        BasicTextField(
            state = runtime.text,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = 0f }
                .uiSlot("otp-input")
                .interactionTracking(interaction, isTextInput = true, focusable = false)
                .focusRequester(runtime.requester)
                .semantics { contentType = ContentType.SmsOtpCode }
                .fieldControl(disabled = off, required = required, invalid = runtime.invalid)
                .onFocusChanged {
                    runtime.core.setFocused(it.isFocused)
                    runtime.revision.bump()
                }
                .onPreviewKeyEvent { event ->
                    val mod = event.isCtrlPressed || event.isMetaPressed
                    if (form != null && !mod && event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                        val _ = form.submit()
                        return@onPreviewKeyEvent true
                    }
                    if (event.type != KeyEventType.KeyDown || !mod) return@onPreviewKeyEvent false
                    when {
                        event.key == Key.Z && event.isShiftPressed -> runtime.mutate { it.redo() }.let { true }
                        event.key == Key.Z -> runtime.mutate { it.undo() }.let { true }
                        event.key == Key.Y -> runtime.mutate { it.redo() }.let { true }
                        else -> false
                    }
                },
            enabled = !off,
            readOnly = readOnly,
            inputTransformation = transformation,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, autoCorrectEnabled = false, platformImeOptions = oneTimeCodeImeOptions),
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(Color.Unspecified),
        )
        scope.content(info)
    }
    PartElement(
        render = render,
        state = info,
        library = modifier,
        wiring = Modifier.uiSlot("otp-input-container"),
        content = { Box { inner() } },
        element = { wired, _ -> Box(wired) { inner() } },
    )
}
