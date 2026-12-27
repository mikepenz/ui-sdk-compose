package com.mikepenz.uisdk.components.checkbox

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.NoTransition
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.agentKey
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.agentReplacement
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.rememberPartTransition
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItems
import com.mikepenz.uisdk.components.controlsupport.PressKeys
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.ClaimField
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldGroupControl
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
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.number.CheckedState

/** Why a [Checkbox] changed. `Reset`/`Restore` exist for hosts that implement form reset / state restoration. */
public enum class CheckboxReason { Press, Reset, Restore, Imperative }

/** Why a [CheckboxGroup] value changed. */
public enum class CheckboxGroupReason { ItemPress, Reset, Restore, Imperative }

/**
 * State of every [Checkbox] part.
 * [startingStyle], [endingStyle] and [completeTransition] are set on an animated indicator only.
 */
public data class CheckboxState(
    val checked: CheckedState,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val invalid: Boolean,
    val interaction: InteractionState,
    val startingStyle: Boolean = false,
    val endingStyle: Boolean = false,
    val completeTransition: () -> Unit = NoTransition,
) {
    /** `data-indeterminate`. */
    val indeterminate: Boolean get() = checked == CheckedState.Indeterminate
}

/** State of a [CheckboxGroup]. */
public data class CheckboxGroupState<out T>(val value: Set<T>, val disabled: Boolean, val readOnly: Boolean, val required: Boolean, val invalid: Boolean = false)

/** Imperative API of a [Checkbox]. Write methods return `false` when canceled. */
@Stable
public class CheckboxApi internal constructor(
    private val state: ControllableState<CheckedState, CheckboxReason>,
    private val focusRequester: FocusRequester,
) {
    /** The current tri-state. */
    public val checked: CheckedState get() = state.value

    /** Sets the tri-state, reporting [reason]. */
    public fun setChecked(checked: CheckedState, reason: CheckboxReason = CheckboxReason.Imperative): Boolean =
        state.change(checked, reason, ChangeSource.Programmatic)

    /** Presses the checkbox (indeterminate becomes checked). */
    public fun toggle(reason: CheckboxReason = CheckboxReason.Imperative): Boolean = setChecked(state.value.toggled(), reason)

    /** Focuses the checkbox. */
    public fun focus() {
        try {
            focusRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }
}

/** Imperative API of a [CheckboxGroup]. */
@Stable
public class CheckboxGroupApi<T : Any> internal constructor(private val group: CheckboxGroupContext) {
    /** Current checked values, in checkbox order. */
    @Suppress("UNCHECKED_CAST")
    public val value: Set<T> get() = group.value.toSet() as Set<T>

    /** Replaces the checked values, reporting [reason]; returns `false` when canceled. */
    public fun setValue(value: Set<T>, reason: CheckboxGroupReason = CheckboxGroupReason.Imperative): Boolean =
        group.commit(value.toList(), reason, ChangeSource.Programmatic)

    /** Focuses the first enabled checkbox. */
    public fun focus() {
        group.focus()
    }
}

/** Creates the controller handed to a [Checkbox]. */
@Composable
public fun rememberCheckboxController(): Controller<CheckboxApi> = rememberController()

/** Creates the controller handed to a [CheckboxGroup]. */
@Composable
public fun <T : Any> rememberCheckboxGroupController(): Controller<CheckboxGroupApi<T>> = rememberController()

/** Shared state of a [CheckboxGroup] with its checkboxes. */
@Stable
internal class CheckboxGroupContext(
    private val state: ControllableState<List<Any>, CheckboxGroupReason>,
    private val allValuesParam: () -> List<Any>?,
) {
    var disabled: Boolean = false
    var readOnly: Boolean = false
    private class Entry(val value: Any, var enabled: Boolean, val focus: FocusRequester) {
        var locked = false
        var onCheckedChange: ((CheckedState, ChangeDetails<CheckboxReason>) -> Unit)? = null
    }
    private val entries = mutableStateListOf<Entry>()

    val value: List<Any> get() = ordered(state.value)

    /** Focuses the first enabled checkbox of the group. */
    fun focus() {
        try {
            entries.firstOrNull { it.enabled }?.focus?.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }

    fun register(value: Any, enabled: Boolean, focus: FocusRequester): () -> Unit {
        val entry = Entry(value, enabled, focus)
        entries.add(entry)
        return { entries.remove(entry) }
    }

    fun setEnabled(value: Any, enabled: Boolean) {
        entries.firstOrNull { it.value == value }?.enabled = enabled
    }

    /** What the actions need to know about the checkbox of [value] beyond whether it is enabled. */
    fun setAgent(value: Any, locked: Boolean, onCheckedChange: ((CheckedState, ChangeDetails<CheckboxReason>) -> Unit)?) {
        entries.firstOrNull { it.value == value }?.let {
            it.locked = locked
            it.onCheckedChange = onCheckedChange
        }
    }

    /**
     * The checkbox of [value] is left as it is: it has none here, it is disabled or read-only, which a person cannot
     * change either, or it is hidden from the agent.
     */
    private fun fixed(value: Any): Boolean = entries.none { it.value == value && it.enabled && !it.locked } || agentHides(this, value)

    /** `setValue` of an agent: the checkboxes named by [values] get checked, the others a person can reach unchecked. */
    fun agentSetValue(values: List<String>): String? =
        withAgentItems(values, entries.map { it.value }, ::fixed, multiple = true) { chosen ->
            agentCommit(agentReplacement(state.value, chosen, ::fixed))
        }

    /** `setChecked` of an agent on the checkbox of [value]. */
    fun agentSetValue(value: Any, checked: Boolean): String? = agentCommit(if (checked) state.value + value else state.value - value)

    /** `setAll` of an agent: what a press on the parent checkbox changes, without what no person can change. */
    fun agentSetAll(checked: Boolean): String? {
        val targets = controlled().filter { value -> entries.none { it.value == value } || !fixed(value) }
        val next = if (checked) state.value + targets else state.value - targets.toSet()
        val there = controlled().all { (it in state.value) == checked }
        return if (next.toSet() == state.value.toSet() && !there) AgentRefusal.UNAVAILABLE else agentCommit(next)
    }

    /** Changes to [next] as an agent, telling each checkbox that changes first; one cancel refuses all of it. */
    private fun agentCommit(next: List<Any>): String? {
        val now = state.value.toSet()
        if (now == next.toSet()) return null
        entries.filter { (it.value in now) != (it.value in next) }.forEach { entry ->
            val details = ChangeDetails(CheckboxReason.Imperative, ChangeSource.Agent)
            entry.onCheckedChange?.invoke(CheckedState.of(entry.value in next), details)
            if (details.canceled) return AgentRefusal.CANCELED
        }
        return agentChange(isThere = false) { commit(next, CheckboxGroupReason.Imperative, ChangeSource.Agent) }
    }

    /** Values the parent checkbox controls: `allValues` when given, otherwise the enabled registered checkboxes. */
    fun controlled(): List<Any> = allValuesParam() ?: entries.filter { it.enabled }.map { it.value }.distinct()

    private fun ordered(values: List<Any>): List<Any> {
        val order = allValuesParam() ?: entries.map { it.value }
        return values.distinct().sortedBy { order.indexOf(it).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    }

    fun parentState(): CheckedState = CheckedState.parentOf(state.value, controlled())

    fun commit(next: List<Any>, reason: CheckboxGroupReason, source: ChangeSource): Boolean {
        val sorted = ordered(next)
        if (sorted == value) return false
        return state.change(sorted, reason, source)
    }

    fun pressItem(item: Any, source: ChangeSource): Boolean {
        val current = state.value
        val next = if (item in current) current - item else current + item
        return commit(next, CheckboxGroupReason.ItemPress, source)
    }

    fun pressParent(source: ChangeSource): Boolean {
        val all = controlled()
        val selected = state.value
        val target = CheckedState.toggleAll(selected, all)
        val untouched = selected.filter { it !in all }
        return commit(untouched + target, CheckboxGroupReason.ItemPress, source)
    }

    fun nextParentState(): CheckedState = parentState().toggled()
}

internal val LocalCheckboxGroup: ProvidableCompositionLocal<CheckboxGroupContext?> = staticCompositionLocalOf { null }

/** Parts of a [Checkbox]. */
@UiPartScope
public class CheckboxScope internal constructor(
    /**
     * The controller API of this checkbox, for parts of your own. In a [CheckboxGroup] it holds the checkbox's own
     * value, not the group's: read what is checked from the [CheckboxState].
     */
    public val api: CheckboxApi,
    initial: CheckboxState,
) {
    internal var state: CheckboxState by mutableStateOf(initial)

    /**
     * `CheckboxIndicator`: visible while checked or indeterminate; [keepMounted] keeps it composed (and visible to
     * the content, which reads the state) while unchecked. [render] draws the element of the part instead
     * ([PartRender]).
     * With [animated] it stays composed after unchecking with `endingStyle` set, until you call `completeTransition()`;
     * `startingStyle` is set for the first frame after checking.
     */
    @Composable
    public fun CheckboxIndicator(
        modifier: Modifier = Modifier,
        keepMounted: Boolean = false,
        animated: Boolean = false,
        render: PartRender<CheckboxState>? = null,
        content: @Composable (CheckboxState) -> Unit = {},
    ) {
        val transition = rememberPartTransition(state.checked != CheckedState.Unchecked, animated)
        val current = state.copy(startingStyle = transition.startingStyle, endingStyle = transition.endingStyle, completeTransition = transition.complete)
        if (keepMounted || transition.mounted) {
            PartElement(
                render,
                current,
                library = modifier,
                wiring = Modifier.uiSlot("checkbox-indicator"),
                content = { content(current) },
            )
        }
    }
}

/**
 * ui-sdk `Checkbox`: tri-state ([CheckedState]) checkbox. Space toggles (indeterminate becomes checked), Enter never
 * toggles, Tab moves. Inside a [CheckboxGroup] pass the checkbox's [value]; [parent] makes it the group's
 * select-all checkbox (checked when every value is selected, indeterminate when some are).
 *
 * [render] draws the element of the checkbox instead ([PartRender]).
 *
 * For agents it declares the named action `setChecked(checked)`, off until the app's policy lists
 * `checkbox.setChecked`. It is refused when the checkbox is disabled or read-only and when the change is canceled, and
 * reports [CheckboxReason.Imperative] with `ChangeSource.Agent`; in a group the group's value changes as with a press,
 * with [CheckboxGroupReason.Imperative]. A checkbox of a group publishes its [value] as its agent value, and
 * `checkbox-group.setValue` names it by that or by its label, unless it is hidden from the agent.
 */
@Composable
public fun Checkbox(
    modifier: Modifier = Modifier,
    value: Any? = null,
    checked: CheckedState? = null,
    defaultChecked: CheckedState = CheckedState.Unchecked,
    onCheckedChange: ((CheckedState, ChangeDetails<CheckboxReason>) -> Unit)? = null,
    parent: Boolean = false,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<CheckboxApi>? = null,
    name: String? = null,
    render: PartRender<CheckboxState>? = null,
    content: @Composable CheckboxScope.(CheckboxState) -> Unit,
) {
    val own = rememberControllable(checked, defaultChecked, onCheckedChange)
    own.observedKey = "checked"
    val group = LocalCheckboxGroup.current
    val off = fieldDisabled(disabled) || group?.disabled == true
    own.editable = { !off && !readOnly }
    val locked = readOnly || group?.readOnly == true
    val isInvalid = fieldInvalid(invalid)
    val focus = remember { FocusRequester() }
    if (group != null && value != null && !parent) {
        DisposableEffect(group, value) {
            val dispose = group.register(value, !off, focus)
            onDispose(dispose)
        }
        androidx.compose.runtime.SideEffect {
            group.setEnabled(value, !off)
            group.setAgent(value, locked, onCheckedChange)
        }
    }
    val current: CheckedState = when {
        group != null && parent -> group.parentState()
        group != null && value != null -> CheckedState.of(value in group.value)
        else -> own.value
    }
    val api = remember(own, focus) { CheckboxApi(own, focus) }
    controller?.AttachEffect(api)
    // A checkbox of a group is submitted by its group; the parent checkbox is not a value of its own.
    if (group == null || (value == null && !parent)) {
        FormControlEffect(
            values = { if (own.value == CheckedState.Checked) listOf(value ?: "on") else emptyList() },
            name = name,
            disabled = off,
            required = required,
            onReset = {
                resetTarget(own.isControlled, defaultChecked, CheckedState.Unchecked)?.let { own.change(it, CheckboxReason.Reset) }
            },
            onRestore = { values -> own.change(CheckedState.of(values.any { it != false }), CheckboxReason.Restore) },
            focus = { focus.tryFocus() },
        )
    }
    val interaction = rememberInteractionState(disabled = off)
    val snapshot = CheckboxState(current, off, locked, required, isInvalid, interaction.value)
    val press = { source: ChangeSource ->
        if (!off && !locked) {
            when {
                group != null && parent -> notifyThen(onCheckedChange, group.nextParentState(), source) { group.pressParent(source) }
                group != null && value != null -> notifyThen(onCheckedChange, CheckedState.of(value !in group.value), source) { group.pressItem(value, source) }
                else -> own.change(own.value.toggled(), CheckboxReason.Press, source)
            }
        }
    }
    val scope = remember(api) { CheckboxScope(api, snapshot) }
    scope.state = snapshot
    val gate = rememberAgentActionGate(disabled = off, readOnly = locked)
    val actions = listOf(
        gate.booleanAction("setChecked", "checked") { checked ->
            val wanted = CheckedState.of(checked)
            when {
                group != null && (parent || value != null) -> {
                    val now = if (parent) group.parentState() else CheckedState.of(value in group.value)
                    if (now == wanted) {
                        null
                    } else {
                        val details = ChangeDetails(CheckboxReason.Imperative, ChangeSource.Agent)
                        // The parent tells its own callback; a checkbox of a value is told as the group changes.
                        if (parent) onCheckedChange?.invoke(wanted, details)
                        when {
                            details.canceled -> AgentRefusal.CANCELED
                            parent -> group.agentSetAll(checked)
                            else -> group.agentSetValue(value!!, checked)
                        }
                    }
                }
                else -> own.agentRequest(wanted, CheckboxReason.Imperative)
            }
        },
    )
    PartElement(
        render,
        snapshot,
        library = modifier,
        wiring = Modifier
            .uiSlot("checkbox")
            .observedControl(own)
            .agentActions(actions)
            // A checkbox of a group is one of its items: `checkbox-group.setValue` names it by this or by its label.
            .agentPart(value = value?.takeIf { group != null && !parent }?.let(::agentKey), fallbackName = agentKey(value))
            .then(if (group != null && value != null && !parent) Modifier.agentOption(group, value) else Modifier)
            .interactionTracking(interaction, focusable = false)
            .focusRequester(focus)
            .submitFormOnEnter()
            .fieldControl(disabled = off, required = required, invalid = isInvalid, onPress = { press(ChangeSource.Mouse) })
            .uiPress(enabled = !off, keys = PressKeys.SpaceOnly) { press(it) }
            .uiRole(UiRole.Checkbox, checked = current == CheckedState.Checked, mixed = current == CheckedState.Indeterminate, disabled = off),
        content = { scope.content(snapshot) },
    )
}

private fun notifyThen(
    callback: ((CheckedState, ChangeDetails<CheckboxReason>) -> Unit)?,
    next: CheckedState,
    source: ChangeSource,
    apply: () -> Unit,
) {
    val details = ChangeDetails(CheckboxReason.Press, source)
    callback?.invoke(next, details)
    if (!details.canceled) apply()
}

/**
 * ui-sdk `CheckboxGroup`: owns the set of checked [value]s of its checkboxes (in checkbox order). [allValues] names
 * every value the [Checkbox] with `parent = true` controls; without it the enabled registered checkboxes are used.
 * [render] draws the element of the group instead ([PartRender]).
 *
 * For agents it declares the named actions `setValue(item…)` and `setAll(checked)`, each off until the app's policy lists
 * it (`checkbox-group.setValue`). An item is named by the value of its checkbox. Disabled and read-only checkboxes, and
 * those hidden from the agent, stay as they are. The checkboxes an action changes get their `onCheckedChange` first; a cancel there or in `onValueChange`
 * refuses the whole action. Changes report [CheckboxGroupReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun <T : Any> CheckboxGroup(
    modifier: Modifier = Modifier,
    value: Set<T>? = null,
    defaultValue: Set<T> = emptySet(),
    onValueChange: ((Set<T>, ChangeDetails<CheckboxGroupReason>) -> Unit)? = null,
    allValues: Set<T>? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<CheckboxGroupApi<T>>? = null,
    name: String? = null,
    render: PartRender<CheckboxGroupState<T>>? = null,
    content: @Composable (CheckboxGroupState<T>) -> Unit,
) {
    @Suppress("UNCHECKED_CAST")
    val report: ((List<Any>, ChangeDetails<CheckboxGroupReason>) -> Unit)? =
        onValueChange?.let { callback -> { next, details -> callback(next.toSet() as Set<T>, details) } }
    val state = rememberControllable(value?.toList<Any>(), defaultValue.toList<Any>(), report)
    state.editable = { !disabled && !readOnly }
    var latestAll by remember { mutableStateOf<List<Any>?>(null) }
    latestAll = allValues?.toList()
    val context = remember(state) { CheckboxGroupContext(state) { latestAll } }
    context.disabled = fieldDisabled(disabled)
    context.readOnly = readOnly
    val isInvalid = fieldInvalid(invalid)
    controller?.AttachEffect(remember(context) { CheckboxGroupApi<T>(context) })
    FormControlEffect(
        values = { context.value },
        name = name,
        disabled = context.disabled,
        required = required,
        onReset = {
            resetTarget(state.isControlled, defaultValue.toList<Any>(), emptyList())?.let {
                context.commit(it, CheckboxGroupReason.Reset, ChangeSource.Programmatic)
            }
        },
        onRestore = { values ->
            context.commit(values.filterNotNull(), CheckboxGroupReason.Restore, ChangeSource.Programmatic)
        },
        focus = context::focus,
    )
    val gate = rememberAgentActionGate(disabled = context.disabled, readOnly = readOnly)
    val actions = listOf(
        gate.action("setValue", AgentArg("item", item = true, rest = true), run = context::agentSetValue),
        gate.booleanAction("setAll", "checked", run = context::agentSetAll),
    )
    CompositionLocalProvider(LocalCheckboxGroup provides context) {
        @Suppress("UNCHECKED_CAST")
        val groupState = CheckboxGroupState(context.value.toSet() as Set<T>, context.disabled, readOnly, required, isInvalid)
        PartElement(
            render,
            groupState,
            library = modifier,
            wiring = Modifier
                .uiSlot("checkbox-group")
                .agentActions(actions)
                .fieldGroupControl(disabled = context.disabled, required = required, invalid = isInvalid, onPress = context::focus),
            content = { ClaimField { content(groupState) } },
        )
    }
}
