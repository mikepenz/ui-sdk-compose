package com.mikepenz.uisdk.components.segmentedcontrol

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentItemValue
import com.mikepenz.uisdk.components.common.agentKey
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItem
import com.mikepenz.uisdk.components.field.ClaimField
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldGroupControl
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.submitFormOnEnter
import com.mikepenz.uisdk.components.roving.ActivationDirection
import com.mikepenz.uisdk.components.roving.DirectionTracker
import com.mikepenz.uisdk.components.roving.IndicatorBounds
import com.mikepenz.uisdk.components.roving.ItemEntry
import com.mikepenz.uisdk.components.roving.Opt
import com.mikepenz.uisdk.components.roving.RovingGroup
import com.mikepenz.uisdk.components.roving.indicatorBounds
import com.mikepenz.uisdk.components.roving.indicatorPlacement
import com.mikepenz.uisdk.components.roving.pressable
import com.mikepenz.uisdk.components.roving.rememberEntry
import com.mikepenz.uisdk.components.roving.rememberOptionalControllable
import com.mikepenz.uisdk.components.roving.rememberPosition
import com.mikepenz.uisdk.components.roving.rememberRovingGroup
import com.mikepenz.uisdk.components.roving.rovingGroup
import com.mikepenz.uisdk.components.roving.rovingItem
import com.mikepenz.uisdk.components.toolbar.LocalToolbar
import com.mikepenz.uisdk.components.toolbar.LocalToolbarDisabled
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

/** Why a [SegmentedControl] value changed (ui-sdk `SegmentedControlReason`). */
public enum class SegmentedControlReason { ItemPress, ListNavigation, Reset, Restore, Imperative }

/** State of the control root. */
@Immutable
public data class SegmentedControlState<out T>(
    val value: T?,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val orientation: Orientation,
    val invalid: Boolean = false,
)

/** State of one item: [direction] is the last move on screen ([ActivationDirection.None] before the first). */
@Immutable
public data class SegmentedControlItemState(
    val checked: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val orientation: Orientation,
    val direction: ActivationDirection,
    val interaction: InteractionState,
)

/** State of the indicator; [bounds] is `null` (and [visible] `false`) until the target item is placed. */
@Immutable
public data class SegmentedControlIndicatorState(
    val orientation: Orientation,
    val direction: ActivationDirection,
    val visible: Boolean,
    val bounds: IndicatorBounds?,
)

/** Imperative API of a segmented control (ui-sdk `createSegmentedControlController`). */
@Stable
public class SegmentedControlApi<T : Any> internal constructor(
    private val current: () -> T?,
    private val write: (T?, SegmentedControlReason) -> Boolean,
    private val focusControl: () -> Unit,
) {
    /** The checked value. */
    public val value: T? get() = current()

    /** Checks [value] like a user (`null` checks nothing); ignored when disabled or read-only. */
    public fun setValue(value: T?, reason: SegmentedControlReason = SegmentedControlReason.Imperative): Boolean = write(value, reason)

    /** Focuses the item holding the tab stop. */
    public fun focus() {
        focusControl()
    }
}

/** Creates the controller to pass to [SegmentedControl]. */
@Composable
public fun <T : Any> rememberSegmentedControlController(): Controller<SegmentedControlApi<T>> = rememberController()

internal class SegmentedContext<T : Any>(
    val group: RovingGroup,
    val inToolbar: Boolean,
    val orientation: Orientation,
    val checked: T?,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val direction: ActivationDirection,
    val select: (T, SegmentedControlReason, ChangeSource) -> Boolean,
    val hover: HoverTracker,
    val root: RootBounds,
    /** Tells the entries of this control apart from the others in a toolbar's registry. */
    val owner: Any,
)

internal class HoverTracker {
    var entry: ItemEntry? by mutableStateOf(null)
}

internal class RootBounds {
    var rect: Rect? by mutableStateOf(null)
    var coordinates: LayoutCoordinates? = null
}

/**
 * ui-sdk `SegmentedControl`: single choice shown as joined segments. Tab enters on the checked item (or the first
 * enabled one); arrows on **both axes** move to the next/previous enabled item and check it (wrapping with [loop]);
 * Space checks; Enter never does. Inside a [com.mikepenz.uisdk.components.toolbar.Toolbar] the items join the toolbar's
 * tab stop, arrows follow the toolbar and only move focus; Space/Enter check, and disabled items stay focusable.
 * [readOnly] blocks changes; [disabled] makes items unfocusable. Slot `segmented-control`.
 *
 * Controlled/uncontrolled like [com.mikepenz.uisdk.components.radio.RadioGroup] (`Controlled(null)` selects nothing).
 *
 * [render] draws the element of the control instead, and each part's `render` that of the part ([PartRender]).
 *
 * For agents it declares the named action `setValue(item)`, off until the app's policy lists `segmented-control.setValue`.
 * An item is named by its label or its value as text. It does no more than a press: nothing while the control or the item is disabled or the control is read-only.
 * A canceled change refuses the action; it reports [SegmentedControlReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun <T : Any> SegmentedControl(
    modifier: Modifier = Modifier,
    value: Controlled<T?>? = null,
    defaultValue: T? = null,
    onValueChange: ((T?, ChangeDetails<SegmentedControlReason>) -> Unit)? = null,
    loop: Boolean = true,
    orientation: Orientation = Orientation.Horizontal,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<SegmentedControlApi<T>>? = null,
    name: String? = null,
    render: PartRender<SegmentedControlState<T>>? = null,
    content: @Composable SegmentedControlScope<T>.(SegmentedControlState<T>) -> Unit,
) {
    val state = rememberOptionalControllable(value, defaultValue, onValueChange)
    val checked = state.value.value
    val toolbar = LocalToolbar.current
    val effectiveDisabled = fieldDisabled(disabled) || LocalToolbarDisabled.current
    val isInvalid = fieldInvalid(invalid)
    state.editable = { !effectiveDisabled }
    val flags by rememberUpdatedState(Pair(effectiveDisabled, readOnly))
    lateinit var ctx: SegmentedContext<T>
    val own = rememberRovingGroup(
        orientation = RovingOrientation.Both,
        loop = loop,
        remember = false,
        preferredValue = checked,
        onMove = { _, entry ->
            @Suppress("UNCHECKED_CAST")
            val v = entry?.value as T?
            if (v != null && !entry.disabled) {
                val _ = ctx.select(v, SegmentedControlReason.ListNavigation, ChangeSource.Keyboard)
            }
        },
    )
    val group = toolbar?.group ?: own
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val tracker = remember { DirectionTracker() }
    val index = group.registry.ordered().indexOfFirst { checked != null && it.value == checked }
    val direction = tracker.update(index, orientation == Orientation.Vertical, rtl)
    val hover = remember { HoverTracker() }
    val root = remember { RootBounds() }
    ctx = SegmentedContext(
        group = group,
        inToolbar = toolbar != null,
        orientation = orientation,
        checked = checked,
        disabled = effectiveDisabled,
        readOnly = readOnly,
        required = required,
        direction = direction,
        hover = hover,
        root = root,
        owner = state,
        select = { v, reason, source ->
            val entry = group.registry.ordered().firstOrNull { it.value == v }
            if (flags.first || flags.second || entry == null || entry.disabled) {
                false
            } else {
                state.change(Opt(v), reason, source)
            }
        },
    )
    val api = remember(group) {
        SegmentedControlApi<T>(
            current = { state.value.value },
            write = { value, reason ->
                when {
                    flags.first || flags.second -> false
                    value == null -> state.change(Opt(null), reason)
                    else -> ctx.select(value, reason, ChangeSource.Programmatic)
                }
            },
            focusControl = {
                val _ = group.handle.focus()
            },
        )
    }
    controller?.AttachEffect(api)
    FormControlEffect(
        values = { listOfNotNull(state.value.value) },
        name = name,
        disabled = effectiveDisabled,
        required = required,
        onReset = {
            if (!state.isControlled || defaultValue != null) {
                val _ = state.change(Opt(defaultValue), SegmentedControlReason.Reset)
            }
        },
        onRestore = { values ->
            @Suppress("UNCHECKED_CAST")
            state.change(Opt(values.firstOrNull() as T?), SegmentedControlReason.Restore)
        },
        focus = api::focus,
    )
    val scope = remember(checked, effectiveDisabled, readOnly, required, direction, orientation, group) { SegmentedControlScope(api, ctx) }
    val gate = rememberAgentActionGate(disabled = effectiveDisabled, readOnly = readOnly)
    val actions = listOf(
        gate.action("setValue", AgentArg("item", item = true)) { values ->
            // In a toolbar the registry holds other parts too.
            @Suppress("UNCHECKED_CAST")
            val entries = group.registry.ordered().filter { it.tag === state && it.value != null }.associateBy { it.value as T }
            withAgentItem(values.single(), entries.keys, { entries[it]?.disabled != false }) { key ->
                agentChange(isThere = state.value.value == key) {
                    ctx.select(key, SegmentedControlReason.Imperative, ChangeSource.Agent)
                }
            }
        },
    )
    var rootMod = Modifier
        .uiSlot("segmented-control")
        .agentActions(actions)
        .uiRole(UiRole.RadioGroup, disabled = effectiveDisabled)
        .onGloballyPositioned {
            root.coordinates = it
            root.rect = it.boundsInRoot()
        }
        .fieldGroupControl(disabled = effectiveDisabled, required = required, invalid = isInvalid, onPress = api::focus)
    if (toolbar == null) rootMod = rootMod.rovingGroup(own)
    val current = SegmentedControlState(checked, effectiveDisabled, readOnly, required, orientation, isInvalid)
    PartElement(render, current, library = modifier, wiring = rootMod, content = { ClaimField { scope.content(current) } })
}

/** Parts of a [SegmentedControl]. */
@UiPartScope
public class SegmentedControlScope<T : Any> internal constructor(
    /** The controller API of this segmented control, for parts of your own. */
    public val api: SegmentedControlApi<T>,
    internal val ctx: SegmentedContext<T>,
) {
    /** One segment (`segmented-control-item`) with [value]. [render] draws its element instead ([PartRender]). */
    @Composable
    public fun SegmentedControlItem(
        value: T,
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        render: PartRender<SegmentedControlItemState>? = null,
        content: @Composable (SegmentedControlItemState) -> Unit,
    ) {
        val c = ctx
        val effective = fieldDisabled(disabled) || c.disabled
        val focusable = !effective || c.inToolbar
        val entry = rememberEntry(value, effective, focusable)
        entry.tag = c.owner
        val checked = c.checked == value
        val interaction = rememberInteractionState(disabled = effective, selected = checked)
        val hovered = interaction.value.hovered
        LaunchedEffect(entry, hovered) {
            if (hovered) {
                c.hover.entry = entry
            } else if (c.hover.entry === entry) {
                c.hover.entry = null
            }
        }
        val (position, count) = rememberPosition(c.group.registry, entry)
        val state = SegmentedControlItemState(checked, effective, c.readOnly, c.required, c.orientation, c.direction, interaction.value)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("segmented-control-item")
                .agentPart(value = agentItemValue(value), fallbackName = agentKey(value))
                .uiRole(UiRole.Radio, selected = checked, disabled = effective, index = position, count = count)
                .submitFormOnEnter()
                .pressable(enabled = !effective, enter = c.inToolbar) { source ->
                    val _ = c.select(value, SegmentedControlReason.ItemPress, source)
                }
                .interactionTracking(interaction, focusable = false)
                .fieldControl(disabled = effective, onPress = {
                    val _ = c.select(value, SegmentedControlReason.ItemPress, ChangeSource.Mouse)
                })
                .rovingItem(c.group, entry),
            content = { content(state) },
        )
    }

    /**
     * The selection highlight (`segmented-control-indicator`): an overlay placed behind the checked item (or the hovered
     * one with [followHover]). It takes no layout space; give it a background through [modifier] / [content]. Place it as a
     * sibling of the items inside the control's content. No box while nothing is checked. [render] draws the element of
     * the part instead ([PartRender]).
     */
    @Composable
    public fun SegmentedControlIndicator(
        modifier: Modifier = Modifier,
        followHover: Boolean = false,
        render: PartRender<SegmentedControlIndicatorState>? = null,
        content: @Composable (SegmentedControlIndicatorState) -> Unit = {},
    ) {
        val c = ctx
        val _ = c.group.registry.layoutVersion
        val checkedEntry = c.group.registry.ordered().firstOrNull { c.checked != null && it.value == c.checked }
        val hoveredEntry = c.hover.entry?.takeIf { followHover && !it.disabled }
        val target = hoveredEntry ?: checkedEntry
        val bounds = indicatorBounds(c.root.rect, target)
        val state = SegmentedControlIndicatorState(c.orientation, c.direction, bounds != null, bounds)
        PartElement(
            render,
            state,
            library = Modifier.indicatorPlacement(bounds) { c.root.coordinates }.then(modifier),
            wiring = Modifier.uiSlot("segmented-control-indicator"),
            content = { content(state) },
        )
    }
}
