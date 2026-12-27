package com.mikepenz.uisdk.compose.semantics

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.mikepenz.uisdk.compose.popup.popupExpanded

/**
 * ARIA-style roles of ui-sdk. Compose has no listbox/option/tree/menuitem roles, so each maps to the closest Compose
 * [Role] plus the matching semantics properties; see [uiRole] for the exact mapping.
 */
public enum class UiRole {
    /** `listbox`: a selectable group with [CollectionInfo]. */
    Listbox,

    /** `option`: a selectable item of a [Listbox]; `selected` and [CollectionItemInfo]. */
    Option,

    /** `tablist`: a selectable group of [Tab]s. */
    TabList,

    /** `tab`: [Role.Tab] with `selected`. */
    Tab,

    /** `tabpanel`: a labeled region. */
    TabPanel,

    /** `menu`: a group with [CollectionInfo]. */
    Menu,

    /** `menuitem`: [Role.Button] (checkable via `checked`). */
    MenuItem,

    /** `tree`: a group with [CollectionInfo]. */
    Tree,

    /** `treeitem`: `selected`, [CollectionItemInfo], expanded/level as `stateDescription`. */
    TreeItem,

    /** `slider`: `progressBarRangeInfo` from `valueNow`/`valueRange`. */
    Slider,

    /** `switch`: [Role.Switch] with a toggle state. */
    Switch,

    /** `checkbox`: [Role.Checkbox] with a toggle state (supports mixed). */
    Checkbox,

    /** `radio`: [Role.RadioButton] with `selected`. */
    Radio,

    /** `radiogroup`: a selectable group. */
    RadioGroup,

    /** `dialog`: a pane titled by the label. */
    Dialog,

    /** `alert`: an assertive live region. */
    Alert,

    /** `status`: a polite live region. */
    Status,

    /** `button`: [Role.Button]. It adds no click and no focus. */
    Button,

    /** `spinbutton`: [Role.ValuePicker] and `progressBarRangeInfo` from `valueNow`/`valueRange`. */
    Spinner,

    /** `group`: a labeled group. */
    Group,

    /** `toolbar`: a labeled container of controls. */
    Toolbar,

    /** `menubar`: a labeled container of menu triggers. */
    Menubar,

    /** `combobox`: Compose has no common [Role] for it, so only [UiRoleKey] and the platform mapping say so. */
    Combobox,

    /** `alertdialog`: a pane titled by the label. */
    AlertDialog,
}

/**
 * The [UiRole] that [uiRole] gave an element. No screen reader reads it; tests and checks do, since Compose has no role
 * of its own for most ARIA widgets.
 */
public val UiRoleKey: SemanticsPropertyKey<UiRole> = SemanticsPropertyKey("UiSdkRole")

/**
 * Applies the semantics of the ui-sdk/ARIA [role] to this element:
 *
 * | [UiRole] | Compose semantics |
 * |---|---|
 * | Listbox / Menu / Tree | `selectableGroup` (Listbox) and [CollectionInfo] of [count] rows |
 * | Option | `selected`, [CollectionItemInfo] at [index] |
 * | TabList / RadioGroup | `selectableGroup` |
 * | Tab | [Role.Tab], `selected` |
 * | TabPanel | label only |
 * | MenuItem | [Role.Button]; [checked] adds a toggle state; [disabled]; [CollectionItemInfo] at [index] |
 * | TreeItem | `selected`, [CollectionItemInfo] at [index], `stateDescription` from [expanded] and [level] (`"Expanded, Level 2"`), `PopupSemantics.Expanded` from [expanded] |
 * | Slider | `progressBarRangeInfo` from [valueNow] in [valueRange] with [steps] |
 * | Switch / Checkbox | [Role.Switch] / [Role.Checkbox] and the toggle state from [checked] ([mixed] = indeterminate) |
 * | Radio | [Role.RadioButton], `selected` |
 * | Dialog / AlertDialog | `paneTitle` = [label] |
 * | Alert / Status | `liveRegion` assertive / polite |
 * | Button | [Role.Button] |
 * | Spinner | [Role.ValuePicker], `progressBarRangeInfo` from [valueNow] in [valueRange] with [steps] |
 * | Group / Toolbar / Menubar / Combobox | label only |
 *
 * Every role is also written to [UiRoleKey].
 *
 * [label] becomes the `contentDescription`; [stateDescription] overrides any state text derived from the role
 * (ARIA `aria-valuetext`); [disabled] marks the node disabled. [mergeDescendants] merges children into one node.
 * [expandedText] and [collapsedText] replace the words of [LocalScreenReaderStrings] for a [UiRole.TreeItem].
 *
 * Where Compose has no [Role] for it, each platform is told what it can be told:
 *
 * | [UiRole] | Android class name | Desktop AWT role |
 * |---|---|---|
 * | Listbox / Option | `ListView` / - | `LIST` / `LIST_ITEM` |
 * | Menu / MenuItem | `ListView` / - | `POPUP_MENU` / `MENU_ITEM` (a checkable one keeps what Compose derives) |
 * | Tree | `ListView` | `TREE` |
 * | TabList | `TabWidget` | `PAGE_TAB_LIST` |
 * | Toolbar / Menubar | - | `TOOL_BAR` / `MENU_BAR` |
 * | Combobox | `Spinner` (not on a text field) | `COMBO_BOX` (not on a text field) |
 * | Dialog / AlertDialog, Alert | - | `DIALOG` / `ALERT` |
 * | Spinner | `NumberPicker` (not on a text field) | `SPIN_BOX` |
 *
 * iOS has state text instead: [checked] and [mixed] of a Checkbox or MenuItem, and `"2 of 5"` for an item given both
 * [index] and [count]. The web gets what Compose derives from the semantics above. A state text, class name or AWT role
 * set on the element itself wins.
 */
public fun Modifier.uiRole(
    role: UiRole,
    selected: Boolean? = null,
    checked: Boolean? = null,
    mixed: Boolean = false,
    expanded: Boolean? = null,
    disabled: Boolean = false,
    label: String? = null,
    stateDescription: String? = null,
    index: Int? = null,
    count: Int? = null,
    level: Int? = null,
    valueNow: Float? = null,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    expandedText: String? = null,
    collapsedText: String? = null,
    mergeDescendants: Boolean = false,
): Modifier {
    val base = if (role == UiRole.Listbox || role == UiRole.TabList || role == UiRole.RadioGroup) {
        this.selectableGroup()
    } else {
        this
    }
    val info = RoleInfo(role, expanded, level, index, count, expandedText, collapsedText)
    return base.platformRole(info).semantics(mergeDescendants = mergeDescendants) {
        this[UiRoleKey] = role
        if (label != null) {
            if (role == UiRole.Dialog || role == UiRole.AlertDialog) paneTitle = label else contentDescription = label
        }
        if (disabled) this.disabled()
        when (role) {
            UiRole.Listbox, UiRole.Menu, UiRole.Tree ->
                if (count != null) collectionInfo = CollectionInfo(rowCount = count, columnCount = 1)
            UiRole.Option -> {
                if (selected != null) this.selected = selected
                itemInfo(index)
            }
            UiRole.Tab -> {
                this.role = Role.Tab
                if (selected != null) this.selected = selected
            }
            UiRole.MenuItem -> {
                this.role = Role.Button
                toggle(checked, mixed)
                itemInfo(index)
            }
            UiRole.TreeItem -> {
                if (selected != null) this.selected = selected
                // `aria-expanded`, for readers that cannot go by the state text, which is in the app's words.
                if (expanded != null) popupExpanded = expanded
                itemInfo(index)
            }
            UiRole.Slider -> if (valueNow != null) {
                progressBarRangeInfo = ProgressBarRangeInfo(valueNow.coerceIn(valueRange), valueRange, steps)
            }
            UiRole.Switch -> {
                this.role = Role.Switch
                toggle(checked, mixed)
            }
            UiRole.Checkbox -> {
                this.role = Role.Checkbox
                toggle(checked, mixed)
            }
            UiRole.Radio -> {
                this.role = Role.RadioButton
                if (selected != null) this.selected = selected
            }
            UiRole.Alert -> liveRegion = LiveRegionMode.Assertive
            UiRole.Status -> liveRegion = LiveRegionMode.Polite
            UiRole.Button -> this.role = Role.Button
            UiRole.Spinner -> {
                this.role = Role.ValuePicker
                if (valueNow != null) progressBarRangeInfo = ProgressBarRangeInfo(valueNow.coerceIn(valueRange), valueRange, steps)
            }
            UiRole.TabList, UiRole.TabPanel, UiRole.RadioGroup, UiRole.Dialog, UiRole.AlertDialog -> Unit
            UiRole.Group, UiRole.Toolbar, UiRole.Menubar, UiRole.Combobox -> Unit
        }
        if (stateDescription != null) this.stateDescription = stateDescription
    }
}

private fun SemanticsPropertyReceiver.itemInfo(index: Int?) {
    if (index != null) {
        collectionItemInfo = CollectionItemInfo(rowIndex = index, rowSpan = 1, columnIndex = 0, columnSpan = 1)
    }
}

private fun SemanticsPropertyReceiver.toggle(checked: Boolean?, mixed: Boolean) {
    if (mixed) {
        toggleableState = ToggleableState.Indeterminate
    } else if (checked != null) {
        toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
    }
}
