package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.withChangeEvent
import com.mikepenz.uisdk.core.text.HistoryDirection
import com.mikepenz.uisdk.core.text.HistoryKeyEvent
import com.mikepenz.uisdk.core.text.InputHistory
import com.mikepenz.uisdk.core.text.InputHistoryReason
import com.mikepenz.uisdk.core.text.TextSelection
import com.mikepenz.uisdk.core.text.createInputHistory

/**
 * Creates the history recall of a text field (ui-sdk `createInputHistory`): ArrowUp brings back the previous of
 * [entries] (oldest first), ArrowDown the next, and ArrowDown past the newest what was being typed. Apply
 * [inputHistory] to the field that edits [state].
 *
 * [onValueChange] hears each entry coming back (reason `history-key`) and may `details.cancel()` it. With [multiline] an
 * entry is only recalled from the first or last line; supply [atEdge] for wrapped lines. [popupOpen] leaves the arrows to
 * an open list, [readOnly] turns recall off.
 */
@Composable
public fun rememberInputHistory(
    state: TextFieldState,
    entries: List<String>,
    multiline: Boolean = false,
    readOnly: Boolean = false,
    popupOpen: Boolean = false,
    atEdge: ((HistoryDirection) -> Boolean)? = null,
    onValueChange: ((String, ChangeDetails<InputHistoryReason>) -> Unit)? = null,
): InputHistory<String> {
    val latestEntries by rememberUpdatedState(entries)
    val latestReadOnly by rememberUpdatedState(readOnly)
    val latestPopup by rememberUpdatedState(popupOpen)
    val latestEdge by rememberUpdatedState(atEdge)
    val latestChange by rememberUpdatedState(onValueChange)
    val reporter = rememberChangeReporter()
    return remember(state, multiline) {
        createInputHistory(
            entries = { latestEntries },
            read = { state.text.toString() },
            write = { text ->
                val details = ChangeDetails(InputHistoryReason.HistoryKey, ChangeSource.Keyboard)
                latestChange?.invoke(text, details)
                if (!details.canceled) {
                    reporter.report(text, state.text.toString(), details) { restored ->
                        state.setTextAndPlaceCursorAtEnd(restored as String)
                        true
                    }
                    state.setTextAndPlaceCursorAtEnd(text)
                }
                !details.canceled
            },
            multiline = multiline,
            selection = { TextSelection(state.selection.min, state.selection.max) },
            atEdge = atEdge?.let { { direction -> latestEdge?.invoke(direction) ?: true } },
            readOnly = { latestReadOnly },
            popupOpen = { latestPopup },
        )
    }
}

private fun KeyEvent.toHistoryEvent(): HistoryKeyEvent? {
    if (type != KeyEventType.KeyDown) return null
    val direction = when (key) {
        Key.DirectionUp -> HistoryDirection.Up
        Key.DirectionDown -> HistoryDirection.Down
        else -> return null
    }
    return HistoryKeyEvent(direction, hasModifier = isCtrlPressed || isMetaPressed || isAltPressed || isShiftPressed)
}

/**
 * Runs [history] on ArrowUp and ArrowDown, consuming only the presses that recall an entry. Works with any history, for
 * example one built with `createInputHistory` over your own editor.
 */
public fun <E> Modifier.inputHistory(history: InputHistory<E>): Modifier = onPreviewKeyEvent { event ->
    val input = event.toHistoryEvent() ?: return@onPreviewKeyEvent false
    withChangeEvent(event) { history.keydown(input) }
}
