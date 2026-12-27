package com.mikepenz.uisdk.core.date

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason

/** Smallest unit a [DateInputMachine] edits. */
public enum class DateGranularity { Day, Hour, Minute, Second }

/** 12-hour (with AM/PM segment) or 24-hour clock. */
public enum class HourCycle { H12, H24 }

/** Kind of a [DateSegment]. */
public enum class DateSegmentType { Year, Month, Day, Hour, Minute, Second, DayPeriod, Literal }

/** A date with an optional time of day; the value of a [DateInputMachine]. */
public data class DateTimeValue(val date: IsoDate, val hour: Int = 0, val minute: Int = 0, val second: Int = 0) {
    init {
        require(hour in 0..23 && minute in 0..59 && second in 0..59) { "invalid time" }
    }
}

/**
 * One editable (or literal) part of a segmented date field: [text] to display, the numeric [value] (`null` when
 * empty; for the day period 0 = AM, 1 = PM), its [min]/[max] and an accessible [label].
 */
public data class DateSegment(
    val type: DateSegmentType,
    val text: String,
    val value: Int?,
    val min: Int,
    val max: Int,
    val editable: Boolean,
    val label: String,
)

/** Why a [DateInputMachine] value changed. */
public enum class DateInputReason : ChangeReason {
    InputChange,
    StepKey,
    Paste,
    Reset,
    Restore,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Keys a segment handles. */
public enum class DateInputKey { ArrowUp, ArrowDown, PageUp, PageDown, Home, End, ArrowLeft, ArrowRight, Backspace, Delete }

/**
 * Pure model of Date Input / Time Input: a row of spinbutton-like segments (year, month, day [, hour, minute, second,
 * AM/PM]) in the order of a [DatePattern].
 *
 * Typing: digits fill the focused segment and advance when it cannot take another digit; a separator (`/ . - : ,`, space
 * or one of the [pattern]'s) moves on from a filled segment and is swallowed right after an automatic advance, so typing
 * `10/16/2026` works whether or not segments advance on their own; arrows step with wrap, Page
 * keys step bigger, Home/End jump to min/max, Backspace/Delete clear (one digit at a time while typing), `A`/`P` set the
 * day period, ArrowLeft/Right move between segments. The composed [value] is `null` until every segment is filled
 * with a date that exists; [invalid] flags nonexistent dates and dates outside `[min, max]` or unavailable.
 */
public class DateInputMachine internal constructor(
    public val pattern: DatePattern = DatePattern.MonthDayYear,
    public val granularity: DateGranularity = DateGranularity.Day,
    public val hourCycle: HourCycle = HourCycle.H24,
    public val min: IsoDate? = null,
    public val max: IsoDate? = null,
    public val unavailable: DateMatcher? = null,
    public val names: DateNames = DateNames.English,
    /** Seeds empty segments when stepped for the first time; also the reference for pasted text. */
    public val today: IsoDate = IsoDate(2000, 1, 1),
    initialValue: DateTimeValue? = null,
    public val disabled: Boolean = false,
    public val readOnly: Boolean = false,
    private val onValueChange: (DateTimeValue?, ChangeDetails<DateInputReason>) -> Unit = { _, _ -> },
) {
    private var fields: Map<DateSegmentType, Int?> = emptyMap()
    private var buffers: Map<DateSegmentType, String> = emptyMap()
    private var lastValue: DateTimeValue? = null

    /** Set while the last typed character already moved focus on, so a separator typed next is swallowed. */
    private var movedOn: Boolean = false

    /** Index (into [segments]) of the focused segment; always an editable one. */
    public var focusedIndex: Int = 0
        private set

    private val interactive: Boolean get() = !disabled && !readOnly

    private val typesInOrder: List<DateSegmentType> = buildTypes()

    private fun buildTypes(): List<DateSegmentType> {
        val list = ArrayList<DateSegmentType>()
        for (f in pattern.fields) {
            list += when (f) {
                DateField.Year -> DateSegmentType.Year
                DateField.Month -> DateSegmentType.Month
                DateField.Day -> DateSegmentType.Day
            }
        }
        if (granularity >= DateGranularity.Hour) list += DateSegmentType.Hour
        if (granularity >= DateGranularity.Minute) list += DateSegmentType.Minute
        if (granularity >= DateGranularity.Second) list += DateSegmentType.Second
        if (granularity >= DateGranularity.Hour && hourCycle == HourCycle.H12) list += DateSegmentType.DayPeriod
        return list
    }

    init {
        applyValue(initialValue)
        lastValue = value
        focusedIndex = segments.indexOfFirst { it.editable }
    }

    private fun get(type: DateSegmentType): Int? = fields[type]

    private fun dayMax(): Int {
        val m = get(DateSegmentType.Month)
        val y = get(DateSegmentType.Year)
        return when {
            m == null -> 31
            y == null || y < 1 -> daysInMonth(2000, m)
            else -> daysInMonth(y, m)
        }
    }

    private fun minValue(type: DateSegmentType): Int = when (type) {
        DateSegmentType.Year -> 1
        DateSegmentType.Month, DateSegmentType.Day -> 1
        DateSegmentType.Hour -> if (hourCycle == HourCycle.H12) 1 else 0
        else -> 0
    }

    private fun maxValue(type: DateSegmentType): Int = when (type) {
        DateSegmentType.Year -> 9999
        DateSegmentType.Month -> 12
        DateSegmentType.Day -> dayMax()
        DateSegmentType.Hour -> if (hourCycle == HourCycle.H12) 12 else 23
        DateSegmentType.Minute, DateSegmentType.Second -> 59
        DateSegmentType.DayPeriod -> 1
        DateSegmentType.Literal -> 0
    }

    private fun label(type: DateSegmentType): String = when (type) {
        DateSegmentType.Year -> "year"
        DateSegmentType.Month -> "month"
        DateSegmentType.Day -> "day"
        DateSegmentType.Hour -> "hour"
        DateSegmentType.Minute -> "minute"
        DateSegmentType.Second -> "second"
        DateSegmentType.DayPeriod -> "AM/PM"
        DateSegmentType.Literal -> ""
    }

    private fun placeholderText(type: DateSegmentType): String = when (type) {
        DateSegmentType.Year -> "yyyy"
        DateSegmentType.Month -> "mm"
        DateSegmentType.Day -> "dd"
        DateSegmentType.Hour -> "––"
        DateSegmentType.Minute, DateSegmentType.Second -> "––"
        DateSegmentType.DayPeriod -> "––"
        DateSegmentType.Literal -> ""
    }

    private fun textOf(type: DateSegmentType): String {
        val value = get(type)
        val buffer = buffers[type].orEmpty()
        return when {
            type == DateSegmentType.DayPeriod -> value?.let { if (it == 0) "AM" else "PM" } ?: placeholderText(type)
            buffer.isNotEmpty() && type == DateSegmentType.Year -> buffer
            value == null -> if (buffer.isNotEmpty()) buffer.padStart(2, '0') else placeholderText(type)
            type == DateSegmentType.Year -> value.toString().padStart(4, '0')
            else -> value.toString().padStart(2, '0')
        }
    }

    /** All segments in display order, including literal separators. */
    public val segments: List<DateSegment>
        get() {
            val out = ArrayList<DateSegment>()
            fun literal(text: String) = out.add(DateSegment(DateSegmentType.Literal, text, null, 0, 0, false, ""))
            for ((i, type) in typesInOrder.withIndex()) {
                if (i > 0) {
                    val prev = typesInOrder[i - 1]
                    val dateToDate = i < 3
                    val separator = when {
                        dateToDate -> pattern.separator
                        type == DateSegmentType.DayPeriod -> " "
                        prev == DateSegmentType.Day || prev == DateSegmentType.Month || prev == DateSegmentType.Year -> ", "
                        else -> ":"
                    }
                    literal(separator)
                }
                out.add(DateSegment(type, textOf(type), get(type), minValue(type), maxValue(type), true, label(type)))
            }
            return out
        }

    private fun hour24(): Int? {
        val h = get(DateSegmentType.Hour) ?: return null
        if (hourCycle == HourCycle.H24) return h
        val period = get(DateSegmentType.DayPeriod) ?: return null
        return h % 12 + 12 * period
    }

    /** The composed value, `null` while incomplete or when the date does not exist. */
    public val value: DateTimeValue?
        get() {
            val date = dateOrNull() ?: return null
            if (granularity == DateGranularity.Day) return DateTimeValue(date)
            val hour = hour24() ?: return null
            val minute = if (granularity >= DateGranularity.Minute) get(DateSegmentType.Minute) ?: return null else 0
            val second = if (granularity >= DateGranularity.Second) get(DateSegmentType.Second) ?: return null else 0
            return DateTimeValue(date, hour, minute, second)
        }

    private fun dateOrNull(): IsoDate? {
        val y = get(DateSegmentType.Year) ?: return null
        if (buffers[DateSegmentType.Year].orEmpty().isNotEmpty()) return null
        val m = get(DateSegmentType.Month) ?: return null
        val d = get(DateSegmentType.Day) ?: return null
        return if (y < 1) null else isoDate(y, m, d)
    }

    /** All date segments filled, but forming no existing date, or outside `[min, max]`, or unavailable. */
    public val invalid: Boolean
        get() {
            val y = get(DateSegmentType.Year)
            val m = get(DateSegmentType.Month)
            val d = get(DateSegmentType.Day)
            if (buffers[DateSegmentType.Year].orEmpty().isNotEmpty()) return false
            if (y != null && m != null && d != null && dateOrNull() == null) return true
            val date = dateOrNull() ?: return false
            return (min != null && date < min) || (max != null && date > max) || unavailable?.matches(date) == true
        }

    /** True when no segment holds a value. */
    public val empty: Boolean get() = typesInOrder.all { get(it) == null }

    private fun snapshot(): Pair<Map<DateSegmentType, Int?>, Map<DateSegmentType, String>> = fields to buffers

    private fun finish(
        before: Pair<Map<DateSegmentType, Int?>, Map<DateSegmentType, String>>,
        reason: DateInputReason,
        source: ChangeSource,
    ): Boolean {
        val now = value
        if (now != lastValue) {
            val details = ChangeDetails(reason, source)
            onValueChange(now, details)
            if (details.canceled) {
                fields = before.first
                buffers = before.second
                return false
            }
            lastValue = now
        }
        return fields != before.first || buffers != before.second
    }

    private fun put(type: DateSegmentType, v: Int?, buffer: String = "") {
        fields = fields + (type to v)
        buffers = buffers + (type to buffer)
    }

    /** ui-sdk keeps the day inside the month: Jan 31 moved to February shows 28. A year counts once it is whole. */
    private fun keepDayInMonth(changed: DateSegmentType) {
        if (changed != DateSegmentType.Month && changed != DateSegmentType.Year) return
        if (buffers[DateSegmentType.Year].orEmpty().isNotEmpty()) return
        val day = get(DateSegmentType.Day) ?: return
        if (day > dayMax()) put(DateSegmentType.Day, dayMax())
    }

    private fun applyValue(v: DateTimeValue?) {
        val map = LinkedHashMap<DateSegmentType, Int?>()
        buffers = emptyMap()
        for (t in typesInOrder) map[t] = null
        if (v != null) {
            map[DateSegmentType.Year] = v.date.year
            map[DateSegmentType.Month] = v.date.month
            map[DateSegmentType.Day] = v.date.day
            if (granularity >= DateGranularity.Hour) {
                if (hourCycle == HourCycle.H12) {
                    map[DateSegmentType.Hour] = if (v.hour % 12 == 0) 12 else v.hour % 12
                    map[DateSegmentType.DayPeriod] = if (v.hour >= 12) 1 else 0
                } else {
                    map[DateSegmentType.Hour] = v.hour
                }
            }
            if (granularity >= DateGranularity.Minute) map[DateSegmentType.Minute] = v.minute
            if (granularity >= DateGranularity.Second) map[DateSegmentType.Second] = v.second
        }
        fields = map
    }

    /** Index of the editable segment of [type], or -1. */
    public fun indexOf(type: DateSegmentType): Int = segments.indexOfFirst { it.type == type }

    /** Focuses the editable segment at [index] (ignored for literals). */
    public fun focusSegment(index: Int) {
        if (segments.getOrNull(index)?.editable != true) return
        if (index != focusedIndex) movedOn = false
        focusedIndex = index
    }

    /** Moves focus to the next ([delta] 1) or previous (-1) editable segment; returns whether it moved. */
    public fun moveFocus(delta: Int): Boolean {
        movedOn = false
        val list = segments
        var i = focusedIndex + delta
        while (i in list.indices) {
            if (list[i].editable) {
                focusedIndex = i
                return true
            }
            i += delta
        }
        return false
    }

    /**
     * Types [char] into segment [type] (default: the focused one). Digits fill and may advance; `a`/`p` set AM/PM; a
     * separator moves to the next segment (see the class docs). Returns `true` when the character was accepted; check [focusedIndex] for auto-advance.
     */
    public fun type(char: Char, type: DateSegmentType = segments[focusedIndex].type): Boolean {
        if (!interactive || type == DateSegmentType.Literal || type !in typesInOrder) return false
        if (isSeparator(char)) {
            typeSeparator(type)
            return true
        }
        val before = snapshot()
        if (type == DateSegmentType.DayPeriod) {
            val period = when (char.lowercaseChar()) {
                'a' -> 0
                'p' -> 1
                else -> return false
            }
            put(type, period)
            finish(before, DateInputReason.InputChange, ChangeSource.Keyboard)
            return true
        }
        if (char !in '0'..'9') return false
        val digit = char - '0'
        if (type == DateSegmentType.Year) {
            var buffer = buffers[type].orEmpty() + char
            if (buffer.length > 4) buffer = char.toString()
            val v = buffer.toInt()
            put(type, v.takeIf { it >= 1 }, if (buffer.length < 4) buffer else "")
            finish(before, DateInputReason.InputChange, ChangeSource.Keyboard)
            movedOn = buffer.length == 4 && moveFocus(1)
            return true
        }
        val max = maxValue(type)
        var buffer = buffers[type].orEmpty() + char
        var v = buffer.toInt()
        if (buffer.length > 2 || v > max) {
            buffer = char.toString()
            v = digit
        }
        val complete = buffer.length == 2 || v * 10 > max
        val valid = v >= minValue(type) && v <= max
        put(type, if (valid) v else null, if (complete) "" else buffer)
        keepDayInMonth(type)
        finish(before, DateInputReason.InputChange, ChangeSource.Keyboard)
        movedOn = complete && valid && moveFocus(1)
        return true
    }

    private fun isSeparator(char: Char): Boolean =
        !char.isLetterOrDigit() && (char in SEPARATORS || char in pattern.separator)

    private fun typeSeparator(type: DateSegmentType) {
        if (movedOn || get(type) == null) return
        // A year keeps its partial digits (the value stays incomplete until it has four).
        if (type != DateSegmentType.Year) buffers = buffers + (type to "")
        focusSegment(indexOf(type))
        movedOn = moveFocus(1)
    }

    private fun placeholderFor(type: DateSegmentType): Int = when (type) {
        DateSegmentType.Year -> today.year
        DateSegmentType.Month -> today.month
        DateSegmentType.Day -> kotlin.math.min(today.day, dayMax())
        DateSegmentType.Hour -> if (hourCycle == HourCycle.H12) 12 else 0
        else -> 0
    }

    private fun stepSize(type: DateSegmentType, page: Boolean): Int = if (!page) 1 else when (type) {
        DateSegmentType.Year -> 10
        DateSegmentType.Month -> 3
        DateSegmentType.Day -> 7
        DateSegmentType.Hour -> 3
        DateSegmentType.Minute, DateSegmentType.Second -> 15
        else -> 1
    }

    private fun stepSegment(type: DateSegmentType, delta: Int): Boolean {
        val current = get(type)
        val next = when {
            current == null -> placeholderFor(type)
            type == DateSegmentType.DayPeriod -> 1 - current
            type == DateSegmentType.Year -> (current + delta).coerceIn(1, 9999)
            else -> {
                val lo = minValue(type)
                val size = maxValue(type) - lo + 1
                lo + (current - lo + delta).mod(size)
            }
        }
        put(type, next)
        return true
    }

    /** Handles a key on segment [type] (default: the focused one). Returns whether it was handled (consume it). */
    public fun onKey(key: DateInputKey, type: DateSegmentType = segments[focusedIndex].type): Boolean {
        movedOn = false
        when (key) {
            DateInputKey.ArrowLeft -> return moveFocus(-1) || true
            DateInputKey.ArrowRight -> return moveFocus(1) || true
            else -> Unit
        }
        if (!interactive || type == DateSegmentType.Literal || type !in typesInOrder) return true
        val before = snapshot()
        val reason: DateInputReason
        when (key) {
            DateInputKey.ArrowUp -> {
                stepSegment(type, stepSize(type, false))
                reason = DateInputReason.StepKey
            }
            DateInputKey.ArrowDown -> {
                stepSegment(type, -stepSize(type, false))
                reason = DateInputReason.StepKey
            }
            DateInputKey.PageUp -> {
                stepSegment(type, stepSize(type, true))
                reason = DateInputReason.StepKey
            }
            DateInputKey.PageDown -> {
                stepSegment(type, -stepSize(type, true))
                reason = DateInputReason.StepKey
            }
            DateInputKey.Home -> {
                put(type, minValue(type))
                reason = DateInputReason.StepKey
            }
            DateInputKey.End -> {
                put(type, maxValue(type))
                reason = DateInputReason.StepKey
            }
            DateInputKey.Backspace, DateInputKey.Delete -> {
                val buffer = buffers[type].orEmpty()
                if (buffer.length > 1) {
                    val rest = buffer.dropLast(1)
                    put(type, rest.toInt().takeIf { it >= minValue(type) && it <= maxValue(type) }, rest)
                } else {
                    put(type, null)
                }
                reason = DateInputReason.InputChange
            }
            DateInputKey.ArrowLeft, DateInputKey.ArrowRight -> return true
        }
        keepDayInMonth(type)
        finish(before, reason, ChangeSource.Keyboard)
        return true
    }

    /** Sets the whole value (`null` clears). Returns whether anything changed. */
    public fun setValue(newValue: DateTimeValue?, reason: DateInputReason = DateInputReason.Imperative): Boolean {
        if (!interactive && reason == DateInputReason.Imperative) return false
        movedOn = false
        val before = snapshot()
        applyValue(newValue)
        return finish(before, reason, ChangeSource.Programmatic)
    }

    /** Form reset to [default]. */
    public fun reset(default: DateTimeValue?): Boolean = setValue(default, DateInputReason.Reset)

    /** Browser restore. */
    public fun restore(restored: DateTimeValue?): Boolean = setValue(restored, DateInputReason.Restore)

    /** Pasted [text] read with [pattern] and [names]; invalid text is ignored. Returns whether the value changed. */
    public fun paste(text: String): Boolean {
        if (!interactive) return false
        val date = parseDate(text, pattern, names, today) ?: return false
        val current = value
        val next = DateTimeValue(date, current?.hour ?: 0, current?.minute ?: 0, current?.second ?: 0)
        val before = snapshot()
        movedOn = false
        applyValue(next)
        return finish(before, DateInputReason.Paste, ChangeSource.Keyboard)
    }

    /** Clears every segment (Backspace on the whole field). */
    public fun clear(): Boolean = setValue(null, DateInputReason.Imperative)
}

private const val SEPARATORS: String = "/.-:, "

/** A new [DateInputMachine]; the parameters are those it documents. */
public fun createDateInput(
    pattern: DatePattern = DatePattern.MonthDayYear,
    granularity: DateGranularity = DateGranularity.Day,
    hourCycle: HourCycle = HourCycle.H24,
    min: IsoDate? = null,
    max: IsoDate? = null,
    unavailable: DateMatcher? = null,
    names: DateNames = DateNames.English,
    today: IsoDate = IsoDate(2000, 1, 1),
    initialValue: DateTimeValue? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    onValueChange: (DateTimeValue?, ChangeDetails<DateInputReason>) -> Unit = { _, _ -> },
): DateInputMachine = DateInputMachine(pattern, granularity, hourCycle, min, max, unavailable, names, today, initialValue, disabled, readOnly, onValueChange)
