package com.mikepenz.uisdk.components.input

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.mikepenz.uisdk.components.common.ControlledEcho
import com.mikepenz.uisdk.components.common.reportRequest
import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource

/** Why the value of an [Input] or password field changed. */
public enum class InputReason { InputChange, ClearPress, Reset, Restore, Imperative }

/**
 * The text of a text-entry component: a [TextFieldState] plus the ui-sdk change protocol (callback first, cancelable,
 * controlled values reconciled after the parent had its say). Used by Input and PasswordInput.
 */
@Stable
public class TextEntry internal constructor(
    /** The text field state backing the `BasicTextField`. */
    public val state: TextFieldState,
    /** Reports typed text as a change; give it to the text field as its `inputTransformation`. */
    public val transformation: InputTransformation,
    private val write: (String, InputReason) -> Boolean,
    internal val reporter: ChangeReporter,
) {
    /** Tells observers about a requested change that did not go through [set] or typing. */
    internal var observe: (value: String, previous: String, details: ChangeDetails<Any>) -> Unit = { _, _, _ -> }

    /** The caller owns the value (a non-null `value` was passed). */
    internal var controlled: Boolean = false

    /** The current text (observable). */
    public val text: String get() = state.text.toString()

    /** Whether the field holds any text (`data-filled`). */
    public val filled: Boolean get() = state.text.isNotEmpty()

    /** Replaces the text with [value]; reports [reason] first and returns `false` when canceled or unchanged. */
    public fun set(value: String, reason: InputReason = InputReason.Imperative): Boolean = write(value, reason)

    /** Empties the field with the `ClearPress` reason. */
    public fun clear(reason: InputReason = InputReason.ClearPress): Boolean = write("", reason)
}

/**
 * Remembers a [TextEntry]. [value] non-null makes it controlled: the field shows the parent's value, and a change the
 * parent makes or refuses wins over what was typed. A value the field reported and the parent hands back late leaves the
 * keys typed since in place; a parent that has not answered
 * [com.mikepenz.uisdk.components.common.LocalOwnerAnswerTimeout] (500 ms) after the last key has refused, and gets its
 * value back into the field. Otherwise [defaultValue] seeds it. [filter] may rewrite typed text.
 */
@Composable
public fun rememberTextEntry(
    value: String?,
    defaultValue: String,
    onValueChange: ((String, ChangeDetails<InputReason>) -> Unit)?,
    filter: ((String) -> String)? = null,
): TextEntry = rememberObservedTextEntry(value, defaultValue, onValueChange, filter)

/**
 * [rememberTextEntry] for the components: changes are observed under [key] (`value`, or `query` for a search box), with
 * [redacted] text withheld (passwords).
 */
@Composable
internal fun rememberObservedTextEntry(
    value: String?,
    defaultValue: String,
    onValueChange: ((String, ChangeDetails<InputReason>) -> Unit)?,
    filter: ((String) -> String)? = null,
    key: String = "value",
    redacted: Boolean = false,
): TextEntry {
    val reporter = rememberChangeReporter(redacted)
    val latestKey by rememberUpdatedState(key)
    val state = rememberTextFieldState(value ?: defaultValue)
    val latestValue by rememberUpdatedState(value)
    val latestChange by rememberUpdatedState(onValueChange)
    val latestFilter by rememberUpdatedState(filter)
    val echo = remember(state) { ControlledEcho<String>() }
    val guard = remember { BooleanArray(1) }
    val holder = remember { arrayOfNulls<TextEntry>(1) }
    val transformation = remember(state) {
        InputTransformation {
            if (guard[0]) return@InputTransformation
            val raw = asCharSequence().toString()
            val old = originalText.toString()
            if (raw == old) return@InputTransformation
            val filtered = latestFilter?.invoke(raw) ?: raw
            if (filtered != raw) replace(0, length, filtered)
            val details = ChangeDetails(InputReason.InputChange, ChangeSource.Keyboard)
            latestChange?.invoke(filtered, details)
            if (details.canceled) {
                revertAllChanges()
            } else {
                echo.report(filtered)
                holder[0]?.let { it.observe(filtered, old, details) }
            }
        }
    }
    val entry = remember(state) {
        TextEntry(state, transformation, reporter = reporter, write = { text, reason ->
            if (state.text.toString() == text) {
                false
            } else {
                val details = ChangeDetails(reason, ChangeSource.Programmatic)
                val previous = state.text.toString()
                latestChange?.invoke(text, details)
                if (details.canceled) {
                    false
                } else {
                    guard[0] = true
                    try {
                        state.setTextAndPlaceCursorAtEnd(text)
                    } finally {
                        guard[0] = false
                    }
                    echo.report(text)
                    holder[0]?.let { it.observe(text, previous, details) }
                    true
                }
            }
        })
    }
    holder[0] = entry
    entry.observe = { next, previous, details ->
        reporter.reportRequest(next, previous, details, current = { state.text.toString() }, key = latestKey, apply = { entry.set(it) })
    }
    entry.controlled = value != null
    if (value == null) echo.release()
    // Right after the composition that read it: a later effect would find keys typed meanwhile and write over them.
    SideEffect {
        if (value != null && echo.takes(value, state.text.toString(), restore = false)) setProgrammatic(state, guard, value)
    }
    echo.Settle { owner -> if (state.text.toString() != owner) setProgrammatic(state, guard, owner) }
    return entry
}

private fun setProgrammatic(state: TextFieldState, guard: BooleanArray, text: String) {
    guard[0] = true
    try {
        state.setTextAndPlaceCursorAtEnd(text)
    } finally {
        guard[0] = false
    }
}
