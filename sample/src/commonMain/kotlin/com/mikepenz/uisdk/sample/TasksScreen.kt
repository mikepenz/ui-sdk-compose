package com.mikepenz.uisdk.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.components.toolbar.ToolbarScope
import com.mikepenz.uisdk.compose.drag.rememberReorder
import com.mikepenz.uisdk.compose.drag.reorderContainer
import com.mikepenz.uisdk.compose.drag.reorderItem
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.sample.design.Ds
import com.mikepenz.uisdk.sample.design.DsButtonFace
import com.mikepenz.uisdk.sample.design.DsButtonKind
import com.mikepenz.uisdk.sample.design.DsCard
import com.mikepenz.uisdk.sample.design.DsChip
import com.mikepenz.uisdk.sample.design.DsDialog
import com.mikepenz.uisdk.sample.design.DsDialogClose
import com.mikepenz.uisdk.sample.design.DsField
import com.mikepenz.uisdk.sample.design.DsInput
import com.mikepenz.uisdk.sample.design.DsMenu
import com.mikepenz.uisdk.sample.design.DsMenuEntry
import com.mikepenz.uisdk.sample.design.DsProgress
import com.mikepenz.uisdk.sample.design.DsSpecs
import com.mikepenz.uisdk.sample.design.DsText
import com.mikepenz.uisdk.sample.design.DsTooltip
import com.mikepenz.uisdk.sample.design.dsInteractive

private val TwoColumnWidth = 680.dp

@Composable
internal fun TasksScreen(vm: TasksViewModel, newTask: Controller<OverlayApi>) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Too narrow for two columns: the details of the one selected task open below the list.
        val stacked = maxWidth < TwoColumnWidth
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Ds.spacing.md)) {
                TaskListHeader(vm, newTask)
                TaskList(vm, Modifier.weight(1f))
                if (stacked && vm.active != null) Box(Modifier.weight(1f).fillMaxWidth()) { TaskDetail(vm) }
            }
            if (!stacked) Box(Modifier.width(380.dp).fillMaxHeight().padding(start = Ds.spacing.lg)) { TaskDetail(vm) }
        }
    }
}

@Composable
private fun TaskListHeader(vm: TasksViewModel, newTask: Controller<OverlayApi>) {
    Column(verticalArrangement = Arrangement.spacedBy(Ds.spacing.md)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            DsText("Tasks", style = Ds.type.heading)
            NewTaskDialog(vm, newTask)
        }
        DsProgress(vm.doneFraction, "Completed")
        Toolbar(Modifier.semantics { contentDescription = "Task tools" }) {
            ToolbarIcon("↶", "Undo", enabled = vm.canUndo) { vm.undo() }
            ToolbarIcon("↷", "Redo", enabled = vm.canRedo) { vm.redo() }
            ToolbarIcon("⊘", "Clear selection", enabled = vm.selected.isNotEmpty()) { vm.selected = emptyList() }
            ToolbarIcon("⌘", "Command palette") { vm.paletteOpen = true }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ds.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                DsField("Search tasks") { DsInput(vm.query, { vm.query = it }, Modifier.testTag("search"), placeholder = "Filter by title") }
            }
            BulkMenu(vm)
        }
    }
}

@Composable
private fun ToolbarScope.ToolbarIcon(
    glyph: String,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    DsTooltip(label) {
        ToolbarButton(onClick, Modifier.semantics { contentDescription = label }, disabled = !enabled) { state ->
            Box(
                Modifier.size(32.dp).dsInteractive(DsSpecs.quiet(), state.interaction, RoundedCornerShape(Ds.radii.md)),
                contentAlignment = Alignment.Center,
            ) { DsText(glyph, style = Ds.type.title) }
        }
    }
}

@Composable
private fun NewTaskDialog(vm: TasksViewModel, controller: Controller<OverlayApi>) {
    val title = remember { mutableStateOf("") }
    val create = {
        vm.create(title.value)
        title.value = ""
        controller.call { it.close() }
        Unit
    }
    DsDialog(
        title = "New task",
        description = "Give the task a short title.",
        controller = controller,
        trigger = {
            DialogTrigger(Modifier.semantics { contentDescription = "New task" }) { state ->
                DsButtonFace("New task", DsButtonKind.Primary, state.interaction)
            }
        },
    ) {
        DsField("Title") { DsInput(title.value, { title.value = it }, placeholder = "e.g. Book flights", onSubmit = { create() }) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ds.spacing.sm, Alignment.End)) {
            DsDialogClose("Cancel")
            DsDialogClose("Create", DsButtonKind.Primary, action = { create() })
        }
    }
}

@Composable
private fun BulkMenu(vm: TasksViewModel) {
    val n = vm.selected.size
    DsMenu(
        entries = listOf(
            DsMenuEntry.Item("done", "Mark selected done", disabled = n == 0),
            DsMenuEntry.Item("undone", "Mark selected not done", disabled = n == 0),
            DsMenuEntry.Item("select-all", "Select all", shortcut = "Ctrl+A"),
            DsMenuEntry.Separator,
            DsMenuEntry.Item("delete", if (n == 0) "Delete selected" else "Delete selected ($n)", destructive = true, disabled = n == 0),
        ),
        onAction = { value ->
            when (value) {
                "done" -> vm.setDone(vm.selected, true)
                "undone" -> vm.setDone(vm.selected, false)
                "select-all" -> vm.selected = vm.visible.map { it.id }
                "delete" -> vm.requestDelete(vm.selected)
            }
        },
        label = "Bulk actions",
    ) { state ->
        DsButtonFace("Bulk actions ▾", DsButtonKind.Outline, state.interaction)
    }
}

/**
 * The task list. Each row is one list option that carries its own controls: the reorder grip on the left and the
 * row menu on the right. The list keeps its keys (arrows, Space, Enter, typeahead) for the option itself, so the
 * nested grip and menu trigger keep theirs: Enter on the trigger opens the menu, not the list action.
 */
@Composable
private fun TaskList(vm: TasksViewModel, modifier: Modifier) {
    val visible = vm.visible
    val reorder = rememberReorder(
        value = visible.map { it.id },
        onValueChange = { order, _ -> vm.reorder(order) },
        label = { id -> vm.tasks.firstOrNull { it.id == id }?.title },
    )
    val byId = visible.associateBy { it.id }
    val ordered = reorder.order.mapNotNull { byId[it] }
    val scroll = rememberLazyListState()
    if (ordered.isEmpty()) {
        DsCard(modifier.fillMaxWidth()) { DsText("No tasks match. Clear the filter or create one.", color = Ds.colors.textMuted) }
        return
    }
    val shape = RoundedCornerShape(Ds.radii.lg)
    val selection = rememberSelection(
        ordered.map { it.id },
        multiple = true,
        value = vm.selected,
        onValueChange = { v, _ -> vm.selected = v },
        toggleOnPress = true,
    )
    val list = rememberOptionList(ordered.map { ListOption(it.id, it.title) }, selection = selection, listState = scroll)
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Ds.colors.border, shape)
            .background(Ds.colors.surface, shape)
            .reorderContainer(reorder, scroll)
            .padding(Ds.spacing.xs)
            .testTag("task-list")
            .semantics { contentDescription = "Task list" }
            .optionList(list),
        state = scroll,
    ) {
        optionListItems(list, key = { it.value }) { option ->
            val task = byId.getValue(option.value)
            val interaction = rememberInteractionState(selected = list.isSelected(option.value))
            Row(
                Modifier
                    .testTag("task-${task.id}")
                    .optionListItem(list, option.value)
                    .fillMaxWidth()
                    .dsInteractive(DsSpecs.quiet(), interaction.value, RoundedCornerShape(Ds.radii.md), selected = list.isSelected(option.value))
                    .padding(horizontal = Ds.spacing.sm, vertical = Ds.spacing.xs)
                    .interactionTracking(interaction, focusable = false),
                horizontalArrangement = Arrangement.spacedBy(Ds.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .testTag("grip-${task.id}")
                        .reorderItem(reorder, task.id, translate = false)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Reorder ${task.title}"
                        }
                        .padding(4.dp),
                ) { DsText("⋮⋮", color = Ds.colors.textMuted) }
                DsText(if (task.done) "●" else "○", color = if (task.done) Ds.colors.success else Ds.colors.textMuted)
                Column(Modifier.weight(1f)) {
                    DsText(
                        task.title,
                        style = Ds.type.body.copy(textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None),
                        color = if (task.done) Ds.colors.textMuted else Ds.colors.text,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Ds.spacing.xs)) {
                        DsText(task.priority.replaceFirstChar { it.uppercase() }, style = Ds.type.caption, color = Ds.colors.textMuted)
                        task.labels.take(2).forEach { DsChip(Catalog.labelName(it)) }
                    }
                }
                RowMenu(vm, task)
            }
        }
    }
}

@Composable
private fun RowMenu(vm: TasksViewModel, task: Task) {
    DsMenu(
        entries = listOf(
            DsMenuEntry.Item("edit", "Edit details"),
            DsMenuEntry.Item("toggle", if (task.done) "Mark as not done" else "Mark as done"),
            DsMenuEntry.Separator,
            DsMenuEntry.Item("delete", "Delete…", destructive = true),
        ),
        onAction = { value ->
            when (value) {
                "edit" -> vm.selected = listOf(task.id)
                "toggle" -> vm.setDone(listOf(task.id), !task.done)
                "delete" -> vm.requestDelete(listOf(task.id))
            }
        },
        modifier = Modifier.testTag("menu-${task.id}"),
        label = "Actions for ${task.title}",
    ) { state ->
        Box(
            Modifier.size(28.dp).dsInteractive(DsSpecs.quiet(), state.interaction, RoundedCornerShape(Ds.radii.md)),
            contentAlignment = Alignment.Center,
        ) { DsText("⋯", style = Ds.type.title) }
    }
}
