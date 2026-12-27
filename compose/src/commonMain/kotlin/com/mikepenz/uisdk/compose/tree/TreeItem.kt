package com.mikepenz.uisdk.compose.tree

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.mikepenz.uisdk.compose.focus.focusTargetItem
import com.mikepenz.uisdk.compose.semantics.AGENT_HIDDEN_REASON
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.RoleInfo
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentPressConfirm
import com.mikepenz.uisdk.compose.semantics.expandedStateText
import com.mikepenz.uisdk.compose.semantics.platformRole
import com.mikepenz.uisdk.compose.semantics.platformRowLevel
import com.mikepenz.uisdk.compose.semantics.platformRowPosition
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.tree.TreeCheckedState

/**
 * One visible row of a tree: the single tab stop while it is the handle's tab stop, takes focus on press,
 * selects per the tree's mode on click (Shift extends, Ctrl/Cmd toggles, touch toggles) and toggles a branch.
 *
 * Semantics: `selected`, `disabled`, expand/collapse actions for branches with `stateDescription`
 * `"expanded"`/`"collapsed"` (none on Android, where screen readers say the state from the actions), and collection
 * item info whose `rowIndex` is the row's position and `columnIndex` its level (0 based). Compose has no tree role, so
 * none is set. On iOS the state text adds `"Level 2"` below the first level and the position among the siblings (`"2 of 5"`). The words are
 * [LocalScreenReaderStrings] in lower case, but for the level. A row whose children are loading, pending or failed to
 * load says that instead of being expanded or collapsed.
 */
@Composable
public fun Modifier.treeItem(handle: TreeHandle, key: String): Modifier {
    val state = handle.state
    val enabled = !handle.isDisabled(key)
    val branch = handle.isBranch(key)
    val expanded = branch && handle.isExpanded(key)
    val selected = handle.isSelected(key)
    val row = handle.row(key)
    val strings = LocalScreenReaderStrings.current
    val status = when {
        handle.isLoading(key) -> strings.loading
        handle.hasFailed(key) -> strings.failedToLoad
        handle.isPending(key) -> strings.pending
        else -> null
    }?.lowercase()
    val level = state.collection.level(key)
    val levelText = platformRowLevel(level, strings)
    val positionText = platformRowPosition(row.position, row.siblings, strings)
    // Lower case, as ui-sdk's rows say it.
    val stateWord = if (branch) (if (expanded) strings.expanded else strings.collapsed).lowercase() else null
    val index = row.index
    val pressNow by rememberUpdatedState { shift: Boolean, primary: Boolean, touch: Boolean -> handle.press(key, shift, primary, touch) }
    return this
        .semantics {
            this.selected = selected
            collectionItemInfo = CollectionItemInfo(rowIndex = index, rowSpan = 1, columnIndex = level - 1, columnSpan = 1)
            if (!enabled) disabled()
            val text = listOfNotNull(status ?: stateWord, levelText, positionText).joinToString(", ")
            // On Android a branch's state is said from its actions, so its word alone is left out there.
            if (status == null && levelText == null && positionText == null) {
                stateWord?.let { expandedStateText(it) }
            } else {
                stateDescription = text
            }
            if (branch) {
                if (expanded) {
                    collapse { handle.collapse(key) }
                } else {
                    expand { handle.expand(key) }
                }
            }
            onClick {
                if (enabled) pressNow(false, false, false)
                enabled
            }
        }
        .focusTargetItem(
            targets = handle.targets,
            key = key,
            tabStop = row.stop,
            disabled = !enabled,
            onFocused = { handle.noteFocus(key) },
            onPress = { },
        )
        .pointerInput(handle, key, enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                val pm = currentEvent.keyboardModifiers
                pressNow(
                    pm.isShiftPressed,
                    pm.isCtrlPressed || pm.isMetaPressed,
                    up.type == PointerType.Touch,
                )
            }
        }
}

/**
 * The expand/collapse arrow of a row: a press toggles the branch and is consumed, so the row's own press (selection)
 * does not run. Exposes the same expand/collapse state as the row to accessibility services.
 */
@Composable
public fun Modifier.treeItemIndicator(handle: TreeHandle, key: String): Modifier {
    val enabled = !handle.isDisabled(key)
    return this
        .semantics(mergeDescendants = false) {
            if (!enabled) disabled()
            onClick {
                if (enabled) handle.indicatorPress(key, ChangeSource.Virtual)
                enabled
            }
        }
        .pointerInput(handle, key, enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                up.consume()
                handle.indicatorPress(key)
            }
        }
}

/**
 * The checkbox of a row (for a `checkable` tree): a press toggles the check state per the tree's strategy and is
 * consumed. Exposes `toggleableState` (checked, unchecked, indeterminate) and the checkbox role.
 */
@Composable
public fun Modifier.treeItemCheckbox(handle: TreeHandle, key: String): Modifier {
    val enabled = !handle.isDisabled(key)
    val state = when (handle.checkedState(key)) {
        TreeCheckedState.Checked -> ToggleableState.On
        TreeCheckedState.Unchecked -> ToggleableState.Off
        TreeCheckedState.Indeterminate -> ToggleableState.Indeterminate
    }
    return this
        .platformRole(RoleInfo(UiRole.Checkbox))
        .agentPressConfirm { handle.checkReasons(key) }
        .semantics(mergeDescendants = false) {
            toggleableState = state
            role = Role.Checkbox
            if (!enabled) disabled()
            onClick {
                if (enabled) handle.toggleChecked(key, ChangeSource.Virtual)
                enabled
            }
        }
        .pointerInput(handle, key, enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                up.consume()
                handle.toggleChecked(key)
            }
        }
}

/** Why checking or unchecking [key] needs approval: the data's reasons for it and everything under it. */
private fun TreeHandle.checkReasons(key: String): List<String> {
    val collection = state.collection
    return (listOf(key) + collection.keys().filter { key in collection.ancestors(it) }).mapNotNull { row ->
        val line = listOf(row) + collection.ancestors(row).asReversed()
        val reason = line.firstNotNullOfOrNull { collection.item(it)?.agentConfirm } ?: return@mapNotNull null
        if (line.any { collection.item(it)?.agentHidden == true }) AGENT_HIDDEN_REASON else reason
    }.distinct()
}
