package com.mikepenz.uisdk.agent

import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.getOrNull
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.compose.semantics.AgentPartKey
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.AgentPartSpec

/** What a slot contributes to the agent's view. */
internal enum class Role {
    /** A line of its own: a button, a switch, an input. */
    Control,

    /** A line of its own whose parts (trigger, options, field) merge into it. */
    Group,

    /** A titled container; what is inside is indented under it. */
    Region,

    /** An option of the enclosing group. */
    Item,

    /** Opens the enclosing group. */
    Trigger,

    /** The text field of the enclosing group. */
    Field,

    /** A secondary button of the enclosing group: addressable by name, not listed. */
    Action,

    /** Names the enclosing entry. */
    Label,

    /** Descriptive text. */
    Text,

    /** A slider thumb: carries the value of the enclosing group. */
    Thumb,

    /** Popup content, merged into the group that owns it. */
    Content,

    /** Content shown by a group (a tab panel): read as if it were outside the group. */
    Panel,

    /** Structure only. */
    Part,

    /** Left out, with everything inside. */
    Skip,
}

/**
 * How one `uiSlot` name is read. [family] ties parts to the entry that accepts them; [kind] is what the agent reads.
 * [accepts] lists further families a group takes parts (and nested groups) from.
 *
 * [optionOf] names the component whose named actions take this control as an item argument, when it publishes an agent
 * value; it keeps its own line. [tellsValue] is `false` where that value is only there for this, and is not printed.
 */
internal class Spec(
    val role: Role,
    val family: String,
    val kind: String = family,
    val accepts: Set<String> = emptySet(),
    val optionOf: String? = null,
    val tellsValue: Boolean = true,
)

/** Every `uiSlot` name of `:ui-sdk-components`. A test fails when a component gains a slot that is not listed. */
internal val SLOTS: Map<String, Spec> = buildMap {
    fun put(slot: String, role: Role, family: String, kind: String = family, accepts: Set<String> = emptySet()) {
        put(slot, Spec(role, family, kind, accepts))
    }

    fun all(role: Role, family: String, vararg slots: String) = slots.forEach { put(it, role, family) }

    // The data-driven pickers share their part names.
    for (family in listOf("select", "combobox", "autocomplete", "command", "trigger-menu")) {
        put(family, Role.Group, family)
        put("$family-item", Role.Item, family, "option")
        put("$family-content", Role.Content, family)
        put("$family-label", Role.Label, family)
        put("$family-input", Role.Field, family, "input")
        put("$family-trigger", Role.Trigger, family, "button")
        put("$family-clear", Role.Action, family, "button")
        put("$family-select-all", Role.Control, family, "checkbox")
        put("$family-empty", Role.Text, family)
        put("$family-status", Role.Text, family)
        all(Role.Skip, family, "$family-separator", "$family-arrow", "$family-announcement", "$family-highlight-announcement") // screen reader only
        all(
            Role.Part, family,
            "$family-list", "$family-group-label", "$family-item-text", "$family-item-indicator",
            "$family-item-icon", "$family-value",
        )
    }
    all(Role.Part, "combobox", "combobox-chips", "combobox-chip", "combobox-chips-overflow", "combobox-value-icon")
    put("select-value-icon", Role.Part, "select")
    put("combobox-create", Role.Item, "combobox", "option")
    put("combobox-sheet-input", Role.Field, "combobox", "input") // the input of the list shown as a sheet
    put("autocomplete-sheet-input", Role.Field, "autocomplete", "input")
    put("select-scroll-up-arrow", Role.Skip, "select")
    put("select-scroll-down-arrow", Role.Skip, "select")
    put("combobox-pending", Role.Skip, "combobox")
    put("command-pending", Role.Skip, "command")
    put("combobox-chip-remove", Role.Skip, "combobox")
    put("command-shortcut", Role.Part, "command")
    put("trigger-menu-hint", Role.Text, "trigger-menu")

    // accordion, collapsible: the trigger is the section.
    all(Role.Part, "accordion", "accordion", "accordion-item", "accordion-header")
    put("accordion-trigger", Spec(Role.Control, "accordion", "section", optionOf = "accordion"))
    put("accordion-panel", Role.Panel, "accordion")
    put("collapsible", Role.Part, "collapsible")
    put("collapsible-trigger", Role.Control, "collapsible", "section")
    put("collapsible-panel", Role.Panel, "collapsible")

    // dialog, alert-dialog, drawer, popover, hover-card, tooltip.
    for ((family, kind) in listOf("dialog" to "dialog", "alert-dialog" to "alertdialog", "drawer" to "drawer", "popover" to "popover")) {
        put(family, Role.Part, family)
        put("$family-trigger", Role.Control, family, "button")
        put("$family-content", Role.Region, family, kind)
        put("$family-title", Role.Label, family)
        put("$family-description", Role.Text, family)
        put("$family-close", Role.Control, family, "button")
        put("$family-backdrop", Role.Skip, family)
        put("$family-shortcut", Role.Part, family)
    }
    put("popover-arrow", Role.Skip, "popover")
    put("drawer-handle", Role.Action, "drawer", "button")
    put("drawer-outlet", Role.Part, "drawer")
    put("drawer-viewport", Role.Part, "drawer")
    put("hover-card", Role.Part, "hover-card")
    put("hover-card-trigger", Role.Control, "hover-card", "link")
    put("hover-card-content", Role.Region, "hover-card", "popover")
    put("hover-card-arrow", Role.Skip, "hover-card")
    all(Role.Part, "tooltip", "tooltip", "tooltip-trigger", "tooltip-content", "tooltip-shortcut")
    put("tooltip-arrow", Role.Skip, "tooltip")

    // simple controls
    put("button", Role.Control, "button")
    put("switch", Role.Control, "switch")
    put("switch-thumb", Role.Skip, "switch")
    put("checkbox", Spec(Role.Control, "checkbox", optionOf = "checkbox-group"))
    put("checkbox-indicator", Role.Skip, "checkbox")
    put("checkbox-group", Role.Region, "checkbox-group")
    put("toggle", Spec(Role.Control, "toggle", optionOf = "toggle-group"))
    put("toggle-icon", Role.Skip, "toggle")
    put("toggle-press", Role.Part, "toggle")
    put("toggle-group", Role.Region, "toggle-group")
    put("input", Role.Control, "input")
    put("input-clear", Role.Skip, "input")
    put("input-group", Role.Part, "input")
    put("separator", Role.Skip, "separator")

    put("dialog-viewport", Role.Part, "dialog")
    put("form", Role.Part, "form")

    // field
    put("field", Role.Part, "field")
    put("field-label", Role.Label, "field")
    put("field-legend", Role.Label, "field-set")
    put("field-description", Role.Text, "field")
    put("field-error", Role.Skip, "field") // reported on the control as `error=`
    put("field-set", Role.Region, "field-set", "group")
    all(Role.Part, "field", "field-control", "field-group")

    // radio, segmented control, tabs
    put("radio-group", Role.Group, "radio-group")
    put("radio", Role.Item, "radio-group", "radio")
    put("radio-indicator", Role.Skip, "radio-group")
    put("segmented-control", Role.Group, "segmented-control", "segmented")
    put("segmented-control-item", Role.Item, "segmented-control", "radio")
    put("segmented-control-indicator", Role.Skip, "segmented-control")
    put("tabs", Role.Group, "tabs")
    put("tabs-tab", Role.Item, "tabs", "tab")
    put("tabs-panel", Role.Panel, "tabs")
    all(Role.Part, "tabs", "tabs-list", "tabs-tab-icon")
    put("tabs-indicator", Role.Skip, "tabs")

    // tree, waterfall
    put("tree", Role.Group, "tree")
    put("tree-item-label", Role.Item, "tree", "treeitem")
    all(Role.Part, "tree", "tree-item", "tree-item-indicator", "tree-item-checkbox")
    put("waterfall", Role.Group, "waterfall")
    put("waterfall-row", Role.Item, "waterfall", "row")
    all(Role.Part, "waterfall", "waterfall-row-header", "waterfall-column-header", "waterfall-header-row", "waterfall-cell", "waterfall-bar")
    all(Role.Skip, "waterfall", "waterfall-axis", "waterfall-tick", "waterfall-mark", "waterfall-indicator")

    // menu, menubar, navigation menu
    put("menu-trigger", Role.Group, "menu")
    put("menu-context-trigger", Role.Group, "menu", "context-menu")
    put("menu-content", Role.Content, "menu")
    put("menu-pending", Role.Skip, "menu")
    put("navigation-menu-viewport", Role.Part, "navigation-menu")
    put("menu-sub-content", Role.Content, "menu")
    put("menu-sub-trigger", Role.Group, "menu-sub", "submenu", accepts = setOf("menu"))
    put("menu-item", Role.Item, "menu", "menuitem")
    put("menu-checkbox-item", Role.Item, "menu", "menuitemcheckbox")
    put("menu-radio-item", Role.Item, "menu", "menuitemradio")
    all(Role.Part, "menu", "menu-radio-group", "menu-group", "menu-group-label", "menu-item-icon", "menu-item-indicator", "menu-shortcut")
    all(Role.Skip, "menu", "menu-separator", "menu-arrow")
    put("menubar", Role.Region, "menubar")
    put("navigation-menu", Role.Region, "navigation-menu", "navigation")
    put("navigation-menu-trigger", Spec(Role.Control, "navigation-menu", "button", optionOf = "navigation-menu", tellsValue = false))
    put("navigation-menu-link", Role.Control, "navigation-menu", "link")
    all(Role.Part, "navigation-menu", "navigation-menu-list", "navigation-menu-item", "navigation-menu-content", "navigation-menu-link-icon")
    put("navigation-menu-indicator", Role.Skip, "navigation-menu")

    // calendar, date and time
    put("calendar", Role.Group, "calendar")
    put("calendar-day", Role.Item, "calendar", "day")
    put("calendar-heading", Role.Label, "calendar")
    put("calendar-previous", Role.Control, "calendar", "button")
    put("calendar-next", Role.Control, "calendar", "button")
    all(Role.Part, "calendar", "calendar-grid", "calendar-weeks", "calendar-week", "calendar-month-select", "calendar-year-select")
    all(Role.Skip, "calendar", "calendar-weekdays", "calendar-weekday")
    put("date-input", Role.Group, "date-input", "date")
    put("date-input-segment", Role.Skip, "date-input")
    put("date-input-ime", Role.Skip, "date-input") // the invisible field the input method types into
    put("time-input", Role.Group, "time-input", "time")
    put("time-input-segment", Role.Skip, "time-input")
    put("time-input-ime", Role.Skip, "time-input") // the invisible field the input method types into
    put("date-picker", Role.Group, "date-picker", accepts = setOf("calendar", "date-input"))
    put("date-picker-input", Role.Part, "date-picker")
    put("date-picker-trigger", Role.Trigger, "date-picker", "button")
    put("date-picker-content", Role.Content, "date-picker")
    put("date-picker-preset", Role.Item, "date-picker", "preset")
    put("date-picker-clear", Role.Action, "date-picker", "button")
    put("date-picker-hint", Role.Text, "date-picker")

    // number, password, one-time code, tokens, files
    put("number-input", Role.Group, "number-input", "number")
    put("number-input-control", Role.Field, "number-input", "number")
    put("number-input-increment", Role.Action, "number-input", "button")
    put("number-input-decrement", Role.Action, "number-input", "button")
    put("number-input-group", Role.Part, "number-input")
    all(Role.Skip, "number-input", "number-input-scrub-area", "number-input-scrub-area-cursor")
    put("password-input", Role.Group, "password-input", "password")
    put("password-input-control", Role.Field, "password-input", "password")
    put("password-input-toggle", Role.Action, "password-input", "button")
    put("otp-input-container", Role.Group, "otp-input", "otp")
    put("otp-input", Role.Field, "otp-input", "otp")
    all(Role.Skip, "otp-input", "otp-input-group", "otp-input-slot", "otp-input-separator")
    put("token-input", Role.Group, "token-input", "tokens")
    put("token-input-editor", Role.Field, "token-input", "tokens")
    put("token-input-token", Role.Item, "token-input", "token")
    put("token-input-text", Role.Part, "token-input")
    put("token-input-token-remove", Role.Skip, "token-input")
    put("token-input-ime", Role.Skip, "token-input") // the invisible field the input method types into
    put("file-input", Role.Group, "file-input", "file")
    put("file-input-trigger", Role.Trigger, "file-input", "button")
    put("file-input-item", Role.Item, "file-input", "file")
    put("file-input-item-remove", Role.Control, "file-input", "button")
    all(Role.Part, "file-input", "file-input-dropzone", "file-input-list")

    // ranges and values
    put("slider", Role.Group, "slider")
    put("slider-thumb", Role.Thumb, "slider")
    all(Role.Part, "slider", "slider-control", "slider-track")
    all(Role.Skip, "slider", "slider-indicator", "slider-value")
    put("rating", Role.Group, "rating")
    put("rating-item", Role.Item, "rating", "star")
    put("progress", Role.Control, "progress")
    put("progress-label", Role.Label, "progress")
    all(Role.Skip, "progress", "progress-value", "progress-track", "progress-indicator")
    put("meter", Role.Control, "meter")
    put("meter-label", Role.Label, "meter")
    all(Role.Skip, "meter", "meter-value", "meter-track", "meter-indicator")

    // colour, image, carousel
    put("color-picker", Role.Group, "color-picker", "color")
    put("color-picker-swatch-item", Role.Item, "color-picker", "swatch")
    put("color-picker-swatches", Role.Part, "color-picker")
    all(
        Role.Skip, "color-picker",
        "color-picker-area", "color-picker-area-canvas", "color-picker-area-thumb", "color-picker-slider",
        "color-picker-slider-thumb", "color-picker-swatch", "color-picker-input", "color-picker-channel-input",
        "color-picker-eye-dropper",
    )
    put("image-cropper", Role.Region, "image-cropper", "cropper")
    put("image-cropper-zoom", Role.Control, "image-cropper", "slider")
    put("image-cropper-rotate", Role.Control, "image-cropper", "button")
    put("image-cropper-flip", Role.Control, "image-cropper", "button")
    all(Role.Part, "image-cropper", "image-cropper-viewport", "image-cropper-image", "image-cropper-selection")
    all(Role.Skip, "image-cropper", "image-cropper-grid", "image-cropper-handle")
    put("carousel", Role.Group, "carousel")
    put("carousel-indicator", Role.Item, "carousel", "slide")
    put("carousel-previous", Role.Control, "carousel", "button")
    put("carousel-next", Role.Control, "carousel", "button")
    put("carousel-play-toggle", Role.Control, "carousel", "button")
    put("carousel-item", Role.Panel, "carousel")
    all(Role.Part, "carousel", "carousel-viewport", "carousel-content", "carousel-indicator-group")

    // pagination, stepper
    put("pagination", Role.Group, "pagination")
    put("pagination-link", Role.Item, "pagination", "page")
    all(Role.Part, "pagination", "pagination-list", "pagination-item")
    put("pagination-ellipsis", Role.Skip, "pagination")
    for (step in listOf("first", "previous", "next", "last")) put("pagination-$step", Role.Action, "pagination", "button")
    put("stepper", Role.Group, "stepper")
    put("stepper-trigger", Role.Item, "stepper", "step")
    put("stepper-previous", Role.Control, "stepper", "button")
    put("stepper-next", Role.Control, "stepper", "button")
    put("stepper-panel", Role.Panel, "stepper")
    all(Role.Part, "stepper", "stepper-list", "stepper-item", "stepper-title", "stepper-description")
    all(Role.Skip, "stepper", "stepper-indicator", "stepper-separator")

    // toast
    put("toast-region", Role.Part, "toast")
    put("toast", Role.Region, "toast")
    put("toast-title", Role.Label, "toast")
    put("toast-description", Role.Text, "toast")
    put("toast-action", Role.Control, "toast", "button")
    put("toast-close", Role.Control, "toast", "button")
    put("toast-progress", Role.Skip, "toast")

    // toolbar, resizable, scroll area, timeline, avatar
    put("toolbar", Role.Region, "toolbar")
    put("toolbar-button", Role.Control, "toolbar", "button")
    put("toolbar-link", Role.Control, "toolbar", "link")
    put("toolbar-input", Role.Control, "toolbar", "input")
    put("toolbar-item", Role.Control, "toolbar", "control")
    put("toolbar-group", Role.Part, "toolbar")
    put("toolbar-separator", Role.Skip, "toolbar")
    put("resizable", Role.Part, "resizable")
    put("resizable-panel", Role.Part, "resizable")
    put("resizable-handle", Role.Control, "resizable", "resizer")
    all(Role.Part, "timeline", "timeline", "timeline-item", "timeline-time", "timeline-title", "timeline-description")
    all(Role.Skip, "timeline", "timeline-marker", "timeline-connector")
    all(Role.Part, "avatar", "avatar", "avatar-fallback")
    put("avatar-image", Role.Skip, "avatar")
}

/** The component families of the shipped components, which a permission of the app's policy is named after. */
internal val SHIPPED_FAMILIES: Set<String> = SLOTS.values.mapTo(HashSet()) { it.family }

/** How an element is read: what a part of the app's own says, else what its `uiSlot` stands for. */
internal fun SemanticsConfiguration.spec(): Spec? = getOrNull(AgentPartKey)?.spec() ?: getOrNull(UiSlotKey)?.let { SLOTS[it] }

/**
 * The component whose named actions an element declares, `null` for none. A part of the app's own that calls itself after a
 * shipped component takes none, so that it cannot inherit what the app allowed for that one.
 */
internal fun SemanticsConfiguration.component(): String? {
    val own = getOrNull(AgentPartKey) ?: return getOrNull(UiSlotKey)?.let { SLOTS[it]?.family }
    return own.component.takeUnless { it in SHIPPED_FAMILIES }
}

private const val MAX_KIND = 40

/** [AgentPartSpec.kind] is printed on the line of an entry, so it is made safe like any text of the app. */
private fun AgentPartSpec.spec(): Spec {
    val told = kind.clip(MAX_KIND).takeUnless { it.isEmpty() || it == Entry.TEXT } ?: "component"
    return Spec(role.role(), component, told)
}

private fun AgentPartRole.role(): Role = when (this) {
    AgentPartRole.Control -> Role.Control
    AgentPartRole.Group -> Role.Group
    AgentPartRole.Region -> Role.Region
    AgentPartRole.Item -> Role.Item
    AgentPartRole.Trigger -> Role.Trigger
    AgentPartRole.Field -> Role.Field
    AgentPartRole.Action -> Role.Action
    AgentPartRole.Label -> Role.Label
    AgentPartRole.Text -> Role.Text
    AgentPartRole.Thumb -> Role.Thumb
    AgentPartRole.Content -> Role.Content
    AgentPartRole.Panel -> Role.Panel
    AgentPartRole.Part -> Role.Part
    AgentPartRole.Skip -> Role.Skip
}
