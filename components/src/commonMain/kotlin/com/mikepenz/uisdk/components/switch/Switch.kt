package com.mikepenz.uisdk.components.switch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.PressKeys
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.components.form.submitFormOnEnter
import com.mikepenz.uisdk.components.form.tryFocus
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.observedControl
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState

/** Why a [Switch] changed. `Reset`/`Restore` exist for hosts that implement form reset / state restoration. */
public enum class SwitchReason { Press, Reset, Restore, Imperative }

/** State of every [Switch] part. */
// region link-switch-state
public data class SwitchState(
    val checked: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val invalid: Boolean,
    val interaction: InteractionState,
)
// endregion link-switch-state

/** Imperative API of a [Switch] (ui-sdk `createSwitchController`). Write methods return `false` when canceled. */
@Stable
public class SwitchApi internal constructor(
    private val state: ControllableState<Boolean, SwitchReason>,
    private val focusRequester: FocusRequester,
) {
    /** The current value. */
    public val checked: Boolean get() = state.value

    /** Sets the value, reporting [reason]. */
    public fun setChecked(checked: Boolean, reason: SwitchReason = SwitchReason.Imperative): Boolean =
        state.change(checked, reason, ChangeSource.Programmatic)

    /** Flips the value, reporting [reason]. */
    public fun toggle(reason: SwitchReason = SwitchReason.Imperative): Boolean = setChecked(!state.value, reason)

    /** Focuses the switch. */
    public fun focus() {
        try {
            focusRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }
}

/** Creates the controller handed to a [Switch]. */
@Composable
public fun rememberSwitchController(): Controller<SwitchApi> = rememberController()

/** Parts of a [Switch]. */
@UiPartScope
public class SwitchScope internal constructor(
    /** The controller API of this switch, for parts of your own. */
    public val api: SwitchApi,
    initial: SwitchState,
) {
    internal var state: SwitchState by mutableStateOf(initial)

    /** `SwitchThumb`: receives the switch state; position/animate it from `checked`. */
    @Composable
    public fun SwitchThumb(
        modifier: Modifier = Modifier,
        render: PartRender<SwitchState>? = null,
        content: @Composable (SwitchState) -> Unit = {},
    ) {
        val current = state
        PartElement(render, current, library = modifier, wiring = Modifier.uiSlot("switch-thumb"), content = { content(current) })
    }
}

/**
 * ui-sdk `Switch`: a role-`switch` toggle. Space toggles, Enter never does (it is left to the form), Tab moves. A
 * [readOnly] switch is focusable but cannot change. Inside a `Field` the label, description and error are wired and
 * pressing the field label toggles it.
 *
 * For agents it declares the named action `setChecked(checked)`, off until the app's policy lists `switch.setChecked`.
 * It is refused when the switch is disabled or read-only or [onCheckedChange] cancels, and reports
 * [SwitchReason.Imperative] with `ChangeSource.Agent`.
 *
 * [render] draws the element of the switch instead, and the `render` of [SwitchScope.SwitchThumb] that of the thumb
 * ([PartRender]).
 */
@Composable
public fun Switch(
    modifier: Modifier = Modifier,
    checked: Boolean? = null,
    defaultChecked: Boolean = false,
    onCheckedChange: ((Boolean, ChangeDetails<SwitchReason>) -> Unit)? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<SwitchApi>? = null,
    name: String? = null,
    render: PartRender<SwitchState>? = null,
    content: @Composable SwitchScope.(SwitchState) -> Unit,
) {
    // region link-switch-binding
    val state = rememberControllable(checked, defaultChecked, onCheckedChange)
    state.observedKey = "checked"
    // endregion link-switch-binding
    val off = fieldDisabled(disabled)
    state.editable = { !off && !readOnly }
    val isInvalid = fieldInvalid(invalid)
    val focus = remember { FocusRequester() }
    val api = remember(state, focus) { SwitchApi(state, focus) }
    controller?.AttachEffect(api)
    FormControlEffect(
        values = { if (state.value) listOf("on") else emptyList() },
        name = name,
        disabled = off,
        required = required,
        onReset = { resetTarget(state.isControlled, defaultChecked, false)?.let { state.change(it, SwitchReason.Reset) } },
        onRestore = { values -> state.change(values.any { it != false }, SwitchReason.Restore) },
        focus = { focus.tryFocus() },
    )
    val interaction = rememberInteractionState(disabled = off)
    val current = SwitchState(state.value, off, readOnly, required, isInvalid, interaction.value)
    val toggle = { source: ChangeSource ->
        if (!off && !readOnly) state.change(!state.value, SwitchReason.Press, source)
    }
    val scope = remember(api) { SwitchScope(api, current) }
    scope.state = current
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    val actions = listOf(gate.booleanAction("setChecked", "checked") { state.agentRequest(it, SwitchReason.Imperative) })
    // region link-switch-wiring
    PartElement(
        render,
        current,
        library = modifier,
        wiring = Modifier
            .uiSlot("switch")
            .observedControl(state)
            .agentActions(actions)
            .submitFormOnEnter()
            .interactionTracking(interaction, focusable = false)
            .focusRequester(focus)
            .fieldControl(disabled = off, required = required, invalid = isInvalid, onPress = { toggle(ChangeSource.Mouse) })
            .uiPress(enabled = !off, keys = PressKeys.SpaceOnly) { toggle(it) }
            .uiRole(UiRole.Switch, checked = state.value, disabled = off),
        content = { scope.content(current) },
    )
    // endregion link-switch-wiring
}
