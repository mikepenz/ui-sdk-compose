package com.mikepenz.uisdk.components.tree

import androidx.compose.runtime.Composable
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.tree.TreeActivation
import com.mikepenz.uisdk.core.tree.TreeCheckStrategy
import com.mikepenz.uisdk.core.tree.TreeCheckedReason
import com.mikepenz.uisdk.core.tree.TreeExpandedReason
import com.mikepenz.uisdk.core.tree.TreeItemData
import com.mikepenz.uisdk.core.tree.TreeSelectionMode

/** [Tree] or [MultiTree], by [mode], with list state. */
@Composable
internal fun TestTree(
    items: List<TreeItemData>,
    mode: TreeSelectionMode = TreeSelectionMode.Single,
    activation: TreeActivation = TreeActivation.Automatic,
    expanded: List<String>? = null,
    defaultExpanded: List<String> = emptyList(),
    onExpandedChange: ((List<String>, ChangeDetails<TreeExpandedReason>) -> Unit)? = null,
    value: List<String>? = null,
    onValueChange: ((List<String>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    checkable: Boolean = false,
    checkStrategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
    defaultChecked: List<String> = emptyList(),
    onCheckedChange: ((List<String>, ChangeDetails<TreeCheckedReason>) -> Unit)? = null,
    current: String? = null,
    disabled: Boolean = false,
    onAction: (suspend (String) -> Unit)? = null,
    controller: Controller<TreeApi>? = null,
    loadChildren: (suspend (String) -> Unit)? = null,
    pendingAnnouncement: String = "",
    onHighlight: ((String, Int) -> Unit)? = null,
    content: @Composable TreeScope.(TreeRootState) -> Unit,
) {
    val expandedChange: ((Set<String>, ChangeDetails<TreeExpandedReason>) -> Unit)? =
        onExpandedChange?.let { cb -> { next, details -> cb(next.toList(), details) } }
    val checkedChange: ((Set<String>, ChangeDetails<TreeCheckedReason>) -> Unit)? =
        onCheckedChange?.let { cb -> { next, details -> cb(next.toList(), details) } }
    if (mode == TreeSelectionMode.Multiple) {
        MultiTree(
            items = items,
            value = value?.toSet(),
            onValueChange = onValueChange?.let { cb -> { next, details -> cb(next.toList(), details) } },
            expanded = expanded?.toSet(),
            defaultExpanded = defaultExpanded.toSet(),
            onExpandedChange = expandedChange,
            checkable = checkable,
            checkStrategy = checkStrategy,
            defaultChecked = defaultChecked.toSet(),
            onCheckedChange = checkedChange,
            current = current,
            disabled = disabled,
            onAction = onAction,
            controller = controller,
            loadChildren = loadChildren,
            pendingAnnouncement = pendingAnnouncement,
            onHighlight = onHighlight,
            content = content,
        )
    } else {
        Tree(
            items = items,
            selectable = mode != TreeSelectionMode.None,
            activation = activation,
            value = value?.let { Controlled(it.firstOrNull()) },
            onValueChange = onValueChange?.let { cb -> { next, details -> cb(listOfNotNull(next), details) } },
            expanded = expanded?.toSet(),
            defaultExpanded = defaultExpanded.toSet(),
            onExpandedChange = expandedChange,
            checkable = checkable,
            checkStrategy = checkStrategy,
            defaultChecked = defaultChecked.toSet(),
            onCheckedChange = checkedChange,
            current = current,
            disabled = disabled,
            onAction = onAction,
            controller = controller,
            loadChildren = loadChildren,
            pendingAnnouncement = pendingAnnouncement,
            onHighlight = onHighlight,
            content = content,
        )
    }
}
