package com.mikepenz.uisdk.components.radio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.common.NoTransition
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentItemValue
import com.mikepenz.uisdk.components.common.agentKey
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.rememberPartTransition
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItem
import com.mikepenz.uisdk.components.field.ClaimField
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldGroupControl
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.submitFormOnEnter
import com.mikepenz.uisdk.components.roving.KeyFlags
import com.mikepenz.uisdk.components.roving.Opt
import com.mikepenz.uisdk.components.roving.pressable
import com.mikepenz.uisdk.components.roving.rememberEntry
import com.mikepenz.uisdk.components.roving.rememberOptionalControllable
import com.mikepenz.uisdk.components.roving.rememberPosition
import com.mikepenz.uisdk.components.roving.rememberRovingGroup
import com.mikepenz.uisdk.components.roving.rovingGroup
import com.mikepenz.uisdk.components.roving.rovingItem
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.Controlled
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
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.interaction.InteractionState

/** Why a [RadioGroup] value changed (ui-sdk `RadioGroupReason`). */
public enum class RadioGroupReason { ItemPress, ListNavigation, Reset, Restore, Imperative }

/** State of the group: the checked [value] (or `null`) and the flags. */
@Immutable
public data class RadioGroupState<out T>(val value: T?, val disabled: Boolean, val readOnly: Boolean, val required: Boolean, val invalid: Boolean = false)

/** State of a [RadioScope] part (`radio`): [checked], group flags and the item's [interaction] state. */
@Immutable
public data class RadioState(
    val checked: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val interaction: InteractionState,
)

/**
 * State of the [RadioScope.RadioIndicator].
 * [startingStyle], [endingStyle] and [completeTransition] are set on an animated indicator only.
 */
@Immutable
public data class RadioIndicatorState(
    val checked: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val startingStyle: Boolean = false,
    val endingStyle: Boolean = false,
    val completeTransition: () -> Unit = NoTransition,
)

/** Imperative API of a radio group (ui-sdk `createRadioGroupController`). */
@Stable
public class RadioGroupApi<T : Any> internal constructor(
    private val current: () -> T?,
    private val write: (T?, RadioGroupReason) -> Boolean,
    private val focusGroup: () -> Unit,
) {
    /** The selected value. */
    public val value: T? get() = current()

    /** Selects [value] like a user (`null` selects nothing); ignored when disabled or read-only. */
    public fun setValue(value: T?, reason: RadioGroupReason = RadioGroupReason.Imperative): Boolean = write(value, reason)

    /** Focuses the radio holding the tab stop. */
    public fun focus() {
        focusGroup()
    }
}

/** Creates the controller to pass to [RadioGroup]; use `controller.call { it.setValue(x) }`. */
@Composable
public fun <T : Any> rememberRadioGroupController(): Controller<RadioGroupApi<T>> = rememberController()

internal class RadioContext<T : Any>(
    val group: com.mikepenz.uisdk.components.roving.RovingGroup,
    val checked: () -> T?,
    val flags: KeyFlags,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val select: (T, RadioGroupReason, ChangeSource) -> Boolean,
)

/**
 * ui-sdk `RadioGroup`: single choice with a roving tab stop. Tab enters on the checked radio (or the first enabled one),
 * arrows move to the next/previous enabled radio **and check it** (wrapping with [loop]; Left/Right swap in RTL), Space
 * checks, Enter never does. [readOnly] keeps focus movement but blocks changes; [disabled] makes every radio unfocusable.
 *
 * Controlled: pass [value] ([Controlled]; `Controlled(null)` checks nothing);
 * uncontrolled: [defaultValue]. `onValueChange(value, details)` runs first and may `cancel()`. Slot `radio-group`.
 * (`name`/`form`/`required` submission belongs to the form layer; [required] is exposed in the state.)
 *
 * [render] draws the element of the group instead, and each part's `render` that of the part ([PartRender]).
 *
 * For agents it declares the named action `setValue(item)`, off until the app's policy lists `radio-group.setValue`.
 * An item is named by its label or its value as text. It does no more than a press: nothing while the group or the radio is disabled or the group is read-only.
 * A canceled change refuses the action; it reports [RadioGroupReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun <T : Any> RadioGroup(
    modifier: Modifier = Modifier,
    value: Controlled<T?>? = null,
    defaultValue: T? = null,
    onValueChange: ((T?, ChangeDetails<RadioGroupReason>) -> Unit)? = null,
    loop: Boolean = true,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<RadioGroupApi<T>>? = null,
    name: String? = null,
    render: PartRender<RadioGroupState<T>>? = null,
    content: @Composable RadioGroupScope<T>.(RadioGroupState<T>) -> Unit,
) {
    val state = rememberOptionalControllable(value, defaultValue, onValueChange)
    val checked = state.value.value
    val off = fieldDisabled(disabled)
    val isInvalid = fieldInvalid(invalid)
    state.editable = { !off && !readOnly }
    val flags by rememberUpdatedState(Triple(off, readOnly, required))
    lateinit var ctx: RadioContext<T>
    val group = rememberRovingGroup(
        orientation = RovingOrientation.Both,
        loop = loop,
        remember = false,
        preferredValue = checked,
        onMove = { _, entry ->
            @Suppress("UNCHECKED_CAST")
            val v = entry?.value as T?
            if (v != null && !entry.disabled) {
                val _ = ctx.select(v, RadioGroupReason.ListNavigation, ChangeSource.Keyboard)
            }
        },
    )
    val choices = remember { KeyFlags() }
    choices.choose(checked)
    ctx = remember(group, off, readOnly, required) {
        RadioContext(
            group = group,
            checked = { state.value.value },
            flags = choices,
            disabled = flags.first,
            readOnly = flags.second,
            required = flags.third,
            select = { v, reason, source ->
                val entry = group.registry.ordered().firstOrNull { it.value == v }
                if (flags.first || flags.second || entry == null || entry.disabled) {
                    false
                } else {
                    state.change(Opt(v), reason, source)
                }
            },
        )
    }
    val api = remember(group) {
        RadioGroupApi<T>(
            current = { state.value.value },
            write = { value, reason ->
                when {
                    flags.first || flags.second -> false
                    value == null -> state.change(Opt(null), reason)
                    else -> ctx.select(value, reason, ChangeSource.Programmatic)
                }
            },
            focusGroup = {
                val _ = group.handle.focus()
            },
        )
    }
    controller?.AttachEffect(api)
    FormControlEffect(
        values = { listOfNotNull(state.value.value) },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            if (!state.isControlled || defaultValue != null) {
                val _ = state.change(Opt(defaultValue), RadioGroupReason.Reset)
            }
        },
        onRestore = { values ->
            @Suppress("UNCHECKED_CAST")
            state.change(Opt(values.firstOrNull() as T?), RadioGroupReason.Restore)
        },
        focus = api::focus,
    )
    val scope = remember(api, ctx) { RadioGroupScope(api, ctx) }
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    val actions = listOf(
        gate.action("setValue", AgentArg("item", item = true)) { values ->
            @Suppress("UNCHECKED_CAST")
            val entries = group.registry.ordered().filter { it.value != null }.associateBy { it.value as T }
            withAgentItem(values.single(), entries.keys, { entries[it]?.disabled != false }) { key ->
                agentChange(isThere = state.value.value == key) { ctx.select(key, RadioGroupReason.Imperative, ChangeSource.Agent) }
            }
        },
    )
    val current = RadioGroupState(checked, off, readOnly, required, isInvalid)
    PartElement(
        render,
        current,
        library = modifier,
        wiring = Modifier
            .uiSlot("radio-group")
            .agentActions(actions)
            .uiRole(UiRole.RadioGroup, disabled = off)
            .fieldGroupControl(disabled = off, required = required, invalid = isInvalid, onPress = api::focus)
            .rovingGroup(group),
        content = { ClaimField { scope.content(current) } },
    )
}

/** Parts of a [RadioGroup]. */
@UiPartScope
public class RadioGroupScope<T : Any> internal constructor(
    /** The controller API of this radio group, for parts of your own. */
    public val api: RadioGroupApi<T>,
    private val ctx: RadioContext<T>,
) {
    /**
     * One radio (`radio`) with [value]; [content] receives the [RadioScope] (for the indicator) and the [RadioState].
     * [render] draws the element of the radio instead ([PartRender]).
     */
    @Composable
    public fun Radio(
        value: T,
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        render: PartRender<RadioState>? = null,
        content: @Composable RadioScope<T>.(RadioState) -> Unit,
    ) {
        val checked = ctx.flags[value]
        val effective = fieldDisabled(disabled) || ctx.disabled
        val entry = rememberEntry(value, effective, !effective)
        val interaction = rememberInteractionState(disabled = effective, selected = checked)
        val (position, count) = rememberPosition(ctx.group.registry, entry)
        val state = RadioState(checked, effective, ctx.readOnly, ctx.required, interaction.value)
        val scope = remember(api, state.checked, effective, ctx.readOnly, ctx.required) {
            RadioScope(api, RadioIndicatorState(checked, effective, ctx.readOnly, ctx.required))
        }
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("radio")
                .agentPart(value = agentItemValue(value), fallbackName = agentKey(value))
                .uiRole(UiRole.Radio, selected = checked, disabled = effective, index = position, count = count)
                .submitFormOnEnter()
                .pressable(enabled = !effective, enter = false) { source ->
                    val _ = ctx.select(value, RadioGroupReason.ItemPress, source)
                }
                .interactionTracking(interaction, focusable = false)
                .fieldControl(disabled = effective, onPress = {
                    val _ = ctx.select(value, RadioGroupReason.ItemPress, ChangeSource.Mouse)
                })
                .rovingItem(ctx.group, entry),
            content = { scope.content(state) },
        )
    }
}

/** Parts of a single radio. */
@UiPartScope
public class RadioScope<T : Any> internal constructor(
    /** The controller API of the radio group this radio is in, for parts of your own. */
    public val api: RadioGroupApi<T>,
    private val indicator: RadioIndicatorState,
) {
    /**
     * The checked mark (`radio-indicator`): composed only while checked, or always with [keepMounted]. [render] draws its
     * element instead ([PartRender]).
     * With [animated] it stays composed after unchecking with `endingStyle` set, until you call `completeTransition()`;
     * `startingStyle` is set for the first frame after checking.
     */
    @Composable
    public fun RadioIndicator(
        modifier: Modifier = Modifier,
        keepMounted: Boolean = false,
        animated: Boolean = false,
        render: PartRender<RadioIndicatorState>? = null,
        content: @Composable (RadioIndicatorState) -> Unit = {},
    ) {
        val transition = rememberPartTransition(indicator.checked, animated)
        val current = indicator.copy(startingStyle = transition.startingStyle, endingStyle = transition.endingStyle, completeTransition = transition.complete)
        if (transition.mounted || keepMounted) {
            PartElement(
                render,
                current,
                library = modifier,
                wiring = Modifier.uiSlot("radio-indicator"),
                content = { content(current) },
            )
        }
    }
}
