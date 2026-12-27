package com.mikepenz.uisdk.components.toggle

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.agentKey
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.agentReplacement
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.asKeys
import com.mikepenz.uisdk.components.common.asKeysChange
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItem
import com.mikepenz.uisdk.components.common.withAgentItems
import com.mikepenz.uisdk.components.field.ClaimField
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldGroupControl
import com.mikepenz.uisdk.components.roving.ItemEntry
import com.mikepenz.uisdk.components.roving.ItemRegistry
import com.mikepenz.uisdk.components.roving.RovingGroup
import com.mikepenz.uisdk.components.roving.mirroredInRtl
import com.mikepenz.uisdk.components.roving.pressable
import com.mikepenz.uisdk.components.roving.rememberEntry
import com.mikepenz.uisdk.components.roving.rememberRovingGroup
import com.mikepenz.uisdk.components.roving.rovingGroup
import com.mikepenz.uisdk.components.roving.rovingItem
import com.mikepenz.uisdk.components.toolbar.LocalToolbar
import com.mikepenz.uisdk.components.toolbar.LocalToolbarDisabled
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.observedControl
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.interaction.InteractionState

/** Why a standalone [Toggle] changed (ui-sdk `ToggleReason`). */
public enum class ToggleReason { Press, Imperative }

/** Why a [ToggleGroup] value changed (ui-sdk `ToggleGroupReason`). */
public enum class ToggleGroupReason { ItemPress, Imperative }

/** State of a toggle: [pressed] is `false` while [mixed]; inside a group it follows the group's value. */
@Immutable
public data class ToggleState(
    val pressed: Boolean,
    val mixed: Boolean,
    val disabled: Boolean,
    val interaction: InteractionState,
    /** The group's orientation; `null` outside a [ToggleGroup]. */
    val orientation: Orientation? = null,
    /** The toggle composes a [ToggleScope.ToggleIcon] (`data-has-icon`). */
    val hasIcon: Boolean = false,
)

/** State of a [ToggleGroup]. */
@Immutable
public data class ToggleGroupState<out T>(
    val value: Set<T>,
    val multiple: Boolean,
    val disabled: Boolean,
    val orientation: Orientation,
    /** A toggle of the group has an icon (`data-has-icons`). */
    val hasIcons: Boolean = false,
)

/** State of a toggle icon (`mirror`). */
@Immutable
public data class ToggleIconState(val mirror: Boolean)

/** Imperative API of a toggle (ui-sdk `createToggleController`). */
@Stable
public class ToggleApi internal constructor(
    private val current: () -> Boolean,
    private val write: (Boolean, ToggleReason) -> Boolean,
    private val flip: (ToggleReason) -> Boolean,
    private val focusToggle: () -> Unit,
) {
    /** Whether the toggle is on. */
    public val isPressed: Boolean get() = current()

    /** Sets the pressed state like a user; ignored when disabled. A toggle of a group reports the group's reason. */
    public fun setPressed(pressed: Boolean, reason: ToggleReason = ToggleReason.Imperative): Boolean = write(pressed, reason)

    /** Flips the pressed state. */
    public fun toggle(reason: ToggleReason = ToggleReason.Imperative): Boolean = flip(reason)

    /** Focuses the toggle. */
    public fun focus() {
        focusToggle()
    }
}

/** Creates the controller to pass to [Toggle]. */
@Composable
public fun rememberToggleController(): Controller<ToggleApi> = rememberController()

/** Imperative API of a toggle group (ui-sdk `createToggleGroupController`). */
@Stable
public class ToggleGroupApi<T : Any> internal constructor(
    private val current: () -> List<T>,
    private val write: (List<T>, ToggleGroupReason) -> Boolean,
    private val flip: (T, ToggleGroupReason) -> Boolean,
    private val focusItem: (T?) -> Unit,
) {
    /** The pressed values in document order. */
    public val value: Set<T> get() = current().toSet()

    /** Replaces the pressed values; ignored when disabled. */
    public fun setValue(value: Set<T>, reason: ToggleGroupReason = ToggleGroupReason.Imperative): Boolean = write(value.toList(), reason)

    /** Whether [value] is pressed. */
    public fun isPressed(value: T): Boolean = value in current()

    /** Presses or releases [value] like a press; `false` when no toggle has it. */
    public fun toggle(value: T, reason: ToggleGroupReason = ToggleGroupReason.Imperative): Boolean = flip(value, reason)

    /** Focuses the toggle of [value], or the one holding the tab stop. */
    public fun focus(value: T? = null) {
        focusItem(value)
    }
}

/** Creates the controller to pass to [ToggleGroup]. */
@Composable
public fun <T : Any> rememberToggleGroupController(): Controller<ToggleGroupApi<T>> = rememberController()

/** Parts of a toggle. */
@UiPartScope
public class ToggleScope internal constructor(
    /**
     * The controller API of this toggle, for parts of your own. In a [ToggleGroup] it presses the toggle in the group,
     * which reports [ToggleGroupReason.Imperative] whatever reason is given here.
     */
    public val api: ToggleApi,
    private val mirrorSupported: Boolean = true,
) {
    internal var icons: Int by mutableIntStateOf(0)

    /**
     * An icon (`toggle-icon`) that flips in RTL when [mirror] is set (directional icons only). [render] draws its element
     * instead ([com.mikepenz.uisdk.components.common.PartRender]).
     */
    @Composable
    public fun ToggleIcon(
        modifier: Modifier = Modifier,
        mirror: Boolean = false,
        render: PartRender<ToggleIconState>? = null,
        content: @Composable (ToggleIconState) -> Unit,
    ) {
        val state = ToggleIconState(mirror)
        DisposableEffect(this) {
            icons++
            onDispose { icons-- }
        }
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier.uiSlot("toggle-icon").mirroredInRtl(mirror && mirrorSupported),
            content = { content(state) },
        )
    }
}

private fun toggleable(pressed: Boolean): ToggleableState = if (pressed) ToggleableState.On else ToggleableState.Off

/**
 * ui-sdk `Toggle`: a two-state (or mixed) button. Enter/Space press it. [pressed] controls it (null = uncontrolled,
 * seeded by [defaultPressed]); `onPressedChange(pressed, details)` runs first and may `cancel()`. While [mixed] it shows
 * the indeterminate state and a press reports `true`; the caller owns [mixed] and clears it, e.g. in `onPressedChange`.
 * A disabled toggle leaves the tab order unless [focusableWhenDisabled];
 * inside a [com.mikepenz.uisdk.components.toolbar.Toolbar] it joins the toolbar's roving focus and stays focusable.
 * For toggles inside a group use [ToggleGroupScope.Toggle]. Slot `toggle`. [render] draws the element of the toggle
 * instead ([PartRender]).
 *
 * For agents it declares the named action `setPressed(pressed)`, off until the app's policy lists `toggle.setPressed`.
 * It is refused when the toggle is disabled and when the change is canceled, and reports
 * [ToggleReason.Imperative] with `ChangeSource.Agent`; a toggle of a group changes the group's value as a
 * press does, with [ToggleGroupReason.Imperative].
 */
@Composable
public fun Toggle(
    modifier: Modifier = Modifier,
    pressed: Boolean? = null,
    defaultPressed: Boolean = false,
    onPressedChange: ((Boolean, ChangeDetails<ToggleReason>) -> Unit)? = null,
    mixed: Boolean = false,
    focusableWhenDisabled: Boolean = false,
    disabled: Boolean = false,
    controller: Controller<ToggleApi>? = null,
    render: PartRender<ToggleState>? = null,
    content: @Composable ToggleScope.(ToggleState) -> Unit,
) {
    // While mixed the toggle counts as off, so that a press reports `true`.
    val state = rememberControllable<Boolean, ToggleReason>(
        value = pressed?.let { it && !mixed },
        defaultValue = defaultPressed,
        onChange = onPressedChange,
    )
    state.observedKey = "pressed"
    val toolbar = LocalToolbar.current
    val effective = fieldDisabled(disabled) || LocalToolbarDisabled.current
    state.editable = { !effective }
    val interaction = rememberInteractionState(disabled = effective, selected = state.value && !mixed)
    val effectiveNow by rememberUpdatedState(effective)
    val mixedNow by rememberUpdatedState(mixed)
    val focusRequester = remember { FocusRequester() }
    val change = remember(state) {
        { next: Boolean, reason: ToggleReason, source: ChangeSource ->
            // An uncontrolled value that was on before it turned mixed has to report the press too.
            if (mixedNow && next && state.value) state.set(false)
            state.change(next, reason, source)
        }
    }
    val api = remember(state) {
        ToggleApi(
            current = { state.value && !mixedNow },
            write = { pressed, reason -> !effectiveNow && change(pressed, reason, ChangeSource.Programmatic) },
            flip = { reason -> !effectiveNow && change(mixedNow || !state.value, reason, ChangeSource.Programmatic) },
            focusToggle = {
                try {
                    focusRequester.requestFocus()
                } catch (_: IllegalStateException) {
                    // not attached (disabled toggle)
                }
            },
        )
    }
    controller?.AttachEffect(api)
    val scope = remember(api) { ToggleScope(api) }
    val toggleState = ToggleState(
        state.value && !mixed,
        mixed,
        effective,
        interaction.value,
        hasIcon = scope.icons > 0,
    )
    val gate = rememberAgentActionGate(disabled = effective, readOnly = false)
    val actions = listOf(
        gate.booleanAction("setPressed", "pressed") {
            state.agentRequest(it, ToggleReason.Imperative)
        },
    )
    val onPress: (ChangeSource) -> Unit = { source ->
        val _ = change(mixedNow || !state.value, ToggleReason.Press, source)
    }
    val base = Modifier
        .uiSlot("toggle")
        .observedControl(state)
        .agentActions(actions)
        .semantics {
            role = Role.Button
            toggleableState = if (mixed) ToggleableState.Indeterminate else toggleable(state.value)
            if (effective) disabled()
        }
        .pressable(enabled = !effective, onPress = onPress)
        .interactionTracking(interaction, focusable = false)
        .fieldControl(disabled = effective, onPress = { onPress(ChangeSource.Mouse) })
    val wiring = if (toolbar != null) {
        base.rovingItem(toolbar.group, rememberEntry(null, effective, true))
    } else if (!effective || focusableWhenDisabled) {
        base.focusRequester(focusRequester).focusable()
    } else {
        base
    }
    PartElement(render, toggleState, library = modifier, wiring = wiring, content = { scope.content(toggleState) })
}

internal class ToggleGroupContext<T : Any>(
    val group: RovingGroup,
    val inToolbar: Boolean,
    val orientation: Orientation,
    val value: List<T>,
    val disabled: Boolean,
    val multiple: Boolean,
    /** Tells the entries of this group apart from the others in a toolbar's registry. */
    val owner: Any,
    /** How many toggles of the group have an icon. */
    val iconToggles: MutableIntState,
    val deselectable: Boolean,
    val press: (T, Boolean, ToggleGroupReason, ChangeSource, ((Boolean, ChangeDetails<ToggleReason>) -> Unit)?) -> Boolean,
)

/**
 * ui-sdk `ToggleGroup`: toggles that share one pressed value ([MultiToggleGroup] presses several). The group is **one tab
 * stop** (entered on the first enabled pressed toggle, else the first enabled one, and re-entered on the last focused
 * one); arrows along [orientation] (Left/Right swap in RTL), Home and End **only move focus**, wrapping with [loop];
 * Enter/Space press. Disabled toggles stay reachable by arrows and ignore presses. In a [ToggleGroup] pressing one
 * unpresses the others; with `deselectable = false` the pressed one cannot be unpressed. Inside a toolbar the toggles
 * join the toolbar's focus order. Slot `toggle-group`. [render] draws the element of the group instead
 * ([PartRender]).
 *
 * For agents it declares the named actions `setValue(item…)` and `toggle(item)`, each off until the app's policy lists
 * it (`toggle-group.toggle`). An item is named by the label of its toggle or by its value as text, which toggles of
 * `String`, `Enum` and `Number` values publish as their agent value; one that is hidden from the agent cannot be named.
 * They do no more than the toggles: nothing while the group is disabled, one item
 * in a [ToggleGroup], the pressed one stays where it is not `deselectable`, and disabled items, and those hidden from
 * the agent, stay as they are. The
 * items an action changes get their `onPressedChange` first; a cancel there or in `onValueChange` refuses the whole
 * action. Changes report [ToggleGroupReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun <T : Any> ToggleGroup(
    modifier: Modifier = Modifier,
    value: Controlled<T?>? = null,
    defaultValue: T? = null,
    onValueChange: ((T?, ChangeDetails<ToggleGroupReason>) -> Unit)? = null,
    deselectable: Boolean = true,
    orientation: Orientation = Orientation.Horizontal,
    loop: Boolean = true,
    disabled: Boolean = false,
    controller: Controller<ToggleGroupApi<T>>? = null,
    render: PartRender<ToggleGroupState<T>>? = null,
    content: @Composable ToggleGroupScope<T>.(ToggleGroupState<T>) -> Unit,
) {
    ToggleGroupRoot(
        modifier = modifier,
        value = value.asKeys(),
        defaultValue = listOfNotNull(defaultValue),
        onValueChange = onValueChange.asKeysChange(),
        multiple = false,
        deselectable = deselectable,
        orientation = orientation,
        loop = loop,
        disabled = disabled,
        controller = controller,
        render = render,
        content = content,
    )
}

/** [ToggleGroup] that presses several toggles: [value] / [defaultValue] are sets (controlled when [value] is non-null). */
@Composable
public fun <T : Any> MultiToggleGroup(
    modifier: Modifier = Modifier,
    value: Set<T>? = null,
    defaultValue: Set<T> = emptySet(),
    onValueChange: ((Set<T>, ChangeDetails<ToggleGroupReason>) -> Unit)? = null,
    orientation: Orientation = Orientation.Horizontal,
    loop: Boolean = true,
    disabled: Boolean = false,
    controller: Controller<ToggleGroupApi<T>>? = null,
    render: PartRender<ToggleGroupState<T>>? = null,
    content: @Composable ToggleGroupScope<T>.(ToggleGroupState<T>) -> Unit,
) {
    ToggleGroupRoot(
        modifier = modifier,
        value = value?.toList(),
        defaultValue = defaultValue.toList(),
        onValueChange = onValueChange?.let { callback -> { next, details -> callback(next.toSet(), details) } },
        multiple = true,
        deselectable = true,
        orientation = orientation,
        loop = loop,
        disabled = disabled,
        controller = controller,
        render = render,
        content = content,
    )
}

@Composable
private fun <T : Any> ToggleGroupRoot(
    modifier: Modifier,
    value: List<T>?,
    defaultValue: List<T>,
    onValueChange: ((List<T>, ChangeDetails<ToggleGroupReason>) -> Unit)?,
    multiple: Boolean,
    deselectable: Boolean,
    orientation: Orientation,
    loop: Boolean,
    disabled: Boolean,
    controller: Controller<ToggleGroupApi<T>>?,
    render: PartRender<ToggleGroupState<T>>?,
    content: @Composable ToggleGroupScope<T>.(ToggleGroupState<T>) -> Unit,
) {
    val state = rememberControllable(value, defaultValue, onValueChange)
    val toolbar = LocalToolbar.current
    val effective = fieldDisabled(disabled) || LocalToolbarDisabled.current
    state.editable = { !effective }
    val pressedNow = state.value
    val own = rememberRovingGroup(
        orientation = if (orientation == Orientation.Horizontal) RovingOrientation.Horizontal else RovingOrientation.Vertical,
        loop = loop,
        remember = true,
        preferredBy = { entries -> entries.firstOrNull { !it.disabled && it.value in pressedNow } },
    )
    val group = toolbar?.group ?: own
    val flags by rememberUpdatedState(Triple(effective, multiple, deselectable))
    fun ordered(values: Set<T>): List<T> {
        val order = group.registry.ordered().mapNotNull {
            @Suppress("UNCHECKED_CAST")
            (it.value as T?)
            }
        val known = order.filter { it in values }
        return known + values.filter { it !in known }
    }
    val iconToggles = remember { mutableIntStateOf(0) }
    val ctx = ToggleGroupContext(
        group = group,
        inToolbar = toolbar != null,
        orientation = orientation,
        value = pressedNow,
        disabled = effective,
        multiple = multiple,
        owner = state,
        iconToggles = iconToggles,
        deselectable = deselectable,
        press = { v, pressed, reason, source, itemCallback ->
            val entry = group.registry.ordered().firstOrNull { it.value == v }
            if (flags.first || entry == null || entry.disabled) {
                false
            } else {
                val next: List<T> = when {
                    flags.second -> ordered(if (pressed) state.value.toSet() + v else state.value.toSet() - v)
                    pressed -> listOf(v)
                    flags.third -> emptyList()
                    else -> state.value
                }
                if (next == state.value) {
                    false
                } else {
                    val itemDetails = ChangeDetails(ToggleReason.Press.takeIf { reason == ToggleGroupReason.ItemPress } ?: ToggleReason.Imperative, source)
                    itemCallback?.invoke(pressed, itemDetails)
                    if (itemDetails.canceled) false else state.change(next, reason, source)
                }
            }
        },
    )
    val api = remember(group, state) {
        ToggleGroupApi<T>(
            current = { ordered(state.value.toSet()) },
            write = { value, reason ->
                !flags.first && state.change(if (flags.second) value.distinct() else value.take(1), reason)
            },
            flip = { value, reason ->
                group.registry.ordered().any { it.value == value } &&
                    ctx.press(value, value !in state.value, reason, ChangeSource.Programmatic, null)
            },
            focusItem = { value ->
                group.focus(if (value == null) null else group.registry.ordered().firstOrNull { it.value == value })
            },
        )
    }
    controller?.AttachEffect(api)
    // A new scope instance when the observable inputs change, so the parts recompose (they read the scope's context).
    val scope = remember(pressedNow, effective, multiple, orientation, group) { ToggleGroupScope(api, ctx) }
    val gate = rememberAgentActionGate(disabled = effective, readOnly = false)
    val actions = toggleGroupActions(gate, state, group.registry, ::ordered, multiple, multiple || deselectable)
    var root = Modifier
        .uiSlot("toggle-group")
        .agentActions(actions)
        .semantics { if (effective) disabled() }
        .fieldGroupControl(disabled = effective, required = false, onPress = { api.focus() })
    if (toolbar == null) root = root.rovingGroup(own)
    val groupState = ToggleGroupState(pressedNow.toSet(), multiple, effective, orientation, iconToggles.intValue > 0)
    CompositionLocalProvider(LocalToolbarDisabled provides effective) {
        PartElement(
            render,
            groupState,
            library = modifier,
            wiring = root,
            content = { ClaimField { scope.content(groupState) } },
        ) { element, inner ->
            if (orientation == Orientation.Horizontal) Row(element) { inner() } else Column(element) { inner() }
        }
    }
}

/** Parts of a [ToggleGroup]. */
@UiPartScope
public class ToggleGroupScope<T : Any> internal constructor(
    /** The controller API of this toggle group, for parts of your own. */
    public val api: ToggleGroupApi<T>,
    internal val ctx: ToggleGroupContext<T>,
) {
    /**
     * A toggle of the group (`toggle`) identified by [value]. [onPressedChange] runs before the group's `onValueChange`;
     * canceling it cancels the group change. [render] draws the element of the toggle instead ([PartRender]).
     */
    @Composable
    public fun Toggle(
        value: T,
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        onPressedChange: ((Boolean, ChangeDetails<ToggleReason>) -> Unit)? = null,
        render: PartRender<ToggleState>? = null,
        content: @Composable ToggleScope.(ToggleState) -> Unit,
    ) {
        val c = ctx
        val effective = fieldDisabled(disabled) || c.disabled
        val pressed = value in c.value
        val entry = rememberEntry(value, effective, true)
        val agent = remember(c.owner) { ToggleItemAgent(c.owner) }
        entry.tag = agent
        agent.onPressedChange = onPressedChange
        val gate = rememberAgentActionGate(disabled = effective, readOnly = false)
        val actions = listOf(
            gate.booleanAction("setPressed", "pressed") { next ->
                when {
                    next == (value in api.value) -> null
                    !next && !c.multiple && !c.deselectable -> AgentRefusal.UNAVAILABLE
                    else -> agentChange(isThere = false) {
                        c.press(value, next, ToggleGroupReason.Imperative, ChangeSource.Agent, agent.onPressedChange)
                    }
                }
            },
        )
        val interaction = rememberInteractionState(disabled = effective, selected = pressed)
        val latest by rememberUpdatedState(onPressedChange)
        val own = remember(c.group, entry) {
            ToggleApi(
                current = { value in api.value },
                write = { pressed, _ -> ctx.press(value, pressed, ToggleGroupReason.Imperative, ChangeSource.Programmatic, latest) },
                flip = { _ -> ctx.press(value, value !in api.value, ToggleGroupReason.Imperative, ChangeSource.Programmatic, latest) },
                focusToggle = { api.focus(value) },
            )
        }
        val scope = remember(own) { ToggleScope(own) }
        val hasIcon = scope.icons > 0
        val state = ToggleState(pressed, false, effective, interaction.value, c.orientation, hasIcon)
        if (hasIcon) {
            DisposableEffect(c.iconToggles) {
                c.iconToggles.intValue++
                onDispose { c.iconToggles.intValue-- }
            }
        }
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("toggle")
                .agentActions(actions)
                // The key that reads as text is also how the group's actions name this item.
                .agentPart(value = agentKey(value), fallbackName = agentKey(value))
                .agentOption(c.owner, value)
                .semantics {
                    role = Role.Button
                    toggleableState = toggleable(pressed)
                    if (effective) disabled()
                }
                .pressable(enabled = !effective) { source ->
                    val _ = c.press(value, !pressed, ToggleGroupReason.ItemPress, source, onPressedChange)
                }
                .interactionTracking(interaction, focusable = false)
                .fieldControl(disabled = effective, onPress = {
                    val _ = c.press(value, !pressed, ToggleGroupReason.ItemPress, ChangeSource.Mouse, onPressedChange)
                })
                .rovingItem(c.group, entry),
            content = { scope.content(state) },
        )
    }
}

/** What the group's actions know about one item beyond its registry entry. */
private class ToggleItemAgent(val owner: Any) {
    var onPressedChange: ((Boolean, ChangeDetails<ToggleReason>) -> Unit)? = null
}

/** The named actions of a toggle group. [mayRelease] is whether the only pressed item may be released. */
private fun <T : Any> toggleGroupActions(
    gate: AgentActionGate,
    state: ControllableState<List<T>, ToggleGroupReason>,
    registry: ItemRegistry,
    ordered: (Set<T>) -> List<T>,
    multiple: Boolean,
    mayRelease: Boolean,
): List<AgentAction> {
    @Suppress("UNCHECKED_CAST")
    fun entries(): Map<T, ItemEntry> = registry.ordered()
        .filter { (it.tag as? ToggleItemAgent)?.owner === state && it.value != null }
        .associateBy { it.value as T }

    /** Presses and releases to get from what is pressed to [next], telling the items in [asked] first. */
    fun apply(next: List<T>, asked: Collection<T>): String? {
        val now = state.value.toSet()
        val wanted = next.toSet()
        if (wanted == now) return null
        if (!mayRelease && wanted.isEmpty()) return AgentRefusal.UNAVAILABLE
        val entries = entries()
        asked.filter { (it in now) != (it in wanted) }.forEach { value ->
            val details = ChangeDetails(ToggleReason.Imperative, ChangeSource.Agent)
            (entries[value]?.tag as? ToggleItemAgent)?.onPressedChange?.invoke(value in wanted, details)
            if (details.canceled) return AgentRefusal.CANCELED
        }
        return state.agentRequest(ordered(wanted), ToggleGroupReason.Imperative)
    }

    /** Disabled, gone or hidden from the agent: the action leaves it as it is. */
    fun disabled(entries: Map<T, ItemEntry>, value: T): Boolean = entries[value]?.disabled != false || agentHides(state, value)

    return listOf(
        gate.action("setValue", AgentArg("item", item = true, rest = true)) { values ->
            val entries = entries()
            withAgentItems(values, entries.keys, { disabled(entries, it) }, multiple) { chosen ->
                // With several pressed, a person cannot release what is disabled; with one, pressing another does.
                if (multiple) {
                    apply(agentReplacement(state.value, chosen) { disabled(entries, it) }, entries.keys)
                } else {
                    apply(chosen, chosen.ifEmpty { state.value })
                }
            }
        },
        gate.action("toggle", AgentArg("item", item = true)) { values ->
            val entries = entries()
            withAgentItem(values.single(), entries.keys, { disabled(entries, it) }) { value ->
                val next = when {
                    value in state.value -> state.value - value
                    multiple -> state.value + value
                    else -> listOf(value)
                }
                apply(next, listOf(value))
            }
        },
    )
}
