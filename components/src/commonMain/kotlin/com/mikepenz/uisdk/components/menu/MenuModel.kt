package com.mikepenz.uisdk.components.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.PopupResult
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.Deferred

/** Where focus goes when a menu opens: the first or last item, the menu container itself, or nowhere. */
public enum class MenuOpenFocus { First, Last, Popup, None }

/** Why a menu opened or closed. */
public typealias MenuReason = PopupReason

/** Why a checkbox or radio item changed (ui-sdk reports `item-press` or `imperative`). */
public enum class MenuSelectionReason { ItemPress, Imperative }

/** Details of the menu's `onAction`: how the item was chosen. */
public class MenuActionDetails internal constructor(
    /** What chose the item. */
    public val source: ChangeSource,
)

/** Details of the menu's `onCheckedChange`: adds the item's [value]; `cancel()` keeps the item as it was. */
public class MenuCheckedDetails internal constructor(
    /** The `value` of the checkbox item. */
    public val value: String,
    reason: MenuSelectionReason,
    source: ChangeSource,
) : ChangeDetails<MenuSelectionReason>(reason, source)

/** Details of the menu's `onValueChange`: adds the [group] name of the radio group; `cancel()` keeps the selection. */
public class MenuRadioDetails internal constructor(
    /** The `name` of the radio group, or `null`. */
    public val group: String?,
    reason: MenuSelectionReason,
    source: ChangeSource,
) : ChangeDetails<MenuSelectionReason>(reason, source)

/** State of a [MenuScope.MenuTrigger]: `data-open`, `data-disabled` and the pointer/keyboard [interaction]. */
public data class MenuTriggerState(val open: Boolean, val disabled: Boolean, val interaction: InteractionState)

/** State of a [MenuScope.MenuContextTrigger]. */
public data class MenuContextTriggerState(val open: Boolean, val disabled: Boolean)

/**
 * State of the menu content (`data-open`, `data-nested`, `data-side`, `data-align`, `data-starting-style`,
 * `data-ending-style`) and the trigger's [payload].
 */
public data class MenuContentState(
    val open: Boolean,
    val nested: Boolean,
    val side: Side?,
    val align: Align?,
    val startingStyle: Boolean,
    val endingStyle: Boolean,
    val payload: Any?,
    /** Shown as a bottom sheet (`data-presentation="sheet"`). */
    val sheet: Boolean = false,
)

/**
 * State of a menu item: `data-highlighted`, `data-disabled`, `data-destructive` and, for checkbox and radio items,
 * [checked] (`data-checked`/`data-unchecked`); `null` for plain items.
 */
public data class MenuItemState(
    val highlighted: Boolean,
    val disabled: Boolean,
    val destructive: Boolean,
    val checked: Boolean?,
    val interaction: InteractionState,
    /** Its suspending `onSelect` or `onAction` is running (`data-pending`). */
    val pending: Boolean = false,
    /** Why its `onSelect` or `onAction` failed, until it is chosen again. */
    val error: Throwable? = null,
)

/** State of a [MenuItemIndicator]: whether its item is checked. */
public data class MenuItemIndicatorState(val checked: Boolean)

/** State of a [MenuArrow]: `data-open`, `data-side`, `data-align` and the arrow's offset along the edge in pixels. */
public data class MenuArrowState(val open: Boolean, val side: Side?, val align: Align?, val offset: Float)

/** Imperative API of a [Menu] (ui-sdk `createMenuController`). Write methods return `false` when canceled. */
@Stable
public class MenuApi internal constructor(private val node: MenuNode) {
    /** Whether the menu is open. */
    public val isOpen: Boolean get() = node.popup.open

    /** Opens or closes it with [reason]. */
    public fun setOpen(open: Boolean, reason: PopupReason = PopupReason.Imperative): Boolean =
        node.popup.setOpen(open, reason, ChangeSource.Programmatic)

    /** Opens it with [focus] and [payload]; the result resolves once on close. */
    public fun open(
        focus: MenuOpenFocus = MenuOpenFocus.First,
        payload: Any? = null,
        reason: PopupReason = PopupReason.Imperative,
    ): Deferred<PopupResult> {
        node.pendingFocus = focus
        return node.popup.open(payload = payload, reason = reason)
    }

    /** Closes it, handing [returnValue] to the promise [open] returned. */
    public fun close(returnValue: Any? = null, reason: PopupReason = PopupReason.Imperative): Boolean =
        node.popup.close(returnValue, reason)

    /** Opens it when closed, closes it when open. */
    public fun toggle(reason: PopupReason = PopupReason.Imperative): Boolean = node.popup.toggle(reason, ChangeSource.Programmatic)

    /** The payload of the trigger that opened the menu last. */
    public val payload: Any? get() = node.popup.payload

    /** Moves focus to the trigger. */
    public fun focus() {
        node.popup.focusTrigger()
    }
}

/** Creates the controller handed to a [Menu] (ui-sdk `createMenuController`). */
@Composable
public fun rememberMenuController(): Controller<MenuApi> = rememberController()

@Composable
internal fun Controller<MenuApi>.AttachMenu(node: MenuNode) {
    AttachEffect(node.api)
}
