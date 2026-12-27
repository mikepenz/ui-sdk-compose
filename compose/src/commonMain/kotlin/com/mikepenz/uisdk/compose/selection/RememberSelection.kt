package com.mikepenz.uisdk.compose.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.reportValue
import com.mikepenz.uisdk.compose.focus.rememberLatestRef
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.selection.SelectionState
import com.mikepenz.uisdk.core.selection.createSelection

/**
 * Compose binding of `createSelection`: a core [SelectionState] whose [SelectionState.selected] is snapshot state, so
 * composables that read it recompose when the selection changes.
 *
 * - [keys] lists every key in list order (include keys of rows that are not composed, e.g. in a lazy list) and drives
 *   Shift ranges and select-all; [multiple] allows more than one selected key; [selectable] excludes keys.
 * - **Controlled**: pass [value] and apply the new value in [onValueChange]. **Uncontrolled**: leave [value] `null`;
 *   the state is seeded from [defaultValue] and written after [onValueChange] ran without calling
 *   [ChangeDetails.cancel]. Keep one mode for the lifetime of the call site.
 * - [toggleOnPress] makes a plain click toggle an item in multiple mode (checkbox lists; Shift still extends a range,
 *   Ctrl/Cmd still toggles); the default keeps the file manager rule where a plain click chooses. Single mode is
 *   unaffected. It can change between recompositions.
 * - The latest lambdas are always used; the returned state keeps its identity (and its range anchor) across
 *   recompositions.
 */
@Composable
public fun <K : Any> rememberSelection(
    keys: List<K>,
    multiple: Boolean = false,
    selectable: (K) -> Boolean = { true },
    value: List<K>? = null,
    defaultValue: List<K> = emptyList(),
    onValueChange: ((List<K>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    toggleOnPress: Boolean = false,
): SelectionState<K> {
    // Read only by the state's event handlers, never while composing: held outside snapshot state so that fresh
    // lists and lambdas allocated on every recomposition cannot invalidate anything (see LatestRef).
    val keysNow = rememberLatestRef(keys)
    val selectableNow = rememberLatestRef(selectable)
    val changeNow = rememberLatestRef(onValueChange)
    val multipleNow by rememberUpdatedState(multiple)
    val valueNow by rememberUpdatedState(value)
    val toggleNow by rememberUpdatedState(toggleOnPress)
    var internal by remember { mutableStateOf(defaultValue) }
    val reporter = rememberChangeReporter()
    return remember {
        createSelection(
            order = { keysNow.value },
            multiple = { multipleNow },
            selectable = { selectableNow.value(it) },
            value = { valueNow ?: internal },
            toggleOnPress = { toggleNow },
            defaultValue = defaultValue,
            onValueChange = { next, details ->
                changeNow.value?.invoke(next, details)
                if (!details.canceled) {
                    reporter.reportValue(
                        next = next,
                        current = { valueNow ?: internal },
                        details = details,
                        ask = { restored, again -> changeNow.value?.invoke(restored, again) },
                        write = { restored -> if (valueNow == null) internal = restored },
                    )
                }
                if (!details.canceled && valueNow == null) internal = next
            },
        )
    }
}
