package com.mikepenz.uisdk.bench

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.compose.list.OptionListHandle
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.list.ListOption
import kotlinx.coroutines.launch

private var chosen by mutableIntStateOf(-1)
private var highlight by mutableIntStateOf(-1)

private class Data(val size: Int) {
    val keys = List(size) { it }
    val options = keys.map { ListOption(it, "Item $it") }
}

private val large = Data(1000)
private val medium = Data(100)

/** Pointer selection and a highlight written from outside: no focus, keys or semantics. */
@Composable
private fun Minimal(data: Data) {
    LazyColumn {
        items(data.size) { i ->
            Box(Modifier.pointerInput(Unit) { detectTapGestures { chosen = i } }.row(chosen == i, highlight == i, 24)) { OptionText(i) }
        }
    }
}

/**
 * One tab stop, arrows that move highlight and focus and scroll to it, Enter/click selects, list and position
 * semantics, hover state. No typeahead, Page keys, ranges or disabled items.
 */
@Composable
private fun Hand(data: Data) {
    val list: LazyListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val requesters = remember { HashMap<Int, FocusRequester>() }
    LazyColumn(
        state = list,
        modifier = Modifier
            .selectableGroup()
            .semantics { collectionInfo = CollectionInfo(data.size, 1) }
            .focusGroup()
            .onPreviewKeyEvent { event ->
                val target = when (event.key) {
                    Key.DirectionDown -> highlight + 1
                    Key.DirectionUp -> highlight - 1
                    Key.MoveHome -> 0
                    Key.MoveEnd -> data.size - 1
                    else -> null
                }?.coerceIn(0, data.size - 1)
                if (target != null && event.type == KeyEventType.KeyDown) {
                    highlight = target
                    val requester = requesters[target]
                    if (requester != null) {
                        requester.requestFocus()
                    } else {
                        scope.launch { list.scrollToItem(target) }
                    }
                }
                target != null
            },
    ) {
        items(data.size) { i ->
            val requester = remember { FocusRequester().also { requesters[i] = it } }
            val source = remember { MutableInteractionSource() }
            val hovered by source.collectIsHoveredAsState()
            Box(
                Modifier
                    .focusRequester(requester)
                    .focusProperties { canFocus = highlight == i || (highlight < 0 && i == 0) }
                    .onFocusChanged { if (it.isFocused) highlight = i }
                    .semantics { collectionItemInfo = CollectionItemInfo(i, 1, 0, 1) }
                    .hoverable(source)
                    .selectable(chosen == i, interactionSource = source, indication = null) {
                        highlight = i
                        chosen = i
                        requester.requestFocus()
                    }
                    .row(chosen == i, hovered || highlight == i, 24),
            ) {
                OptionText(i)
            }
        }
    }
}

@Composable
private fun Behaviors(data: Data) {
    val selection = rememberSelection(
        keys = data.keys,
        value = if (chosen < 0) emptyList() else listOf(chosen),
        onValueChange = { value, _ -> chosen = value.firstOrNull() ?: -1 },
    )
    val list = rememberOptionList(
        items = data.options,
        selection = selection,
        onHighlight = { key, _ -> highlight = key ?: -1 },
    )
    LazyColumn(state = list.listState, modifier = Modifier.optionList(list)) {
        optionListItems(list) { Row(list, it.value) }
    }
}

@Composable
private fun Row(list: OptionListHandle<Int>, i: Int) {
    Box(Modifier.optionListItem(list, i).row(list.isSelected(i), list.isHighlighted(i), 24)) { OptionText(i) }
}

private fun Scene.clear() {
    chosen = -1
    highlight = -1
    settle()
}

private val write = Op("move by state write", { highlight }, setup = { clear() }) {
    highlight = if (highlight == 5) 6 else 5
    settle()
}

private val arrow = Op(
    "move by arrow key",
    { highlight },
    setup = {
        clear()
        click(100, 132)
    },
) { key(if (highlight == 5) Key.DirectionDown else Key.DirectionUp) }

private val select = Op("select by click", { chosen }, setup = { clear() }) { click(100, if (chosen == 5) 156 else 132) }

private fun optionLists(name: String, data: Data): List<Case> = listOf(
    Case(name, "a minimal", listOf(write, select)) { Minimal(data) },
    Case(name, "b hand-written", listOf(arrow, select)) { Hand(data) },
    Case(name, "c behaviors", listOf(arrow, select)) { Behaviors(data) },
)

fun optionListCases(): List<Case> = optionLists("3 option list 1000", large) + optionLists("3s option list 100", medium)
