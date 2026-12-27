package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.center
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.button.ButtonType
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.checkbox.rememberCheckboxController
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.field.FieldGroup
import com.mikepenz.uisdk.components.field.FieldRules
import com.mikepenz.uisdk.components.field.FieldSet
import com.mikepenz.uisdk.components.form.Form
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.input.InputGroup
import com.mikepenz.uisdk.components.input.rememberInputController
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.numberinput.rememberNumberInputController
import com.mikepenz.uisdk.components.otpinput.OtpInput
import com.mikepenz.uisdk.components.otpinput.rememberOtpInputController
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.passwordinput.PasswordInputVisibleReason
import com.mikepenz.uisdk.components.passwordinput.rememberPasswordInputController
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.radio.rememberRadioGroupController
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControl
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControlIndicatorState
import com.mikepenz.uisdk.components.segmentedcontrol.rememberSegmentedControlController
import com.mikepenz.uisdk.components.slider.RangeSlider
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.slider.rememberRangeSliderController
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.switch.rememberSwitchController
import com.mikepenz.uisdk.components.toggle.MultiToggleGroup
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.components.toggle.ToggleGroup
import com.mikepenz.uisdk.components.toggle.rememberToggleController
import com.mikepenz.uisdk.components.toggle.rememberToggleGroupController
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.interaction.InputModalityProvider
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import com.mikepenz.uisdk.compose.platform.POLITE_REGION_TAG
import com.mikepenz.uisdk.compose.platform.ProvideIsApple
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.number.CheckedState
import com.mikepenz.uisdk.core.number.NumberFormatOptions
import com.mikepenz.uisdk.core.number.NumberStyle
import com.mikepenz.uisdk.core.number.NumberSymbols
import com.mikepenz.uisdk.core.number.ThumbAlignment
import com.mikepenz.uisdk.core.otp.OtpPattern
import com.mikepenz.uisdk.core.token.SubmitShortcut
import com.mikepenz.uisdk.sample.allTexts
import com.mikepenz.uisdk.sample.byTag
import com.mikepenz.uisdk.sample.press
import com.mikepenz.uisdk.sample.slot
import com.mikepenz.uisdk.sample.slotAt
import com.mikepenz.uisdk.sample.slots
import com.mikepenz.uisdk.sample.textExists
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

// ---------------------------------------------------------------------------------------------------------------
// Snippets of the component pages Button, Label, Input, Textarea, Field, Password Input, Switch, Checkbox, Toggle,
// Radio, Segmented Control, Slider, Number Input and OTP Input (site/content/components/*.md). Every region is shown
// on the page as is; every snippet has a test below that drives it with real input and asserts what the page claims.
// ---------------------------------------------------------------------------------------------------------------

// ============================================================ Button

// region button-basic
@Composable
fun Forms1ButtonBasic() {
    var saves by remember { mutableIntStateOf(0) }
    Button(onClick = { saves++ }) {
        BasicText("Saved $saves times")
    }
}
// endregion button-basic

// region button-source
@Composable
fun Forms1ButtonSource() {
    var last by remember { mutableStateOf<ChangeSource?>(null) }
    Button(onClick = { press -> last = press.source }) {
        BasicText("Last press: ${last ?: "none"}")
    }
}
// endregion button-source

// region button-pending
@Composable
fun Forms1ButtonPending(save: suspend () -> Unit) {
    Button(onClick = { save() }) { state ->
        BasicText(if (state.pending) "Saving…" else "Save")
    }
}
// endregion button-pending

// region button-error
@Composable
fun Forms1ButtonError(save: suspend () -> Unit) {
    Button(onClick = { save() }) { state ->
        BasicText(state.error?.message ?: "Save")
    }
}
// endregion button-error

// region button-disabled
@Composable
fun Forms1ButtonDisabled(onPress: () -> Unit) {
    Column {
        Button(onClick = { onPress() }, disabled = true) { BasicText("Disabled") }
        Button(onClick = { onPress() }, disabled = true, focusableWhenDisabled = true) { BasicText("Disabled but focusable") }
    }
}
// endregion button-disabled

// region button-announce
@Composable
fun Forms1ButtonAnnounce(save: suspend () -> Unit) {
    AnnouncerHost {
        Button(onClick = { save() }, pendingAnnouncement = "Saving…", pendingAnnouncementDelay = 500.milliseconds) {
            BasicText("Save")
        }
    }
}
// endregion button-announce

// ============================================================ Input

// region input-basic
@Composable
fun Forms1InputBasic() {
    var last by remember { mutableStateOf("") }
    Column {
        Input(
            Modifier.width(200.dp),
            onValueChange = { text, details -> last = "$text (${details.reason})" },
            decorationBox = { inner, state ->
                Box(Modifier.border(1.dp, if (state.interaction.focusVisible) Color.Blue else Color.Gray).padding(8.dp)) {
                    if (!state.filled) BasicText("Your name")
                    inner()
                }
            },
        )
        BasicText(last)
    }
}
// endregion input-basic

// region input-controlled
@Composable
fun Forms1InputControlled() {
    var code by remember { mutableStateOf("") }
    Column {
        Input(Modifier.width(200.dp), value = code, onValueChange = { text, _ -> code = text.uppercase() })
        BasicText("Code: $code")
    }
}
// endregion input-controlled

// region input-cancel
@Composable
fun Forms1InputCancel() {
    Input(
        Modifier.width(200.dp),
        onValueChange = { text, details -> if (text.any { !it.isLetter() }) details.cancel() },
    )
}
// endregion input-cancel

// region input-submit
@Composable
fun Forms1InputSubmit() {
    var submitted by remember { mutableIntStateOf(0) }
    Column {
        Input(
            Modifier.width(200.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onSubmit = { submitted++ },
        )
        BasicText("Submitted $submitted times")
    }
}
// endregion input-submit

// region input-states
@Composable
fun Forms1InputStates() {
    Column {
        Input(Modifier.width(200.dp), defaultValue = "Read only", readOnly = true)
        Input(Modifier.width(200.dp), defaultValue = "Disabled", disabled = true)
        Input(Modifier.width(200.dp), defaultValue = "Invalid", invalid = true)
    }
}
// endregion input-states

// region input-clear
@Composable
fun Forms1InputClear() {
    InputGroup {
        Row {
            Input(Modifier.width(160.dp), defaultValue = "draft")
            InputClear { BasicText("×") }
        }
    }
}
// endregion input-clear

// region input-controller
@Composable
fun Forms1InputController() {
    val controller = rememberInputController()
    Column {
        Input(Modifier.width(200.dp), controller = controller)
        Button(onClick = { controller.call { it.setValue("Ada Lovelace") } }) { BasicText("Fill") }
        Button(onClick = { controller.call { it.clear() } }) { BasicText("Clear") }
    }
}
// endregion input-controller

// region input-transformation
@Composable
fun Forms1InputTransformation() {
    Input(
        Modifier.width(200.dp),
        inputTransformation = InputTransformation.maxLengthReject(5),
        outputTransformation = OutputTransformation { replace(0, 0, "#") },
    )
}
// endregion input-transformation

// ============================================================ Textarea

// region textarea-basic
@Composable
fun Forms1TextareaBasic() {
    var text by remember { mutableStateOf("") }
    Column {
        Input(Modifier.width(240.dp), multiline = true, value = text, onValueChange = { value, _ -> text = value }, rows = 4)
        BasicText("${text.length} characters")
    }
}
// endregion textarea-basic

// region textarea-submit
@Composable
fun Forms1TextareaSubmit() {
    var sent by remember { mutableStateOf<String?>(null) }
    Column {
        Input(
            multiline = true,
            modifier = Modifier.width(240.dp),
            submitShortcut = SubmitShortcut.Enter,
            onSubmit = { message -> sent = message },
        )
        BasicText("Sent: ${sent ?: "nothing"}")
    }
}
// endregion textarea-submit

// region textarea-mod-enter
@Composable
fun Forms1TextareaModEnter() {
    var sent by remember { mutableStateOf<String?>(null) }
    Column {
        Input(
            multiline = true,
            modifier = Modifier.width(240.dp),
            submitShortcut = SubmitShortcut.ModEnter,
            onSubmit = { message -> sent = message },
        )
        BasicText("Sent: ${sent ?: "nothing"}")
    }
}
// endregion textarea-mod-enter

// region textarea-auto-resize
@Composable
fun Forms1TextareaAutoResize() {
    Input(Modifier.width(240.dp), multiline = true, rows = 2, autoResize = true, maxRows = 4)
}
// endregion textarea-auto-resize

// ============================================================ Field

// region field-basic
@Composable
fun Forms1FieldBasic() {
    Field {
        Column {
            FieldLabel(text = "Email")
            Input(Modifier.width(200.dp))
            FieldDescription(text = "We never share it.")
        }
    }
}
// endregion field-basic

// region field-validation
@Composable
fun Forms1FieldValidation() {
    var email by remember { mutableStateOf("") }
    val invalid = email.isNotEmpty() && '@' !in email
    Field(invalid = invalid) {
        Column {
            FieldLabel(text = "Email")
            Input(Modifier.width(200.dp), value = email, onValueChange = { text, _ -> email = text })
            FieldError(message = "Enter a valid email") { BasicText("Enter a valid email") }
        }
    }
}
// endregion field-validation

// region field-validate
@Composable
fun Forms1FieldValidate(onSubmit: (String) -> Unit) {
    Form(onSubmit = { data -> onSubmit(data.text("email").orEmpty()) }) {
        Column {
            Field(name = "email", validate = FieldRules.email("Enter a valid email")) {
                Column {
                    FieldLabel(text = "Email")
                    Input(Modifier.width(200.dp))
                    FieldError()
                }
            }
            Button(onClick = {}, type = ButtonType.Submit) { BasicText("Submit") }
        }
    }
}
// endregion field-validate

// region field-submit
@Composable
fun Forms1FieldSubmit() {
    var name by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    val missing = submitted && name.isBlank()
    Column {
        Field(invalid = missing) {
            Column {
                FieldLabel(text = "Name")
                Input(Modifier.width(200.dp), value = name, onValueChange = { text, _ -> name = text }, required = true)
                FieldError(match = missing, message = "Name is required") { state -> BasicText(state.message.orEmpty()) }
            }
        }
        Button(onClick = { submitted = true }) { BasicText("Submit") }
    }
}
// endregion field-submit

// region field-state
@Composable
fun Forms1FieldState() {
    var email by remember { mutableStateOf("") }
    val invalid: Boolean? = if (email.isEmpty()) null else '@' !in email
    Field(invalid = invalid) { state ->
        Column {
            FieldLabel(text = "Email")
            Input(Modifier.width(200.dp), value = email, onValueChange = { text, _ -> email = text }, required = true)
            BasicText("focused=${state.focused} required=${state.required} valid=${state.valid} invalid=${state.invalid}")
        }
    }
}
// endregion field-state

// region field-set
@Composable
fun Forms1FieldSet(locked: Boolean) {
    FieldSet(disabled = locked) {
        FieldLegend { legend -> BasicText(if (legend.disabled) "Account (locked)" else "Account") }
        FieldGroup {
            Column {
                Field {
                    Column {
                        FieldLabel(text = "Username")
                        Input(Modifier.width(200.dp))
                    }
                }
                Field {
                    Column {
                        FieldLabel(text = "Display name")
                        Input(Modifier.width(200.dp))
                    }
                }
            }
        }
    }
}
// endregion field-set

// region field-custom-control
@Composable
fun Forms1FieldCustomControl() {
    var rating by remember { mutableIntStateOf(0) }
    Field {
        Column {
            FieldLabel(text = "Rating")
            FieldControl { controlModifier, state ->
                Box(controlModifier.focusable().testTag("rating")) {
                    BasicText("Rating $rating (focused=${state.focused})")
                }
            }
            Button(onClick = { rating++ }) { BasicText("More") }
        }
    }
}
// endregion field-custom-control

// ============================================================ PasswordInput

// region password-basic
@Composable
fun Forms1PasswordBasic() {
    PasswordInput {
        Row {
            PasswordInputControl(Modifier.width(180.dp))
            PasswordInputToggle { state -> BasicText(if (state.visible) "Hide" else "Show") }
        }
    }
}
// endregion password-basic

// region password-controlled
@Composable
fun Forms1PasswordControlled() {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    Column {
        PasswordInput(
            value = password,
            onValueChange = { text, _ -> password = text },
            visible = visible,
            onVisibleChange = { show, _ -> visible = show },
        ) {
            Row {
                PasswordInputControl(Modifier.width(180.dp))
                PasswordInputToggle { BasicText("Toggle") }
            }
        }
        BasicText("${password.length} characters, ${if (visible) "visible" else "hidden"}")
    }
}
// endregion password-controlled

// region password-lock
@Composable
fun Forms1PasswordLock(allowReveal: Boolean) {
    PasswordInput(
        defaultValue = "hunter2",
        onVisibleChange = { _, details -> if (!allowReveal) details.cancel() },
    ) {
        Row {
            PasswordInputControl(Modifier.width(180.dp))
            PasswordInputToggle { state -> BasicText(if (state.visible) "Hide" else "Show") }
        }
    }
}
// endregion password-lock

// region password-submit
@Composable
fun Forms1PasswordSubmit() {
    val controller = rememberPasswordInputController()
    var signedIn by remember { mutableStateOf(false) }
    Column {
        PasswordInput(controller = controller, defaultVisible = true, defaultValue = "hunter2") {
            Row {
                PasswordInputControl(
                    Modifier.width(180.dp),
                    onSubmit = {
                        signedIn = true
                        // Hide the text again the way a form submission would.
                        controller.call { it.setVisible(false, PasswordInputVisibleReason.FormSubmit) }
                    },
                )
                PasswordInputToggle { state -> BasicText(if (state.visible) "Hide" else "Show") }
            }
        }
        BasicText(if (signedIn) "Signed in" else "Signed out")
    }
}
// endregion password-submit

// region password-field
@Composable
fun Forms1PasswordField(invalid: Boolean) {
    Field(invalid = invalid) {
        Column {
            FieldLabel(text = "Password")
            PasswordInput(required = true) {
                Row {
                    PasswordInputControl(Modifier.width(180.dp))
                    PasswordInputToggle { state -> BasicText(if (state.visible) "Hide" else "Show") }
                }
            }
            FieldError(message = "At least 8 characters") { BasicText("At least 8 characters") }
        }
    }
}
// endregion password-field

// ============================================================ Switch

// region switch-basic
@Composable
fun Forms1SwitchBasic() {
    Switch(Modifier.size(40.dp, 24.dp).background(Color.LightGray)) { state ->
        SwitchThumb {
            Box(Modifier.size(20.dp).background(if (state.checked) Color.Green else Color.Gray))
        }
    }
}
// endregion switch-basic

// region switch-controlled
@Composable
fun Forms1SwitchControlled() {
    var enabled by remember { mutableStateOf(false) }
    Row {
        Switch(Modifier.size(40.dp, 24.dp), checked = enabled, onCheckedChange = { checked, _ -> enabled = checked }) {
            SwitchThumb { Box(Modifier.size(20.dp).background(Color.Gray)) }
        }
        BasicText(if (enabled) "On" else "Off")
    }
}
// endregion switch-controlled

// region switch-reason
@Composable
fun Forms1SwitchReason() {
    var last by remember { mutableStateOf("none") }
    Column {
        Switch(
            Modifier.size(40.dp, 24.dp),
            onCheckedChange = { checked, details -> last = "$checked via ${details.reason} (${details.source})" },
        ) {
            SwitchThumb { Box(Modifier.size(20.dp).background(Color.Gray)) }
        }
        BasicText(last)
    }
}
// endregion switch-reason

// region switch-cancel
@Composable
fun Forms1SwitchCancel() {
    Switch(
        Modifier.size(40.dp, 24.dp),
        defaultChecked = true,
        onCheckedChange = { checked, details -> if (!checked) details.cancel() }, // it can be turned on, never off
    ) {
        SwitchThumb { Box(Modifier.size(20.dp).background(Color.Gray)) }
    }
}
// endregion switch-cancel

// region switch-field
@Composable
fun Forms1SwitchField() {
    Field {
        Column {
            Row {
                FieldLabel(text = "Notifications")
                Switch(Modifier.size(40.dp, 24.dp)) {
                    SwitchThumb { Box(Modifier.size(20.dp).background(Color.Gray)) }
                }
            }
            FieldDescription(text = "Sent once a day.")
        }
    }
}
// endregion switch-field

// region switch-states
@Composable
fun Forms1SwitchStates() {
    Column {
        Switch(Modifier.size(40.dp, 24.dp), defaultChecked = true, readOnly = true) { Box(Modifier.size(20.dp)) }
        Switch(Modifier.size(40.dp, 24.dp), disabled = true) { Box(Modifier.size(20.dp)) }
        Switch(Modifier.size(40.dp, 24.dp), invalid = true) { Box(Modifier.size(20.dp)) }
    }
}
// endregion switch-states

// region switch-controller
@Composable
fun Forms1SwitchController() {
    val controller = rememberSwitchController()
    Column {
        Switch(Modifier.size(40.dp, 24.dp), controller = controller) { Box(Modifier.size(20.dp)) }
        Button(onClick = { controller.call { it.toggle() } }) { BasicText("Toggle") }
        Button(onClick = { controller.call { it.setChecked(true) } }) { BasicText("Turn on") }
    }
}
// endregion switch-controller

// ============================================================ Checkbox

// region checkbox-basic
@Composable
fun Forms1CheckboxBasic() {
    Checkbox(Modifier.size(20.dp).border(1.dp, Color.Gray)) { state ->
        CheckboxIndicator {
            BasicText(if (state.indeterminate) "−" else "✓")
        }
    }
}
// endregion checkbox-basic

// region checkbox-controlled
@Composable
fun Forms1CheckboxControlled() {
    var state by remember { mutableStateOf(CheckedState.Indeterminate) }
    Column {
        Checkbox(Modifier.size(20.dp), checked = state, onCheckedChange = { next, _ -> state = next }) {
            CheckboxIndicator(keepMounted = true) { BasicText(" ") }
        }
        BasicText("State: $state")
    }
}
// endregion checkbox-controlled

// region checkbox-group
@Composable
fun Forms1CheckboxGroup() {
    var toppings by remember { mutableStateOf(setOf("cheese")) }
    Column {
        CheckboxGroup<String>(value = toppings, onValueChange = { next, _ -> toppings = next }) {
            Row {
                Checkbox(Modifier.size(20.dp), value = "cheese") { CheckboxIndicator { BasicText("✓") } }
                BasicText("Cheese")
                Checkbox(Modifier.size(20.dp), value = "olives") { CheckboxIndicator { BasicText("✓") } }
                BasicText("Olives")
                Checkbox(Modifier.size(20.dp), value = "basil", disabled = true) { CheckboxIndicator { BasicText("✓") } }
                BasicText("Basil")
            }
        }
        BasicText("Chosen: ${toppings.joinToString()}")
    }
}
// endregion checkbox-group

// region checkbox-parent
@Composable
fun Forms1CheckboxParent() {
    var selected by remember { mutableStateOf(setOf("a")) }
    Column {
        CheckboxGroup<String>(value = selected, onValueChange = { next, _ -> selected = next }, allValues = setOf("a", "b", "c")) {
            Column {
                Checkbox(Modifier.size(20.dp), parent = true) { state ->
                    CheckboxIndicator { BasicText(if (state.indeterminate) "−" else "✓") }
                }
                BasicText("All")
                Checkbox(Modifier.size(20.dp), value = "a") { CheckboxIndicator { BasicText("✓") } }
                Checkbox(Modifier.size(20.dp), value = "b") { CheckboxIndicator { BasicText("✓") } }
                Checkbox(Modifier.size(20.dp), value = "c") { CheckboxIndicator { BasicText("✓") } }
            }
        }
        BasicText("Selected: ${selected.joinToString()}")
    }
}
// endregion checkbox-parent

// region checkbox-field
@Composable
fun Forms1CheckboxField() {
    var accepted by remember { mutableStateOf(CheckedState.Unchecked) }
    Field(invalid = accepted != CheckedState.Checked) {
        Column {
            Row {
                Checkbox(Modifier.size(20.dp), checked = accepted, onCheckedChange = { next, _ -> accepted = next }, required = true) {
                    CheckboxIndicator { BasicText("✓") }
                }
                FieldLabel(text = "I accept the terms")
            }
            FieldError(message = "You must accept the terms") { BasicText("You must accept the terms") }
        }
    }
}
// endregion checkbox-field

// region checkbox-controller
@Composable
fun Forms1CheckboxController() {
    val controller = rememberCheckboxController()
    Column {
        Checkbox(Modifier.size(20.dp), controller = controller) { CheckboxIndicator { BasicText("✓") } }
        Button(onClick = { controller.call { it.setChecked(CheckedState.Indeterminate) } }) { BasicText("Mixed") }
        Button(onClick = { controller.call { it.toggle() } }) { BasicText("Toggle") }
    }
}
// endregion checkbox-controller

// ============================================================ Toggle

// region toggle-basic
@Composable
fun Forms1ToggleBasic() {
    Toggle { state ->
        BasicText(if (state.pressed) "Bold (on)" else "Bold")
    }
}
// endregion toggle-basic

// region toggle-mixed
@Composable
fun Forms1ToggleMixed() {
    var pressed by remember { mutableStateOf(false) }
    var mixed by remember { mutableStateOf(true) }
    Toggle(
        pressed = pressed,
        mixed = mixed,
        onPressedChange = { on, _ ->
            pressed = on
            mixed = false
        },
    ) { state ->
        BasicText("pressed=${state.pressed} mixed=${state.mixed}")
    }
}
// endregion toggle-mixed

// region toggle-disabled
@Composable
fun Forms1ToggleDisabled() {
    Column {
        Toggle(disabled = true) { BasicText("Disabled") }
        Toggle(disabled = true, focusableWhenDisabled = true) { BasicText("Disabled but focusable") }
    }
}
// endregion toggle-disabled

// region toggle-icon
@Composable
fun Forms1ToggleIcon() {
    Toggle {
        ToggleIcon(mirror = true) { icon -> BasicText("→ (mirror=${icon.mirror})") }
        BasicText("Next")
    }
}
// endregion toggle-icon

// region toggle-controller
@Composable
fun Forms1ToggleController() {
    val controller = rememberToggleController()
    Column {
        Toggle(controller = controller) { state -> BasicText(if (state.pressed) "Pinned" else "Not pinned") }
        Button(onClick = { controller.call { it.toggle() } }) { BasicText("Flip") }
        Button(onClick = { controller.call { it.setPressed(true) } }) { BasicText("Pin") }
    }
}
// endregion toggle-controller

// region toggle-group-single
@Composable
fun Forms1ToggleGroupSingle(deselectable: Boolean = true) {
    var alignment by remember { mutableStateOf<String?>("left") }
    Column {
        ToggleGroup(value = Controlled(alignment), onValueChange = { next, _ -> alignment = next }, deselectable = deselectable) {
            Toggle("left") { BasicText("Left") }
            Toggle("center") { BasicText("Center") }
            Toggle("right") { BasicText("Right") }
        }
        BasicText("Alignment: ${alignment.orEmpty()}")
    }
}
// endregion toggle-group-single

// region toggle-group-multiple
@Composable
fun Forms1ToggleGroupMultiple() {
    val formats = listOf("bold", "italic", "underline")
    var active by remember { mutableStateOf<Set<String>>(emptySet()) }
    Column {
        MultiToggleGroup(value = active, onValueChange = { next, _ -> active = next }) {
            formats.forEach { format ->
                Toggle(format) { state -> BasicText(if (state.pressed) "[$format]" else format) }
            }
        }
        BasicText("Active: ${active.joinToString()} (${active.size})")
    }
}
// endregion toggle-group-multiple

// region toggle-group-vertical
@Composable
fun Forms1ToggleGroupVertical() {
    ToggleGroup<String>(orientation = Orientation.Vertical, loop = false) {
        Toggle("one") { BasicText("One") }
        Toggle("two", disabled = true) { BasicText("Two (disabled)") }
        Toggle("three") { BasicText("Three") }
    }
}
// endregion toggle-group-vertical

// region toggle-group-cancel
@Composable
fun Forms1ToggleGroupCancel() {
    var last by remember { mutableStateOf("none") }
    Column {
        MultiToggleGroup<String>(
            onValueChange = { next, details -> last = "${next.joinToString()} (${details.reason})" },
        ) {
            Toggle("free") { BasicText("Free") }
            Toggle("locked", onPressedChange = { _, details -> details.cancel() }) { BasicText("Locked") }
        }
        BasicText(last)
    }
}
// endregion toggle-group-cancel

// region toggle-group-controller
@Composable
fun Forms1ToggleGroupController() {
    val controller = rememberToggleGroupController<String>()
    var value by remember { mutableStateOf("") }
    Column {
        MultiToggleGroup(controller = controller, onValueChange = { next, _ -> value = next.joinToString() }) {
            Toggle("a") { BasicText("A") }
            Toggle("b") { BasicText("B") }
        }
        Button(onClick = { controller.call { it.setValue(setOf("b", "a")) } }) { BasicText("Both") }
        Button(onClick = { controller.call { it.toggle("a") } }) { BasicText("Toggle A") }
        BasicText("Value: $value")
    }
}
// endregion toggle-group-controller

// ============================================================ Radio

// region radio-basic
@Composable
fun Forms1RadioBasic() {
    var plan by remember { mutableStateOf("pro") }
    Column {
        RadioGroup(value = Controlled(plan), onValueChange = { next, _ -> if (next != null) plan = next }) {
            Column {
                Radio("free") { state ->
                    Row {
                        RadioIndicator { BasicText("●") }
                        BasicText(if (state.checked) "Free (selected)" else "Free")
                    }
                }
                Radio("pro") { state ->
                    Row {
                        RadioIndicator { BasicText("●") }
                        BasicText(if (state.checked) "Pro (selected)" else "Pro")
                    }
                }
                Radio("team", disabled = true) { BasicText("Team (disabled)") }
                Radio("enterprise") { BasicText("Enterprise") }
            }
        }
        BasicText("Plan: $plan")
    }
}
// endregion radio-basic

// region radio-uncontrolled
@Composable
fun Forms1RadioUncontrolled() {
    var last by remember { mutableStateOf("none") }
    Column {
        RadioGroup<String>(onValueChange = { next, details -> last = "$next via ${details.reason} (${details.source})" }) {
            Column {
                Radio("a") { BasicText("A") }
                Radio("b") { BasicText("B") }
                Radio("c") { BasicText("C") }
            }
        }
        BasicText(last)
    }
}
// endregion radio-uncontrolled

// region radio-nullable
@Composable
fun Forms1RadioNullable() {
    var size by remember { mutableStateOf<String?>(null) }
    Column {
        RadioGroup(value = Controlled(size), onValueChange = { next, _ -> size = next }) {
            Row {
                Radio("s") { BasicText("S") }
                Radio("m") { BasicText("M") }
                Radio("l") { BasicText("L") }
            }
        }
        Button(onClick = { size = null }) { BasicText("Clear") }
        BasicText("Size: ${size ?: "none"}")
    }
}
// endregion radio-nullable

// region radio-readonly
@Composable
fun Forms1RadioReadOnly() {
    RadioGroup(defaultValue = "b", readOnly = true) {
        Column {
            Radio("a") { BasicText("A") }
            Radio("b") { BasicText("B") }
            Radio("c") { BasicText("C") }
        }
    }
}
// endregion radio-readonly

// region radio-controller
@Composable
fun Forms1RadioController() {
    val controller = rememberRadioGroupController<String>()
    var value by remember { mutableStateOf<String?>(null) }
    Column {
        RadioGroup(controller = controller, onValueChange = { next, _ -> value = next }) {
            Row {
                Radio("a") { BasicText("A") }
                Radio("b") { BasicText("B") }
            }
        }
        Button(onClick = { controller.call { it.setValue("b") } }) { BasicText("Pick B") }
        Button(onClick = { controller.call { it.setValue(null) } }) { BasicText("Pick nothing") }
        BasicText("Value: ${value ?: "none"}")
    }
}
// endregion radio-controller

// ============================================================ Segmented Control

// region segmented-basic
@Composable
fun Forms1SegmentedBasic() {
    var range by remember { mutableStateOf<String?>("week") }
    SegmentedControl(value = Controlled(range), onValueChange = { next, _ -> range = next }) { state ->
        Column {
            Box {
                SegmentedControlIndicator(Modifier.background(Color.LightGray))
                Row {
                    SegmentedControlItem("day") { BasicText("Day") }
                    SegmentedControlItem("week") { BasicText("Week") }
                    SegmentedControlItem("month") { BasicText("Month") }
                }
            }
            BasicText("Selected: ${state.value}")
        }
    }
}
// endregion segmented-basic

// region segmented-uncontrolled
@Composable
fun Forms1SegmentedUncontrolled() {
    var last by remember { mutableStateOf("none") }
    Column {
        SegmentedControl<String>(
            defaultValue = "list",
            onValueChange = { next, details -> last = "$next via ${details.reason}" },
        ) {
            Row {
                SegmentedControlItem("list") { state -> BasicText(if (state.checked) "[List]" else "List") }
                SegmentedControlItem("grid") { state -> BasicText(if (state.checked) "[Grid]" else "Grid") }
                SegmentedControlItem("map", disabled = true) { BasicText("Map") }
            }
        }
        BasicText(last)
    }
}
// endregion segmented-uncontrolled

// region segmented-vertical
@Composable
fun Forms1SegmentedVertical() {
    SegmentedControl<String>(orientation = Orientation.Vertical, defaultValue = "a", loop = false) {
        Column {
            SegmentedControlItem("a") { BasicText("A") }
            SegmentedControlItem("b") { BasicText("B") }
            SegmentedControlItem("c") { BasicText("C") }
        }
    }
}
// endregion segmented-vertical

// region segmented-indicator
@Composable
fun Forms1SegmentedIndicator(onIndicator: (SegmentedControlIndicatorState) -> Unit) {
    SegmentedControl<String>(defaultValue = "day") {
        Box {
            SegmentedControlIndicator(Modifier.background(Color.LightGray), followHover = true) { state ->
                onIndicator(state)
            }
            Row {
                SegmentedControlItem("day", Modifier.size(60.dp, 24.dp)) { BasicText("Day") }
                SegmentedControlItem("week", Modifier.size(60.dp, 24.dp)) { BasicText("Week") }
                SegmentedControlItem("month", Modifier.size(60.dp, 24.dp)) { BasicText("Month") }
            }
        }
    }
}
// endregion segmented-indicator

// region segmented-readonly
@Composable
fun Forms1SegmentedReadOnly() {
    SegmentedControl<String>(defaultValue = "b", readOnly = true) {
        Row {
            SegmentedControlItem("a") { BasicText("A") }
            SegmentedControlItem("b") { BasicText("B") }
            SegmentedControlItem("c") { BasicText("C") }
        }
    }
}
// endregion segmented-readonly

// region segmented-controller
@Composable
fun Forms1SegmentedController() {
    val controller = rememberSegmentedControlController<String>()
    Column {
        SegmentedControl<String>(controller = controller, defaultValue = "a") { state ->
            Row {
                SegmentedControlItem("a") { BasicText("A") }
                SegmentedControlItem("b") { BasicText("B") }
                BasicText("Value: ${state.value}")
            }
        }
        Button(onClick = { controller.call { it.setValue("b") } }) { BasicText("Pick B") }
    }
}
// endregion segmented-controller

// ============================================================ Slider

// region slider-basic
@Composable
fun Forms1SliderBasic() {
    Slider(defaultValue = 30.0) {
        Column {
            SliderValue { info -> BasicText("Volume: ${info.text}") }
            SliderControl(Modifier.width(200.dp).height(24.dp)) {
                SliderTrack(Modifier.fillMaxWidth().height(24.dp)) {
                    SliderIndicator(Modifier.height(4.dp).background(Color.Blue))
                    SliderThumb(modifier = Modifier.size(20.dp).background(Color.Black))
                }
            }
        }
    }
}
// endregion slider-basic

// region slider-callbacks
@Composable
fun Forms1SliderCallbacks() {
    var changes by remember { mutableStateOf("none") }
    var committed by remember { mutableStateOf("none") }
    Column {
        Slider(
            defaultValue = 0.0,
            onValueChange = { value, details -> changes = "$value ${details.reason}" },
            onValueCommit = { value, details -> committed = "$value ${details.reason}" },
        ) {
            SliderControl(Modifier.width(200.dp).height(24.dp)) {
                SliderTrack(Modifier.fillMaxWidth().height(24.dp)) {
                    SliderThumb(modifier = Modifier.size(20.dp).background(Color.Black))
                }
            }
        }
        BasicText("Change: $changes")
        BasicText("Commit: $committed")
    }
}
// endregion slider-callbacks

// region slider-controlled
@Composable
fun Forms1SliderControlled() {
    var volume by remember { mutableStateOf(40.0) }
    Column {
        Slider(value = volume, onValueChange = { value, _ -> volume = value }) {
            SliderControl(Modifier.width(200.dp).height(24.dp)) {
                SliderTrack(Modifier.fillMaxWidth().height(24.dp)) {
                    SliderThumb(modifier = Modifier.size(20.dp).background(Color.Black))
                }
            }
        }
        Button(onClick = { volume = 0.0 }) { BasicText("Mute") }
        BasicText("Volume $volume")
    }
}
// endregion slider-controlled

// region slider-steps
@Composable
fun Forms1SliderSteps() {
    Slider(defaultValue = 10.0, min = 10.0, max = 50.0, step = 5.0, largeStep = 20.0) {
        Column {
            SliderValue { info -> BasicText("Value: ${info.text}") }
            SliderControl(Modifier.width(200.dp).height(24.dp)) {
                SliderTrack(Modifier.fillMaxWidth().height(24.dp)) {
                    SliderThumb(modifier = Modifier.size(20.dp).background(Color.Black))
                }
            }
        }
    }
}
// endregion slider-steps

// region slider-format
@Composable
fun Forms1SliderFormat() {
    Slider(
        defaultValue = 0.5,
        min = 0.0,
        max = 1.0,
        step = 0.05,
        format = NumberFormatOptions(style = NumberStyle.Percent),
    ) {
        Column {
            SliderValue { info -> BasicText("Opacity: ${info.text}") }
            SliderControl(Modifier.width(200.dp).height(24.dp)) {
                SliderTrack(Modifier.fillMaxWidth().height(24.dp)) {
                    SliderThumb(modifier = Modifier.size(20.dp).background(Color.Black))
                }
            }
        }
    }
}
// endregion slider-format

// region slider-range
@Composable
fun Forms1SliderRange() {
    RangeSlider(defaultValue = listOf(20.0, 80.0), minStepsBetweenThumbs = 5) {
        Column {
            SliderValue { info -> BasicText("Price: ${info.text}") }
            SliderControl(Modifier.width(200.dp).height(24.dp)) {
                SliderTrack(Modifier.fillMaxWidth().height(24.dp)) {
                    SliderIndicator(Modifier.height(4.dp).background(Color.Blue))
                    SliderThumb(Modifier.size(20.dp).background(Color.Black), 0)
                    SliderThumb(Modifier.size(20.dp).background(Color.Black), 1)
                }
            }
        }
    }
}
// endregion slider-range

// region slider-vertical
@Composable
fun Forms1SliderVertical() {
    Slider(defaultValue = 50.0, orientation = Orientation.Vertical) {
        SliderControl(Modifier.width(24.dp).height(200.dp)) {
            SliderTrack(Modifier.width(24.dp).height(200.dp)) {
                SliderIndicator(Modifier.width(4.dp).background(Color.Blue))
                SliderThumb(modifier = Modifier.size(20.dp).background(Color.Black))
            }
        }
    }
}
// endregion slider-vertical

// region slider-thumb-alignment
@Composable
fun Forms1SliderThumbAlignment(alignment: ThumbAlignment) {
    Slider(defaultValue = 0.0, thumbAlignment = alignment) {
        SliderControl(Modifier.width(200.dp).height(24.dp)) {
            SliderTrack(Modifier.fillMaxWidth().height(24.dp)) {
                SliderThumb(modifier = Modifier.size(20.dp).background(Color.Black))
            }
        }
    }
}
// endregion slider-thumb-alignment

// region slider-states
@Composable
fun Forms1SliderStates() {
    Column {
        Slider(defaultValue = 30.0, readOnly = true) {
            SliderControl(Modifier.width(200.dp).height(24.dp)) {
                SliderTrack(Modifier.fillMaxWidth().height(24.dp)) { SliderThumb(modifier = Modifier.size(20.dp)) }
            }
        }
        Slider(defaultValue = 60.0, disabled = true) {
            SliderControl(Modifier.width(200.dp).height(24.dp)) {
                SliderTrack(Modifier.fillMaxWidth().height(24.dp)) { SliderThumb(modifier = Modifier.size(20.dp)) }
            }
        }
    }
}
// endregion slider-states

// region slider-field
@Composable
fun Forms1SliderField() {
    Field {
        Column {
            FieldLabel(text = "Brightness")
            Slider(defaultValue = 50.0) {
                SliderControl(Modifier.width(200.dp).height(24.dp)) {
                    SliderTrack(Modifier.fillMaxWidth().height(24.dp)) { SliderThumb(modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
}
// endregion slider-field

// region slider-controller
@Composable
fun Forms1SliderController() {
    val controller = rememberRangeSliderController()
    Column {
        RangeSlider(controller = controller, defaultValue = listOf(10.0, 90.0)) {
            SliderControl(Modifier.width(200.dp).height(24.dp)) {
                SliderTrack(Modifier.fillMaxWidth().height(24.dp)) {
                    SliderThumb(Modifier.size(20.dp), 0)
                    SliderThumb(Modifier.size(20.dp), 1)
                }
            }
        }
        Button(onClick = { controller.call { it.setValue(listOf(40.0, 60.0)) } }) { BasicText("Narrow") }
        Button(onClick = { controller.call { it.focus(1) } }) { BasicText("Focus upper") }
    }
}
// endregion slider-controller

// ============================================================ Number Input

// region number-basic
@Composable
fun Forms1NumberBasic() {
    NumberInput(defaultValue = 5.0, min = 0.0, max = 10.0) {
        NumberInputGroup {
            Row {
                NumberInputDecrement { info -> BasicText(if (info.atBound) "− (min)" else "−") }
                NumberInputControl(Modifier.width(80.dp))
                NumberInputIncrement { info -> BasicText(if (info.atBound) "+ (max)" else "+") }
            }
        }
    }
}
// endregion number-basic

// region number-controlled
@Composable
fun Forms1NumberControlled() {
    var quantity by remember { mutableStateOf<Double?>(1.0) }
    var committed by remember { mutableStateOf("nothing yet") }
    Column {
        NumberInput(
            value = Controlled(quantity),
            min = 1.0,
            max = 99.0,
            onValueChange = { value, _ -> quantity = value },
            onValueCommit = { value, details -> committed = "$value via ${details.reason}" },
        ) {
            NumberInputControl(Modifier.width(80.dp))
        }
        BasicText("Quantity: ${quantity ?: "empty"}")
        BasicText("Committed: $committed")
    }
}
// endregion number-controlled

// region number-steps
@Composable
fun Forms1NumberSteps() {
    NumberInput(defaultValue = 10.0, step = 0.5, largeStep = 5.0, smallStep = 0.1) {
        NumberInputControl(Modifier.width(80.dp))
    }
}
// endregion number-steps

// region number-format
@Composable
fun Forms1NumberFormat() {
    NumberInput(
        defaultValue = 1234.5,
        step = 0.5,
        min = 0.0,
        format = NumberFormatOptions(style = NumberStyle.Currency, currency = "€", currencyAfter = true),
        symbols = NumberSymbols.CommaDecimal,
    ) {
        NumberInputControl(Modifier.width(120.dp))
    }
}
// endregion number-format

// region number-wheel
@Composable
fun Forms1NumberWheel() {
    NumberInput(defaultValue = 5.0, wheel = true) {
        NumberInputControl(Modifier.width(80.dp))
    }
}
// endregion number-wheel

// region number-scrub
@Composable
fun Forms1NumberScrub() {
    NumberInput(defaultValue = 0.0) { info ->
        Row {
            NumberInputScrubArea(Modifier.size(80.dp, 24.dp), pixelsPerStep = 8.0) {
                BasicText("Drag to change")
                NumberInputScrubAreaCursor { BasicText("↔ scrubbing") }
            }
            NumberInputControl(Modifier.width(80.dp))
            BasicText(if (info.scrubbing) "…" else "idle")
        }
    }
}
// endregion number-scrub

// region number-states
@Composable
fun Forms1NumberStates() {
    Column {
        NumberInput(defaultValue = 3.0, readOnly = true) {
            Row {
                NumberInputControl(Modifier.width(60.dp))
                NumberInputIncrement { BasicText("+") }
            }
        }
        NumberInput(defaultValue = 4.0, disabled = true) { NumberInputControl(Modifier.width(60.dp)) }
    }
}
// endregion number-states

// region number-controller
@Composable
fun Forms1NumberController() {
    val controller = rememberNumberInputController()
    Column {
        NumberInput(controller = controller, defaultValue = 1.0) { NumberInputControl(Modifier.width(80.dp)) }
        Button(onClick = { controller.call { it.increment(large = true) } }) { BasicText("Big step up") }
        Button(onClick = { controller.call { it.decrement() } }) { BasicText("Step down") }
        Button(onClick = { controller.call { it.setValue(null) } }) { BasicText("Empty") }
    }
}
// endregion number-controller

// ============================================================ OTP Input

// region otp-basic
@Composable
fun Forms1OtpBasic() {
    OtpInput(maxLength = 6) {
        Row {
            OtpInputGroup {
                Row {
                    repeat(3) { index ->
                        OtpInputSlot(index, Modifier.size(32.dp, 40.dp)) { info ->
                            BasicText(info.slot.char?.toString() ?: if (info.slot.hasFakeCaret) "|" else "·")
                        }
                    }
                }
            }
            OtpInputSeparator { BasicText("–") }
            OtpInputGroup {
                Row {
                    repeat(3) { offset ->
                        OtpInputSlot(offset + 3, Modifier.size(32.dp, 40.dp)) { info ->
                            BasicText(info.slot.char?.toString() ?: if (info.slot.hasFakeCaret) "|" else "·")
                        }
                    }
                }
            }
        }
    }
}
// endregion otp-basic

// region otp-callbacks
@Composable
fun Forms1OtpCallbacks() {
    var last by remember { mutableStateOf("none") }
    var verified by remember { mutableStateOf("not verified") }
    Column {
        OtpInput(
            maxLength = 4,
            onValueChange = { code, details -> last = "$code (${details.reason})" },
            onValueCommit = { code, _ -> verified = "verifying $code" },
        ) { info ->
            Row {
                OtpInputGroup {
                    Row {
                        repeat(4) { index ->
                            OtpInputSlot(index, Modifier.size(32.dp, 40.dp)) { slot ->
                                BasicText(slot.slot.char?.toString() ?: "·")
                            }
                        }
                    }
                }
                BasicText(if (info.complete) "complete" else "incomplete")
            }
        }
        BasicText("Change: $last")
        BasicText("Commit: $verified")
    }
}
// endregion otp-callbacks

// region otp-pattern
@Composable
fun Forms1OtpPattern() {
    OtpInput(
        maxLength = 4,
        pattern = OtpPattern.Custom { it in "0123456789abcdefABCDEF" }, // hexadecimal
        keyboardType = KeyboardType.Ascii,
    ) {
        OtpInputGroup {
            Row {
                repeat(4) { index ->
                    OtpInputSlot(index, Modifier.size(32.dp, 40.dp)) { info ->
                        BasicText(info.slot.char?.toString() ?: "·")
                    }
                }
            }
        }
    }
}
// endregion otp-pattern

// region otp-controlled
@Composable
fun Forms1OtpControlled() {
    var code by remember { mutableStateOf("") }
    Column {
        OtpInput(value = code, onValueChange = { next, _ -> code = next }, maxLength = 4) {
            OtpInputGroup {
                Row {
                    repeat(4) { index ->
                        OtpInputSlot(index, Modifier.size(32.dp, 40.dp)) { info ->
                            BasicText(info.slot.char?.toString() ?: "·")
                        }
                    }
                }
            }
        }
        Button(onClick = { code = "" }) { BasicText("Reset") }
        BasicText("Code: '$code'")
    }
}
// endregion otp-controlled

// region otp-controller
@Composable
fun Forms1OtpController() {
    val controller = rememberOtpInputController()
    Column {
        OtpInput(controller = controller, maxLength = 4) {
            OtpInputGroup {
                Row {
                    repeat(4) { index ->
                        OtpInputSlot(index, Modifier.size(32.dp, 40.dp)) { info ->
                            BasicText(info.slot.char?.toString() ?: "·")
                        }
                    }
                }
            }
        }
        Button(onClick = { controller.call { it.setValue("12-34-56") } }) { BasicText("Fill") }
        Button(onClick = { controller.call { it.clear() } }) { BasicText("Clear") }
    }
}
// endregion otp-controller

// region otp-states
@Composable
fun Forms1OtpStates() {
    Column {
        OtpInput(defaultValue = "1234", maxLength = 4, readOnly = true) {
            OtpInputGroup {
                Row {
                    repeat(4) { index ->
                        OtpInputSlot(index, Modifier.size(32.dp, 40.dp)) { info -> BasicText(info.slot.char?.toString() ?: "·") }
                    }
                }
            }
        }
        OtpInput(defaultValue = "56", maxLength = 4, disabled = true) {
            OtpInputGroup {
                Row {
                    repeat(4) { index ->
                        OtpInputSlot(index, Modifier.size(32.dp, 40.dp)) { info -> BasicText(info.slot.char?.toString() ?: "·") }
                    }
                }
            }
        }
    }
}
// endregion otp-states

// ============================================================ test helpers

private fun ComposeUiTest.forms1Root(content: @Composable () -> Unit) {
    setContent {
        ProvideIsApple(false) {
            InputModalityProvider {
                PopupHost(Modifier.fillMaxSize()) { content() }
            }
        }
    }
    waitForIdle()
}

private fun SemanticsNodeInteraction.editable(): String? = fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

private fun SemanticsNodeInteraction.focused(): Boolean = fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true

private fun SemanticsNodeInteraction.has(key: SemanticsPropertyKey<*>): Boolean = fetchSemanticsNode().config.contains(key)

private fun SemanticsNodeInteraction.stateText(): String? = fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

private fun SemanticsNodeInteraction.toggle(): ToggleableState? = fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState)

private fun SemanticsNodeInteraction.mouseClick(): SemanticsNodeInteraction = performMouseInput { click() }

@OptIn(ExperimentalTestApi::class)
class SnippetsFormsOneTest {
    // ------------------------------------------------------------ Button

    @Test
    fun forms1ButtonBasicPressesWithEnterSpaceAndClick() = runComposeUiTest {
        forms1Root { Forms1ButtonBasic() }
        slot("button").requestFocus()
        press(Key.Enter)
        assertTrue(textExists("Saved 1 times"), "Enter presses a button")
        press(Key.Spacebar)
        assertTrue(textExists("Saved 2 times"), "Space presses a button")
        slot("button").mouseClick()
        waitForIdle()
        assertTrue(textExists("Saved 3 times"), "a mouse click presses a button")
    }

    @Test
    fun forms1ButtonSourceDistinguishesKeyboardMouseAndAccessibility() = runComposeUiTest {
        forms1Root { Forms1ButtonSource() }
        slot("button").requestFocus()
        press(Key.Enter)
        assertTrue(textExists("Last press: Keyboard"))
        slot("button").mouseClick()
        waitForIdle()
        assertTrue(textExists("Last press: Mouse"))
        slot("button").performSemanticsAction(SemanticsActions.OnClick) // what an accessibility service performs
        waitForIdle()
        assertTrue(textExists("Last press: Virtual"))
    }

    @Test
    fun forms1ButtonPendingStaysBusyUntilTheHandlerReturns() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        var saves = 0
        forms1Root { Forms1ButtonPending { saves++; gate.await() } }
        assertTrue(textExists("Save"))
        slot("button").mouseClick()
        waitForIdle()
        assertTrue(textExists("Saving…"), "the content sees state.pending")
        assertEquals("Busy", slot("button").stateText(), "and the semantics say Busy")
        slot("button").mouseClick()
        waitForIdle()
        assertEquals(1, saves, "presses while pending are ignored")
        gate.complete(Unit)
        waitForIdle()
        assertTrue(textExists("Save"), "pending ends when the handler returns")
        assertNull(slot("button").stateText())
    }

    @Test
    fun forms1ButtonErrorShowsTheThrownMessageUntilTheNextPress() = runComposeUiTest {
        var fail = true
        forms1Root { Forms1ButtonError { if (fail) error("Network down") } }
        slot("button").mouseClick()
        waitForIdle()
        assertTrue(textExists("Network down"), "state.error carries what the handler threw")
        fail = false
        slot("button").mouseClick()
        waitForIdle()
        assertTrue(textExists("Save"), "the next press clears the error")
    }

    @Test
    fun forms1ButtonDisabledBlocksPressesAndOptionallyKeepsFocus() = runComposeUiTest {
        var presses = 0
        forms1Root { Forms1ButtonDisabled { presses++ } }
        val plain = slotAt("button", 0)
        val focusable = slotAt("button", 1)
        assertFalse(plain.has(SemanticsActions.RequestFocus), "a disabled button cannot take focus")
        assertTrue(focusable.has(SemanticsActions.RequestFocus), "focusableWhenDisabled keeps it focusable")
        focusable.requestFocus()
        waitForIdle()
        assertTrue(focusable.focused())
        press(Key.Enter)
        press(Key.Spacebar)
        plain.mouseClick()
        focusable.mouseClick()
        waitForIdle()
        assertEquals(0, presses, "neither of them presses")
        assertTrue(plain.has(SemanticsProperties.Disabled) && focusable.has(SemanticsProperties.Disabled))
    }

    @Test
    fun forms1ButtonAnnouncesPendingAfterTheDelay() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        forms1Root { Forms1ButtonAnnounce { gate.await() } }
        val region = {
            onAllNodes(hasTestTag(POLITE_REGION_TAG), useUnmergedTree = true).fetchSemanticsNodes()
                .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        }
        slot("button").mouseClick()
        mainClock.advanceTimeBy(300)
        waitForIdle()
        assertFalse("Saving…" in region(), "nothing is announced before the delay")
        mainClock.advanceTimeBy(400)
        waitForIdle()
        assertTrue("Saving…" in region(), "the polite live region carries the pending announcement")
        gate.complete(Unit)
        waitForIdle()
    }

    // ------------------------------------------------------------ Label

    // ------------------------------------------------------------ Input

    @Test
    fun forms1InputBasicReportsTheReasonAndHidesThePlaceholderOnceFilled() = runComposeUiTest {
        forms1Root { Forms1InputBasic() }
        assertTrue(textExists("Your name"))
        slot("input").performTextInput("Ada")
        waitForIdle()
        assertEquals("Ada", slot("input").editable())
        assertTrue(textExists("Ada (InputChange)"), "the callback received the text and the reason")
        assertFalse(textExists("Your name"), "state.filled is true, the placeholder is gone")
    }

    @Test
    fun forms1InputControlledRewritesWhatIsTyped() = runComposeUiTest {
        forms1Root { Forms1InputControlled() }
        slot("input").performTextInput("ab")
        waitForIdle()
        assertTrue(textExists("Code: AB"), "the parent stores the uppercase text")
        assertEquals("AB", slot("input").editable(), "and the field shows what the parent stored")
    }

    @Test
    fun forms1InputCancelRefusesAChange() = runComposeUiTest {
        forms1Root { Forms1InputCancel() }
        slot("input").performTextInput("ab")
        slot("input").performTextInput("1")
        waitForIdle()
        assertEquals("ab", slot("input").editable(), "details.cancel() reverts the digit")
    }

    @Test
    fun forms1InputSubmitRunsOnEnter() = runComposeUiTest {
        forms1Root { Forms1InputSubmit() }
        slot("input").requestFocus()
        press(Key.Enter)
        assertTrue(textExists("Submitted 1 times"))
    }

    @Test
    fun forms1InputStatesReadOnlyDisabledInvalid() = runComposeUiTest {
        forms1Root { Forms1InputStates() }
        val readOnly = slotAt("input", 0)
        val disabled = slotAt("input", 1)
        val invalid = slotAt("input", 2)
        assertEquals("Read only", readOnly.editable())
        assertFalse(readOnly.has(SemanticsProperties.Disabled))
        val _ = runCatching { readOnly.performTextInput("x") } // a read-only field exposes no text-insertion action
        assertEquals("Read only", readOnly.editable())
        assertTrue(disabled.has(SemanticsProperties.Disabled), "disabled is exposed")
        assertFalse(disabled.has(SemanticsActions.RequestFocus), "a disabled field cannot take focus")
        assertEquals("Invalid", invalid.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error), "invalid sets the semantics error")
        assertFalse(readOnly.has(SemanticsProperties.Error))
    }

    @Test
    fun forms1InputClearButtonEmptiesAndKeepsFocusInTheInput() = runComposeUiTest {
        forms1Root { Forms1InputClear() }
        assertTrue(textExists("×"), "filled: the clear button shows")
        slot("input-clear").mouseClick()
        waitForIdle()
        assertEquals("", slot("input").editable())
        assertFalse(textExists("×"), "empty: the clear button is gone")
        assertTrue(slot("input").focused(), "focus returns to the input")
    }

    @Test
    fun forms1InputEscapeEmptiesAFilledField() = runComposeUiTest {
        forms1Root { Forms1InputClear() }
        slot("input").requestFocus()
        press(Key.Escape)
        assertEquals("", slot("input").editable())
    }

    @Test
    fun forms1InputControllerSetsAndClears() = runComposeUiTest {
        forms1Root { Forms1InputController() }
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertEquals("Ada Lovelace", slot("input").editable())
        slotAt("button", 1).mouseClick()
        waitForIdle()
        assertEquals("", slot("input").editable())
    }

    @Test
    fun forms1InputTransformationLimitsAndDecorates() = runComposeUiTest {
        forms1Root { Forms1InputTransformation() }
        slot("input").performTextInput("abcd")
        waitForIdle()
        slot("input").performTextInput("efgh")
        waitForIdle()
        val shown = slot("input").editable()
        assertNotNull(shown)
        assertEquals("#abcd", shown, "maxLengthReject(5) refuses the change that would exceed it; the output transformation shows a leading #")
    }

    // ------------------------------------------------------------ Textarea

    @Test
    fun forms1TextareaBasicCountsCharacters() = runComposeUiTest {
        forms1Root { Forms1TextareaBasic() }
        assertTrue(textExists("0 characters"))
        slot("input").performTextInput("line one\nline two")
        waitForIdle()
        assertTrue(textExists("17 characters"))
        assertEquals("line one\nline two", slot("input").editable())
    }

    @Test
    fun forms1TextareaEnterSubmitsAndShiftEnterInsertsANewline() = runComposeUiTest {
        forms1Root { Forms1TextareaSubmit() }
        slot("input").performTextInput("hello")
        slot("input").requestFocus()
        press(Key.Enter, shift = true)
        assertEquals("hello\n", slot("input").editable(), "Shift+Enter inserts a newline")
        assertTrue(textExists("Sent: nothing"))
        press(Key.Enter)
        assertTrue(textExists("Sent: hello\n"), "Enter submits the text")
        assertEquals("hello\n", slot("input").editable(), "and does not insert a newline")
    }

    @Test
    fun forms1TextareaModEnterSubmitsAndEnterInsertsANewline() = runComposeUiTest {
        forms1Root { Forms1TextareaModEnter() }
        slot("input").performTextInput("hello")
        slot("input").requestFocus()
        press(Key.Enter)
        assertEquals("hello\n", slot("input").editable(), "plain Enter inserts a newline")
        assertTrue(textExists("Sent: nothing"))
        press(Key.Enter, ctrl = true)
        assertTrue(textExists("Sent: hello\n"), "Ctrl+Enter submits (Cmd on Apple platforms)")
    }

    @Test
    fun forms1TextareaAutoResizeGrowsUpToMaxRows() = runComposeUiTest {
        forms1Root { Forms1TextareaAutoResize() }
        val height = { slot("input").fetchSemanticsNode().size.height }
        val initial = height()
        slot("input").performTextInput("1\n2\n3\n4")
        waitForIdle()
        val four = height()
        assertTrue(four > initial, "four lines are taller than the two initial rows ($four > $initial)")
        slot("input").performTextInput("\n5\n6\n7\n8")
        waitForIdle()
        assertEquals(four, height(), "growth stops at maxRows = 4")
    }

    // ------------------------------------------------------------ Field

    @Test
    fun forms1FieldBasicWiresLabelAndDescriptionToTheControl() = runComposeUiTest {
        forms1Root { Forms1FieldBasic() }
        assertEquals(
            listOf("Email", "We never share it."),
            slot("input").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription),
            "label text then description text name the control",
        )
        slot("field-label").mouseClick()
        waitForIdle()
        assertTrue(slot("input").focused(), "pressing the label focuses the control")
    }

    @Test
    fun forms1FieldValidationShowsAndClearsTheError() = runComposeUiTest {
        forms1Root { Forms1FieldValidation() }
        assertTrue(slots("field-error").isEmpty(), "nothing is shown while the text is empty")
        slot("input").performTextInput("abc")
        waitForIdle()
        assertTrue(textExists("Enter a valid email"))
        assertEquals("Enter a valid email", slot("input").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error), "the control exposes the message as its semantics error")
        slot("input").performTextInput("@x")
        waitForIdle()
        assertTrue(slots("field-error").isEmpty(), "valid text hides the error")
        assertFalse(slot("input").has(SemanticsProperties.Error))
    }

    @Test
    fun forms1FieldValidateBlocksTheSubmission() = runComposeUiTest {
        var sent: String? = null
        forms1Root { Forms1FieldValidate { sent = it } }
        slot("input").performTextInput("abc")
        onNodeWithText("Submit").performMouseInput { click() }
        waitForIdle()
        assertEquals(null, sent)
        assertTrue(textExists("Enter a valid email"))
        slot("input").performTextInput("@x")
        onNodeWithText("Submit").performMouseInput { click() }
        waitForIdle()
        assertEquals("abc@x", sent)
    }

    @Test
    fun forms1FieldSubmitMatchesOnDemand() = runComposeUiTest {
        forms1Root { Forms1FieldSubmit() }
        assertFalse(textExists("Name is required"))
        slot("button").mouseClick()
        waitForIdle()
        assertTrue(textExists("Name is required"), "FieldError(match = true) renders, its content reads state.message")
        assertEquals("Name is required", slot("input").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error))
        slot("input").performTextInput("Ada")
        waitForIdle()
        assertFalse(textExists("Name is required"), "match = false hides it again")
    }

    @Test
    fun forms1FieldStateReportsFocusRequiredAndValidity() = runComposeUiTest {
        forms1Root { Forms1FieldState() }
        assertTrue(textExists("focused=false required=true valid=false invalid=false"), "invalid = null is neither valid nor invalid")
        slot("input").requestFocus()
        waitForIdle()
        assertTrue(textExists("focused=true required=true valid=false invalid=false"))
        slot("input").performTextInput("a")
        waitForIdle()
        assertTrue(textExists("focused=true required=true valid=false invalid=true"))
        slot("input").performTextInput("@b")
        waitForIdle()
        assertTrue(textExists("focused=true required=true valid=true invalid=false"), "invalid = false marks it valid")
    }

    @Test
    fun forms1FieldSetDisablesEveryFieldInside() = runComposeUiTest {
        var locked by mutableStateOf(true)
        forms1Root { Forms1FieldSet(locked) }
        assertTrue(textExists("Account (locked)"), "FieldLegend receives the disabled flag")
        assertTrue(slotAt("input", 0).has(SemanticsProperties.Disabled) && slotAt("input", 1).has(SemanticsProperties.Disabled))
        locked = false
        waitForIdle()
        assertTrue(textExists("Account"))
        assertFalse(slotAt("input", 0).has(SemanticsProperties.Disabled) || slotAt("input", 1).has(SemanticsProperties.Disabled))
        assertEquals("field-set", slot("field-set").fetchSemanticsNode().config.getOrNull(UiSlotKey))
        assertEquals("heading", if (slot("field-legend").has(SemanticsProperties.Heading)) "heading" else "none", "the legend is a heading")
    }

    @Test
    fun forms1FieldCustomControlGetsFocusAndName() = runComposeUiTest {
        forms1Root { Forms1FieldCustomControl() }
        assertEquals(listOf("Rating"), byTag("rating").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        assertEquals("field-control", slot("field-control").fetchSemanticsNode().config.getOrNull(UiSlotKey))
        slot("field-label").mouseClick()
        waitForIdle()
        assertTrue(byTag("rating").focused(), "the label focuses the custom control through the modifier")
        assertTrue(textExists("Rating 0 (focused=true)"), "FieldState.focused follows it")
    }

    // ------------------------------------------------------------ Password Input

    private val bullets = { n: Int -> "\u2022".repeat(n) }

    @Test
    fun forms1PasswordBasicMasksUntilToggled() = runComposeUiTest {
        forms1Root { Forms1PasswordBasic() }
        slot("password-input-control").performTextInput("secret")
        waitForIdle()
        assertEquals(bullets(6), slot("password-input-control").editable(), "the shown text is masked")
        assertTrue(textExists("Show"))
        slot("password-input-toggle").mouseClick()
        waitForIdle()
        assertEquals("secret", slot("password-input-control").editable())
        assertTrue(textExists("Hide"))
        assertEquals(ToggleableState.On, slot("password-input-toggle").toggle(), "the toggle is pressed while the text is visible")
        slot("password-input-toggle").mouseClick()
        waitForIdle()
        assertEquals(bullets(6), slot("password-input-control").editable())
        assertEquals(Role.Button, slot("password-input-toggle").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
    }

    @Test
    fun forms1PasswordToggleRespondsToEnterAndSpace() = runComposeUiTest {
        forms1Root { Forms1PasswordBasic() }
        slot("password-input-control").performTextInput("pw")
        slot("password-input-toggle").requestFocus()
        press(Key.Enter)
        assertEquals("pw", slot("password-input-control").editable())
        press(Key.Spacebar)
        assertEquals(bullets(2), slot("password-input-control").editable())
    }

    @Test
    fun forms1PasswordControlledValueAndVisibility() = runComposeUiTest {
        forms1Root { Forms1PasswordControlled() }
        slot("password-input-control").performTextInput("abc")
        waitForIdle()
        assertTrue(textExists("3 characters, hidden"))
        slot("password-input-toggle").mouseClick()
        waitForIdle()
        assertTrue(textExists("3 characters, visible"))
        assertEquals("abc", slot("password-input-control").editable())
    }

    @Test
    fun forms1PasswordCancelKeepsTheMask() = runComposeUiTest {
        var allow by mutableStateOf(false)
        forms1Root { Forms1PasswordLock(allow) }
        slot("password-input-toggle").mouseClick()
        waitForIdle()
        assertEquals(bullets(7), slot("password-input-control").editable(), "details.cancel() refuses the reveal")
        allow = true
        waitForIdle()
        slot("password-input-toggle").mouseClick()
        waitForIdle()
        assertEquals("hunter2", slot("password-input-control").editable())
    }

    @Test
    fun forms1PasswordEnterSubmitsAndNeverPressesTheToggle() = runComposeUiTest {
        forms1Root { Forms1PasswordSubmit() }
        assertEquals("hunter2", slot("password-input-control").editable(), "defaultVisible = true")
        assertTrue(textExists("Signed out"))
        slot("password-input-control").requestFocus()
        press(Key.Enter)
        assertTrue(textExists("Signed in"), "Enter in the field calls onSubmit")
        assertEquals(bullets(7), slot("password-input-control").editable(), "the controller hid the text with FormSubmit")
        assertTrue(textExists("Show"))
    }

    @Test
    fun forms1PasswordFieldNamesAndFlagsTheControl() = runComposeUiTest {
        var invalid by mutableStateOf(false)
        forms1Root { Forms1PasswordField(invalid) }
        assertEquals(listOf("Password"), slot("password-input-control").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        slot("field-label").mouseClick()
        waitForIdle()
        assertTrue(slot("password-input-control").focused(), "FieldLabel focuses the text field")
        assertFalse(slot("password-input-control").has(SemanticsProperties.Error))
        invalid = true
        waitForIdle()
        assertEquals("At least 8 characters", slot("password-input-control").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error))
    }

    // ------------------------------------------------------------ Switch

    @Test
    fun forms1SwitchBasicToggleWithSpaceNotEnter() = runComposeUiTest {
        forms1Root { Forms1SwitchBasic() }
        assertEquals(Role.Switch, slot("switch").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        assertEquals(ToggleableState.Off, slot("switch").toggle())
        slot("switch").requestFocus()
        press(Key.Enter)
        assertEquals(ToggleableState.Off, slot("switch").toggle(), "Enter never toggles a switch")
        press(Key.Spacebar)
        assertEquals(ToggleableState.On, slot("switch").toggle())
        slot("switch").mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.Off, slot("switch").toggle(), "a click toggles too")
        assertEquals(1, slots("switch-thumb").size)
    }

    @Test
    fun forms1SwitchControlledEchoesTheParentValue() = runComposeUiTest {
        forms1Root { Forms1SwitchControlled() }
        assertTrue(textExists("Off"))
        slot("switch").mouseClick()
        waitForIdle()
        assertTrue(textExists("On"))
        assertEquals(ToggleableState.On, slot("switch").toggle())
    }

    @Test
    fun forms1SwitchReportsReasonAndSource() = runComposeUiTest {
        forms1Root { Forms1SwitchReason() }
        slot("switch").requestFocus()
        press(Key.Spacebar)
        assertTrue(textExists("true via Press (Keyboard)"))
        slot("switch").mouseClick()
        waitForIdle()
        assertTrue(textExists("false via Press (Mouse)"))
    }

    @Test
    fun forms1SwitchCancelRefusesTurningOff() = runComposeUiTest {
        forms1Root { Forms1SwitchCancel() }
        assertEquals(ToggleableState.On, slot("switch").toggle())
        slot("switch").requestFocus()
        press(Key.Spacebar)
        assertEquals(ToggleableState.On, slot("switch").toggle(), "details.cancel() keeps an uncontrolled switch on")
    }

    @Test
    fun forms1SwitchFieldLabelTogglesAndNamesIt() = runComposeUiTest {
        forms1Root { Forms1SwitchField() }
        assertEquals(listOf("Notifications", "Sent once a day."), slot("switch").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        slot("field-label").mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.On, slot("switch").toggle(), "pressing the field label toggles the switch")
    }

    @Test
    fun forms1SwitchStatesReadOnlyDisabledInvalid() = runComposeUiTest {
        forms1Root { Forms1SwitchStates() }
        val readOnly = slotAt("switch", 0)
        val disabled = slotAt("switch", 1)
        val invalid = slotAt("switch", 2)
        readOnly.requestFocus()
        waitForIdle()
        assertTrue(readOnly.focused(), "a read-only switch is focusable")
        press(Key.Spacebar)
        readOnly.mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.On, readOnly.toggle(), "but it cannot change")
        assertTrue(disabled.has(SemanticsProperties.Disabled))
        assertFalse(disabled.has(SemanticsActions.RequestFocus), "a disabled switch is not focusable")
        disabled.mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.Off, disabled.toggle())
        assertEquals("Invalid", invalid.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error))
    }

    @Test
    fun forms1SwitchControllerToggles() = runComposeUiTest {
        forms1Root { Forms1SwitchController() }
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.On, slot("switch").toggle())
        slotAt("button", 1).mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.On, slot("switch").toggle(), "setChecked(true) on an on switch changes nothing")
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.Off, slot("switch").toggle())
    }

    // ------------------------------------------------------------ Checkbox

    @Test
    fun forms1CheckboxBasicSpaceTogglesEnterDoesNot() = runComposeUiTest {
        forms1Root { Forms1CheckboxBasic() }
        assertEquals(Role.Checkbox, slot("checkbox").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        assertTrue(slots("checkbox-indicator").isEmpty(), "the indicator is not composed while unchecked")
        slot("checkbox").requestFocus()
        press(Key.Enter)
        assertEquals(ToggleableState.Off, slot("checkbox").toggle())
        press(Key.Spacebar)
        assertEquals(ToggleableState.On, slot("checkbox").toggle())
        assertEquals(1, slots("checkbox-indicator").size, "the indicator appears while checked")
    }

    @Test
    fun forms1CheckboxControlledStartsIndeterminateAndBecomesChecked() = runComposeUiTest {
        forms1Root { Forms1CheckboxControlled() }
        assertTrue(textExists("State: Indeterminate"))
        assertEquals(ToggleableState.Indeterminate, slot("checkbox").toggle())
        assertEquals(1, slots("checkbox-indicator").size, "keepMounted keeps the indicator composed")
        slot("checkbox").mouseClick()
        waitForIdle()
        assertTrue(textExists("State: Checked"), "a press turns indeterminate into checked")
        slot("checkbox").mouseClick()
        waitForIdle()
        assertTrue(textExists("State: Unchecked"))
    }

    @Test
    fun forms1CheckboxGroupCollectsValuesInCheckboxOrder() = runComposeUiTest {
        forms1Root { Forms1CheckboxGroup() }
        assertTrue(textExists("Chosen: cheese"))
        assertEquals(ToggleableState.On, slotAt("checkbox", 0).toggle())
        slotAt("checkbox", 1).mouseClick()
        waitForIdle()
        assertTrue(textExists("Chosen: cheese, olives"))
        slotAt("checkbox", 2).mouseClick()
        waitForIdle()
        assertTrue(textExists("Chosen: cheese, olives"), "a disabled checkbox cannot be pressed")
        slotAt("checkbox", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("Chosen: olives"))
    }

    @Test
    fun forms1CheckboxParentSelectsEverythingAndShowsIndeterminate() = runComposeUiTest {
        forms1Root { Forms1CheckboxParent() }
        val parent = slotAt("checkbox", 0)
        assertEquals(ToggleableState.Indeterminate, parent.toggle(), "one of three selected")
        parent.mouseClick()
        waitForIdle()
        assertTrue(textExists("Selected: a, b, c"), "pressing an indeterminate parent selects all")
        assertEquals(ToggleableState.On, parent.toggle())
        parent.mouseClick()
        waitForIdle()
        assertTrue(textExists("Selected: "))
        assertEquals(ToggleableState.Off, parent.toggle())
        slotAt("checkbox", 2).mouseClick()
        waitForIdle()
        assertTrue(textExists("Selected: b"))
        assertEquals(ToggleableState.Indeterminate, parent.toggle())
    }

    @Test
    fun forms1CheckboxFieldErrorClearsWhenAccepted() = runComposeUiTest {
        forms1Root { Forms1CheckboxField() }
        assertTrue(textExists("You must accept the terms"))
        assertEquals("You must accept the terms", slot("checkbox").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error))
        slot("field-label").mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.On, slot("checkbox").toggle(), "pressing the field label toggles the checkbox")
        assertFalse(textExists("You must accept the terms"))
    }

    @Test
    fun forms1CheckboxControllerSetsMixedAndToggles() = runComposeUiTest {
        forms1Root { Forms1CheckboxController() }
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.Indeterminate, slot("checkbox").toggle())
        slotAt("button", 1).mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.On, slot("checkbox").toggle(), "toggle() turns indeterminate into checked")
    }

    // ------------------------------------------------------------ Toggle

    @Test
    fun forms1ToggleBasicEnterAndSpacePress() = runComposeUiTest {
        forms1Root { Forms1ToggleBasic() }
        assertEquals(Role.Button, slot("toggle").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        assertEquals(ToggleableState.Off, slot("toggle").toggle())
        slot("toggle").requestFocus()
        press(Key.Enter)
        assertTrue(textExists("Bold (on)"), "Enter presses a toggle")
        assertEquals(ToggleableState.On, slot("toggle").toggle())
        press(Key.Spacebar)
        assertTrue(textExists("Bold"), "Space presses it again")
        slot("toggle").mouseClick()
        waitForIdle()
        assertTrue(textExists("Bold (on)"))
    }

    @Test
    fun forms1ToggleMixedBecomesPressedOnAUserPress() = runComposeUiTest {
        forms1Root { Forms1ToggleMixed() }
        assertTrue(textExists("pressed=false mixed=true"))
        assertEquals(ToggleableState.Indeterminate, slot("toggle").toggle())
        slot("toggle").requestFocus()
        press(Key.Spacebar)
        assertTrue(textExists("pressed=true mixed=false"))
        assertEquals(ToggleableState.On, slot("toggle").toggle())
    }

    @Test
    fun forms1ToggleDisabledIsNotFocusableUnlessAsked() = runComposeUiTest {
        forms1Root { Forms1ToggleDisabled() }
        val plain = slotAt("toggle", 0)
        val focusable = slotAt("toggle", 1)
        assertFalse(plain.has(SemanticsActions.RequestFocus))
        assertTrue(focusable.has(SemanticsActions.RequestFocus))
        focusable.requestFocus()
        press(Key.Enter)
        plain.mouseClick()
        focusable.mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.Off, plain.toggle())
        assertEquals(ToggleableState.Off, focusable.toggle(), "disabled toggles never press")
        assertTrue(plain.has(SemanticsProperties.Disabled))
    }

    @Test
    fun forms1ToggleIconRendersItsPart() = runComposeUiTest {
        forms1Root { Forms1ToggleIcon() }
        assertEquals(1, slots("toggle-icon").size)
        assertTrue(textExists("→ (mirror=true)"), "the icon content receives ToggleIconState")
    }

    @Test
    fun forms1ToggleControllerFlipsAndPins() = runComposeUiTest {
        forms1Root { Forms1ToggleController() }
        assertTrue(textExists("Not pinned"))
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("Pinned"), "toggle() flips")
        slotAt("button", 1).mouseClick()
        waitForIdle()
        assertTrue(textExists("Pinned"), "setPressed(true) keeps it pressed")
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("Not pinned"))
    }

    @Test
    fun forms1ToggleGroupSingleReplacesAndDeselects() = runComposeUiTest {
        forms1Root { Forms1ToggleGroupSingle() }
        assertTrue(textExists("Alignment: left"))
        slotAt("toggle", 1).mouseClick()
        waitForIdle()
        assertTrue(textExists("Alignment: center"), "pressing another toggle unpresses the first")
        assertEquals(ToggleableState.Off, slotAt("toggle", 0).toggle())
        slotAt("toggle", 1).mouseClick()
        waitForIdle()
        assertTrue(textExists("Alignment: "), "pressing the pressed toggle deselects it")
        assertEquals(ToggleableState.Off, slotAt("toggle", 1).toggle())
    }

    @Test
    fun forms1ToggleGroupNotDeselectableKeepsOneOn() = runComposeUiTest {
        forms1Root { Forms1ToggleGroupSingle(deselectable = false) }
        slotAt("toggle", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("Alignment: left"), "the pressed toggle cannot be unpressed with deselectable = false")
    }

    @Test
    fun forms1ToggleGroupArrowsMoveFocusSpacePresses() = runComposeUiTest {
        forms1Root { Forms1ToggleGroupSingle() }
        slotAt("toggle", 0).requestFocus()
        press(Key.DirectionRight)
        assertTrue(slotAt("toggle", 1).focused(), "Right moves focus")
        assertTrue(textExists("Alignment: left"), "and only moves it")
        press(Key.Spacebar)
        assertTrue(textExists("Alignment: center"))
        press(Key.MoveEnd)
        assertTrue(slotAt("toggle", 2).focused())
        press(Key.DirectionRight)
        assertTrue(slotAt("toggle", 0).focused(), "the default loop wraps")
        press(Key.MoveEnd)
        press(Key.Enter)
        assertTrue(textExists("Alignment: right"), "Enter presses too")
    }

    @Test
    fun forms1ToggleGroupMultipleKeepsDocumentOrder() = runComposeUiTest {
        forms1Root { Forms1ToggleGroupMultiple() }
        assertTrue(textExists("Active:  (0)"))
        slotAt("toggle", 2).mouseClick()
        slotAt("toggle", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("Active: bold, underline (2)"), "values are reported in document order, not press order")
        assertTrue(textExists("[bold]") && textExists("[underline]") && textExists("italic"))
    }

    @Test
    fun forms1ToggleGroupVerticalUsesUpDownAndKeepsDisabledReachable() = runComposeUiTest {
        forms1Root { Forms1ToggleGroupVertical() }
        slotAt("toggle", 0).requestFocus()
        press(Key.DirectionRight)
        assertTrue(slotAt("toggle", 0).focused(), "Left/Right do nothing in a vertical group")
        press(Key.DirectionUp)
        assertTrue(slotAt("toggle", 0).focused(), "loop = false stops at the first toggle")
        press(Key.DirectionDown)
        assertTrue(slotAt("toggle", 1).focused(), "a disabled toggle is still reachable by arrows")
        assertTrue(slotAt("toggle", 1).has(SemanticsProperties.Disabled))
        press(Key.DirectionDown)
        assertTrue(slotAt("toggle", 2).focused())
        press(Key.DirectionDown)
        assertTrue(slotAt("toggle", 2).focused(), "loop = false stops at the last toggle")
        assertEquals(1, slots("toggle-group").size)
    }

    @Test
    fun forms1ToggleGroupItemCancelCancelsTheGroupChange() = runComposeUiTest {
        forms1Root { Forms1ToggleGroupCancel() }
        slotAt("toggle", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("free (ItemPress)"))
        slotAt("toggle", 1).mouseClick()
        waitForIdle()
        assertTrue(textExists("free (ItemPress)"), "the item callback canceled, the group callback never ran")
        assertEquals(ToggleableState.Off, slotAt("toggle", 1).toggle())
    }

    @Test
    fun forms1ToggleGroupControllerSetsAndToggles() = runComposeUiTest {
        forms1Root { Forms1ToggleGroupController() }
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertEquals(ToggleableState.On, slotAt("toggle", 0).toggle())
        assertEquals(ToggleableState.On, slotAt("toggle", 1).toggle())
        slotAt("button", 1).mouseClick()
        waitForIdle()
        assertTrue(textExists("Value: b"), "toggle(\"a\") unpressed a")
    }

    // ------------------------------------------------------------ Radio

    private fun SemanticsNodeInteraction.selected(): Boolean? = fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected)

    @Test
    fun forms1RadioBasicChecksSkipsDisabledAndWraps() = runComposeUiTest {
        forms1Root { Forms1RadioBasic() }
        assertTrue(textExists("Plan: pro") && textExists("Pro (selected)"))
        assertEquals(Role.RadioButton, slotAt("radio", 0).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        assertEquals(1, slots("radio-indicator").size, "only the checked radio composes its indicator")
        slotAt("radio", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("Plan: free"))
        slotAt("radio", 2).mouseClick()
        waitForIdle()
        assertTrue(textExists("Plan: free"), "a disabled radio cannot be pressed")
        slotAt("radio", 0).requestFocus()
        press(Key.DirectionDown)
        assertTrue(textExists("Plan: pro"), "arrows move and check")
        press(Key.DirectionDown)
        assertTrue(textExists("Plan: enterprise"), "the disabled radio is skipped")
        assertTrue(slotAt("radio", 3).focused())
        press(Key.DirectionDown)
        assertTrue(textExists("Plan: free"), "the default loop wraps")
    }

    @Test
    fun forms1RadioSpaceChecksEnterDoesNot() = runComposeUiTest {
        forms1Root { Forms1RadioUncontrolled() }
        slotAt("radio", 0).requestFocus()
        press(Key.Enter)
        assertTrue(textExists("none"), "Enter never checks a radio")
        press(Key.Spacebar)
        assertTrue(textExists("a via ItemPress (Keyboard)"))
        press(Key.DirectionRight)
        assertTrue(textExists("b via ListNavigation (Keyboard)"))
        slotAt("radio", 2).mouseClick()
        waitForIdle()
        assertTrue(textExists("c via ItemPress (Mouse)"))
        assertEquals(Role.RadioButton, slotAt("radio", 0).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        assertTrue(slotAt("radio", 2).selected() == true && slotAt("radio", 1).selected() == false)
    }

    @Test
    fun forms1RadioNullableValueCanBeCleared() = runComposeUiTest {
        forms1Root { Forms1RadioNullable() }
        assertTrue(textExists("Size: none"))
        assertTrue((0..2).none { slotAt("radio", it).selected() == true }, "nothing is checked")
        slotAt("radio", 1).mouseClick()
        waitForIdle()
        assertTrue(textExists("Size: m"))
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("Size: none"))
        assertEquals(false, slotAt("radio", 1).selected())
    }

    @Test
    fun forms1RadioReadOnlyMovesFocusButNeverChecks() = runComposeUiTest {
        forms1Root { Forms1RadioReadOnly() }
        slotAt("radio", 1).requestFocus()
        press(Key.DirectionDown)
        assertTrue(slotAt("radio", 2).focused(), "focus moves")
        press(Key.Spacebar)
        slotAt("radio", 0).mouseClick()
        waitForIdle()
        assertEquals(true, slotAt("radio", 1).selected(), "but the value stays")
        assertEquals(false, slotAt("radio", 2).selected())
    }

    @Test
    fun forms1RadioControllerSetsAndClears() = runComposeUiTest {
        forms1Root { Forms1RadioController() }
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("Value: b"))
        assertEquals(true, slotAt("radio", 1).selected())
        slotAt("button", 1).mouseClick()
        waitForIdle()
        assertTrue(textExists("Value: none"), "setValue(null) checks nothing")
    }

    // ------------------------------------------------------------ Segmented Control

    @Test
    fun forms1SegmentedBasicSelectsWithClickAndArrows() = runComposeUiTest {
        forms1Root { Forms1SegmentedBasic() }
        assertTrue(textExists("Selected: week"))
        assertEquals(1, slots("segmented-control-indicator").size)
        slotAt("segmented-control-item", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("Selected: day"))
        press(Key.DirectionRight)
        assertTrue(textExists("Selected: week"), "arrows move and select")
        assertEquals(Role.RadioButton, slotAt("segmented-control-item", 0).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
    }

    @Test
    fun forms1SegmentedUncontrolledSkipsDisabledAndReportsReasons() = runComposeUiTest {
        forms1Root { Forms1SegmentedUncontrolled() }
        assertTrue(textExists("[List]"))
        slotAt("segmented-control-item", 0).requestFocus()
        press(Key.DirectionRight)
        assertTrue(textExists("grid via ListNavigation") && textExists("[Grid]"))
        press(Key.DirectionRight)
        assertTrue(textExists("list via ListNavigation"), "the disabled item is skipped and the default loop wraps")
        press(Key.Enter)
        assertTrue(textExists("list via ListNavigation"), "Enter never checks")
        slotAt("segmented-control-item", 1).mouseClick()
        waitForIdle()
        assertTrue(textExists("grid via ItemPress"))
        slotAt("segmented-control-item", 2).mouseClick()
        waitForIdle()
        assertTrue(textExists("grid via ItemPress") && !textExists("[Map]"), "a disabled item cannot be pressed")
    }

    @Test
    fun forms1SegmentedVerticalArrowsWorkOnBothAxes() = runComposeUiTest {
        forms1Root { Forms1SegmentedVertical() }
        val items = { i: Int -> slotAt("segmented-control-item", i) }
        items(0).requestFocus()
        press(Key.DirectionUp)
        assertTrue(items(0).focused() && items(0).selected() == true, "loop = false stops at the first item")
        press(Key.DirectionRight)
        assertTrue(items(1).focused() && items(1).selected() == true, "Right also moves in a vertical control")
        press(Key.DirectionDown)
        assertTrue(items(2).focused() && items(2).selected() == true)
        press(Key.DirectionLeft)
        assertTrue(items(1).selected() == true)
    }

    @Test
    fun forms1SegmentedIndicatorFollowsSelectionAndHover() = runComposeUiTest {
        val seen = mutableListOf<SegmentedControlIndicatorState>()
        forms1Root { Forms1SegmentedIndicator { seen += it } }
        waitForIdle()
        val bounds = seen.last().bounds
        assertNotNull(bounds)
        assertEquals(0, bounds.left)
        assertEquals(60, bounds.width)
        assertEquals(24, bounds.height)
        slotAt("segmented-control-item", 2).mouseClick()
        waitForIdle()
        val moved = seen.last()
        assertEquals(120, moved.bounds?.left, "the indicator sits behind the checked item")
        assertEquals(0, moved.bounds?.right)
        assertEquals("Right", moved.direction.name, "the direction is the last move on screen")
        slotAt("segmented-control-item", 1).performMouseInput { moveTo(center) }
        waitForIdle()
        assertEquals(60, seen.last().bounds?.left, "followHover moves it behind the hovered item")
        assertEquals(true, seen.last().visible)
    }

    @Test
    fun forms1SegmentedReadOnlyMovesFocusButNeverChecks() = runComposeUiTest {
        forms1Root { Forms1SegmentedReadOnly() }
        slotAt("segmented-control-item", 1).requestFocus()
        press(Key.DirectionRight)
        assertTrue(slotAt("segmented-control-item", 2).focused())
        press(Key.Spacebar)
        slotAt("segmented-control-item", 0).mouseClick()
        waitForIdle()
        assertEquals(true, slotAt("segmented-control-item", 1).selected())
        assertEquals(false, slotAt("segmented-control-item", 2).selected())
    }

    @Test
    fun forms1SegmentedControllerSetsTheValue() = runComposeUiTest {
        forms1Root { Forms1SegmentedController() }
        assertTrue(textExists("Value: a"))
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertTrue(textExists("Value: b"))
    }

    // ------------------------------------------------------------ Slider

    private fun ComposeUiTest.now(thumb: Int = 0): Float =
        slotAt("slider-thumb", thumb).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)!!.current

    private fun ComposeUiTest.key(thumb: Int, first: Key) {
        slotAt("slider-thumb", thumb).requestFocus()
        waitForIdle()
        press(first)
    }

    @Test
    fun forms1SliderBasicKeysAndTrackPress() = runComposeUiTest {
        forms1Root { Forms1SliderBasic() }
        assertTrue(textExists("Volume: 30"))
        assertEquals(30f, now())
        key(0, Key.DirectionRight)
        assertEquals(31f, now())
        assertTrue(textExists("Volume: 31"))
        press(Key.DirectionUp)
        assertEquals(32f, now(), "Up also increases")
        press(Key.PageUp)
        assertEquals(42f, now(), "PageUp takes a large step (ten steps)")
        press(Key.DirectionDown, shift = true)
        assertEquals(32f, now(), "Shift+arrow takes a large step")
        press(Key.MoveEnd)
        assertEquals(100f, now())
        press(Key.MoveHome)
        assertEquals(0f, now())
        slot("slider-control").performMouseInput {
            moveTo(Offset(width * 0.75f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(75f, now(), "pressing the track moves the thumb there")
        assertTrue(slotAt("slider-thumb", 0).focused(), "and focuses it")
    }

    @Test
    fun forms1SliderCallbacksReportReasonsAndCommitOnce() = runComposeUiTest {
        forms1Root { Forms1SliderCallbacks() }
        key(0, Key.DirectionRight)
        assertTrue(textExists("Change: 1.0 StepKey"))
        assertTrue(textExists("Commit: 1.0 StepKey"), "a key step commits")
        slot("slider-control").performMouseInput {
            moveTo(Offset(width * 0.25f, height / 2f))
            press()
            moveTo(Offset(width * 0.5f, height / 2f))
        }
        waitForIdle()
        assertTrue(textExists("Change: 50.0 Drag"), "moving while pressed drags")
        assertTrue(textExists("Commit: 1.0 StepKey"), "nothing is committed while dragging")
        slot("slider-control").performMouseInput { release() }
        waitForIdle()
        assertTrue(textExists("Commit: 50.0 Drag"), "release commits once")
    }

    @Test
    fun forms1SliderControlledEchoesAndFollowsTheParent() = runComposeUiTest {
        forms1Root { Forms1SliderControlled() }
        assertEquals(40f, now())
        key(0, Key.DirectionRight)
        assertTrue(textExists("Volume 41.0"))
        slot("button").mouseClick()
        waitForIdle()
        assertTrue(textExists("Volume 0.0"))
        assertEquals(0f, now())
    }

    @Test
    fun forms1SliderStepsAndBounds() = runComposeUiTest {
        forms1Root { Forms1SliderSteps() }
        assertTrue(textExists("Value: 10"))
        key(0, Key.DirectionRight)
        assertEquals(15f, now())
        press(Key.PageUp)
        assertEquals(35f, now(), "largeStep = 20")
        press(Key.MoveEnd)
        assertEquals(50f, now())
        press(Key.MoveHome)
        assertEquals(10f, now(), "Home goes to min")
        assertEquals(10f..50f, slotAt("slider-thumb", 0).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)!!.range)
    }

    @Test
    fun forms1SliderFormatWritesPercent() = runComposeUiTest {
        forms1Root { Forms1SliderFormat() }
        assertTrue(textExists("Opacity: 50%"))
        key(0, Key.DirectionRight)
        assertTrue(textExists("Opacity: 55%"))
    }

    @Test
    fun forms1SliderRangeKeepsThumbsApart() = runComposeUiTest {
        forms1Root { Forms1SliderRange() }
        assertTrue(textExists("Price: 20 – 80"), "ranges are written with an en dash")
        assertEquals(2, slots("slider-thumb").size)
        key(0, Key.MoveEnd)
        assertEquals(75f, now(0), "the lower thumb stops five steps below the upper one")
        assertTrue(textExists("Price: 75 – 80"))
        key(1, Key.MoveHome)
        assertEquals(80f, now(1), "and the upper one five steps above the lower")
        key(1, Key.MoveEnd)
        assertTrue(textExists("Price: 75 – 100"))
    }

    @Test
    fun forms1SliderVerticalUpIncreases() = runComposeUiTest {
        forms1Root { Forms1SliderVertical() }
        key(0, Key.DirectionUp)
        assertEquals(51f, now(), "Up increases a vertical slider")
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        assertEquals(49f, now())
        slot("slider-control").performMouseInput {
            moveTo(Offset(width / 2f, height * 0.25f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(75f, now(), "the top of a vertical track is the maximum")
    }

    @Test
    fun forms1SliderThumbAlignmentCenterOverflowsEdgeStaysInside() = runComposeUiTest {
        forms1Root {
            Column {
                Forms1SliderThumbAlignment(ThumbAlignment.Center)
                Forms1SliderThumbAlignment(ThumbAlignment.Edge)
            }
        }
        val x = { name: String, i: Int -> slotAt(name, i).fetchSemanticsNode().positionInRoot.x }
        assertEquals(x("slider-track", 0), x("slider-track", 1))
        assertEquals(x("slider-track", 0) - 10f, x("slider-thumb", 0), "Center: the thumb's centre sits on the track start, so half of it overflows")
        assertEquals(x("slider-track", 1), x("slider-thumb", 1), "Edge: the thumb's edge touches the track start")
    }

    @Test
    fun forms1SliderStatesReadOnlyAndDisabled() = runComposeUiTest {
        forms1Root { Forms1SliderStates() }
        val readOnly = slotAt("slider-thumb", 0)
        val disabled = slotAt("slider-thumb", 1)
        readOnly.requestFocus()
        waitForIdle()
        assertTrue(readOnly.focused(), "a read-only thumb is focusable")
        press(Key.DirectionRight)
        press(Key.MoveEnd)
        assertEquals(30f, now(0), "but it never changes")
        slotAt("slider-control", 0).performMouseInput {
            moveTo(Offset(width * 0.9f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(30f, now(0))
        assertFalse(disabled.has(SemanticsActions.RequestFocus), "a disabled thumb is not focusable")
        assertTrue(disabled.has(SemanticsProperties.Disabled))
        assertEquals(60f, now(1))
    }

    @Test
    fun forms1SliderFieldNamesTheSliderAndFocusesTheFirstThumb() = runComposeUiTest {
        forms1Root { Forms1SliderField() }
        assertEquals(listOf("Brightness"), slot("slider").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        slot("field-label").mouseClick()
        waitForIdle()
        assertTrue(slotAt("slider-thumb", 0).focused(), "pressing the label focuses the slider's first thumb")
    }

    @Test
    fun forms1SliderControllerSetsValuesAndFocusesAThumb() = runComposeUiTest {
        forms1Root { Forms1SliderController() }
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertEquals(40f, now(0))
        assertEquals(60f, now(1))
        slotAt("button", 1).mouseClick()
        waitForIdle()
        assertTrue(slotAt("slider-thumb", 1).focused())
    }

    // ------------------------------------------------------------ Number Input

    private fun ComposeUiTest.numberText(): String? = slot("number-input-control").editable()

    @Test
    fun forms1NumberBasicButtonsKeysAndBounds() = runComposeUiTest {
        forms1Root { Forms1NumberBasic() }
        assertEquals("5", numberText())
        repeat(5) { slot("number-input-increment").mouseClick() }
        waitForIdle()
        assertEquals("10", numberText(), "each press of + steps once")
        assertTrue(textExists("+ (max)") && textExists("−"), "atBound is true for the button towards the reached bound")
        slot("number-input-increment").mouseClick()
        waitForIdle()
        assertEquals("10", numberText(), "the maximum holds")
        repeat(10) { slot("number-input-decrement").mouseClick() }
        waitForIdle()
        assertEquals("0", numberText())
        assertTrue(textExists("− (min)") && textExists("+"))
        slot("number-input-control").requestFocus()
        press(Key.DirectionUp)
        assertEquals("1", numberText(), "ArrowUp steps up")
    }

    @Test
    fun forms1NumberBasicTypingIsClampedOnCommit() = runComposeUiTest {
        forms1Root { Forms1NumberBasic() }
        slot("number-input-control").requestFocus()
        slot("number-input-control").performTextReplacement("42")
        waitForIdle()
        assertEquals("42", numberText(), "typing accepts a valid number as is")
        press(Key.Enter)
        assertEquals("10", numberText(), "Enter commits: clamped to max")
        slot("number-input-control").performTextReplacement("1x")
        waitForIdle()
        assertEquals("10", numberText(), "invalid text is rejected")
    }

    @Test
    fun forms1NumberControlledCommitsOnEnter() = runComposeUiTest {
        forms1Root { Forms1NumberControlled() }
        assertTrue(textExists("Quantity: 1.0"))
        slot("number-input-control").requestFocus()
        slot("number-input-control").performTextReplacement("150")
        waitForIdle()
        assertTrue(textExists("Quantity: 150.0"), "onValueChange reports typing before the commit")
        assertTrue(textExists("Committed: nothing yet"))
        press(Key.Enter)
        assertTrue(textExists("Quantity: 99.0"), "the commit clamps and reports the clamped value")
        assertTrue(textExists("Committed: 99.0 via InputCommit"))
        assertEquals("99", numberText())
        slot("number-input-control").performTextReplacement("")
        waitForIdle()
        assertTrue(textExists("Quantity: empty"), "an empty field is null")
    }

    @Test
    fun forms1NumberStepsUseStepLargeAndSmall() = runComposeUiTest {
        forms1Root { Forms1NumberSteps() }
        slot("number-input-control").requestFocus()
        press(Key.DirectionUp)
        assertEquals("10.5", numberText())
        press(Key.PageUp)
        assertEquals("15.5", numberText(), "PageUp takes largeStep")
        press(Key.DirectionDown, shift = true)
        assertEquals("10.5", numberText(), "Shift+arrow takes largeStep too")
        press(Key.DirectionUp, alt = true)
        assertEquals("10.6", numberText(), "Alt+arrow takes smallStep")
    }

    @Test
    fun forms1NumberFormatUsesSymbolsAndCurrency() = runComposeUiTest {
        forms1Root { Forms1NumberFormat() }
        val shown = numberText()
        assertEquals("1.234,50\u00A0€", shown, "comma-decimal symbols, grouping, currency after a no-break space")
        slot("number-input-control").requestFocus()
        slot("number-input-control").performTextReplacement("7,5")
        waitForIdle()
        press(Key.Enter)
        assertEquals("7,50\u00A0€", numberText(), "typed text is parsed with the same symbols and re-formatted on commit")
    }

    @Test
    fun forms1NumberDefaultValueIsSnappedToTheStepGrid() = runComposeUiTest {
        forms1Root { NumberInput(defaultValue = 1234.5) { NumberInputControl(Modifier.width(80.dp)) } }
        assertEquals("1,235", numberText(), "step = 1 snaps 1234.5 to a whole number")
    }

    @Test
    fun forms1NumberWheelStepsWhileFocused() = runComposeUiTest {
        forms1Root { Forms1NumberWheel() }
        slot("number-input-control").performMouseInput { moveTo(center); scroll(-1f) }
        waitForIdle()
        assertEquals("5", numberText(), "the wheel does nothing before the field has focus")
        slot("number-input-control").requestFocus()
        waitForIdle()
        slot("number-input-control").performMouseInput { moveTo(center); scroll(-1f) }
        waitForIdle()
        val up = numberText()
        slot("number-input-control").performMouseInput { moveTo(center); scroll(1f); scroll(1f) }
        waitForIdle()
        assertEquals("6", up, "scrolling up increments")
        assertEquals("4", numberText(), "scrolling down decrements")
    }

    @Test
    fun forms1NumberScrubDragsTheValue() = runComposeUiTest {
        forms1Root { Forms1NumberScrub() }
        assertTrue(textExists("idle"))
        slot("number-input-scrub-area").performMouseInput {
            moveTo(Offset(10f, 10f))
            press()
            moveBy(Offset(80f, 0f))
        }
        waitForIdle()
        assertEquals("10", numberText(), "80 px at 8 px per step is ten steps")
        assertTrue(textExists("↔ scrubbing") && textExists("…"), "the cursor part shows while scrubbing")
        slot("number-input-scrub-area").performMouseInput { release() }
        waitForIdle()
        assertFalse(textExists("↔ scrubbing"))
        assertTrue(textExists("idle"))
        slot("number-input-scrub-area").performMouseInput {
            moveTo(Offset(10f, 10f))
            press()
            release()
        }
        waitForIdle()
        assertEquals("10", numberText(), "a press without movement changes nothing")
    }

    @Test
    fun forms1NumberStatesReadOnlyAndDisabled() = runComposeUiTest {
        forms1Root { Forms1NumberStates() }
        val readOnly = slotAt("number-input-control", 0)
        val disabled = slotAt("number-input-control", 1)
        slot("number-input-increment").mouseClick()
        waitForIdle()
        readOnly.requestFocus()
        press(Key.DirectionUp)
        assertEquals("3", readOnly.editable(), "a read-only field does not step")
        assertTrue(disabled.has(SemanticsProperties.Disabled))
        assertFalse(disabled.has(SemanticsActions.RequestFocus))
        assertEquals("4", disabled.editable())
    }

    @Test
    fun forms1NumberControllerStepsSetsAndEmpties() = runComposeUiTest {
        forms1Root { Forms1NumberController() }
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertEquals("11", numberText(), "a large step is ten steps")
        slotAt("button", 1).mouseClick()
        waitForIdle()
        assertEquals("10", numberText())
        slotAt("button", 2).mouseClick()
        waitForIdle()
        assertEquals("", numberText())
    }

    // ------------------------------------------------------------ OTP Input

    private fun ComposeUiTest.otp(index: Int = 0): SemanticsNodeInteraction = slotAt("otp-input", index)

    private fun ComposeUiTest.slotChars(): String =
        slots("otp-input-slot").joinToString("") { n -> n.allTexts().firstOrNull() ?: "?" }

    @Test
    fun forms1OtpBasicTypingFillsSlotsAndShowsTheCaret() = runComposeUiTest {
        forms1Root { Forms1OtpBasic() }
        assertEquals("······", slotChars())
        otp().requestFocus()
        waitForIdle()
        assertEquals("|·····", slotChars(), "the first empty slot shows the fake caret while focused")
        otp().performTextInput("1")
        otp().performTextInput("a") // not a digit: dropped
        otp().performTextInput("2")
        waitForIdle()
        assertEquals("12", otp().editable())
        assertEquals("12|···", slotChars())
        otp().performTextInput("3456")
        waitForIdle()
        assertEquals("123456", otp().editable())
        assertEquals("123456", slotChars())
        otp().performTextInput("7")
        waitForIdle()
        assertEquals("123456", otp().editable(), "typing into a full code is ignored")
        assertEquals(1, slots("otp-input-separator").size)
        assertEquals(2, slots("otp-input-group").size)
    }

    @Test
    fun forms1OtpPasteStripsSeparatorsAndFillsEverySlot() = runComposeUiTest {
        forms1Root { Forms1OtpBasic() }
        otp().performTextInput("123-456")
        waitForIdle()
        assertEquals("123456", otp().editable(), "separators and other characters outside the pattern vanish")
        assertEquals("123456", slotChars())
    }

    @Test
    fun forms1OtpCallbacksReportReasonsAndCommitOnlyWhenFull() = runComposeUiTest {
        forms1Root { Forms1OtpCallbacks() }
        otp().performTextInput("1")
        otp().performTextInput("2")
        waitForIdle()
        assertTrue(textExists("Change: 12 (InputChange)"), "typing one character at a time is an input change")
        assertTrue(textExists("incomplete"))
        assertTrue(textExists("Commit: not verified"))
        otp().performTextInput("3")
        otp().performTextInput("4")
        waitForIdle()
        assertTrue(textExists("Commit: verifying 1234"), "the commit fires when the last slot is filled")
        assertTrue(textExists("complete"))
        otp().requestFocus()
        press(Key.Backspace)
        assertTrue(textExists("Change: 123 (InputChange)"))
        assertTrue(textExists("incomplete"))
        assertTrue(textExists("Commit: verifying 1234"), "deleting never commits")
        otp().performTextInput("9")
        waitForIdle()
        assertTrue(textExists("Commit: verifying 1239"))
    }

    @Test
    fun forms1OtpPasteReportsThePasteReason() = runComposeUiTest {
        forms1Root { Forms1OtpCallbacks() }
        otp().performTextInput("9-8-7-6")
        waitForIdle()
        assertTrue(textExists("Change: 9876 (Paste)"), "a multi-character insert (paste, autofill, IME commit) is a paste")
        assertTrue(textExists("Commit: verifying 9876"))
    }

    @Test
    fun forms1OtpUndoAndRedo() = runComposeUiTest {
        forms1Root { Forms1OtpCallbacks() }
        otp().requestFocus()
        otp().performTextInput("1")
        otp().performTextInput("2")
        otp().performTextInput("3")
        waitForIdle()
        assertEquals("123", otp().editable())
        press(Key.Z, ctrl = true)
        val undone = otp().editable()
        assertTrue(undone != "123" && "123".startsWith(undone.orEmpty()), "Ctrl+Z undoes ($undone)")
        assertTrue(textExists("Change: $undone (Undo)"))
        press(Key.Y, ctrl = true)
        assertEquals("123", otp().editable(), "Ctrl+Y redoes")
        assertTrue(textExists("Change: 123 (Redo)"))
        press(Key.Z, ctrl = true)
        press(Key.Z, ctrl = true, shift = true)
        assertEquals("123", otp().editable(), "Ctrl+Shift+Z redoes too")
    }

    @Test
    fun forms1OtpPatternAcceptsOnlyHexCharacters() = runComposeUiTest {
        forms1Root { Forms1OtpPattern() }
        otp().performTextInput("zA9g!")
        waitForIdle()
        assertEquals("A9", otp().editable())
        otp().performTextInput("f")
        waitForIdle()
        assertEquals("A9f", otp().editable())
    }

    @Test
    fun forms1OtpControlledFollowsTheParent() = runComposeUiTest {
        forms1Root { Forms1OtpControlled() }
        otp().performTextInput("12")
        waitForIdle()
        assertTrue(textExists("Code: '12'"))
        slot("button").mouseClick()
        waitForIdle()
        assertTrue(textExists("Code: ''"))
        assertEquals("", otp().editable())
    }

    @Test
    fun forms1OtpControllerFillsLikeTypingAndClears() = runComposeUiTest {
        forms1Root { Forms1OtpController() }
        slotAt("button", 0).mouseClick()
        waitForIdle()
        assertEquals("1234", otp().editable(), "setValue filters and truncates like typing")
        slotAt("button", 1).mouseClick()
        waitForIdle()
        assertEquals("", otp().editable())
    }

    @Test
    fun forms1OtpClickingAFilledSlotSelectsItSoTypingReplacesIt() = runComposeUiTest {
        forms1Root { Forms1OtpControlled() }
        otp().performTextInput("1234")
        waitForIdle()
        slotAt("otp-input-slot", 1).mouseClick()
        waitForIdle()
        assertTrue(otp().focused())
        otp().performTextInput("9")
        waitForIdle()
        assertEquals("1934", otp().editable())
    }

    @Test
    fun forms1OtpStatesReadOnlyAndDisabled() = runComposeUiTest {
        forms1Root { Forms1OtpStates() }
        val readOnly = otp(0)
        val disabled = otp(1)
        assertEquals("1234", readOnly.editable())
        val _ = runCatching { readOnly.performTextInput("9") } // a read-only field exposes no text-insertion action
        assertEquals("1234", readOnly.editable(), "a read-only code does not change")
        assertTrue(disabled.has(SemanticsProperties.Disabled))
        assertFalse(disabled.has(SemanticsActions.RequestFocus))
        assertEquals("56", disabled.editable())
    }
}
