package com.mikepenz.uisdk.components.menu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.compose.platform.LocalIsApple
import com.mikepenz.uisdk.compose.platform.ShortcutBinding
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.core.platform.formatShortcut

/**
 * A menu described as data (ui-sdk `MenuData`). Give it to `Menu(items = ...)` (or `MenuSub`), or render it yourself
 * with [MenuItems].
 *
 * `Menu` and `MenuSub` also tell the agent bridge these entries, so a closed menu can be searched and acted on. An
 * `agentHidden` entry is never told to it (nor is anything under an `agentHidden` group or submenu), and `agentConfirm`
 * holds for the entry and, on a group or submenu, for everything in it. Marks on the trigger or around the `Menu`
 * (`Modifier.agentHidden()`, `agentSecret()`, `agentConfirm()`) apply to all of them; a mark on `MenuContent` or on an
 * item's modifier only exists while that is composed, so it does not guard a closed menu.
 */
@Stable
public sealed interface MenuData {
    /** An entry with a visible [label]. */
    public sealed interface Labeled : MenuData {
        /** The text shown, which typeahead matches. */
        public val label: String
    }

    /** A plain item: choosing it calls the menu's `onAction` with [value]. */
    public class Item(
        public val value: String,
        override val label: String = value,
        public val shortcut: String? = null,
        public val disabled: Boolean = false,
        public val destructive: Boolean = false,
        public val agentHidden: Boolean = false,
        public val agentConfirm: String? = null,
    ) : Labeled

    /** A divider. */
    public data object Separator : MenuData

    /** A checkbox item; the menu's `onCheckedChange` reports it. */
    public class Checkbox(
        public val value: String,
        override val label: String = value,
        public val defaultChecked: Boolean = false,
        public val disabled: Boolean = false,
        public val agentHidden: Boolean = false,
        public val agentConfirm: String? = null,
    ) : Labeled

    /** One choice of a [RadioGroup]. */
    public class Choice(
        public val value: String,
        override val label: String = value,
        public val disabled: Boolean = false,
        public val agentHidden: Boolean = false,
        public val agentConfirm: String? = null,
    ) : Labeled

    /** A group of choices of which one is checked; the menu's `onValueChange` reports it with [name]. */
    public class RadioGroup(
        public val name: String,
        public val items: List<Choice>,
        public val label: String? = null,
        public val defaultValue: String? = null,
        public val agentHidden: Boolean = false,
        public val agentConfirm: String? = null,
    ) : MenuData

    /** A labeled set of entries. */
    public class Group(
        public val label: String,
        public val items: List<MenuData>,
        public val agentHidden: Boolean = false,
        public val agentConfirm: String? = null,
    ) : MenuData

    /** A submenu. */
    public class Submenu(
        override val label: String,
        public val items: List<MenuData>,
        public val disabled: Boolean = false,
        public val agentHidden: Boolean = false,
        public val agentConfirm: String? = null,
    ) : Labeled
}

/**
 * The shortcuts of every enabled [MenuData.Item], submenus and groups included: attach them to a focused ancestor of
 * the page (`Modifier.shortcuts(*bindings.toTypedArray())`) so they work while the menu is closed (ui-sdk
 * `itemShortcuts`). Inside an open menu `MenuItems` handles them by itself.
 */
public fun List<MenuData>.shortcutBindings(onAction: (String) -> Unit): List<ShortcutBinding> = flatMap { data ->
    when (data) {
        is MenuData.Item -> {
            val spec = data.shortcut
            if (spec == null || data.disabled) emptyList() else listOf(ShortcutBinding(spec) { onAction(data.value) })
        }
        is MenuData.Group -> data.items.shortcutBindings(onAction)
        is MenuData.Submenu -> if (data.disabled) emptyList() else data.items.shortcutBindings(onAction)
        else -> emptyList()
    }
}

/** The marks of a data entry, on the part rendered for it. */
private fun Modifier.agentMarks(hidden: Boolean, confirm: String?): Modifier {
    val marked = if (hidden) agentHidden() else this
    return if (confirm != null) marked.agentConfirm(confirm) else marked
}

/** The label, plus the check of a checked item and an item's shortcut. */
@Composable
private fun DefaultEntry(data: MenuData.Labeled) {
    Row {
        if (data is MenuData.Checkbox || data is MenuData.Choice) MenuItemIndicator { BasicText("✓ ") }
        BasicText(data.label)
        val shortcut = (data as? MenuData.Item)?.shortcut
        if (shortcut != null) MenuShortcut { BasicText(" " + formatShortcut(shortcut, LocalIsApple.current)) }
    }
}

/**
 * Renders [items] (by default the ones given to this `Menu` or `MenuSub`) as the matching menu parts, submenus
 * included, inside `MenuContent`. [item] draws an entry inside its
 * part (the part itself takes [itemModifier]), [groupLabel] a group's heading, [separator] a divider, and submenu popups
 * take [subContentModifier]. Checked boxes and radio choices are remembered while the `Menu` is composed.
 */
@Composable
public fun MenuContentScope.MenuItems(
    items: List<MenuData> = node.data.orEmpty(),
    itemModifier: Modifier = Modifier,
    subContentModifier: Modifier = Modifier,
    groupLabel: @Composable MenuContentScope.(String) -> Unit = { label -> MenuGroupLabel { BasicText(label) } },
    separator: @Composable MenuContentScope.() -> Unit = { MenuSeparator() },
    item: @Composable (MenuData.Labeled, MenuItemState) -> Unit = { data, _ -> DefaultEntry(data) },
) {
    val memory = node.root.dataState
    val scope = this

    @Composable
    fun nested(list: List<MenuData>) {
        scope.MenuItems(list, itemModifier, subContentModifier, groupLabel, separator, item)
    }
    items.forEach { data ->
        when (data) {
            is MenuData.Item -> key(data.value) {
                MenuItem(
                    data.value,
                    itemModifier.agentMarks(data.agentHidden, data.agentConfirm),
                    label = data.label,
                    disabled = data.disabled,
                    destructive = data.destructive,
                    shortcut = data.shortcut,
                ) { item(data, it) }
            }
            MenuData.Separator -> separator()
            is MenuData.Checkbox -> key(data.value) {
                val slot = "checkbox:${data.value}"
                MenuCheckboxItem(
                    data.value,
                    itemModifier.agentMarks(data.agentHidden, data.agentConfirm),
                    label = data.label,
                    disabled = data.disabled,
                    defaultChecked = memory[slot] as? Boolean ?: data.defaultChecked,
                ) { state ->
                    SideEffect { memory[slot] = state.checked }
                    item(data, state)
                }
            }
            is MenuData.Choice -> key(data.value) {
                val modifier = itemModifier.agentMarks(data.agentHidden, data.agentConfirm)
                MenuRadioItem(data.value, modifier, label = data.label, disabled = data.disabled) { item(data, it) }
            }
            is MenuData.RadioGroup -> key(data.name) {
                val slot = "radio:${data.name}"
                MenuRadioGroup(
                    modifier = Modifier.agentMarks(data.agentHidden, data.agentConfirm),
                    defaultValue = memory[slot] as? String ?: data.defaultValue,
                    name = data.name,
                ) {
                    data.label?.let { groupLabel(it) }
                    data.items.forEach { choice ->
                        key(choice.value) {
                            val modifier = itemModifier.agentMarks(choice.agentHidden, choice.agentConfirm)
                            MenuRadioItem(choice.value, modifier, label = choice.label, disabled = choice.disabled) { state ->
                                SideEffect { if (state.checked == true) memory[slot] = choice.value }
                                item(choice, state)
                            }
                        }
                    }
                }
            }
            is MenuData.Group -> key(data.label) {
                MenuGroup(Modifier.agentMarks(data.agentHidden, data.agentConfirm)) {
                    groupLabel(data.label)
                    nested(data.items)
                }
            }
            is MenuData.Submenu -> key(data.label) {
                MenuSub(items = data.items) {
                    val modifier = itemModifier.agentMarks(data.agentHidden, data.agentConfirm)
                    MenuSubTrigger(data.label, modifier, disabled = data.disabled) { item(data, it) }
                    MenuSubContent(subContentModifier) { Column { nested(data.items) } }
                }
            }
        }
    }
}
