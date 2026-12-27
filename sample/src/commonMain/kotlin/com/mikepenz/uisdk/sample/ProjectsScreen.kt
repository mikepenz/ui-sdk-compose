package com.mikepenz.uisdk.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.sample.design.Ds
import com.mikepenz.uisdk.sample.design.DsCard
import com.mikepenz.uisdk.sample.design.DsProgress
import com.mikepenz.uisdk.sample.design.DsText
import com.mikepenz.uisdk.sample.design.DsTree

@Composable
internal fun ProjectsScreen(vm: TasksViewModel) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Ds.spacing.md)) {
        DsText("Projects", style = Ds.type.heading)
        DsText("Check projects to filter the Tasks list. Arrow keys expand, collapse and move; Space checks.", color = Ds.colors.textMuted)
        DsProgress(vm.doneFraction, "All tasks completed")
        DsCard(Modifier.fillMaxWidth()) {
            DsTree(
                items = Catalog.projects,
                checked = vm.checkedProjects,
                onCheckedChange = { vm.checkedProjects = it },
                modifier = Modifier.testTag("project-tree").semantics { contentDescription = "Projects" },
                defaultExpanded = listOf("work"),
            )
        }
        DsText(
            "Showing ${vm.visible.size} of ${vm.tasks.size} tasks" + if (vm.checkedProjects.isEmpty()) "" else " in ${vm.checkedProjects.size} checked project(s)",
            style = Ds.type.caption,
            color = Ds.colors.textMuted,
            modifier = Modifier.testTag("project-summary"),
        )
    }
}
