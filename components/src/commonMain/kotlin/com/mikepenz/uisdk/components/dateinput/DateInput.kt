package com.mikepenz.uisdk.components.dateinput

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.components.calendar.resolveToday
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.platformSoftKeyboard
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.ClipboardAccess
import com.mikepenz.uisdk.components.controlsupport.rememberClipboardAccess
import com.mikepenz.uisdk.components.field.LocalFieldContext
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.date.DateGranularity
import com.mikepenz.uisdk.core.date.DateInputReason
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.DatePattern
import com.mikepenz.uisdk.core.date.DateSegment
import com.mikepenz.uisdk.core.date.DateSegmentType
import com.mikepenz.uisdk.core.date.DateTimeValue
import com.mikepenz.uisdk.core.date.HourCycle
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.createDateInput
import com.mikepenz.uisdk.core.date.datePattern
import com.mikepenz.uisdk.core.date.localeHourCycle

/** State of the [DateInput] root: the ISO [value] (`null` until complete), its [segments] and validity. */
public data class DateInputState(
    /** The date, `null` while incomplete. */
    val value: IsoDate?,
    /** The date with its time of day ([DateTimeInput]). */
    val dateTime: DateTimeValue?,
    val segments: List<DateSegment>,
    val invalid: Boolean,
    val empty: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
) {
    /** A [required] field without a whole value: the caller's submit must not go through. */
    val valueMissing: Boolean get() = required && value == null
}

/** Imperative API of a [DateInput] (ui-sdk `createDateInputController`). Write methods return `false` when refused. */
@Stable
public class DateInputApi internal constructor(private val runtime: SegmentedRuntime, private val granularity: DateGranularity) {
    /** The date, `null` while incomplete. */
    public val value: IsoDate? get() = runtime.core.value?.date

    /** The date with its time of day, `null` while incomplete. */
    public val dateTime: DateTimeValue? get() = runtime.core.value

    /** Sets the date (`null` clears), reporting [reason]; `false` when canceled or unchanged. */
    public fun setValue(value: IsoDate?, reason: DateInputReason = DateInputReason.Imperative): Boolean =
        runtime.setImperative(value?.let { DateTimeValue(it) }, reason)

    /** [setValue] with a time of day, for a [DateTimeInput]. */
    public fun setDateTime(value: DateTimeValue?, reason: DateInputReason = DateInputReason.Imperative): Boolean =
        runtime.setImperative(value, reason)

    /** Clears every segment. */
    public fun clear(reason: DateInputReason = DateInputReason.Imperative): Boolean = runtime.setImperative(null, reason)

    /** Pastes text read with the field's pattern (reason `Paste`). */
    public fun paste(text: String): Boolean = runtime.mutate { it.paste(text) }

    /** Focuses the segment of [type] (the first editable one by default). */
    public fun focus(type: DateSegmentType? = null) {
        val index = if (type == null) runtime.core.segments.indexOfFirst { it.editable } else runtime.core.indexOf(type)
        if (index >= 0) runtime.focus(index)
    }
}

/** Creates the controller handed to a [DateInput]. */
@Composable
public fun rememberDateInputController(): Controller<DateInputApi> = rememberController()

/** Whether a [DateInput] is a part of a date picker, which declares the named actions itself. */
internal val LocalDateInputPart = staticCompositionLocalOf { false }

/** Parts of a [DateInput]. */
@UiPartScope
public class DateInputScope internal constructor(
    /** The imperative API of this input, the one its `controller` gets. */
    public val api: DateInputApi,
    private val runtime: SegmentedRuntime,
    private val disabled: Boolean,
    private val readOnly: Boolean,
    private val clipboard: ClipboardAccess,
    private val required: Boolean = false,
    private val ime: Boolean = false,
) {
    /**
     * `DateInputSegment` number [index] of [DateInputState.segments]: an editable spinbutton (year, month, day, hour,
     * minute, second, AM/PM) or a literal separator. Digits fill and advance, a separator (`/`, `.`, `-`, `:`) moves
     * on, Up/Down step with wrap, Page keys step
     * further, Home/End jump, Left/Right move between segments (in screen order), Backspace/Delete clear, `A`/`P` pick AM/PM, Ctrl/Cmd+V pastes.
     */
    @Composable
    public fun DateInputSegment(
        index: Int,
        modifier: Modifier = Modifier,
        render: PartRender<DateInputSegmentState>? = null,
        content: @Composable (DateInputSegmentState) -> Unit,
    ) {
        SegmentNode(runtime, index, "date-input-segment", disabled, readOnly, clipboard, modifier, required, ime, render, content)
    }

    /**
     * Every segment of the field in a row, as one block: a [DateInputSegment] per entry of [DateInputState.segments].
     * [segmentModifier] goes on each segment and [content] draws its inside, by default its text.
     */
    @Composable
    public fun DateInputSegments(
        modifier: Modifier = Modifier,
        segmentModifier: Modifier = Modifier,
        content: @Composable (DateInputSegmentState) -> Unit = { BasicText(it.segment.text) },
    ) {
        runtime.revision.read()
        Row(modifier) {
            repeat(runtime.core.segments.size) { index -> DateInputSegment(index, segmentModifier, content = content) }
        }
    }
}

private data class DateConfig(
    val pattern: DatePattern,
    val granularity: DateGranularity,
    val hourCycle: HourCycle,
    val min: IsoDate?,
    val max: IsoDate?,
    val unavailable: DateMatcher?,
    val names: DateNames,
    val today: IsoDate,
    val disabled: Boolean,
    val readOnly: Boolean,
)

/**
 * ui-sdk `DateInput`: a segmented date field. [value] is an [IsoDate]; `Controlled(null)` is an empty field (see
 * [Controlled]). [onValueChange] reports a whole value, or `null` when a segment is erased
 * (callback first, cancelable) with a [DateInputReason].
 *
 * The segment order follows [pattern] (or the [locale]'s numeric pattern). [today] seeds an empty segment when it is
 * stepped; it defaults to the current date on the platform clock in [timeZone] (an IANA id; `null` is the system time
 * zone), read once when first composed. [min] and [max] bound the date. For a time of day use [DateTimeInput].
 *
 * Inside a `Form` it submits the ISO text (`""` while incomplete) under [name] or the `Field`'s name; a reset returns to
 * [defaultValue] (reason `Reset`), a restore writes saved text back (reason `Restore`), and [required] blocks a
 * submission until the value is complete.
 *
 * The root and every part that emits an element take a `render` that draws it with an element of the app (see
 * [PartRender]), and the part scope carries the
 * [DateInputApi] of this instance as `api`, for parts the app writes on it.
 *
 * For agents the root declares the named actions `setValue(value)` (`YYYY-MM-DD`, with `THH:mm` where the granularity has a time) and `clear`,
 * off until the app's policy lists them (`date-input.setValue`). They are refused while it is disabled or read-only, and
 * `setValue` also for a value finer than the granularity, outside [min]..[max] or on an [unavailable] date.
 * Changes report [DateInputReason.Imperative] and `ChangeSource.Agent`. The input of a date picker declares none.
 *
 * @param ime adds one invisible text field, so a soft keyboard (number pad; letters on AM/PM) can type. On by default
 *   on Android and iOS. That field then holds the focus for all segments: a segment reports the focus in its state and
 *   semantics but is no focus target, so `onFocusChanged` on its `modifier` stays silent. A `render` of the root has to
 *   call `content`.
 */
@Composable
public fun DateInput(
    modifier: Modifier = Modifier,
    value: Controlled<IsoDate?>? = null,
    defaultValue: IsoDate? = null,
    onValueChange: ((IsoDate?, ChangeDetails<DateInputReason>) -> Unit)? = null,
    hourCycle: HourCycle? = null,
    locale: String? = null,
    pattern: DatePattern = if (locale != null) datePattern(locale) else DatePattern.MonthDayYear,
    min: IsoDate? = null,
    max: IsoDate? = null,
    unavailable: DateMatcher? = null,
    names: DateNames = DateNames.English,
    today: IsoDate? = null,
    timeZone: String? = null,
    ime: Boolean = platformSoftKeyboard,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<DateInputApi>? = null,
    name: String? = null,
    render: PartRender<DateInputState>? = null,
    content: @Composable DateInputScope.(DateInputState) -> Unit,
) {
    DateInputRoot(
        modifier = modifier,
        value = value?.let { Controlled(it.value?.let { date -> DateTimeValue(date) }) },
        defaultValue = defaultValue?.let { DateTimeValue(it) },
        onValueChange = onValueChange?.let { callback -> { next, details -> callback(next?.date, details) } },
        granularity = DateGranularity.Day,
        hourCycle = hourCycle,
        locale = locale,
        pattern = pattern,
        min = min?.let { DateTimeValue(it) },
        max = max?.let { DateTimeValue(it) },
        unavailable = unavailable,
        names = names,
        today = today,
        timeZone = timeZone,
        disabled = disabled,
        readOnly = readOnly,
        required = required,
        invalid = invalid,
        controller = controller,
        name = name,
        ime = ime,
        render = render,
        content = content,
    )
}

/**
 * [DateInput] with a time of day: the value is a [DateTimeValue] and [granularity] is the smallest segment. [min] and
 * [max] bound the date and the time. [hourCycle] picks 12-hour (with an AM/PM segment) or 24-hour display and defaults
 * to the [locale]'s clock (24-hour without one). Everything else is as in [DateInput].
 */
@Composable
public fun DateTimeInput(
    modifier: Modifier = Modifier,
    value: Controlled<DateTimeValue?>? = null,
    defaultValue: DateTimeValue? = null,
    onValueChange: ((DateTimeValue?, ChangeDetails<DateInputReason>) -> Unit)? = null,
    granularity: DateGranularity = DateGranularity.Minute,
    hourCycle: HourCycle? = null,
    locale: String? = null,
    pattern: DatePattern = if (locale != null) datePattern(locale) else DatePattern.MonthDayYear,
    min: DateTimeValue? = null,
    max: DateTimeValue? = null,
    unavailable: DateMatcher? = null,
    names: DateNames = DateNames.English,
    today: IsoDate? = null,
    timeZone: String? = null,
    ime: Boolean = platformSoftKeyboard,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<DateInputApi>? = null,
    name: String? = null,
    render: PartRender<DateInputState>? = null,
    content: @Composable DateInputScope.(DateInputState) -> Unit,
) {
    DateInputRoot(
        modifier, value, defaultValue, onValueChange, granularity, hourCycle, locale, pattern, min, max, unavailable,
        names, today, timeZone, disabled, readOnly, required, invalid, controller, name, ime, render, content,
    )
}

@Composable
private fun DateInputRoot(
    modifier: Modifier,
    value: Controlled<DateTimeValue?>?,
    defaultValue: DateTimeValue?,
    onValueChange: ((DateTimeValue?, ChangeDetails<DateInputReason>) -> Unit)?,
    granularity: DateGranularity,
    hourCycle: HourCycle?,
    locale: String?,
    pattern: DatePattern,
    min: DateTimeValue?,
    max: DateTimeValue?,
    unavailable: DateMatcher?,
    names: DateNames,
    today: IsoDate?,
    timeZone: String?,
    disabled: Boolean,
    readOnly: Boolean,
    required: Boolean,
    invalid: Boolean,
    controller: Controller<DateInputApi>?,
    name: String?,
    ime: Boolean,
    render: PartRender<DateInputState>?,
    content: @Composable DateInputScope.(DateInputState) -> Unit,
) {
    val controlled = value != null
    val runtime = remember { SegmentedRuntime(timeOnly = false) }
    runtime.reporter = rememberChangeReporter()
    runtime.format = { it.format(granularity) }
    val off = fieldDisabled(disabled)
    runtime.reporter?.editable = { !off && !readOnly }
    runtime.marked = fieldInvalid(invalid)
    val day = remember(today, timeZone) { resolveToday(today, timeZone) }
    val config = DateConfig(
        pattern, granularity, hourCycle ?: locale?.let(::localeHourCycle) ?: HourCycle.H24,
        min?.date,
        max?.date,
        unavailable, names, day, off, readOnly,
    )
    runtime.configure(
        config = config,
        value = value,
        defaultValue = defaultValue,
        onChange = { v, d -> onValueChange?.invoke(v, d) },
    ) { initial ->
        createDateInput(
            pattern = config.pattern,
            granularity = config.granularity,
            hourCycle = config.hourCycle,
            min = config.min,
            max = config.max,
            unavailable = config.unavailable,
            names = config.names,
            today = config.today,
            initialValue = initial,
            disabled = off,
            readOnly = readOnly,
            onValueChange = { v, d -> runtime.report(v, d) },
        )
    }
    runtime.echo.Settle { runtime.sync(it?.let(runtime.parse)) }
    runtime.revision.read()
    runtime.outOfRange = dateTimeBounds(granularity, min, max)
    val api = remember(runtime, granularity) { DateInputApi(runtime, granularity) }
    controller?.AttachEffect(api)
    FormControlEffect(
        values = {
            runtime.revision.read()
            listOf(runtime.core.value?.format(granularity).orEmpty())
        },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            if (!controlled || defaultValue != null) {
                val _ = runtime.setImperative(defaultValue, DateInputReason.Reset)
            }
        },
        onRestore = { values ->
            val text = values.joinToString("")
            val parsed = parseDateTime(text)
            if (parsed != null || text.isEmpty()) {
                val _ = runtime.setImperative(parsed, DateInputReason.Restore)
            }
        },
        focus = runtime::focusFirstSegment,
        invalid = {
            runtime.revision.read()
            val typed = runtime.visibleSegments().any { it.second.editable && it.second.value != null }
            runtime.invalid || (typed && runtime.core.value == null)
        },
    )
    val clipboard = rememberClipboardAccess()
    runtime.typing = ime && !off
    val scope = remember(api, off, readOnly, clipboard, required, ime) { DateInputScope(api, runtime, off, readOnly, clipboard, required, ime) }
    val core = runtime.core
    val info = DateInputState(core.value?.date, core.value, core.segments, runtime.invalid || runtime.marked, core.empty, off, readOnly, required)
    val field = LocalFieldContext.current
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    val actions = remember(runtime, gate) { segmentedActions(gate, runtime) }
    val own = if (LocalDateInputPart.current) Modifier else Modifier.agentActions(actions)
    PartElement(
        render = render,
        state = info,
        library = modifier,
        wiring = Modifier
            .uiSlot("date-input")
            .then(own)
            .agentPart(value = core.value?.format(granularity), set = { values -> runtime.agentSet(values, "YYYY-MM-DD", ::parseDateTime) })
            .semantics {
                val names = listOfNotNull(field?.labelTarget?.text) + (field?.descriptions?.toList().orEmpty())
                if (names.isNotEmpty()) this[SemanticsProperties.ContentDescription] = names
            },
        content = {
            // First, so that it is the field's place in the Tab order, before anything else the content holds.
            if (runtime.typing) SegmentKeyboard(runtime, "date-input-ime", off, readOnly, clipboard)
            scope.content(info)
        },
    )
}

/** The time-of-day part of the bounds; the date part is checked by the core. Bounds without a time are ignored here. */
private fun dateTimeBounds(granularity: DateGranularity, min: DateTimeValue?, max: DateTimeValue?): (DateTimeValue) -> Boolean {
    if (granularity == DateGranularity.Day) return { false }
    val lo = min?.format(DateGranularity.Second)
    val hi = max?.format(DateGranularity.Second)
    return { value ->
        val at = value.format(DateGranularity.Second)
        (lo != null && at < lo) || (hi != null && at > hi)
    }
}
