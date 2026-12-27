package com.mikepenz.uisdk.components.passwordinput

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.LocalForm
import com.mikepenz.uisdk.components.form.tryFocus
import com.mikepenz.uisdk.components.input.InputReason
import com.mikepenz.uisdk.components.input.InputState
import com.mikepenz.uisdk.components.input.TextEntry
import com.mikepenz.uisdk.components.input.TextEntryField
import com.mikepenz.uisdk.components.input.rememberObservedTextEntry
import com.mikepenz.uisdk.components.input.submitOnEnter
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller

/** Why the visibility of a password field changed. */
public enum class PasswordInputVisibleReason { TogglePress, FormSubmit, Reset, PageHide, Imperative }

/** What browsers and password managers fill into a [PasswordInput] (ui-sdk `autoComplete`). */
public enum class PasswordAutoComplete {
    /** `"current-password"`: signing in. */
    CurrentPassword,

    /** `"new-password"`: signing up or changing it. */
    NewPassword,

    /** `"off"`: nothing. */
    Off,
}

/** State of the [PasswordInput] parts; [capsLock] is on while the focused field sees Caps Lock typing. */
public data class PasswordInputState(
    val visible: Boolean,
    val filled: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val capsLock: Boolean = false,
    val invalid: Boolean = false,
)

/** Imperative API of a [PasswordInput] (ui-sdk `createPasswordInputController`). */
@Stable
public class PasswordInputApi internal constructor(
    private val entry: TextEntry,
    private val visible: ControllableState<Boolean, PasswordInputVisibleReason>,
    private val focus: FocusRequester,
) {
    /** The current text. */
    public val value: String get() = entry.text

    /** Replaces the text, reporting [reason]. */
    public fun setValue(value: String, reason: InputReason = InputReason.Imperative): Boolean = entry.set(value, reason)

    /** Empties the field, reporting [reason]. */
    public fun clear(reason: InputReason = InputReason.Imperative): Boolean = entry.set("", reason)

    /** Whether the text is shown. */
    public val isVisible: Boolean get() = visible.value

    /** Shows or hides the text with [reason] (e.g. `FormSubmit` or `PageHide` from the host). */
    public fun setVisible(show: Boolean, reason: PasswordInputVisibleReason = PasswordInputVisibleReason.Imperative): Boolean =
        visible.change(show, reason, ChangeSource.Programmatic)

    /** Shows the text when hidden and hides it when shown; returns `false` when canceled. */
    public fun toggleVisible(reason: PasswordInputVisibleReason = PasswordInputVisibleReason.Imperative): Boolean =
        setVisible(!visible.value, reason)

    /** Focuses the field. */
    public fun focus() {
        try {
            focus.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }
}

/** Creates the controller handed to a [PasswordInput]. */
@Composable
public fun rememberPasswordInputController(): Controller<PasswordInputApi> = rememberController()

private val MaskTransformation = OutputTransformation {
    for (i in 0 until length) replace(i, i + 1, "\u2022")
}

@Stable
internal class PasswordRuntime(val entry: TextEntry, val visible: ControllableState<Boolean, PasswordInputVisibleReason>) {
    var disabled: Boolean = false
    var readOnly: Boolean = false
    var required: Boolean = false
    var invalid: Boolean = false
    var name: String? = null
    var capsLock: Boolean by mutableStateOf(false)
    var autoComplete: PasswordAutoComplete = PasswordAutoComplete.CurrentPassword
    var defaultValue: String = ""
    val requester: FocusRequester = FocusRequester()
    val api: PasswordInputApi = PasswordInputApi(entry, visible, requester)

    fun state(): PasswordInputState =
        PasswordInputState(visible.value, entry.filled, disabled, readOnly, required, capsLock, invalid)

    /**
     * Common code has no lock-key state, so Caps Lock is read off the key events: its own key toggles it, and a typed
     * letter whose case does not match Shift settles it. Soft keyboards send no such events.
     */
    fun observeCapsLock(event: KeyEvent) {
        if (event.type != KeyEventType.KeyDown) return
        if (event.key == Key.CapsLock) {
            capsLock = !capsLock
            return
        }
        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return
        val typed = event.utf16CodePoint.takeIf { it in 1..Char.MAX_VALUE.code }?.toChar() ?: return
        if (typed.uppercaseChar() == typed.lowercaseChar()) return
        capsLock = typed.isUpperCase() != event.isShiftPressed
    }
}

/** Parts of a [PasswordInput]. */
@UiPartScope
public class PasswordInputScope internal constructor(private val runtime: PasswordRuntime) {
    /** The imperative API of this input, the one its `controller` gets. */
    public val api: PasswordInputApi get() = runtime.api

    /** `PasswordInputControl`: the text field; masked unless visible. Enter calls [onSubmit], never the toggle. */
    @Composable
    public fun PasswordInputControl(
        modifier: Modifier = Modifier,
        onSubmit: ((String) -> Unit)? = null,
        inputTransformation: InputTransformation? = null,
        textStyle: TextStyle = TextStyle.Default,
        cursorBrush: Brush = SolidColor(Color.Black),
        render: TextPartRender? = null,
        decorationBox: @Composable (inner: @Composable () -> Unit, state: InputState) -> Unit = { inner, _ -> inner() },
    ) {
        val masked = if (runtime.visible.value) null else MaskTransformation
        val form = LocalForm.current
        val submit: (() -> Unit)? =
            onSubmit?.let { callback -> { callback(runtime.entry.text) } } ?: form?.let { f -> { val _ = f.submit() } }
        // The password is drawn by the app's element here: whatever it draws is withheld from an agent.
        val own: TextPartRender? = render?.let { r -> { wiring, field -> AgentScope(secret = true) { r(wiring, field) } } }
        TextEntryField(
            slot = "password-input-control",
            entry = runtime.entry,
            modifier = modifier,
            render = own,
            wiring = Modifier
                .focusRequester(runtime.requester)
                .onFocusChanged { if (!it.isFocused) runtime.capsLock = false }
                .onPreviewKeyEvent {
                    runtime.observeCapsLock(it)
                    false
                }
                .semantics {
                    when (runtime.autoComplete) {
                        PasswordAutoComplete.CurrentPassword -> contentType = ContentType.Password
                        PasswordAutoComplete.NewPassword -> contentType = ContentType.NewPassword
                        PasswordAutoComplete.Off -> Unit
                    }
                },
            disabled = runtime.disabled,
            readOnly = runtime.readOnly,
            required = runtime.required,
            invalid = runtime.invalid,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            onKeyboardAction = submit?.let { handler -> KeyboardActionHandler { handler() } },
            outputTransformation = masked,
            inputTransformation = inputTransformation,
            textStyle = textStyle,
            cursorBrush = cursorBrush,
            clearOnEscape = false,
            controller = null,
            extraKeys = Modifier.submitOnEnter(submit),
            name = runtime.name,
            defaultValue = runtime.defaultValue,
            // Submitting or resetting the form hides the password again.
            onFormSubmit = { runtime.visible.change(false, PasswordInputVisibleReason.FormSubmit, ChangeSource.Programmatic) },
            onFormReset = { runtime.visible.change(false, PasswordInputVisibleReason.Reset, ChangeSource.Programmatic) },
            decorationBox = decorationBox,
        )
    }

    /** `PasswordInputToggle`: a button (`aria-pressed`) that shows or hides the text; Enter/Space press it. */
    @Composable
    public fun PasswordInputToggle(
        modifier: Modifier = Modifier,
        render: PartRender<PasswordInputState>? = null,
        content: @Composable (PasswordInputState) -> Unit,
    ) {
        val state = runtime.state()
        val off = state.disabled
        val interaction = rememberInteractionState(disabled = off)
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("password-input-toggle")
                .interactionTracking(interaction, focusable = false)
                .uiPress(enabled = !off) { source ->
                    runtime.visible.change(!runtime.visible.value, PasswordInputVisibleReason.TogglePress, source)
                    if (source == ChangeSource.Mouse || source == ChangeSource.Touch) runtime.requester.tryFocus()
                }
                .semantics {
                    role = Role.Button
                    toggleableState = if (state.visible) ToggleableState.On else ToggleableState.Off
                    if (off) disabled()
                },
            content = { content(state) },
        )
    }
}

/**
 * ui-sdk `PasswordInput`: a masked text field with a show/hide toggle. The root owns the text ([value]/[defaultValue],
 * [onValueChange] with [InputReason]) and the visibility ([visible]/[defaultVisible], [onVisibleChange] with
 * [PasswordInputVisibleReason], cancelable). Submitting or resetting a surrounding `Form` hides the password
 * (`FormSubmit`, `Reset`); hosts report `PageHide` hiding through the controller.
 *
 * The root and every part that emits an element take a `render` that draws it with an element of the app (see
 * [PartRender]), and the part scope carries the
 * [PasswordInputApi] of this instance as `api`. What a `render` of [PasswordInputScope.PasswordInputControl] draws is
 * withheld from an agent, like the built-in field.
 */
@Composable
public fun PasswordInput(
    modifier: Modifier = Modifier,
    value: String? = null,
    defaultValue: String = "",
    onValueChange: ((String, ChangeDetails<InputReason>) -> Unit)? = null,
    visible: Boolean? = null,
    defaultVisible: Boolean = false,
    onVisibleChange: ((Boolean, ChangeDetails<PasswordInputVisibleReason>) -> Unit)? = null,
    autoComplete: PasswordAutoComplete = PasswordAutoComplete.CurrentPassword,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<PasswordInputApi>? = null,
    name: String? = null,
    render: PartRender<PasswordInputState>? = null,
    content: @Composable PasswordInputScope.(PasswordInputState) -> Unit,
) {
    val entry = rememberObservedTextEntry(value, defaultValue, onValueChange, redacted = true)
    entry.reporter.editable = { !disabled && !readOnly }
    val visibility = rememberControllable(visible, defaultVisible, onVisibleChange)
    visibility.observedKey = "visible"
    val runtime = remember(entry, visibility) { PasswordRuntime(entry, visibility) }
    runtime.disabled = fieldDisabled(disabled)
    runtime.readOnly = readOnly
    runtime.required = required
    runtime.invalid = fieldInvalid(invalid)
    runtime.name = name
    runtime.autoComplete = autoComplete
    runtime.defaultValue = defaultValue
    controller?.AttachEffect(runtime.api)
    val scope = remember(runtime) { PasswordInputScope(runtime) }
    val state = runtime.state()
    PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("password-input"), content = { scope.content(state) })
}
