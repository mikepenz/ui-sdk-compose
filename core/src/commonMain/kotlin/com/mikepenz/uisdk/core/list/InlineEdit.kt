package com.mikepenz.uisdk.core.list

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.layer.ChangeReason

/** Why an inline edit was saved (`enter-key`, `tab-key`, `focus-out`, `imperative`). */
public enum class InlineEditReason : ChangeReason {
    EnterKey,
    TabKey,
    FocusOut,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** How the editor's text is selected when it opens. */
public enum class InlineEditSelection {
    /** Enter/F2/double-click: the whole text is selected. */
    SelectAll,

    /** A typed character replaced the text: the caret goes after it. */
    CaretAtEnd,
}

/**
 * Kotlin equivalent of `createInlineEdit`: a state machine for editing, committing and canceling a value in place.
 *
 * Idle ([editing] is `null`) -> [start] (via [keydown], [dblclick] or code) -> editing ([text] holds the draft, edited
 * with [setText]) -> [end] saves, [cancel] discards. Only one key is edited at a time.
 *
 * - [value] returns the text an key shows now. [commit] saves and returns whether it went through; returning `false`
 *   (or canceling the [ChangeDetails]) keeps the editor open. Unchanged text ends the edit without calling [commit].
 * - [disabled] ids cannot be edited. With [multiline], Shift+Enter is left to the text field (newline).
 */
public class InlineEditState<K : Any> internal constructor(
    private val value: (K) -> String,
    private val commit: (K, String, ChangeDetails<InlineEditReason>) -> Boolean,
    private val disabled: (K) -> Boolean = { false },
    private val multiline: Boolean = false,
    private val onEditingChange: ((K?) -> Unit)? = null,
) {
    /** The key being edited, or `null` when idle. */
    public var editing: K? = null
        private set

    /** The draft text of the editor (valid while [editing] is not `null`). */
    public var text: String = ""
        private set

    /** How the editor should select [text] when it opens. */
    public var selection: InlineEditSelection = InlineEditSelection.SelectAll
        private set

    /** Whether [key] is the one being edited. */
    public fun isEditing(key: K): Boolean = editing == key

    /** Updates the draft text (the editor's input changed). */
    public fun setText(newText: String) {
        if (editing != null) text = newText
    }

    /**
     * On the value (not in the editor): Enter or F2 starts editing with the text selected; a typed character starts
     * with that character replacing the text. Space, Ctrl/Cmd/Alt combinations and handled events do not start.
     * Returns whether an edit started.
     */
    public fun keydown(event: NavEvent, key: K): Boolean {
        if (event.defaultPrevented || event.alt || event.primary || event.composing) return false
        return when (event.key) {
            NavKey.Enter, NavKey.F2 -> start(key)
            NavKey.Character -> start(key, event.character)
            else -> false
        }
    }

    /** A double-click on the value starts editing. Returns whether an edit started. */
    public fun dblclick(key: K): Boolean = start(key)

    /**
     * Starts editing [key]; [startText] replaces the value (caret after it). Returns `false` for disabled keys and for
     * the key already edited. Starting another key first saves the current edit (and stays put if that is refused).
     */
    public fun start(key: K, startText: String? = null): Boolean {
        if (disabled(key) || editing == key) return false
        if (editing != null && !end(InlineEditReason.FocusOut)) return false
        text = startText ?: value(key)
        selection = if (startText == null) InlineEditSelection.SelectAll else InlineEditSelection.CaretAtEnd
        editing = key
        onEditingChange?.invoke(key)
        return true
    }

    /**
     * Keys inside the editor: Enter saves (not while an input method composition is active, and not Shift+Enter in a
     * multiline editor), Tab saves (the component decides where focus goes next), Escape restores the old text and
     * ends the edit (do not propagate it). Returns `true` when it saved or canceled.
     */
    public fun inputKeydown(event: NavEvent): Boolean {
        if (editing == null || event.defaultPrevented) return false
        return when (event.key) {
            NavKey.Enter -> {
                if (event.composing || (multiline && event.shift)) false else end(InlineEditReason.EnterKey, ChangeSource.Keyboard)
            }
            NavKey.Tab -> end(InlineEditReason.TabKey, ChangeSource.Keyboard)
            NavKey.Escape -> {
                cancel()
                true
            }
            else -> false
        }
    }

    /**
     * Saves what the editor holds and ends the edit; returns whether it saved. With no reason it reports
     * [InlineEditReason.Imperative]. On focus-out a refused commit can be reverted with `if (!end(FocusOut)) cancel()`.
     */
    public fun end(reason: InlineEditReason = InlineEditReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean {
        val key = editing ?: return false
        val draft = text
        if (draft == value(key)) {
            close()
            return true
        }
        val details = ChangeDetails(reason, source)
        val saved = commit(key, draft, details) && !details.canceled
        if (saved) close()
        return saved
    }

    /** Ends the edit without saving. */
    public fun cancel() {
        if (editing != null) close()
    }

    private fun close() {
        editing = null
        text = ""
        onEditingChange?.invoke(null)
    }
}

/** Kotlin equivalent of `createInlineEdit(...)`. */
public fun <K : Any> createInlineEdit(
    value: (K) -> String,
    commit: (K, String, ChangeDetails<InlineEditReason>) -> Boolean,
    disabled: (K) -> Boolean = { false },
    multiline: Boolean = false,
    onEditingChange: ((K?) -> Unit)? = null,
): InlineEditState<K> = InlineEditState(value, commit, disabled, multiline, onEditingChange)
