package com.mikepenz.uisdk.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.mikepenz.uisdk.core.number.CheckedState
import com.mikepenz.uisdk.sample.design.Ds
import com.mikepenz.uisdk.sample.design.DsCard
import com.mikepenz.uisdk.sample.design.DsCheckbox
import com.mikepenz.uisdk.sample.design.DsCombobox
import com.mikepenz.uisdk.sample.design.DsDateInput
import com.mikepenz.uisdk.sample.design.DsField
import com.mikepenz.uisdk.sample.design.DsInput
import com.mikepenz.uisdk.sample.design.DsNumberInput
import com.mikepenz.uisdk.sample.design.DsSelect
import com.mikepenz.uisdk.sample.design.DsSlider
import com.mikepenz.uisdk.sample.design.DsSwitch
import com.mikepenz.uisdk.sample.design.DsText
import com.mikepenz.uisdk.sample.design.DsTextarea

@Composable
internal fun TaskDetail(vm: TasksViewModel) {
    val task = vm.active
    if (task == null) {
        DsCard(Modifier.fillMaxSize()) {
            val n = vm.selected.size
            DsText(
                if (n == 0) "Select a task to edit it." else "$n tasks selected. Use Bulk actions, or select a single task to edit.",
                color = Ds.colors.textMuted,
            )
        }
        return
    }
    key(task.id) {
        DsCard(Modifier.fillMaxSize(), padding = Ds.spacing.lg) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(end = Ds.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Ds.spacing.md),
            ) {
                DsText("Task details", style = Ds.type.title)
                DsField("Title") { DsInput(task.title, { v -> vm.edit(task.id) { it.copy(title = v) } }, Modifier.testTag("title")) }
                DsField("Notes") { DsTextarea(task.notes, { v -> vm.edit(task.id) { it.copy(notes = v) } }, Modifier.testTag("notes")) }
                DsField("Priority") {
                    DsSelect(
                        Catalog.priorities,
                        task.priority,
                        { v -> vm.edit(task.id, null) { it.copy(priority = v) } },
                        itemToLabel = { id -> Catalog.priorities.first { it.value == id }.label },
                        tag = "priority",
                    )
                }
                DsField("Assignee") {
                    DsCombobox(
                        Catalog.people,
                        value = listOfNotNull(task.assignee),
                        onValueChange = { v -> vm.edit(task.id, null) { it.copy(assignee = v.lastOrNull()) } },
                        placeholder = "Search people…",
                        tag = "assignee",
                        itemToLabel = Catalog::personLabel,
                    )
                }
                DsField("Labels") {
                    DsCombobox(
                        Catalog.labels,
                        value = task.labels,
                        onValueChange = { v -> vm.edit(task.id, null) { it.copy(labels = v) } },
                        placeholder = "Add label…",
                        tag = "labels",
                        multiple = true,
                        itemToLabel = Catalog::labelName,
                    )
                }
                DsField("Urgent", inline = true) { DsSwitch(task.urgent, { v -> vm.edit(task.id, null) { it.copy(urgent = v) } }, Modifier.testTag("urgent")) }
                DsField("Done", inline = true) {
                    DsCheckbox(CheckedState.of(task.done), { v -> vm.setDone(listOf(task.id), v == CheckedState.Checked) }, Modifier.testTag("done"))
                }
                DsField("Progress") { DsSlider(task.progress, { v -> vm.edit(task.id, "progress:${task.id}") { it.copy(progress = v) } }, Modifier.testTag("progress")) }
                DsField("Estimate (hours)") { DsNumberInput(task.hours, { v -> vm.edit(task.id, null) { it.copy(hours = v) } }, Modifier.testTag("hours"), min = 0.0, max = 999.0, step = 0.5) }
                DsField("Due date", description = "Month / day / year") { DsDateInput(task.due, { v -> vm.edit(task.id, null) { it.copy(due = v) } }, Modifier.testTag("due")) }
            }
        }
    }
}
