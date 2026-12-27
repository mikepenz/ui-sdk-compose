package com.mikepenz.uisdk.core.otp

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason

/** Which characters an OTP slot accepts. */
public sealed interface OtpPattern {
    /** Whether [char] is allowed. */
    public fun accepts(char: Char): Boolean

    /** `0-9` only (default). */
    public data object Digits : OtpPattern {
        override fun accepts(char: Char): Boolean = char in '0'..'9'
    }

    /** ASCII letters. */
    public data object Letters : OtpPattern {
        override fun accepts(char: Char): Boolean = char in 'a'..'z' || char in 'A'..'Z'
    }

    /** ASCII letters and digits. */
    public data object Alphanumeric : OtpPattern {
        override fun accepts(char: Char): Boolean = Digits.accepts(char) || Letters.accepts(char)
    }

    /** Any predicate, e.g. hex characters. */
    public class Custom(private val test: (Char) -> Boolean) : OtpPattern {
        override fun accepts(char: Char): Boolean = test(char)
    }
}

/** Why an [OtpInputMachine] value changed. */
public enum class OtpInputReason : ChangeReason {
    InputChange,
    Paste,
    Undo,
    Redo,
    Reset,
    Restore,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** One visual slot of the code. */
public data class OtpSlot(
    val index: Int,
    /** The character shown, or `null` when empty. */
    val char: Char?,
    /** The slot holds the caret or is inside the selection (only while focused). */
    val active: Boolean,
    /** Active and empty: draw a fake caret. */
    val hasFakeCaret: Boolean,
)

/** Editing keys of the hidden input. */
public enum class OtpKey { Backspace, Delete, ArrowLeft, ArrowRight, Home, End }

/**
 * Pure model of the OTP Input: one string holding the whole code (the native input), displayed as [maxLength] slots.
 *
 * - Characters not matching [pattern] are dropped when typed, pasted or autofilled; separators in pasted text vanish
 *   because they never match (`123-456` fills six slots).
 * - Paste: text with at least [maxLength] valid characters replaces the whole code; shorter text replaces the
 *   selection (or is inserted at the caret) and is truncated to [maxLength].
 * - Typing at the end of a full code is ignored; clicking a filled slot selects it ([selectSlot]) so typing replaces it.
 * - [onValueCommit] fires when a change fills every slot (again for a changed full code), not on deletes, undo, redo,
 *   reset or restore.
 *
 * Callback first, then state; `cancel()` rejects the change. Selection is a half-open character range.
 */
public class OtpInputMachine internal constructor(
    public val maxLength: Int = 6,
    public val pattern: OtpPattern = OtpPattern.Digits,
    initialValue: String = "",
    public val disabled: Boolean = false,
    public val readOnly: Boolean = false,
    private val onValueChange: (String, ChangeDetails<OtpInputReason>) -> Unit = { _, _ -> },
    private val onValueCommit: (String, ChangeDetails<OtpInputReason>) -> Unit = { _, _ -> },
) {
    init {
        require(maxLength >= 1) { "maxLength must be >= 1" }
    }

    /** The code typed so far (`0..maxLength` characters). */
    public var value: String = filter(initialValue)
        private set

    /** Selection start (== [selectionEnd] for a caret). */
    public var selectionStart: Int = value.length
        private set

    /** Selection end, exclusive. */
    public var selectionEnd: Int = value.length
        private set

    /** The input has focus. */
    public var focused: Boolean = false
        private set

    private var undoStack: List<Triple<String, Int, Int>> = emptyList()
    private var redoStack: List<Triple<String, Int, Int>> = emptyList()

    /** Every slot is filled. */
    public val complete: Boolean get() = value.length == maxLength

    private val editable: Boolean get() = !disabled && !readOnly

    /** Keeps only characters matching [pattern] and truncates to [maxLength]. */
    public fun filter(text: String): String = text.filter { pattern.accepts(it) }.take(maxLength)

    /** State of every slot for rendering (data-filled, data-active, data-fake-caret). */
    public val slots: List<OtpSlot>
        get() = List(maxLength) { i ->
            val char = value.getOrNull(i)
            val inSelection = if (selectionStart != selectionEnd) i >= selectionStart && i < selectionEnd else i == minOf(selectionStart, maxLength - 1)
            val active = focused && inSelection
            OtpSlot(i, char, active, active && char == null)
        }

    /** Focus entered/left the input. */
    public fun setFocused(isFocused: Boolean) {
        focused = isFocused
    }

    /** Sets the selection (clamped); a collapsed range is a caret. */
    public fun select(start: Int, end: Int = start) {
        val a = start.coerceIn(0, value.length)
        val b = end.coerceIn(0, value.length)
        selectionStart = minOf(a, b)
        selectionEnd = maxOf(a, b)
    }

    /** Pointer press on slot [index]: a filled slot is selected (retype it), an empty one gets the caret at the end. */
    public fun selectSlot(index: Int) {
        if (index < value.length) select(index, index + 1) else select(value.length)
    }

    private fun apply(next: String, caret: Int, reason: OtpInputReason, source: ChangeSource, commit: Boolean): Boolean {
        if (next == value) {
            select(caret)
            return false
        }
        val details = ChangeDetails(reason, source)
        onValueChange(next, details)
        if (details.canceled) return false
        if (reason != OtpInputReason.Undo && reason != OtpInputReason.Redo) {
            undoStack = undoStack + Triple(value, selectionStart, selectionEnd)
            redoStack = emptyList()
        }
        value = next
        select(caret)
        if (commit && next.length == maxLength) onValueCommit(next, ChangeDetails(reason, source))
        return true
    }

    private fun replaceSelection(text: String, reason: OtpInputReason, source: ChangeSource): Boolean {
        val inserted = text.filter { pattern.accepts(it) }
        if (inserted.isEmpty()) return false
        if (reason == OtpInputReason.Paste && inserted.length >= maxLength) {
            return apply(inserted.take(maxLength), maxLength, reason, source, commit = true)
        }
        val before = value.substring(0, selectionStart)
        val after = value.substring(selectionEnd)
        val room = maxLength - before.length - after.length
        if (room <= 0) return false
        val piece = inserted.take(room)
        return apply(before + piece + after, before.length + piece.length, reason, source, commit = true)
    }

    /**
     * Types [text] (one or more characters) at the caret, replacing the selection. A full code with a collapsed caret
     * at the end ignores typing. Returns whether the code changed.
     */
    public fun type(text: String, source: ChangeSource = ChangeSource.Keyboard): Boolean =
        editable && replaceSelection(text, OtpInputReason.InputChange, source)

    /** Pastes [text]; see the class doc for the distribution rules. */
    public fun paste(text: String): Boolean = editable && replaceSelection(text, OtpInputReason.Paste, ChangeSource.Keyboard)

    /** The whole input text changed natively (autofill, IME, suggestion): filtered and truncated like typing. */
    public fun input(text: String, source: ChangeSource = ChangeSource.Keyboard): Boolean {
        if (!editable) return false
        val next = filter(text)
        return apply(next, next.length, OtpInputReason.InputChange, source, commit = true)
    }

    /** Backspace/Delete/arrows/Home/End. Returns whether the key was handled. */
    public fun onKey(key: OtpKey, shift: Boolean = false): Boolean {
        val collapsed = selectionStart == selectionEnd
        when (key) {
            OtpKey.ArrowLeft -> if (shift) select(selectionStart - 1, selectionEnd) else if (collapsed) select(selectionStart - 1) else select(selectionStart)
            OtpKey.ArrowRight -> if (shift) select(selectionStart, selectionEnd + 1) else if (collapsed) select(selectionStart + 1) else select(selectionEnd)
            OtpKey.Home -> if (shift) select(0, selectionEnd) else select(0)
            OtpKey.End -> if (shift) select(selectionStart, value.length) else select(value.length)
            OtpKey.Backspace, OtpKey.Delete -> {
                if (!editable) return true
                val from: Int
                val to: Int
                when {
                    !collapsed -> {
                        from = selectionStart
                        to = selectionEnd
                    }
                    key == OtpKey.Backspace && selectionStart > 0 -> {
                        from = selectionStart - 1
                        to = selectionStart
                    }
                    key == OtpKey.Delete && selectionStart < value.length -> {
                        from = selectionStart
                        to = selectionStart + 1
                    }
                    else -> return true
                }
                apply(value.removeRange(from, to), from, OtpInputReason.InputChange, ChangeSource.Keyboard, commit = false)
            }
        }
        return true
    }

    /** Undo (Cmd/Ctrl+Z). */
    public fun undo(): Boolean {
        if (!editable || undoStack.isEmpty()) return false
        val (v, s, e) = undoStack.last()
        val currentSnapshot = Triple(value, selectionStart, selectionEnd)
        val ok = apply(v, e, OtpInputReason.Undo, ChangeSource.Keyboard, commit = false)
        if (ok) {
            undoStack = undoStack.dropLast(1)
            redoStack = redoStack + currentSnapshot
            select(s, e)
        }
        return ok
    }

    /** Redo (Shift+Cmd/Ctrl+Z, Ctrl+Y). */
    public fun redo(): Boolean {
        if (!editable || redoStack.isEmpty()) return false
        val (v, s, e) = redoStack.last()
        val currentSnapshot = Triple(value, selectionStart, selectionEnd)
        val ok = apply(v, e, OtpInputReason.Redo, ChangeSource.Keyboard, commit = false)
        if (ok) {
            redoStack = redoStack.dropLast(1)
            undoStack = undoStack + currentSnapshot
            select(s, e)
        }
        return ok
    }

    /** Controller `setValue`: pattern and length filtered; returns false if canceled or unchanged. Fires commit when full. */
    public fun setValue(text: String, reason: OtpInputReason = OtpInputReason.Imperative): Boolean {
        if (disabled || readOnly) return false
        val next = filter(text)
        return apply(next, next.length, reason, ChangeSource.Programmatic, commit = true)
    }

    /** Controller `clear`. */
    public fun clear(reason: OtpInputReason = OtpInputReason.Imperative): Boolean = setValue("", reason)

    /** Form reset to [default] (no commit). */
    public fun reset(default: String): Boolean = apply(filter(default), filter(default).length, OtpInputReason.Reset, ChangeSource.Programmatic, commit = false)

    /** Browser restore (no commit). */
    public fun restore(restored: String): Boolean = apply(filter(restored), filter(restored).length, OtpInputReason.Restore, ChangeSource.Programmatic, commit = false)

    /** Controlled value from outside (no callback). */
    public fun syncValue(text: String) {
        value = filter(text)
        select(selectionStart, selectionEnd)
    }
}

/** A new [OtpInputMachine]; the parameters are those it documents. */
public fun createOtpInput(
    maxLength: Int = 6,
    pattern: OtpPattern = OtpPattern.Digits,
    initialValue: String = "",
    disabled: Boolean = false,
    readOnly: Boolean = false,
    onValueChange: (String, ChangeDetails<OtpInputReason>) -> Unit = { _, _ -> },
    onValueCommit: (String, ChangeDetails<OtpInputReason>) -> Unit = { _, _ -> },
): OtpInputMachine = OtpInputMachine(maxLength, pattern, initialValue, disabled, readOnly, onValueChange, onValueCommit)
