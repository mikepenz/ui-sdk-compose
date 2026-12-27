package com.mikepenz.uisdk.core.text

import com.mikepenz.uisdk.core.layer.ChangeReason

/** Why a history binding changed a field's text (ui-sdk reason `history-key`). */
public enum class InputHistoryReason(override val id: String) : ChangeReason {
    /** ArrowUp or ArrowDown recalled an entry. */
    HistoryKey("history-key"),
}

/** Arrow-key direction that recalls history: [Up] goes to the previous (older) entry, [Down] to the next. */
public enum class HistoryDirection { Up, Down }

/**
 * A key press seen by [InputHistory]. [hasModifier] is true when Ctrl/Meta/Alt/Shift is held; [isComposing] while an IME
 * composes.
 */
public data class HistoryKeyEvent(
    val direction: HistoryDirection,
    val hasModifier: Boolean = false,
    val isComposing: Boolean = false,
)

/** Caret/selection in the edited text, as UTF-16 offsets. A collapsed selection has `start == end`. */
public data class TextSelection(val start: Int, val end: Int) {
    /** `true` when text is selected. */
    val hasSelection: Boolean get() = start != end
}

/**
 * Shell-style history recall for a text field (ui-sdk `createInputHistory`): ArrowUp recalls the previous entry,
 * ArrowDown the next, and ArrowDown past the newest restores what was being typed.
 *
 * Behavior:
 * - [keydown] returns `true` when it recalled an entry (the host consumes the key); `false` means "not handled",
 *   run your own key handling.
 * - In [multiline] fields an entry is recalled only when the caret is on the first line (Up) or last line (Down), and
 *   never while text is selected. Lines are split on `'\n'`; for wrapped lines supply [atEdge].
 * - Edits made to a recalled entry persist while moving through the other entries (until [reset]).
 * - When [entries] changes the navigation restarts from the newest entry, unless [getEntryKey] lets the current entry
 *   keep its place.
 * - Ignored: modifier keys held, IME composition, [readOnly] fields and [popupOpen] fields.
 * - [write] returns `false` to refuse the value (a canceled change): state is then unchanged and `keydown` returns
 *   `false`. After a successful write the host should move the caret to the end of the text.
 *
 * @param E entry type.
 * @param entries previous entries, oldest first.
 * @param toText text of an entry.
 * @param read current text of the field.
 * @param write sets the text of the field; return `false` if refused.
 * @param getEntryKey identity of an entry, to keep position and edits when the list is rebuilt.
 * @param multiline whether the field has several lines (textarea).
 * @param selection current selection (used for multiline selection check and the default [atEdge]).
 * @param atEdge override for non-text editors or wrapped text: `true` when the caret is on the first line for
 * [HistoryDirection.Up] / the last line for [HistoryDirection.Down].
 * @param readOnly whether the field is read-only.
 * @param popupOpen whether a popup (e.g. open listbox) owns the arrow keys.
 */
public class InputHistory<E>(
    private val entries: () -> List<E>,
    private val toText: (E) -> String,
    private val read: () -> String,
    private val write: (String) -> Boolean,
    private val getEntryKey: ((E) -> Any?)? = null,
    private val multiline: Boolean = false,
    private val selection: () -> TextSelection = { TextSelection(read().length, read().length) },
    private val atEdge: ((HistoryDirection) -> Boolean)? = null,
    private val readOnly: () -> Boolean = { false },
    private val popupOpen: () -> Boolean = { false },
) {
    private var index = -1
    private var draft = ""
    private var snapshot: List<E> = emptyList()
    private val edits = HashMap<Any?, String>()

    /** Index (oldest-first) of the recalled entry, or `-1` when showing the text being typed. */
    public val position: Int get() = index

    private fun keyOf(list: List<E>, i: Int): Any? = getEntryKey?.invoke(list[i]) ?: i

    private fun syncEntries(): List<E> {
        val current = entries()
        if (current != snapshot) {
            val keyFn = getEntryKey
            var newIndex = -1
            if (keyFn != null && index >= 0 && index < snapshot.size) {
                val key = keyFn(snapshot[index])
                newIndex = current.indexOfFirst { keyFn(it) == key }
            }
            if (newIndex < 0) {
                index = -1
                edits.clear()
            } else {
                index = newIndex
            }
            snapshot = current
        }
        return current
    }

    private fun edgeOk(direction: HistoryDirection): Boolean {
        atEdge?.let { return it(direction) }
        if (!multiline) return true
        val sel = selection()
        if (sel.hasSelection) return false
        val text = read()
        val caret = sel.start.coerceIn(0, text.length)
        return when (direction) {
            HistoryDirection.Up -> !text.substring(0, caret).contains('\n')
            HistoryDirection.Down -> !text.substring(caret).contains('\n')
        }
    }

    private fun rememberEdit(list: List<E>) {
        if (index in list.indices) {
            val original = toText(list[index])
            val now = read()
            val key = keyOf(list, index)
            if (now != original) edits[key] = now else edits.remove(key)
        }
    }

    private fun show(list: List<E>, newIndex: Int): Boolean {
        val text = if (newIndex < 0) draft else edits[keyOf(list, newIndex)] ?: toText(list[newIndex])
        if (!write(text)) return false
        index = newIndex
        return true
    }

    /** Handles an arrow key; see the class docs. Returns `true` when an entry was recalled. */
    public fun keydown(event: HistoryKeyEvent): Boolean {
        if (event.hasModifier || event.isComposing || readOnly() || popupOpen()) return false
        if (multiline && selection().hasSelection) return false
        val list = syncEntries()
        if (!edgeOk(event.direction)) return false
        return when (event.direction) {
            HistoryDirection.Up -> {
                if (list.isEmpty() || index == 0) return false
                if (index < 0) {
                    val typed = read()
                    if (!show(list, list.lastIndex)) return false
                    draft = typed
                    true
                } else {
                    val before = edits.toMap()
                    rememberEdit(list)
                    if (!show(list, index - 1)) {
                        edits.clear()
                        edits.putAll(before)
                        false
                    } else {
                        true
                    }
                }
            }
            HistoryDirection.Down -> {
                if (index < 0) return false
                val before = edits.toMap()
                rememberEdit(list)
                val target = if (index == list.lastIndex) -1 else index + 1
                if (!show(list, target)) {
                    edits.clear()
                    edits.putAll(before)
                    false
                } else {
                    true
                }
            }
        }
    }

    /** Starts again from the newest entry and forgets the draft and recalled-entry edits. */
    public fun reset() {
        index = -1
        draft = ""
        edits.clear()
        snapshot = emptyList()
    }
}

/** Creates an [InputHistory] over `String` entries; see [InputHistory] for the parameters. */
public fun createInputHistory(
    entries: () -> List<String>,
    read: () -> String,
    write: (String) -> Boolean,
    multiline: Boolean = false,
    selection: () -> TextSelection = { TextSelection(read().length, read().length) },
    atEdge: ((HistoryDirection) -> Boolean)? = null,
    readOnly: () -> Boolean = { false },
    popupOpen: () -> Boolean = { false },
): InputHistory<String> = InputHistory(entries, { it }, read, write, null, multiline, selection, atEdge, readOnly, popupOpen)
