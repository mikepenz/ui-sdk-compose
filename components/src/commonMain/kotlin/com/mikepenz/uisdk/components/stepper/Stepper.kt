package com.mikepenz.uisdk.components.stepper

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.PartText
import com.mikepenz.uisdk.components.common.StepStatus
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentKey
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItem
import com.mikepenz.uisdk.components.controlsupport.RovingGroup
import com.mikepenz.uisdk.components.controlsupport.rememberRovingGroup
import com.mikepenz.uisdk.components.controlsupport.rovingItem
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState

/** Why the current step of a [Stepper] changed. */
public enum class StepperReason { ItemPress, NextPress, PreviousPress, ItemRemoved, Imperative }

/** State of the [Stepper] root and its list/panels/step buttons. */
public data class StepperState(
    val value: String?,
    val orientation: Orientation,
    val hasNext: Boolean,
    val hasPrevious: Boolean,
)

/** State of a step ([StepperScope.StepperItem] and its parts). */
public data class StepperItemState(
    val value: String,
    val status: StepStatus,
    val disabled: Boolean,
    /** Pressing the step would make it current (not disabled and, when `linear`, not too far ahead). */
    val reachable: Boolean,
    val orientation: Orientation,
    val interaction: InteractionState? = null,
    /** The `text` of the title or description part, set on the state that part gets. */
    val text: String? = null,
)

/** Imperative API of a [Stepper] (ui-sdk `createStepperController`). Write methods return `false` when refused. */
@Stable
public class StepperApi internal constructor(private val model: StepperModel) {
    /** The current step value. */
    public val value: String? get() = model.current

    /** Makes [value] current, reporting [reason]; `false` for a disabled, unreachable or unknown step. */
    public fun setValue(value: String, reason: StepperReason = StepperReason.Imperative): Boolean =
        model.go(value, reason, ChangeSource.Programmatic)

    /** Moves to the next reachable step. */
    public fun next(reason: StepperReason = StepperReason.Imperative): Boolean = model.step(1, reason, ChangeSource.Programmatic)

    /** Moves to the previous enabled step. */
    public fun previous(reason: StepperReason = StepperReason.Imperative): Boolean = model.step(-1, reason, ChangeSource.Programmatic)

    /** Focuses the tab-stop step. */
    public fun focus() {
        model.roving.tabStopKey()?.let { model.roving.focus(it) }
    }
}

/** Creates the controller handed to a [Stepper]. */
@Composable
public fun rememberStepperController(): Controller<StepperApi> = rememberController()

@Stable
internal class StepperModel(
    private val state: ControllableState<String?, StepperReason>,
    val roving: RovingGroup,
) {
    class Entry(val value: String, completed: Boolean, disabled: Boolean) {
        var completed: Boolean by mutableStateOf(completed)
        var disabled: Boolean by mutableStateOf(disabled)
    }

    val entries = mutableStateListOf<Entry>()
    var linear: Boolean = true
    var orientation: Orientation = Orientation.Horizontal
    private var lastIndex: Int = 0
    private var lastTabStop: String? = null

    /** The current step: the stored value when it exists, otherwise the first enabled step. */
    val current: String?
        get() {
            val stored = state.value
            if (stored != null && entries.any { it.value == stored }) return stored
            return (entries.firstOrNull { !it.disabled } ?: entries.firstOrNull())?.value
        }

    val currentIndex: Int get() = entries.indexOfFirst { it.value == current }

    fun statusOf(index: Int): StepStatus {
        val cur = currentIndex
        return when {
            index == cur -> StepStatus.Current
            index < cur || entries[index].completed -> StepStatus.Complete
            else -> StepStatus.Upcoming
        }
    }

    fun reachable(index: Int): Boolean {
        val entry = entries.getOrNull(index) ?: return false
        if (entry.disabled) return false
        if (!linear) return true
        val cur = currentIndex
        if (index <= cur) return true
        return (cur + 1 until index).all { entries[it].completed || entries[it].disabled }
    }

    fun go(value: String, reason: StepperReason, source: ChangeSource): Boolean {
        val index = entries.indexOfFirst { it.value == value }
        if (index < 0 || !reachable(index) || value == current) return false
        return state.change(value, reason, source)
    }

    private fun target(direction: Int): Int? {
        var i = currentIndex + direction
        while (i in entries.indices) {
            if (reachable(i)) return i
            if (!entries[i].disabled && direction > 0) return null
            i += direction
        }
        return null
    }

    val hasNext: Boolean get() = target(1) != null
    val hasPrevious: Boolean get() = target(-1) != null

    fun step(direction: Int, reason: StepperReason, source: ChangeSource): Boolean {
        val index = target(direction) ?: return false
        return state.change(entries[index].value, reason, source)
    }

    /** Moves the roving tab stop to the current step when that changed. */
    fun syncTabStop() {
        val cur = current
        if (cur != lastTabStop) {
            lastTabStop = cur
            roving.preferred = cur
            roving.setTabStop(cur)
        }
    }

    /** After an item left: moves the current step to its neighbour (reason `ItemRemoved`). */
    fun reconcile() {
        val stored = state.value
        if (stored != null && entries.isNotEmpty() && entries.none { it.value == stored }) {
            val enabled = entries.filter { !it.disabled }
            val pick = enabled.getOrNull((lastIndex - 1).coerceAtLeast(0).coerceAtMost(enabled.lastIndex)) ?: entries.first()
            state.change(pick.value, StepperReason.ItemRemoved, ChangeSource.Programmatic)
        }
        lastIndex = currentIndex.coerceAtLeast(0)
    }
}

/** Parts of a [Stepper]. */
@UiPartScope
public class StepperScope internal constructor(private val model: StepperModel) {
    /** The controller API of this stepper, for parts of your own. */
    public val api: StepperApi = StepperApi(model)

    /**
     * `StepperList`: the ordered list of steps. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun StepperList(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable StepperScope.() -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("stepper-list"), content = { content() })
    }

    /**
     * `StepperItem` [value]: one step. [completed] marks a later step as done (it can be jumped past).
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun StepperItem(
        value: String,
        modifier: Modifier = Modifier,
        completed: Boolean = false,
        disabled: Boolean = false,
        render: PartRender<StepperItemState>? = null,
        content: @Composable StepperItemScope.(StepperItemState) -> Unit,
    ) {
        DisposableEffect(model, value) {
            val entry = StepperModel.Entry(value, completed, disabled)
            model.entries.add(entry)
            onDispose { model.entries.remove(entry) }
        }
        SideEffect {
            model.entries.firstOrNull { it.value == value }?.let {
                it.completed = completed
                it.disabled = disabled
            }
        }
        val index = model.entries.indexOfFirst { it.value == value }
        val itemState = if (index < 0) {
            StepperItemState(value, StepStatus.Upcoming, disabled, false, model.orientation)
        } else {
            StepperItemState(value, model.statusOf(index), disabled, model.reachable(index), model.orientation)
        }
        val scope = remember(model, value) { StepperItemScope(model, value) }
        PartElement(
            render,
            itemState,
            library = modifier,
            wiring = Modifier.uiSlot("stepper-item"),
            content = { scope.content(itemState) },
        )
    }

    /**
     * `StepperPanel` for [value]: composed only while that step is current unless [keepMounted] (then it is hidden).
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun StepperPanel(
        value: String,
        modifier: Modifier = Modifier,
        keepMounted: Boolean = false,
        render: PartRender<StepperState>? = null,
        content: @Composable (StepperState) -> Unit,
    ) {
        val active = model.current == value
        if (active || keepMounted) {
            val hide = if (active) {
                Modifier
            } else {
                Modifier.uiSlot("stepper-panel").clipToBounds().layout { m, c ->
                    m.measure(c)
                    layout(0, 0) {}
                }.clearAndSetSemantics { }
            }
            val state = StepperState(model.current, model.orientation, model.hasNext, model.hasPrevious)
            PartElement(
                render,
                state,
                library = modifier.then(hide),
                // A hidden panel is named by its own node, so an element of the app cannot say otherwise.
                wiring = if (active) Modifier.uiSlot("stepper-panel") else Modifier,
                content = { content(state) },
            )
        }
    }

    /**
     * `StepperPrevious`: moves to the previous enabled step. With none it reports disabled and stays in the tab order;
     * [focusableWhenDisabled] `false` takes it out. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun StepperPrevious(
        modifier: Modifier = Modifier,
        focusableWhenDisabled: Boolean = true,
        render: PartRender<StepperState>? = null,
        content: @Composable (StepperState) -> Unit,
    ) {
        Navigator("stepper-previous", -1, StepperReason.PreviousPress, model.hasPrevious, focusableWhenDisabled, modifier, render, content)
    }

    /**
     * `StepperNext`: moves to the next reachable step. With none it reports disabled and stays in the tab order;
     * [focusableWhenDisabled] `false` takes it out. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun StepperNext(
        modifier: Modifier = Modifier,
        focusableWhenDisabled: Boolean = true,
        render: PartRender<StepperState>? = null,
        content: @Composable (StepperState) -> Unit,
    ) {
        Navigator("stepper-next", 1, StepperReason.NextPress, model.hasNext, focusableWhenDisabled, modifier, render, content)
    }

    @Composable
    private fun Navigator(
        slot: String,
        direction: Int,
        reason: StepperReason,
        available: Boolean,
        focusableWhenDisabled: Boolean,
        modifier: Modifier,
        render: PartRender<StepperState>?,
        content: @Composable (StepperState) -> Unit,
    ) {
        val state = StepperState(model.current, model.orientation, model.hasNext, model.hasPrevious)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot(slot)
                .uiPress(enabled = available, focusEnabled = available || focusableWhenDisabled) { model.step(direction, reason, it) }
                .semantics {
                    role = Role.Button
                    if (!available) disabled()
                },
            content = { content(state) },
        )
    }
}

/** Parts of a [StepperScope.StepperItem]. */
@UiPartScope
public class StepperItemScope internal constructor(private val model: StepperModel, private val value: String) {
    /** The controller API of the stepper this step is in, for parts of your own. */
    public val api: StepperApi = StepperApi(model)

    private var title: String? by mutableStateOf(null)
    private var description: String? by mutableStateOf(null)

    private fun state(): StepperItemState {
        val index = model.entries.indexOfFirst { it.value == value }
        return if (index < 0) {
            StepperItemState(value, StepStatus.Upcoming, false, false, model.orientation)
        } else {
            StepperItemState(value, model.statusOf(index), model.entries[index].disabled, model.reachable(index), model.orientation)
        }
    }

    /**
     * `StepperTrigger`: selects the step. One tab stop for the whole stepper (on the current step); arrows move
     * focus (left/right, up/down when vertical), Home/End jump, Enter/Space make the focused step current if reachable.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun StepperTrigger(
        modifier: Modifier = Modifier,
        render: PartRender<StepperItemState>? = null,
        content: @Composable (StepperItemState) -> Unit,
    ) {
        val s = state()
        val interaction = rememberInteractionState(disabled = s.disabled)
        val current = s.copy(interaction = interaction.value)
        val strings = LocalScreenReaderStrings.current
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier
                .uiSlot("stepper-trigger")
                .agentPart(value = value, fallbackName = agentKey(value))
                .interactionTracking(interaction, focusable = false)
                .rovingItem(model.roving, value, true)
                .uiPress(enabled = s.reachable, focusEnabled = true) { model.go(value, StepperReason.ItemPress, it) }
                .semantics {
                    role = Role.Button
                    val names = listOfNotNull(title, description)
                    if (names.isNotEmpty()) this[SemanticsProperties.ContentDescription] = names
                    selected = s.status == StepStatus.Current
                    stateDescription = when (s.status) {
                        StepStatus.Current -> strings.currentStep
                        StepStatus.Complete -> strings.completed
                        StepStatus.Upcoming -> strings.upcoming
                    }
                    if (!s.reachable) disabled()
                },
            content = { content(current) },
        )
    }

    /**
     * `StepperIndicator`: the step marker (number / check). [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun StepperIndicator(
        modifier: Modifier = Modifier,
        render: PartRender<StepperItemState>? = null,
        content: @Composable (StepperItemState) -> Unit,
    ) {
        val current = state()
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier.uiSlot("stepper-indicator"),
            content = { content(current) },
        )
    }

    /**
     * `StepperSeparator`: the line to the next step, hidden from assistive technology. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun StepperSeparator(
        modifier: Modifier = Modifier,
        render: PartRender<StepperItemState>? = null,
        content: @Composable (StepperItemState) -> Unit = {},
    ) {
        val current = state()
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier.uiSlot("stepper-separator").clearAndSetSemantics { uiSlot = "stepper-separator" },
            content = { content(current) },
        )
    }

    /**
     * `StepperTitle`. [render] draws its element instead ([PartRender]). [text] names the trigger.
     */
    @Composable
    public fun StepperTitle(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<StepperItemState>? = null,
        content: @Composable (StepperItemState) -> Unit = { PartText(it.text) },
    ) {
        val current = state().copy(text = text)
        DisposableEffect(text) {
            title = text
            onDispose { title = null }
        }
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier.uiSlot("stepper-title"),
            content = { content(current) },
        )
    }

    /**
     * `StepperDescription`. [text] describes the trigger. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun StepperDescription(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<StepperItemState>? = null,
        content: @Composable (StepperItemState) -> Unit = { PartText(it.text) },
    ) {
        val current = state().copy(text = text)
        DisposableEffect(text) {
            description = text
            onDispose { description = null }
        }
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier.uiSlot("stepper-description"),
            content = { content(current) },
        )
    }
}

/**
 * ui-sdk `Stepper`: a sequence of steps with one current step. [value]/[defaultValue] hold the current step's value
 * (`null` = the first step, also as `Controlled(null)`, see [Controlled]); [onValueChange] reports `(value, details)`
 * with a [StepperReason] (cancelable). With [linear] (default) only the previous and next step are reachable, unless
 * the steps between are `completed` or disabled; disabled steps are never reachable but stay focusable. [loop] (default)
 * wraps arrow-key focus.
 * [render] draws the element of the stepper instead ([PartRender]).
 *
 * For agents it declares the named action `setValue(item)`, off until the app's policy lists `stepper.setValue`.
 * An item is named by its label or its value as text. It does no more than a press: a disabled step, or one that is not reachable yet, is not opened.
 * A canceled change refuses the action; it reports [StepperReason.Imperative] with `ChangeSource.Agent`.
 */
@Composable
public fun Stepper(
    modifier: Modifier = Modifier,
    value: Controlled<String?>? = null,
    defaultValue: String? = null,
    onValueChange: ((String?, ChangeDetails<StepperReason>) -> Unit)? = null,
    orientation: Orientation = Orientation.Horizontal,
    linear: Boolean = true,
    loop: Boolean = true,
    controller: Controller<StepperApi>? = null,
    render: PartRender<StepperState>? = null,
    content: @Composable StepperScope.(StepperState) -> Unit,
) {
    val state = rememberControllable(value?.value, defaultValue, onValueChange, controlled = value != null)
    val roving = rememberRovingGroup(orientation, loop)
    val model = remember(state, roving) { StepperModel(state, roving) }
    model.linear = linear
    model.orientation = orientation
    SideEffect {
        model.reconcile()
        model.syncTabStop()
    }
    val scope = remember(model) { StepperScope(model) }
    controller?.AttachEffect(scope.api)
    val current = StepperState(model.current, orientation, model.hasNext, model.hasPrevious)
    val gate = rememberAgentActionGate(disabled = false, readOnly = false)
    val actions = listOf(
        gate.action("setValue", AgentArg("item", item = true)) { values ->
            val entries = model.entries.associateBy { it.value }
            withAgentItem(values.single(), entries.keys, { entries[it]?.disabled != false }) { key ->
                when {
                    model.current == key -> null
                    !model.reachable(model.entries.indexOfFirst { it.value == key }) -> AgentRefusal.UNAVAILABLE
                    else -> agentChange(isThere = false) { model.go(key, StepperReason.Imperative, ChangeSource.Agent) }
                }
            }
        },
    )
    val wiring = Modifier.uiSlot("stepper").agentActions(actions)
    PartElement(render, current, library = modifier, wiring = wiring, content = { scope.content(current) })
}
