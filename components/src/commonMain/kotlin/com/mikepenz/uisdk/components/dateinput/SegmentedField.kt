package com.mikepenz.uisdk.components.dateinput

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.requestFocus
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ControlledEcho
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.reportRequest
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.ClipboardAccess
import com.mikepenz.uisdk.components.field.LocalFieldContext
import com.mikepenz.uisdk.components.field.labelledBy
import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.Revision
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.toKeyChord
import com.mikepenz.uisdk.compose.keys.typedCodePoint
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.date.DateGranularity
import com.mikepenz.uisdk.core.date.DateInputKey
import com.mikepenz.uisdk.core.date.DateInputMachine
import com.mikepenz.uisdk.core.date.DateInputReason
import com.mikepenz.uisdk.core.date.DateSegment
import com.mikepenz.uisdk.core.date.DateSegmentType
import com.mikepenz.uisdk.core.date.DateTimeValue
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.interaction.InteractionEvent
import com.mikepenz.uisdk.core.interaction.InteractionState

/** State of one segment of a [com.mikepenz.uisdk.components.dateinput.DateInput] / `TimeInput`. */
public data class DateInputSegmentState(
    /** The core segment: `type`, `text`, `value`, `min`, `max`, `editable`, `label`. */
    val segment: DateSegment,
    /** Position in the segment list of the field's state (focus order). */
    val index: Int,
    val focused: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val invalid: Boolean,
    val interaction: InteractionState,
    /** The field needs a value (`data-required`). */
    val required: Boolean = false,
) {
    /** An editable segment without a value (`data-empty`). */
    val empty: Boolean get() = segment.editable && segment.value == null
}

/** Formats [this] for [granularity]: `2026-11-02`, `2026-11-02T14`, `...T14:30`, `...T14:30:15`. */
public fun DateTimeValue.format(granularity: DateGranularity): String {
    val d = date.toString()
    return when (granularity) {
        DateGranularity.Day -> d
        DateGranularity.Hour -> "${d}T${two(hour)}"
        DateGranularity.Minute -> "${d}T${two(hour)}:${two(minute)}"
        DateGranularity.Second -> "${d}T${two(hour)}:${two(minute)}:${two(second)}"
    }
}

/** Reads `YYYY-MM-DD` optionally followed by `Thh[:mm[:ss]]`; `null` when malformed. */
internal fun parseDateTime(text: String?): DateTimeValue? {
    if (text == null) return null
    val parts = text.split('T')
    val date = IsoDate.parse(parts[0]) ?: return null
    if (parts.size == 1) return DateTimeValue(date)
    return parseTime(parts[1])?.let { DateTimeValue(date, it.hour, it.minute, it.second) }
}

/** Reads `hh[:mm[:ss]]`; the date part of the result is a placeholder. */
internal fun parseTime(text: String?): DateTimeValue? {
    if (text == null) return null
    val t = text.split(':').map { it.toIntOrNull() ?: return null }
    if (t.isEmpty() || t.size > 3) return null
    val h = t[0]
    val m = t.getOrElse(1) { 0 }
    val s = t.getOrElse(2) { 0 }
    if (h !in 0..23 || m !in 0..59 || s !in 0..59) return null
    return DateTimeValue(PLACEHOLDER_DATE, h, m, s)
}

private const val MAX_DIGITS = 4

/** Sets a segmented field to what an agent wrote; empty text clears it. */
internal fun SegmentedRuntime.agentSet(values: List<String>, shape: String, parse: (String?) -> DateTimeValue?): String? {
    val text = values.singleOrNull()?.trim() ?: return "takes one value as $shape"
    val next = if (text.isEmpty()) null else parse(text) ?: return "takes a value as $shape"
    if (next == core.value) return null
    return if (setImperative(next)) null else "refused"
}

/** Fixed date behind a time-only field (not shown, never edited). */
internal val PLACEHOLDER_DATE: IsoDate = IsoDate(2000, 1, 1)

private fun two(n: Int): String = n.toString().padStart(2, '0')

/** Segment index a submission focuses when a required value is missing: the first editable one. */
internal fun SegmentedRuntime.focusFirstSegment() {
    val index = core.segments.withIndex().indexOfFirst { it.index >= firstVisible && it.value.editable }
    if (index >= 0) focus(index)
}

/** Shared runtime of the segmented fields: the core state, focus requesters and the change plumbing. */
@Stable
internal class SegmentedRuntime(val timeOnly: Boolean) {
    val revision: Revision = Revision()
    lateinit var core: DateInputMachine
    var config: Any? = null
    var silent: Boolean = false
    var onChange: ((DateTimeValue?, ChangeDetails<DateInputReason>) -> Unit)? = null
    var focusedSegment: Int = -1

    /** Compared in the public text form: the owner hands back what it was given. */
    val echo: ControlledEcho<String?> = ControlledEcho()
    var reporter: ChangeReporter? = null

    /** The field's value as observers know it: the core has already moved on when it asks. */
    var observed: DateTimeValue? = null

    /** The public text of a value, and back. */
    var format: (DateTimeValue) -> String = { it.date.toString() }
    var parse: (String) -> DateTimeValue? = ::parseDateTime
    private val requesters: MutableMap<Int, FocusRequester> = HashMap()

    /**
     * Whether one input method field holds the focus for every segment. Moving on then changes no focus, so no new input
     * session starts and nothing typed meanwhile is lost.
     */
    var typing: Boolean = false
    val keyboard: FocusRequester = FocusRequester()
    private var keyboardFocused: Boolean = false

    /** Whether a complete value lies outside the field's time-of-day bounds. */
    var outOfRange: (DateTimeValue) -> Boolean = { false }

    /** Whether the field's value is invalid: the core rules plus [outOfRange]. */
    val invalid: Boolean get() = core.invalid || core.value?.let(outOfRange) == true

    /** The `invalid` the caller or the field marks the control with: shown, but no reason to block the form. */
    var marked: Boolean by mutableStateOf(false)

    /** Index of the first segment shown: 0 for dates, the first time segment for time-only fields. */
    val firstVisible: Int
        get() = if (timeOnly) core.segments.indexOfFirst { it.type == DateSegmentType.Hour }.coerceAtLeast(0) else 0

    /** Reason reported instead of the core's for the next change(s) (controller writes); `null` = the core's. */
    var reasonOverride: DateInputReason? = null

    /** Empties every visible editable segment (time fields keep their hidden placeholder date). */
    fun clearVisible() {
        for ((_, segment) in visibleSegments()) {
            if (segment.editable) repeat(MAX_DIGITS) { core.onKey(DateInputKey.Delete, segment.type) }
        }
    }

    /** Writes [value] without notifying `onValueChange` (controlled reconciliation). */
    fun setSilently(value: DateTimeValue?) {
        silent = true
        try {
            if (timeOnly) {
                if (value == null) clearVisible() else core.setValue(value.copy(date = PLACEHOLDER_DATE), DateInputReason.Restore)
            } else {
                core.setValue(value, DateInputReason.Restore)
            }
        } finally {
            silent = false
        }
    }

    /** Sets [value] reporting [reason] (controller writes, `Imperative` by default). */
    fun setImperative(value: DateTimeValue?, reason: DateInputReason = DateInputReason.Imperative): Boolean {
        reasonOverride = reason
        try {
            return mutate {
                if (timeOnly) {
                    if (value == null) {
                        val before = it.value
                        clearVisible()
                        before != it.value
                    } else {
                        it.setValue(value.copy(date = PLACEHOLDER_DATE), DateInputReason.Imperative)
                    }
                } else {
                    it.setValue(value, DateInputReason.Imperative)
                }
            }
        } finally {
            reasonOverride = null
        }
    }

    /** Forwards a core change to `onValueChange` (unless silenced), honouring [reasonOverride] and cancellation. */
    fun report(value: DateTimeValue?, details: ChangeDetails<DateInputReason>) {
        if (silent) return
        val mapped = reasonOverride?.let { ChangeDetails(it, details.source) } ?: details
        val previous = observed
        onChange?.invoke(value, mapped)
        if (mapped.canceled) {
            details.cancel()
            return
        }
        observed = value
        echo.report(value?.let(format))
        reporter?.reportRequest(value?.let(format), previous?.let(format), mapped, current = { core.value?.let(format) }, apply = { text ->
            setImperative(text?.let(parse), DateInputReason.Restore)
        })
    }

    /** Shows the owner's [value] (controlled). */
    fun sync(value: DateTimeValue?) {
        if (core.value == value) return
        setSilently(value)
        observed = core.value
        revision.bump()
    }

    fun requester(index: Int): FocusRequester = requesters.getOrPut(index) { FocusRequester() }

    fun <T> mutate(block: (DateInputMachine) -> T): T {
        val result = block(core)
        revision.bump()
        return result
    }

    fun focus(index: Int) {
        if (typing) {
            core.focusSegment(index)
            if (keyboardFocused) focusedSegment = index
            revision.bump()
        }
        try {
            (if (typing) keyboard else requester(index)).requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }

    /** Focus of the input method field: its segment is the one the core last focused. */
    fun onKeyboardFocus(focused: Boolean) {
        keyboardFocused = focused
        val first = visibleSegments().firstOrNull { it.second.editable }?.first ?: return
        if (focused) {
            if (core.focusedIndex < first) core.focusSegment(first)
            focusedSegment = core.focusedIndex
        } else if (focusedSegment >= 0) {
            focusedSegment = -1
            // Coming back starts at the first segment, as with a focus target per segment.
            core.focusSegment(first)
        }
        revision.bump()
    }

    /** Tab inside the input method field; `false` leaves the field. */
    private fun tab(delta: Int): Boolean {
        val editable = visibleSegments().filter { it.second.editable }.map { it.first }
        val next = editable.getOrNull(editable.indexOf(focusedSegment) + delta) ?: return false
        focus(next)
        return true
    }

    /** Keys reaching the input method field. */
    fun onKeyboardKey(event: KeyEvent, clipboard: ClipboardAccess, rtl: Boolean): Boolean {
        if (focusedSegment < 0) return false
        val plain = !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed
        if (event.key == Key.Tab && plain) return event.type == KeyEventType.KeyDown && tab(if (event.isShiftPressed) -1 else 1)
        return onKey(event, focusedSegment, clipboard, rtl)
    }

    fun visibleSegments(): List<Pair<Int, DateSegment>> =
        core.segments.withIndex().filter { it.index >= firstVisible }.map { it.index to it.value }

    /** Key handling of segment [index]; returns whether the event was handled. */
    fun onKey(event: KeyEvent, index: Int, clipboard: ClipboardAccess, rtl: Boolean): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        val segment = core.segments.getOrNull(index) ?: return false
        if (!segment.editable) return false
        val mod = event.isCtrlPressed || event.isMetaPressed
        if (mod && event.key == Key.V) {
            val text = clipboard.read() ?: return true
            mutate { it.paste(text) }
            return true
        }
        if (mod || event.isAltPressed) return false
        val key = when (event.key) {
            Key.DirectionUp -> DateInputKey.ArrowUp
            Key.DirectionDown -> DateInputKey.ArrowDown
            Key.PageUp -> DateInputKey.PageUp
            Key.PageDown -> DateInputKey.PageDown
            Key.MoveHome -> DateInputKey.Home
            Key.MoveEnd -> DateInputKey.End
            // Arrows follow the order on screen: a right-to-left row lays the segments out mirrored.
            Key.DirectionLeft -> if (rtl) DateInputKey.ArrowRight else DateInputKey.ArrowLeft
            Key.DirectionRight -> if (rtl) DateInputKey.ArrowLeft else DateInputKey.ArrowRight
            Key.Backspace -> DateInputKey.Backspace
            Key.Delete -> DateInputKey.Delete
            else -> null
        }
        if (key != null) return handleNavigationKey(key, index)
        // With Alt only what was typed counts: the chord names the key (Option+1 is `1`), and nothing was typed there.
        val typed = if (event.isAltPressed) event.typedCodePoint.toChar().takeIf { it > ' ' } else event.toKeyChord().key.singleOrNull()
        val ch = typed ?: separatorOf(event.key) ?: return false
        core.focusSegment(index)
        val accepted = mutate { it.type(ch, segment.type) }
        moveFocusToCore(index)
        return accepted
    }

    /**
     * One edit of the input method's field, as keys. The text is left as the keyboard made it: writing it back would
     * restart the input, and a key tapped meanwhile is lost.
     */
    fun onKeyboardEdit(before: CharSequence, after: CharSequence) {
        var kept = 0
        while (kept < before.length && kept < after.length && before[kept] == after[kept]) kept++
        // Clearing the whole field is one deletion, not one per character.
        val removed = if (after.isEmpty()) 1 else before.length - kept
        repeat(removed) {
            if (focusedSegment >= 0) {
                val _ = handleNavigationKey(DateInputKey.Backspace, focusedSegment)
            }
        }
        if (after.length > kept) typeCommitted(after.substring(kept))
    }

    /** Text an input method committed: a whole date pastes, anything else types on from the focused segment. */
    fun typeCommitted(text: String) {
        val index = focusedSegment
        if (index < 0) return
        core.focusSegment(index)
        // Digits alone are keys that arrived together, not a date to read.
        val paste = !timeOnly && text.length > 1 && text.any { !it.isDigit() }
        if (!paste || !mutate { it.paste(text) }) {
            for (ch in text) mutate { it.type(ch) }
        }
        moveFocusToCore(index)
    }

    /** What a key that moves or edits does at segment [index]; also a soft keyboard's Backspace. */
    fun handleNavigationKey(key: DateInputKey, index: Int): Boolean {
        val segment = core.segments[index]
        core.focusSegment(index)
        val wasEmpty = segment.value == null
        when (key) {
            DateInputKey.ArrowLeft -> {
                val moved = core.moveFocus(-1)
                if (moved && core.focusedIndex < firstVisible) core.focusSegment(index)
            }
            DateInputKey.ArrowRight -> core.moveFocus(1)
            else -> mutate { it.onKey(key, segment.type) }
        }
        if (key == DateInputKey.Backspace && wasEmpty) {
            if (core.moveFocus(-1) && core.focusedIndex < firstVisible) core.focusSegment(index)
        }
        revision.bump()
        moveFocusToCore(index)
        return true
    }

    /** The separator a punctuation key stands for when the platform reports no character. */
    private fun separatorOf(key: Key): Char? = when (key) {
        Key.Slash, Key.NumPadDivide -> '/'
        Key.Period, Key.NumPadDot -> '.'
        Key.Minus, Key.NumPadSubtract -> '-'
        Key.Comma -> ','
        Key.Semicolon -> ':'
        else -> null
    }

    private fun moveFocusToCore(from: Int) {
        val target = core.focusedIndex
        if (target != from) focus(target)
    }
}

/** One segment of a segmented field: a focusable spinbutton-like node (literals are plain text). */
@Composable
internal fun SegmentNode(
    runtime: SegmentedRuntime,
    index: Int,
    slot: String,
    disabled: Boolean,
    readOnly: Boolean,
    clipboard: ClipboardAccess,
    modifier: Modifier,
    required: Boolean = false,
    ime: Boolean = false,
    render: PartRender<DateInputSegmentState>? = null,
    content: @Composable (DateInputSegmentState) -> Unit,
) {
    runtime.revision.read()
    val segment = runtime.core.segments.getOrNull(index) ?: return
    val invalid = runtime.invalid || runtime.marked
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val interaction = rememberInteractionState(disabled = disabled)
    val position = index - runtime.firstVisible
    val info = DateInputSegmentState(segment, position, runtime.core.focusedIndex == index && runtime.focusedSegment == index, disabled, readOnly, invalid, interaction.value, required)
    if (!segment.editable) {
        PartElement(
            render = render,
            state = info,
            library = modifier,
            wiring = Modifier.uiSlot(slot).clearAndSetSemantics { uiSlot = slot },
            content = { content(info) },
        )
        return
    }
    val requester = remember(runtime, index) { runtime.requester(index) }
    val field = LocalFieldContext.current
    val firstEditable = runtime.core.segments.indexOfFirst { it.editable }
    val strings = LocalScreenReaderStrings.current
    val typing = ime && !disabled
    // The segment is not the focus target then, so it tells its own focus.
    if (typing) {
        DisposableEffect(interaction, info.focused) {
            if (info.focused) interaction.send(InteractionEvent.FocusGained(isTextInput = false))
            onDispose { if (info.focused) interaction.send(InteractionEvent.FocusLost) }
        }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val label = strings.dateSegment(segment.type)
    val labelModifier = if (index == firstEditable) Modifier.labelledBy(field?.labelTarget, disabled, name = false) else Modifier
    PartElement(
        render = render,
        state = info,
        library = modifier,
        wiring = Modifier
            .uiSlot(slot)
            .focusRequester(requester)
            .onFocusChanged {
                field?.focused = it.isFocused
                if (it.isFocused) {
                    runtime.focusedSegment = index
                    runtime.core.focusSegment(index)
                } else if (runtime.focusedSegment == index) {
                    runtime.focusedSegment = -1
                }
                runtime.revision.bump()
            }
            .then(labelModifier)
            .interactionTracking(interaction, focusable = !typing)
            .onPreviewKeyEvent { event -> !disabled && runtime.onKey(event, index, clipboard, rtl) }
            .pointerInput(runtime, index, disabled) {
                detectTapGestures {
                    if (!disabled) {
                        runtime.focus(index)
                        if (typing && !readOnly) keyboard?.show()
                    }
                }
            }
            .semantics {
                role = Role.ValuePicker
                contentDescription = label
                // The focus is the input method field's: the focused segment reports it as its own.
                if (typing) {
                    focused = info.focused
                    requestFocus {
                        runtime.focus(index)
                        true
                    }
                }
                stateDescription = segment.text
                val v = segment.value
                if (v != null) progressBarRangeInfo = ProgressBarRangeInfo(v.toFloat(), segment.min.toFloat()..segment.max.toFloat())
                if (invalid) error(strings.invalidValue)
                if (disabled) disabled()
            },
        content = { content(info) },
    )
}

/** What the input method's field holds before anything is typed, so that a soft keyboard has something to delete. */
private val KEYBOARD_PADDING = "\u200B".repeat(64)

/** The one field a soft keyboard types a segmented field into; it holds the focus for all segments. */
@Composable
internal fun SegmentKeyboard(runtime: SegmentedRuntime, slot: String, disabled: Boolean, readOnly: Boolean, clipboard: ClipboardAccess) {
    runtime.revision.read()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val field = LocalFieldContext.current
    val segment = runtime.core.segments.getOrNull(runtime.focusedSegment)
    val label = segment?.let { LocalScreenReaderStrings.current.dateSegment(it.type) }
    // A field that goes away while focused (disabled, say) reports no blur of its own.
    DisposableEffect(runtime) {
        onDispose {
            if (runtime.focusedSegment >= 0) field?.focused = false
            runtime.onKeyboardFocus(false)
        }
    }
    val transformation = remember(runtime) {
        InputTransformation {
            runtime.onKeyboardEdit(originalText, asCharSequence())
            // Refilled only when deletions have used it up: rewriting the text restarts the input.
            if (length < KEYBOARD_PADDING.length / 2) {
                replace(0, length, KEYBOARD_PADDING)
                placeCursorAtEnd()
            }
        }
    }
    BasicTextField(
        state = rememberTextFieldState(KEYBOARD_PADDING),
        modifier = Modifier
            .uiSlot(slot)
            .agentHidden()
            .labelledBy(field?.labelTarget, disabled, name = false)
            .focusRequester(runtime.keyboard)
            .onFocusChanged {
                field?.focused = it.isFocused
                runtime.onKeyboardFocus(it.isFocused)
            }
            .onPreviewKeyEvent { runtime.onKeyboardKey(it, clipboard, rtl) }
            .semantics { if (label != null) contentDescription = label }
            .size(1.dp)
            .alpha(0f),
        readOnly = readOnly,
        inputTransformation = transformation,
        // Letters only where AM/PM is picked: that keyboard shows up before a letter can be tapped.
        keyboardOptions = KeyboardOptions(
            keyboardType = if (segment?.type == DateSegmentType.DayPeriod) KeyboardType.Text else KeyboardType.Number,
            imeAction = ImeAction.Done,
            autoCorrectEnabled = false,
        ),
        lineLimits = TextFieldLineLimits.SingleLine,
    )
}

/** Reconciles [runtime] with this composition's configuration and controlled value; call once per composition. */
@Composable
internal fun SegmentedRuntime.configure(
    config: Any,
    value: Controlled<DateTimeValue?>?,
    defaultValue: DateTimeValue?,
    onChange: ((DateTimeValue?, ChangeDetails<DateInputReason>) -> Unit)?,
    create: (initial: DateTimeValue?) -> DateInputMachine,
) {
    this.onChange = onChange
    val controlled = value != null
    val current = value?.value
    if (this.config != config) {
        val initial = if (this.config != null) this.core.value else if (controlled) current else defaultValue
        this.core = create(initial)
        this.config = config
    }
    if (!controlled) {
        echo.release()
    } else if (echo.takes(current?.let(format), this.core.value?.let(format), restore = true)) {
        sync(current)
    }
    observed = this.core.value
    revision.read()
}
