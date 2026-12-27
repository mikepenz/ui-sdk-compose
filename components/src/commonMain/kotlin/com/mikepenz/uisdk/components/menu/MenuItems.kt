package com.mikepenz.uisdk.components.menu

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.SelectEvent
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.effectiveSource
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.AgentBusyKey
import com.mikepenz.uisdk.compose.semantics.AgentItem
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentOpens
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource

private val LocalMenuItem = compositionLocalOf<MenuItemState?> { null }

@Stable
internal class RadioGroupContext(val state: ControllableState<String?, MenuSelectionReason>)

private val LocalRadioGroup = compositionLocalOf<RadioGroupContext?> { null }

/**
 * Items and groups of a [MenuScope.MenuContent] (and of a submenu's content). Every element part takes `render`
 * ([PartRender]) to draw its element yourself.
 */
@UiPartScope
@Stable
public class MenuContentScope internal constructor(internal val node: MenuNode) {
    /** The controller of the menu these parts belong to, the one a `controller` passed to [Menu] is attached to (in a submenu too). */
    public val api: MenuApi get() = node.api

    /**
     * `MenuItem`: runs an action. Enter, Space or a click calls [onSelect] (its event's `preventDefault()` keeps the
     * menu open and skips the menu's `onAction`), then the menu's `onAction(value, ...)`, then closes the menu when
     * [closeOnSelect]. [label] is what typeahead matches. A [disabled] item stays focusable but does nothing.
     *
     * [shortcut] (e.g. `"mod+n"`) chooses it from the keyboard while its menu level has focus (show it with
     * `MenuShortcut`).
     *
     * **Suspending** (ui-sdk's promises): [onSelect] and the menu's `onAction` may suspend. Each starts at once;
     * `onAction` does not wait for [onSelect] to return, so call `preventDefault()` before the first suspension. While
     * either runs the item is [MenuItemState.pending] (also disabled for semantics), the menu stays open and choosing
     * the item again does nothing. The menu closes when both returned; an exception keeps it open with
     * [MenuItemState.error] until the item is chosen again. Closing the menu does not stop them; a `Menu` that leaves
     * the composition cancels them.
     */
    @Composable
    public fun MenuItem(
        value: String,
        modifier: Modifier = Modifier,
        label: String = value,
        disabled: Boolean = false,
        destructive: Boolean = false,
        closeOnSelect: Boolean = true,
        onSelect: (suspend (SelectEvent) -> Unit)? = null,
        shortcut: String? = null,
        render: PartRender<MenuItemState>? = null,
        content: @Composable (MenuItemState) -> Unit,
    ) {
        val root = node.root
        MenuItemBase(
            node = node,
            slot = "menu-item",
            value = value,
            modifier = modifier,
            label = label,
            disabled = disabled,
            destructive = destructive,
            checked = null,
            shortcut = shortcut,
            pending = root.pendingItems[value] == true,
            error = root.itemErrors[value],
            render = render,
            content = content,
        ) { source ->
            node.activate(value, closeOnSelect, source, onSelect) { run ->
                val details = MenuActionDetails(effectiveSource(source))
                root.onAction?.let { action -> run.call { action(value, details) } }
            }
        }
    }

    /**
     * `MenuCheckboxItem`: toggles independently and stays open by default ([closeOnSelect]). [checked] makes it
     * controlled, [defaultChecked] seeds it; [onCheckedChange] reports `(checked, details)` first and may cancel. The
     * menu's `onCheckedChange` also hears it, with the item's [value]. [onSelect] may suspend as on [MenuItem]: the box
     * toggles at once unless it called `preventDefault()`.
     */
    @Composable
    public fun MenuCheckboxItem(
        value: String,
        modifier: Modifier = Modifier,
        label: String = value,
        disabled: Boolean = false,
        checked: Boolean? = null,
        defaultChecked: Boolean = false,
        onCheckedChange: ((Boolean, ChangeDetails<MenuSelectionReason>) -> Unit)? = null,
        closeOnSelect: Boolean = false,
        onSelect: (suspend (SelectEvent) -> Unit)? = null,
        render: PartRender<MenuItemState>? = null,
        content: @Composable (MenuItemState) -> Unit,
    ) {
        val state = rememberControllable<Boolean, MenuSelectionReason>(
            value = checked,
            defaultValue = defaultChecked,
            onChange = { next, details ->
                onCheckedChange?.invoke(next, details)
                if (!details.canceled) {
                    val root = MenuCheckedDetails(value, details.reason, details.source)
                    node.root.onCheckedChange?.invoke(next, root)
                    if (root.canceled) details.cancel()
                }
            },
        )
        state.observedKey = "checked"
        val key = "checkbox" to value
        MenuItemBase(
            node, "menu-checkbox-item", modifier, label, disabled, false, state.value, value = value,
            pending = node.root.pendingItems[key] == true, error = node.root.itemErrors[key], render = render, content = content,
        ) { source ->
            node.activate(key, closeOnSelect, source, onSelect) {
                state.change(!state.value, MenuSelectionReason.ItemPress, source)
            }
        }
    }

    /**
     * `MenuRadioGroup`: one choice among its [MenuRadioItem]s. [value] makes it controlled
     * (`Controlled(null)` checks nothing, see [Controlled]), [defaultValue] seeds it;
     * [onValueChange] reports first and may cancel; the menu's `onValueChange` hears it with the group [name].
     */
    @Composable
    public fun MenuRadioGroup(
        modifier: Modifier = Modifier,
        value: Controlled<String?>? = null,
        defaultValue: String? = null,
        name: String? = null,
        onValueChange: ((String?, ChangeDetails<MenuSelectionReason>) -> Unit)? = null,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        val state = rememberControllable<String?, MenuSelectionReason>(
            value = value?.value,
            controlled = value != null,
            defaultValue = defaultValue,
            onChange = { next, details ->
                onValueChange?.invoke(next, details)
                if (!details.canceled) {
                    val root = MenuRadioDetails(name, details.reason, details.source)
                    node.root.onValueChange?.invoke(next, root)
                    if (root.canceled) details.cancel()
                }
            },
        )
        val context = remember(state) { RadioGroupContext(state) }
        CompositionLocalProvider(LocalRadioGroup provides context) {
            PartElement(
                render = render,
                state = Unit,
                library = modifier,
                wiring = Modifier.uiSlot("menu-radio-group").uiRole(UiRole.RadioGroup),
                content = { if (render == null) content() else Column { content() } },
            ) { m, inner -> Column(m) { inner() } }
        }
    }

    /**
     * `MenuRadioItem`: chooses [value] in the enclosing [MenuRadioGroup]; stays open by default ([closeOnSelect]).
     * [onSelect] may suspend as on [MenuItem].
     */
    @Composable
    public fun MenuRadioItem(
        value: String,
        modifier: Modifier = Modifier,
        label: String = value,
        disabled: Boolean = false,
        closeOnSelect: Boolean = false,
        onSelect: (suspend (SelectEvent) -> Unit)? = null,
        render: PartRender<MenuItemState>? = null,
        content: @Composable (MenuItemState) -> Unit,
    ) {
        val group = LocalRadioGroup.current
        val checked = group?.state?.value == value
        val key = "radio" to (group to value)
        MenuItemBase(
            node, "menu-radio-item", modifier, label, disabled, false, checked, value = value,
            pending = node.root.pendingItems[key] == true, error = node.root.itemErrors[key], render = render, content = content,
        ) { source ->
            node.activate(key, closeOnSelect, source, onSelect) {
                group?.state?.change(value, MenuSelectionReason.ItemPress, source)
            }
        }
    }

    /** `MenuGroup`: groups items (a labeled set; label it with [MenuGroupLabel]). */
    @Composable
    public fun MenuGroup(modifier: Modifier = Modifier, render: PartRender<Unit>? = null, content: @Composable () -> Unit) {
        PartElement(
            render = render,
            state = Unit,
            library = modifier,
            wiring = Modifier.uiSlot("menu-group"),
            content = { if (render == null) content() else Column { content() } },
        ) { m, inner -> Column(m) { inner() } }
    }

    /** `MenuGroupLabel`: the visible label of a [MenuGroup]; not a focus stop. */
    @Composable
    public fun MenuGroupLabel(modifier: Modifier = Modifier, render: PartRender<Unit>? = null, content: @Composable () -> Unit) {
        PartElement(render, Unit, modifier, Modifier.uiSlot("menu-group-label"), content)
    }

    /** `MenuSeparator`: a divider between items; not a focus stop. */
    @Composable
    public fun MenuSeparator(modifier: Modifier = Modifier, render: PartRender<Unit>? = null, content: @Composable () -> Unit = {}) {
        PartElement(render, Unit, modifier, Modifier.uiSlot("menu-separator"), content)
    }
}

/** The body shared by every item part: registration, focus following the pointer, press handling and semantics. */
@Composable
internal fun MenuItemBase(
    node: MenuNode,
    slot: String,
    modifier: Modifier,
    label: String,
    disabled: Boolean,
    destructive: Boolean,
    checked: Boolean?,
    trigger: Modifier? = null,
    owner: Any? = null,
    items: (() -> List<AgentItem>)? = null,
    value: String? = null,
    onEntry: (MenuEntry) -> Unit = {},
    shortcut: String? = null,
    pending: Boolean = false,
    error: Throwable? = null,
    render: PartRender<MenuItemState>? = null,
    content: @Composable (MenuItemState) -> Unit,
    onActivate: (ChangeSource) -> Unit = {},
) {
    val entry = remember(node) { MenuEntry(label) }
    SideEffect {
        entry.label = label
        entry.disabled = disabled
        entry.shortcut = shortcut
        entry.activate = onActivate
        onEntry(entry)
    }
    DisposableEffect(node, entry) {
        node.entries.add(entry)
        onDispose {
            node.entries.remove(entry)
            if (node.highlighted === entry) node.highlighted = null
        }
    }
    // What a screen reader reads as "2 of 5"; -1 until the item was placed among the others.
    val position by remember(node, entry) { derivedStateOf { node.ordered().indexOf(entry) } }
    val siblings by remember(node) { derivedStateOf { node.ordered().size } }
    val interaction = rememberInteractionState(disabled = disabled)
    val strings = LocalScreenReaderStrings.current
    val state = MenuItemState(entry.isHighlighted, disabled, destructive, checked, interaction.value, pending, error)
    val wiring = Modifier
        .uiSlot(slot)
        .agentPart(owner = owner, fallbackName = label, items = items, value = value)
        .onGloballyPositioned {
            entry.y = it.positionInRoot().y
            entry.bounds = it.boundsInRoot()
        }
        .interactionTracking(interaction, focusable = false)
        .onFocusChanged {
            if (it.isFocused) {
                node.highlighted = entry
            } else if (node.highlighted === entry) {
                node.highlighted = null
            }
        }
        .focusRequester(entry.requester)
        .pointerInput(node, entry) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == PointerEventType.Enter && event.changes.firstOrNull()?.type == PointerType.Mouse) {
                        node.hoverEntry(entry)
                    }
                }
            }
        }
        .uiRole(UiRole.MenuItem, checked = checked, disabled = disabled || pending, index = position.takeIf { it >= 0 }, count = siblings)
        .then(
            if (pending) {
                Modifier.semantics {
                    stateDescription = strings.loading
                    this[AgentBusyKey] = Unit
                }
            } else {
                Modifier
            },
        )
        .then(
            if (trigger != null) {
                trigger.then(if (disabled) Modifier.focusable() else Modifier)
            } else {
                Modifier.uiPress(enabled = !disabled, focusEnabled = true) { onActivate(it) }
            },
        )
    // A submenu's trigger declares its popup, whose content takes the marks here.
    val library = if (trigger != null && owner != null) modifier.agentOpens(owner) else modifier
    // Around the element, so an element of the app may hold the item's indicator too.
    CompositionLocalProvider(LocalMenuItem provides state) {
        PartElement(render, state, library, wiring, { content(state) })
    }
}

/** `MenuItemIndicator`: the check of a checkbox or radio item. Renders [content] while checked (or always with [keepMounted]). */
@Composable
public fun MenuItemIndicator(
    modifier: Modifier = Modifier,
    keepMounted: Boolean = false,
    render: PartRender<MenuItemIndicatorState>? = null,
    content: @Composable (MenuItemIndicatorState) -> Unit,
) {
    val checked = LocalMenuItem.current?.checked == true
    if (checked || keepMounted) {
        val state = MenuItemIndicatorState(checked)
        PartElement(render, state, modifier, Modifier.uiSlot("menu-item-indicator"), { content(state) })
    }
}

/** State of [MenuItemIcon]: [mirror] as passed to it. */
public data class MenuItemIconState(val mirror: Boolean)

/** `MenuItemIcon`: a decorative icon of an item. [mirror] marks directional icons a design system flips in right-to-left text. */
@Composable
public fun MenuItemIcon(
    modifier: Modifier = Modifier,
    mirror: Boolean = false,
    render: PartRender<MenuItemIconState>? = null,
    content: @Composable (MenuItemIconState) -> Unit,
) {
    val state = MenuItemIconState(mirror)
    PartElement(render, state, modifier, Modifier.uiSlot("menu-item-icon"), { content(state) })
}

/** `MenuShortcut`: the keyboard shortcut hint of an item (display only; the app handles the key). */
@Composable
public fun MenuShortcut(modifier: Modifier = Modifier, render: PartRender<Unit>? = null, content: @Composable () -> Unit) {
    PartElement(render, Unit, modifier, Modifier.uiSlot("menu-shortcut"), content)
}

/** `MenuArrow`: an element on the content edge that points at the trigger; [content] gets where to put it. */
@Composable
public fun MenuArrow(
    modifier: Modifier = Modifier,
    render: PartRender<MenuArrowState>? = null,
    content: @Composable (MenuArrowState) -> Unit,
) {
    val node = LocalMenuNode.current ?: return
    val placement = node.popup.placement
    val state = MenuArrowState(node.popup.open, placement?.side, placement?.align, (placement?.arrowOffset ?: 0.0).toFloat())
    PartElement(render, state, modifier, Modifier.uiSlot("menu-arrow"), { content(state) })
}
