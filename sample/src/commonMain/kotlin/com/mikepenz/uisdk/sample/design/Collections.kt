package com.mikepenz.uisdk.sample.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.accordion.AccordionScope
import com.mikepenz.uisdk.components.accordion.MultiAccordion
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.combobox.ComboboxScope
import com.mikepenz.uisdk.components.combobox.MultiCombobox
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.tree.TreeCheckedState
import com.mikepenz.uisdk.core.tree.TreeItemData

/** A tab of a [DsTabs]. */
data class DsTab(val value: String, val label: String, val glyph: String = "")

/**
 * Tabs. In [vertical] mode this is the app's sidebar: the SDK `Tabs` provides the roving focus, arrow selection and
 * Tab semantics; the list and panels are laid out and painted here. [panel] draws the selected tab's content.
 */
@Composable
fun DsTabs(
    tabs: List<DsTab>,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    panelModifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
    panel: @Composable (String) -> Unit,
) {
    Tabs(
        modifier = modifier,
        value = Controlled(value),
        onValueChange = { v, _ -> if (v != null) onValueChange(v) },
        orientation = if (vertical) Orientation.Vertical else Orientation.Horizontal,
    ) {
        TabsList(Modifier.then(if (vertical) Modifier.width(200.dp) else Modifier.fillMaxWidth())) {
            val body: @Composable () -> Unit = {
                tabs.forEach { tab ->
                    TabsTab(tab.value, if (vertical) Modifier.fillMaxWidth() else Modifier.width(112.dp)) { state ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .dsInteractive(DsSpecs.quiet(), state.interaction, RoundedCornerShape(Ds.radii.md), selected = state.selected)
                                .padding(horizontal = Ds.spacing.md, vertical = Ds.spacing.sm),
                            horizontalArrangement = Arrangement.spacedBy(Ds.spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (tab.glyph.isNotEmpty()) DsText(tab.glyph, color = Ds.colors.textMuted)
                            DsText(tab.label, style = Ds.type.label, color = if (state.selected) Ds.colors.accent else Ds.colors.text)
                        }
                    }
                }
            }
            if (vertical) {
                Column(verticalArrangement = Arrangement.spacedBy(Ds.spacing.xs)) {
                    header()
                    body()
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(Ds.spacing.xs)) { body() }
            }
        }
        tabs.forEach { tab -> TabsPanel(tab.value, panelModifier) { panel(tab.value) } }
    }
}

/** One section of a [DsAccordion]. */
data class DsAccordionItem(val value: String, val title: String, val content: @Composable () -> Unit)

/** Accordion: SDK `Accordion` (Enter/Space toggle, expanded semantics) with a bordered, chevron-style trigger. */
@Composable
fun DsAccordion(
    items: List<DsAccordionItem>,
    modifier: Modifier = Modifier,
    multiple: Boolean = true,
    defaultValue: List<String> = emptyList(),
) {
    val look = modifier.fillMaxWidth().border(1.dp, Ds.colors.border, RoundedCornerShape(Ds.radii.lg))
    if (multiple) {
        MultiAccordion(look, defaultValue = defaultValue.toSet()) { DsAccordionItems(items) }
    } else {
        Accordion(look, defaultValue = defaultValue.firstOrNull()) { DsAccordionItems(items) }
    }
}

@Composable
private fun AccordionScope<String>.DsAccordionItems(items: List<DsAccordionItem>) {
        items.forEachIndexed { index, item ->
            AccordionItem(item.value) { state ->
                if (index > 0) DsDivider()
                AccordionHeader {
                    AccordionTrigger { s ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .dsInteractive(DsSpecs.quiet(), s.interaction, RoundedCornerShape(Ds.radii.md), selected = false)
                                .padding(Ds.spacing.md),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DsText(item.title, style = Ds.type.title)
                            DsText(if (state.open) "▾" else "▸", color = Ds.colors.textMuted)
                        }
                    }
                }
                AccordionPanel { Box(Modifier.fillMaxWidth().padding(Ds.spacing.md)) { item.content() } }
            }
        }
}

/** Single-value select: SDK `Select` (typeahead, popup, virtual highlight) painted with the design tokens. */
@Composable
fun <K : Any> DsSelect(
    items: List<ListEntry<K>>,
    value: K?,
    onValueChange: (K) -> Unit,
    placeholder: String = "Select…",
    itemToLabel: (K) -> String = { it.toString() },
    disabled: Boolean = false,
    tag: String? = null,
) {
    val density = LocalDensity.current
    Select(
        items = items,
        value = Controlled(value),
        onValueChange = { v, _ -> v?.let(onValueChange) },
        itemToLabel = itemToLabel,
        disabled = disabled,
    ) {
        SelectTrigger(Modifier.widthIn(min = 180.dp).then(if (tag != null) Modifier.testTag(tag) else Modifier)) { state ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .dsInteractive(DsSpecs.surface(), state.interaction, RoundedCornerShape(Ds.radii.md), selected = false)
                    .border(1.dp, Ds.colors.border, RoundedCornerShape(Ds.radii.md))
                    .padding(horizontal = Ds.spacing.md, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The default text is black whatever the theme.
                SelectValue(placeholder = placeholder) { DsText(if (it.placeholder) placeholder else it.label) }
                DsText(if (state.open) "▴" else "▾", color = Ds.colors.textMuted)
            }
        }
        SelectContent { popup ->
            val width = with(density) { popup.anchorWidth.toDp() }
            Column(
                Modifier
                    .width(maxOf(width, 180.dp))
                    .background(Ds.colors.surfaceRaised, RoundedCornerShape(Ds.radii.md))
                    .border(1.dp, Ds.colors.border, RoundedCornerShape(Ds.radii.md))
                    .padding(Ds.spacing.xs),
            ) {
                SelectList { option ->
                    SelectItem(option.value) { state ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .dsOption(state.highlighted, state.selected, state.disabled)
                                .padding(horizontal = Ds.spacing.sm, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            SelectItemText { DsText(it.text) }
                            SelectItemIndicator { DsText("✓", color = Ds.colors.accent) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Combobox with chips for multiple selection (labels) or a plain input for a single value (assignee). Typing filters,
 * arrows move the highlight, Enter chooses, Backspace removes the last chip: all SDK behaviour.
 */
@Composable
fun <K : Any> DsCombobox(
    items: List<ListEntry<K>>,
    value: List<K>,
    onValueChange: (List<K>) -> Unit,
    placeholder: String = "Search…",
    multiple: Boolean = false,
    itemToLabel: (K) -> String = { it.toString() },
    tag: String? = null,
) {
    val density = LocalDensity.current
    val content: @Composable ComboboxScope<K>.() -> Unit = {
        val input: @Composable () -> Unit = {
            ComboboxInput(
                Modifier.widthIn(min = 120.dp).then(if (tag != null) Modifier.testTag(tag) else Modifier),
                textStyle = Ds.type.body.copy(color = Ds.colors.text),
                cursorBrush = SolidColor(Ds.colors.text),
                decorationBox = { inner, state ->
                    Box(Modifier.padding(horizontal = Ds.spacing.xs, vertical = 4.dp)) {
                        if (!state.filled && value.isEmpty() || (!state.filled && multiple)) DsText(placeholder, color = Ds.colors.textMuted)
                        inner()
                    }
                },
            )
        }
        val frame = Modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp)
            .border(1.dp, Ds.colors.border, RoundedCornerShape(Ds.radii.md))
            .background(Ds.colors.surface, RoundedCornerShape(Ds.radii.md))
            .padding(horizontal = Ds.spacing.sm, vertical = 2.dp)
        if (multiple) {
            ComboboxChips(frame) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Ds.spacing.xs), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    value.forEach { v ->
                        ComboboxChip(v) { chip ->
                            DsChip(chip.label) {
                                ComboboxChipRemove(v) { DsText("✕", style = Ds.type.caption, color = Ds.colors.textMuted) }
                            }
                        }
                    }
                    input()
                }
            }
        } else {
            Box(frame, contentAlignment = Alignment.CenterStart) { input() }
        }
        ComboboxContent { popup ->
            val width = with(density) { popup.anchorWidth.toDp() }
            Column(
                Modifier
                    .width(maxOf(width, 200.dp))
                    .background(Ds.colors.surfaceRaised, RoundedCornerShape(Ds.radii.md))
                    .border(1.dp, Ds.colors.border, RoundedCornerShape(Ds.radii.md))
                    .padding(Ds.spacing.xs),
            ) {
                ComboboxList { option ->
                    ComboboxItem(option.value) { state ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .dsOption(state.highlighted, state.selected, state.disabled)
                                .padding(horizontal = Ds.spacing.sm, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            ComboboxItemText { DsText(it.text) }
                            ComboboxItemIndicator { DsText("✓", color = Ds.colors.accent) }
                        }
                    }
                }
                ComboboxEmpty { DsText("No matches", color = Ds.colors.textMuted, modifier = Modifier.padding(Ds.spacing.sm)) }
            }
        }
    }
    if (multiple) {
        MultiCombobox(items, value = value.toSet(), onValueChange = { v, _ -> onValueChange(v.toList()) }, itemToLabel = itemToLabel, content = content)
    } else {
        Combobox(
            items,
            value = Controlled(value.firstOrNull()),
            onValueChange = { v, _ -> onValueChange(listOfNotNull(v)) },
            itemToLabel = itemToLabel,
            content = content,
        )
    }
}

/** Checkable project tree: SDK `Tree` (arrows expand/collapse, type-ahead, tri-state checks) painted with tokens. */
@Composable
fun DsTree(
    items: List<TreeItemData>,
    checked: List<String>,
    onCheckedChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    defaultExpanded: List<String> = emptyList(),
) {
    Tree(
        items = items,
        modifier = modifier,
        checkable = true,
        checked = checked.toSet(),
        onCheckedChange = { v, _ -> onCheckedChange(v.toList()) },
        defaultExpanded = defaultExpanded.toSet(),
    ) {
        TreeItems { state ->
            TreeItemLabel(
                Modifier
                    .fillMaxWidth()
                    .dsInteractive(DsSpecs.quiet(), state.interaction, RoundedCornerShape(Ds.radii.sm), selected = state.selected)
                    .padding(start = (state.level * 16).dp, top = 4.dp, bottom = 4.dp, end = Ds.spacing.sm),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Ds.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    TreeItemIndicator(Modifier.width(14.dp)) {
                        DsText(if (!state.branch) "" else if (state.expanded) "▾" else "▸", color = Ds.colors.textMuted)
                    }
                    TreeItemCheckbox {
                        DsText(
                            when (state.checked) {
                                TreeCheckedState.Checked -> "☑"
                                TreeCheckedState.Indeterminate -> "▣"
                                TreeCheckedState.Unchecked -> "☐"
                            },
                            color = Ds.colors.accent,
                        )
                    }
                    DsText(state.label)
                }
            }
        }
    }
}
