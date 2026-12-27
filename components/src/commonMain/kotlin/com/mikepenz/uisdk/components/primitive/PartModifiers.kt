package com.mikepenz.uisdk.components.primitive

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.mikepenz.uisdk.components.common.agentNumber
import com.mikepenz.uisdk.components.common.expandedStateText
import com.mikepenz.uisdk.components.common.takesOfferedName
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.listpopup.activeDescendant
import com.mikepenz.uisdk.compose.interaction.InteractionHandle
import com.mikepenz.uisdk.compose.interaction.PressKeys
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.list.optionHighlighted
import com.mikepenz.uisdk.compose.move.holdable
import com.mikepenz.uisdk.compose.move.rememberHold
import com.mikepenz.uisdk.compose.move.rememberRepeat
import com.mikepenz.uisdk.compose.move.repeatable
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.popup.popupExpanded
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentPartKey
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.agentSecret
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.move.HoldInput

/** Counts the presses of one element, for [UiPartInfo.pressCount]. */
private class PressCounter {
    var count: Int = 0
}

/**
 * Makes this element the [part] of the surrounding [UiPrimitive]: its `uiSlot`, role and state semantics, focus, declared
 * keys, press and agent marks. It draws nothing. Every state it says (checked, selected, value...) is the caller's: it
 * changes nothing itself.
 *
 * A name comes from a `Field` or `Label` (put `fieldControl()` **before** this modifier), else from [label], else from a
 * label tooltip around the element. What a press does is one of:
 *
 * - `Press` and `Toggle` call [onPress] on a click, Enter or Space (a checkbox or switch only on Space).
 * - `Repeat` calls [onStep] as the press starts and again while it is held; return `false` to stop.
 * - `Hold` calls [onPress] once the press has been held, and from a screen reader's long click.
 *
 * `enabled = false` ends a press under way, so a step button disabled at its limit stops its own hold.
 *
 * Keys are handled before the children see them (`onPreviewKeyEvent`); chain an `onKeyEvent` for work on release. An
 * [PartFocus.Owner] part takes no focus: the keys of its owner do its job.
 *
 * A [highlighted] [PartFocus.ActiveDescendant] part is applied by the part that holds focus and handles the keys: that
 * one writes `activeDescendant` and, while focused, announces the highlighted part's [label] (`LocalAnnouncer`, so desktop
 * stays silent). A secret component announces nothing, since the announcement would leave it unredacted.
 *
 * @param part a part of the definition the surrounding [UiPrimitive] was given.
 * @param key which use of a repeated part this is, unique within the instance.
 * @param label the name; a highlighted part needs one.
 * @param value the value of a slider or spin button, or of any part that shows one.
 * @param keys narrows the declared keys, as for an orientation; it never adds one.
 * @param roving the place in the group, for a [PartFocus.Roving] part.
 * @param interaction receives hover, press and focus, for styling.
 * @param onKey gets the declared keys while enabled; `true` consumes the event.
 * @param actions one [AgentAction] per action the part declares, each with a label for a person.
 */
@Composable
public fun Modifier.uiPart(
    part: UiPart,
    key: Any? = null,
    disabled: Boolean = false,
    label: String? = null,
    selected: Boolean? = null,
    checked: Boolean? = null,
    expanded: Boolean? = null,
    highlighted: Boolean = false,
    value: PartValue? = null,
    keys: Set<NavKey>? = null,
    roving: PartRoving? = null,
    interaction: InteractionHandle? = null,
    onKey: ((NavEvent) -> Boolean)? = null,
    onPress: ((ChangeSource) -> Unit)? = null,
    onStep: ((ChangeSource) -> Boolean)? = null,
    actions: List<AgentAction> = emptyList(),
): Modifier {
    val instance = instanceOf(part, key)
    val focus = part.focus
    val press = part.press?.takeUnless { it is PartPress.None }
    val at = describe(part, key)
    require((focus == PartFocus.Roving) == (roving != null)) { "$at: roving is for, and required by, a PartFocus.Roving part" }
    if (press is PartPress.Repeat) {
        require(onStep != null && onPress == null) { "$at: a Repeat part takes onStep, not onPress" }
    } else {
        require(onStep == null) { "$at: onStep is for a Repeat part" }
        require((press != null) == (onPress != null)) { "$at: onPress is for, and required by, a part with a press" }
    }
    val declared = part.handledKeys
    require(onKey == null || declared.isNotEmpty()) { "$at: onKey is for a part that declares keys" }
    require(keys == null || declared.containsAll(keys)) { "$at: keys can only narrow the declared $declared" }
    require(part.reads == null || value == null || value.fits(part.reads)) { "$at: the value does not fit reads = ${part.reads}" }
    checkActions(part, at, actions)

    val active = keys ?: declared
    val focusable = focus == PartFocus.TabStop || focus == PartFocus.TabStopEach || focus == PartFocus.Roving
    val presses = remember { PressCounter() }
    val latestPress by rememberUpdatedState(onPress)
    val latestStep by rememberUpdatedState(onStep)
    val pressBy: (ChangeSource) -> Unit = { source ->
        presses.count++
        latestPress?.invoke(source)
    }
    val tracking = interaction
        ?: if (focusable || focus == PartFocus.Native || press != null) rememberInteractionState(disabled = disabled) else null
    var pressed: () -> Boolean = { tracking?.pressed == true }
    val pressing: Modifier = when (press) {
        PartPress.Press, PartPress.Toggle -> Modifier.press(
            disabled = disabled,
            focusable = false,
            role = null,
            keys = if (part.role == UiRole.Checkbox || part.role == UiRole.Switch) {
                PressKeys.SpaceOnly
            } else {
                PressKeys.EnterAndSpace
            },
            onPress = pressBy,
        )
        is PartPress.Repeat -> {
            val repeat = rememberRepeat(
                delay = press.delay,
                repeat = press.interval,
                disabled = disabled,
                onStep = {
                    presses.count++
                    latestStep?.invoke(it.input.toSource()) == true
                },
            )
            pressed = { repeat.isHolding }
            Modifier.repeatable(repeat, disabled = disabled, focusable = false)
        }
        is PartPress.Hold -> {
            val hold = rememberHold(
                delay = press.delay,
                disabled = disabled,
                onHold = {
                    pressBy(it.input.toSource())
                    false
                },
            )
            pressed = { hold.isHolding }
            // A screen reader cannot hold, so its long click stands for it.
            Modifier.holdable(hold, disabled = disabled, focusable = false).semantics {
                if (!disabled) {
                    onLongClick {
                        pressBy(ChangeSource.Virtual)
                        true
                    }
                }
            }
        }
        is PartPress.None, null -> Modifier
    }

    val owns = part in instance.definition.highlightOwners
    val highlight = if (owns) instance.highlight else null
    var holdsFocus by remember { mutableStateOf(false) }
    if (owns && !instance.definition.secret) {
        val announcer = LocalAnnouncer.current
        LaunchedEffect(holdsFocus, highlight?.part, highlight?.key, highlight?.name) {
            if (holdsFocus && highlight != null) {
                val _ = announcer?.announce(highlight.name)
            }
        }
    }
    if (highlighted && focus == PartFocus.ActiveDescendant) {
        val name = requireNotNull(label) { "$at: a highlighted part needs a label, which is what is announced" }
        DisposableEffect(instance, part, key, name) {
            val entry = Highlight(part, key, name)
            instance.add(entry)
            onDispose { instance.remove(entry) }
        }
    }

    val info = UiPartInfo(
        part = part,
        instance = instance,
        key = key,
        keys = active,
        declaredOnly = false,
        highlighted = highlighted,
        pressCount = if (press != null) ({ presses.count }) else null,
        pressed = pressed,
    )
    val disabled = disabled
    val strings = LocalScreenReaderStrings.current
    var modifier = identity(part)
        .semantics(mergeDescendants = press != null) {
            this[UiPartKey] = info
            this[AgentPartKey] = part.agent
            if (selected != null) this.selected = selected
            if (checked != null) toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
            if (disabled) disabled()
            if (highlighted) optionHighlighted = true
            if (highlight != null) activeDescendant = highlight.name
            when (value) {
                is PartValue.Range -> {
                    val range = value.range
                    progressBarRangeInfo = ProgressBarRangeInfo(value.current.coerceIn(range), range, value.steps)
                    if (value.text != null) stateDescription = value.text
                    val set = value.onSet
                    if (set != null && !disabled) setProgress { set(it.coerceIn(range)) }
                }
                is PartValue.Text -> stateDescription = value.text
                null -> Unit
            }
            // A tree item says it with its level, through `uiRole`.
            if (expanded != null && part.role != UiRole.TreeItem) {
                popupExpanded = expanded
                if (value == null) expandedStateText(if (expanded) strings.expanded else strings.collapsed)
                if (!disabled && (press == PartPress.Press || press == PartPress.Toggle)) {
                    val toggle: () -> Boolean = {
                        pressBy(ChangeSource.Virtual)
                        true
                    }
                    if (expanded) collapse(action = toggle) else expand(action = toggle)
                }
            }
        }
        .then(agentValue(value, !disabled))
    if (actions.isNotEmpty()) modifier = modifier.agentActions(actions)
    modifier = modifier.partRole(
        role = part.role,
        label = label,
        disabled = disabled,
        selected = selected,
        checked = checked,
        expanded = expanded?.takeIf { part.role == UiRole.TreeItem },
    )
    if (focusable || press != null) modifier = modifier.takesOfferedName()
    if (!disabled && active.isNotEmpty() && onKey != null) {
        modifier = modifier.onPreviewKeyEvent { event ->
            val nav = event.toPartNav()
            nav != null && nav.key in active && onKey(nav)
        }
    }
    if (owns) {
        modifier = modifier.onFocusChanged {
            // A container owns the highlight for whatever holds focus in it.
            holdsFocus = if (part.isOneStop) it.isFocused else it.hasFocus
        }
    }
    if (tracking != null) {
        modifier = modifier.interactionTracking(tracking, isTextInput = focus == PartFocus.Native, focusable = false)
    }
    modifier = modifier.then(pressing)
    return when {
        roving != null -> roving.item(modifier, disabled)
        focusable -> modifier.focusable(!disabled)
        else -> modifier
    }
}

/**
 * Names the element of a part whose focus, keys, press and semantics come from a behavior modifier (`sliderThumb`,
 * `optionListItem`, `popupTrigger`, `selectableItem`, `movable`, `gridFocusItem`...): its `uiSlot`, identity, name, agent
 * marks and actions, and never a second behavior. Put it on the same element as that behavior, which then has to deliver
 * what the part declares. It adds no role: where the behavior sets none, add `uiRole`.
 *
 * In a secret component it marks the element secret itself, whatever behavior drives it. The behavior's changes are
 * redacted only when it is remembered inside [UiPrimitive].
 *
 * @param pressCount how often the press has fired, when a press has no effect a check can read.
 */
@Composable
public fun Modifier.uiPartDeclared(
    part: UiPart,
    key: Any? = null,
    label: String? = null,
    pressCount: (() -> Int)? = null,
    actions: List<AgentAction> = emptyList(),
): Modifier {
    val instance = instanceOf(part, key)
    checkActions(part, describe(part, key), actions)
    val info = UiPartInfo(
        part = part,
        instance = instance,
        key = key,
        keys = part.handledKeys,
        declaredOnly = true,
        highlighted = false,
        pressCount = pressCount,
        pressed = { false },
    )
    var modifier = identity(part).semantics {
        this[UiPartKey] = info
        this[AgentPartKey] = part.agent
    }
    if (actions.isNotEmpty()) modifier = modifier.agentActions(actions)
    if (label != null) modifier = modifier.partRole(role = null, label = label)
    val takesName = part.focus == PartFocus.TabStop ||
        part.focus == PartFocus.TabStopEach ||
        part.focus == PartFocus.Roving ||
        (part.press != null && part.press !is PartPress.None)
    return if (takesName) modifier.takesOfferedName() else modifier
}

@Composable
private fun instanceOf(part: UiPart, key: Any?): PrimitiveInstance {
    val instance = LocalPrimitiveScope.current?.find(part)
    requireNotNull(instance) { "${describe(part, key)} is used outside UiPrimitive of \"${part.primitive}\"" }
    require(!part.repeated || key != null) { "${describe(part, key)}: a repeated part needs a key" }
    return instance
}

private fun describe(part: UiPart, key: Any?): String = "${part.primitive}/${part.name ?: "root"}" + if (key != null) "[$key]" else ""

/** The slot and, for a secret component, the mark that does not depend on anything around the element. */
private fun Modifier.identity(part: UiPart): Modifier {
    val slot = uiSlot(part.slot)
    return if (part.token.secret) slot.agentSecret() else slot
}

private fun checkActions(part: UiPart, at: String, actions: List<AgentAction>) {
    require(actions.size == part.actions.size && actions.map { it.spec }.toSet() == part.actions.toSet()) {
        "$at: actions must bind exactly ${part.actions.map { it.name }}"
    }
    require(actions.all { !it.label.isNullOrBlank() }) { "$at: every action needs a label" }
}

private fun PartValue.fits(reads: PartReading): Boolean = when (reads) {
    PartReading.Range -> this is PartValue.Range
    PartReading.Text -> this is PartValue.Text || (this is PartValue.Range && text != null)
}

/** What an agent reads and, unless the element is disabled or read only, sets. */
private fun agentValue(value: PartValue?, enabled: Boolean): Modifier = when (value) {
    is PartValue.Range -> Modifier.agentPart(
        value = value.text ?: value.current.agentText(),
        set = value.onSet?.takeIf { enabled }?.let { apply ->
            { values ->
                val number = values.singleOrNull()?.trim()?.toFloatOrNull()
                val range = value.range
                when {
                    number == null || number !in range ->
                        "expected a number from ${range.start.agentText()} to ${range.endInclusive.agentText()}"
                    apply(number) -> null
                    else -> "the value was refused"
                }
            }
        },
    )
    is PartValue.Text -> Modifier.agentPart(
        value = value.text,
        set = value.onSet?.takeIf { enabled }?.let { apply ->
            { values -> if (values.size == 1) apply(values[0]) else "expected one value" }
        },
    )
    null -> Modifier
}

// Through the text of the float, so that 0.1f does not read as 0.10000000149011612.
private fun Float.agentText(): String = agentNumber(toString().toDouble())

private fun HoldInput.toSource(): ChangeSource = when (this) {
    HoldInput.Mouse -> ChangeSource.Mouse
    HoldInput.Touch -> ChangeSource.Touch
    HoldInput.Pen -> ChangeSource.Pen
    HoldInput.Keyboard -> ChangeSource.Keyboard
    HoldInput.Click -> ChangeSource.Virtual
}

/** `uiRole` for a part with a role; without one, [label] is just its name. */
private fun Modifier.partRole(
    role: UiRole?,
    label: String?,
    disabled: Boolean = false,
    selected: Boolean? = null,
    checked: Boolean? = null,
    expanded: Boolean? = null,
): Modifier = when {
    role != null ->
        uiRole(role, selected = selected, checked = checked, expanded = expanded, disabled = disabled, label = label)
    label != null -> semantics { contentDescription = label }
    else -> this
}
