package com.mikepenz.uisdk.core.popup

import com.mikepenz.uisdk.core.layer.ChangeReason
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Why a popup opened or closed (ui-sdk popup reasons), reported to `onOpenChange` in [com.mikepenz.uisdk.core.change.ChangeDetails]. */
public enum class PopupReason(override val id: String) : ChangeReason {
    /** The trigger was pressed (click, Enter or Space). */
    TriggerPress("trigger-press"),

    /** The pointer rested on the trigger, or left it. */
    TriggerHover("trigger-hover"),

    /** Keyboard focus reached the trigger. */
    TriggerFocus("trigger-focus"),

    /** Escape closed the topmost popup. */
    EscapeKey("escape-key"),

    /** A press landed outside the popup. */
    OutsidePress("outside-press"),

    /** A press-and-hold open was released outside the popup (menu triggers). */
    TriggerRelease("trigger-release"),

    /** Focus left the popup. */
    FocusOut("focus-out"),

    /** The window lost focus. */
    WindowBlur("window-blur"),

    /** A Close part was pressed. */
    ClosePress("close-press"),

    /** Code opened or closed it. */
    Imperative("imperative"),

    /** The system back gesture closed it. */
    Back("back"),

    /** A swipe dismissed a sheet. */
    Swipe("swipe"),

    /** The anchor stopped rendering. */
    AnchorHidden("anchor-hidden"),

    /** A trigger shortcut toggled it. */
    Shortcut("shortcut"),

    /** The popup it was nested in closed. */
    ParentClose("parent-close"),

    /** A dialog action button closed it. */
    Action("action"),

    /** An item of a menu was chosen. */
    ItemPress("item-press"),

    /** A menu moved to another submenu. */
    SubmenuSwitch("submenu-switch"),

    /** The popup's component went away while a promise from `open` was pending. */
    Unmount("unmount"),
}

/** The ARIA role the content of a popup takes. */
public enum class PopupRole { Dialog, AlertDialog, Menu, Tooltip }

/** How a popup is presented: next to its trigger, as a sheet from the bottom, or a sheet on small touch screens. */
public enum class Presentation { Popover, Sheet, Auto }

/**
 * A popup behavior (ui-sdk `PopupPreset`): the content's role, how it opens and closes, whether it sits beside a trigger
 * and whether it is modal. Use [popoverPreset], [dialogPreset], [tooltipPreset], [hoverCardPreset] or [menuPreset].
 */
public data class PopupPreset(
    /** The preset's name. */
    val name: String,
    /** The content's role, or null for none. */
    val role: PopupRole?,
    /** Whether the page outside is inert while open. */
    val modal: Boolean,
    /** Whether the content is placed beside its trigger; a dialog is centered instead. */
    val anchored: Boolean,
    /** The default [Side]. */
    val side: Side,
    /** The default [Align]. */
    val align: Align,
    /** A press on the trigger opens it. */
    val opensOnPress: Boolean,
    /** The pointer resting on the trigger opens it. */
    val opensOnHover: Boolean,
    /** Keyboard focus on the trigger opens it. */
    val opensOnFocus: Boolean,
    /** Focus opens it at once instead of after [delay]. */
    val focusOpensImmediately: Boolean,
    /** Milliseconds the pointer rests on the trigger before it opens. */
    val delay: Duration,
    /** Milliseconds after the pointer leaves before it closes. */
    val closeDelay: Duration,
    /** Escape closes it. */
    val closesOnEscape: Boolean,
    /** A press outside closes it. */
    val closesOnOutsidePress: Boolean,
    /** Focus leaving closes it. */
    val closesOnFocusOut: Boolean,
    /** The window losing focus closes it. */
    val closesOnWindowBlur: Boolean,
    /** A press on the trigger while it is open closes it. */
    val closesOnTriggerPress: Boolean,
    /** Focus moves into the content when it opens. */
    val movesFocusIn: Boolean,
    /** Focus returns to the trigger when it closes. */
    val restoresFocus: Boolean,
)

/** Interactive content beside a trigger (ui-sdk `popoverPreset`). */
public val popoverPreset: PopupPreset = PopupPreset(
    name = "popover", role = PopupRole.Dialog, modal = false, anchored = true, side = Side.Bottom, align = Align.Center,
    opensOnPress = true, opensOnHover = false, opensOnFocus = false, focusOpensImmediately = false, delay = 300.milliseconds, closeDelay = Duration.ZERO,
    closesOnEscape = true, closesOnOutsidePress = true, closesOnFocusOut = true, closesOnWindowBlur = false,
    closesOnTriggerPress = true, movesFocusIn = true, restoresFocus = true,
)

/** A modal task that holds focus (ui-sdk `dialogPreset`). */
public val dialogPreset: PopupPreset = PopupPreset(
    name = "dialog", role = PopupRole.Dialog, modal = true, anchored = false, side = Side.Bottom, align = Align.Center,
    opensOnPress = true, opensOnHover = false, opensOnFocus = false, focusOpensImmediately = false, delay = Duration.ZERO, closeDelay = Duration.ZERO,
    closesOnEscape = true, closesOnOutsidePress = true, closesOnFocusOut = false, closesOnWindowBlur = false,
    closesOnTriggerPress = true, movesFocusIn = true, restoresFocus = true,
)

/** A short label shown on hover or focus (ui-sdk `tooltipPreset`): opens above its trigger after 600 ms, closes as the pointer leaves (100 ms to cross from the trigger to it). */
public val tooltipPreset: PopupPreset = PopupPreset(
    name = "tooltip", role = PopupRole.Tooltip, modal = false, anchored = true, side = Side.Top, align = Align.Center,
    opensOnPress = false, opensOnHover = true, opensOnFocus = true, focusOpensImmediately = true, delay = 600.milliseconds, closeDelay = Duration.ZERO,
    closesOnEscape = true, closesOnOutsidePress = true, closesOnFocusOut = true, closesOnWindowBlur = false,
    closesOnTriggerPress = true, movesFocusIn = false, restoresFocus = false,
)

/** A preview shown on hover or focus (ui-sdk `hoverCardPreset`): opens after 600 ms, closes 300 ms after the pointer leaves. */
public val hoverCardPreset: PopupPreset = PopupPreset(
    name = "hover-card", role = null, modal = false, anchored = true, side = Side.Bottom, align = Align.Center,
    opensOnPress = false, opensOnHover = true, opensOnFocus = true, focusOpensImmediately = false, delay = 600.milliseconds, closeDelay = 300.milliseconds,
    closesOnEscape = true, closesOnOutsidePress = true, closesOnFocusOut = true, closesOnWindowBlur = false,
    closesOnTriggerPress = false, movesFocusIn = false, restoresFocus = false,
)

/** A list of actions beside a trigger (the preset behind ui-sdk's Menu); submenus open after 100 ms of hover. */
public val menuPreset: PopupPreset = PopupPreset(
    name = "menu", role = PopupRole.Menu, modal = false, anchored = true, side = Side.Bottom, align = Align.Start,
    opensOnPress = true, opensOnHover = false, opensOnFocus = false, focusOpensImmediately = false, delay = 100.milliseconds, closeDelay = Duration.ZERO,
    closesOnEscape = true, closesOnOutsidePress = true, closesOnFocusOut = true, closesOnWindowBlur = false,
    closesOnTriggerPress = true, movesFocusIn = true, restoresFocus = true,
)
