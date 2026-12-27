package com.mikepenz.uisdk.components.timeinput

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.platformSoftKeyboard
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.ClipboardAccess
import com.mikepenz.uisdk.components.controlsupport.rememberClipboardAccess
import com.mikepenz.uisdk.components.dateinput.DateInputSegmentState
import com.mikepenz.uisdk.components.dateinput.PLACEHOLDER_DATE
import com.mikepenz.uisdk.components.dateinput.SegmentKeyboard
import com.mikepenz.uisdk.components.dateinput.SegmentNode
import com.mikepenz.uisdk.components.dateinput.SegmentedRuntime
import com.mikepenz.uisdk.components.dateinput.agentSet
import com.mikepenz.uisdk.components.dateinput.configure
import com.mikepenz.uisdk.components.dateinput.focusFirstSegment
import com.mikepenz.uisdk.components.dateinput.parseTime
import com.mikepenz.uisdk.components.dateinput.segmentedActions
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
import com.mikepenz.uisdk.core.date.DateSegment
import com.mikepenz.uisdk.core.date.DateSegmentType
import com.mikepenz.uisdk.core.date.DateTimeValue
import com.mikepenz.uisdk.core.date.HourCycle
import com.mikepenz.uisdk.core.date.createDateInput
import com.mikepenz.uisdk.core.date.localeHourCycle

/** Smallest unit a [TimeInput] edits. */
public enum class TimeGranularity { Hour, Minute, Second }

/** State of the [TimeInput] root: the 24-hour [value] (`HH:mm[:ss]`, `null` until complete), its [segments], validity. */
public data class TimeInputState(
    val value: String?,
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

/** Why the value of a [TimeInput] changed. */
public enum class TimeInputReason {
    /** Digits or the period typed into a segment. */
    InputChange,

    /** An arrow, page, Home or End key stepped a segment. */
    StepKey,

    /** A time was pasted. */
    Paste,

    /** The form was reset. */
    Reset,

    /** The form restored a value. */
    Restore,

    /** The controller (or code) changed it. */
    Imperative,
}

/** Imperative API of a [TimeInput]. Write methods return `false` when refused. */
@Stable
public class TimeInputApi internal constructor(private val runtime: SegmentedRuntime, private val granularity: TimeGranularity) {
    /** The 24-hour value, `null` while incomplete. */
    public val value: String? get() = runtime.core.value?.let { formatTime(it, granularity) }

    /** Sets the value (`HH:mm[:ss]`, `null` clears), reporting [reason]; `false` when malformed, canceled or unchanged. */
    public fun setValue(value: String?, reason: TimeInputReason = TimeInputReason.Imperative): Boolean {
        val parsed = if (value == null) null else parseTime(value) ?: return false
        return runtime.setImperative(parsed, DateInputReason.valueOf(reason.name))
    }

    /** Clears every segment. */
    public fun clear(reason: TimeInputReason = TimeInputReason.Imperative): Boolean =
        runtime.setImperative(null, DateInputReason.valueOf(reason.name))

    /** Focuses the segment of [type] (hour by default). */
    public fun focus(type: DateSegmentType = DateSegmentType.Hour) {
        val index = runtime.core.indexOf(type)
        if (index >= 0) runtime.focus(index)
    }
}

/** Creates the controller handed to a [TimeInput]. */
@Composable
public fun rememberTimeInputController(): Controller<TimeInputApi> = rememberController()

/** Parts of a [TimeInput]. */
@UiPartScope
public class TimeInputScope internal constructor(
    /** The imperative API of this input, the one its `controller` gets. */
    public val api: TimeInputApi,
    private val runtime: SegmentedRuntime,
    private val disabled: Boolean,
    private val readOnly: Boolean,
    private val clipboard: ClipboardAccess,
    private val required: Boolean = false,
    private val ime: Boolean = false,
) {
    /**
     * `TimeInputSegment` number [index] of [TimeInputState.segments]: an editable hour/minute/second/AM-PM spinbutton or
     * a literal. Same keys as the date segments. [DateInputSegmentState.index] is the same number; an index outside the list
     * renders nothing.
     */
    @Composable
    public fun TimeInputSegment(
        index: Int,
        modifier: Modifier = Modifier,
        render: PartRender<DateInputSegmentState>? = null,
        content: @Composable (DateInputSegmentState) -> Unit,
    ) {
        if (index < 0) return
        // The date engine under the field keeps its hidden date segments in front of the time segments.
        SegmentNode(runtime, runtime.firstVisible + index, "time-input-segment", disabled, readOnly, clipboard, modifier, required, ime, render, content)
    }

    /**
     * Every segment of the field in a row, as one block: a [TimeInputSegment] per entry of [TimeInputState.segments].
     * [segmentModifier] goes on each segment and [content] draws its inside, by default its text.
     */
    @Composable
    public fun TimeInputSegments(
        modifier: Modifier = Modifier,
        segmentModifier: Modifier = Modifier,
        content: @Composable (DateInputSegmentState) -> Unit = { BasicText(it.segment.text) },
    ) {
        runtime.revision.read()
        Row(modifier) {
            repeat(runtime.visibleSegments().size) { index -> TimeInputSegment(index, segmentModifier, content = content) }
        }
    }
}

private data class TimeConfig(
    val granularity: TimeGranularity,
    val hourCycle: HourCycle,
    val disabled: Boolean,
    val readOnly: Boolean,
)

private fun formatTime(v: DateTimeValue, g: TimeGranularity): String {
    val h = v.hour.toString().padStart(2, '0')
    val m = v.minute.toString().padStart(2, '0')
    val s = v.second.toString().padStart(2, '0')
    return when (g) {
        TimeGranularity.Hour -> "$h:00"
        TimeGranularity.Minute -> "$h:$m"
        TimeGranularity.Second -> "$h:$m:$s"
    }
}

private fun minutesOf(text: String?): Int? = parseTime(text)?.let { it.hour * 3600 + it.minute * 60 + it.second }

/**
 * ui-sdk `TimeInput`: a segmented time field on the core date-input engine. [value] is 24-hour `HH:mm` (`HH:mm:ss`
 * for [TimeGranularity.Second]); `Controlled(null)` is an empty field ([Controlled]).
 * [min]/[max] (`HH:mm`) flag values outside the range as [TimeInputState.invalid]. [hourCycle] picks 12-hour (with an
 * AM/PM segment) or 24-hour display and defaults to the [locale]'s clock (24-hour without one); the value stays 24-hour.
 *
 * Inside a `Form` it submits the value (`""` while incomplete) under [name] or the `Field`'s name; a reset returns to
 * [defaultValue] (reason `Reset`), a restore writes saved text back (reason `Restore`), and [required] blocks a
 * submission until the value is complete.
 *
 * The root and every part that emits an element take a `render` that draws it with an element of the app (see
 * [PartRender]), and the part scope carries the
 * [TimeInputApi] of this instance as `api`, for parts the app writes on it.
 *
 * For agents the root declares the named actions `setValue(value)` (`HH:mm`, or what the granularity makes of it) and `clear`,
 * off until the app's policy lists them (`time-input.setValue`). They are refused while it is disabled or read-only, and
 * `setValue` also for a value finer than the granularity, outside [min]..[max].
 * Changes report [TimeInputReason.Imperative] and `ChangeSource.Agent`.
 *
 * [ime] adds one invisible text field, so a soft keyboard can type; it then holds the focus for all segments, as in
 * `DateInput`. On by default on Android and iOS.
 */
@Composable
public fun TimeInput(
    modifier: Modifier = Modifier,
    value: Controlled<String?>? = null,
    defaultValue: String? = null,
    onValueChange: ((String?, ChangeDetails<TimeInputReason>) -> Unit)? = null,
    granularity: TimeGranularity = TimeGranularity.Minute,
    hourCycle: HourCycle? = null,
    min: String? = null,
    max: String? = null,
    locale: String? = null,
    ime: Boolean = platformSoftKeyboard,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<TimeInputApi>? = null,
    name: String? = null,
    render: PartRender<TimeInputState>? = null,
    content: @Composable TimeInputScope.(TimeInputState) -> Unit,
) {
    val controlled = value != null
    val runtime = remember { SegmentedRuntime(timeOnly = true) }
    runtime.reporter = rememberChangeReporter()
    runtime.format = { formatTime(it, granularity) }
    runtime.parse = ::parseTime
    val off = fieldDisabled(disabled)
    runtime.reporter?.editable = { !off && !readOnly }
    runtime.marked = fieldInvalid(invalid)
    val cycle = hourCycle ?: locale?.let(::localeHourCycle) ?: HourCycle.H24
    val config = TimeConfig(granularity, cycle, off, readOnly)
    runtime.configure(
        config = config,
        value = value?.let { Controlled(parseTime(it.value)) },
        defaultValue = parseTime(defaultValue),
        onChange = { v, d ->
            val details = ChangeDetails(TimeInputReason.valueOf(d.reason.name), d.source)
            onValueChange?.invoke(v?.let { formatTime(it, granularity) }, details)
            if (details.canceled) d.cancel()
        },
    ) { initial ->
        runtime.silent = true
        val state = createDateInput(
            granularity = when (granularity) {
                TimeGranularity.Hour -> DateGranularity.Hour
                TimeGranularity.Minute -> DateGranularity.Minute
                TimeGranularity.Second -> DateGranularity.Second
            },
            hourCycle = cycle,
            today = PLACEHOLDER_DATE,
            initialValue = (initial ?: DateTimeValue(PLACEHOLDER_DATE)).copy(date = PLACEHOLDER_DATE),
            disabled = off,
            readOnly = readOnly,
            onValueChange = { v, d -> runtime.report(v, d) },
        )
        runtime.core = state
        if (initial == null) runtime.clearVisible()
        runtime.silent = false
        state
    }
    runtime.echo.Settle { runtime.sync(it?.let(runtime.parse)) }
    runtime.revision.read()
    runtime.outOfRange = { v ->
        val at = v.hour * 3600 + v.minute * 60 + v.second
        minutesOf(min)?.let { at < it } == true || minutesOf(max)?.let { at > it } == true
    }
    val api = remember(runtime, granularity) { TimeInputApi(runtime, granularity) }
    controller?.AttachEffect(api)
    FormControlEffect(
        values = {
            runtime.revision.read()
            listOf(runtime.core.value?.let { formatTime(it, granularity) }.orEmpty())
        },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            if (!controlled || defaultValue != null) {
                val _ = runtime.setImperative(parseTime(defaultValue), DateInputReason.Reset)
            }
        },
        onRestore = { values ->
            val text = values.joinToString("")
            val parsed = parseTime(text)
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
    val scope = remember(api, off, readOnly, clipboard, required, ime) { TimeInputScope(api, runtime, off, readOnly, clipboard, required, ime) }
    val core = runtime.core
    val current = core.value
    val text = current?.let { formatTime(it, granularity) }
    val timeSegments = runtime.visibleSegments().map { it.second }
    val empty = timeSegments.none { it.editable && it.value != null }
    val info = TimeInputState(text, timeSegments, runtime.invalid || runtime.marked, empty, off, readOnly, required)
    val field = LocalFieldContext.current
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    val actions = remember(runtime, gate) { segmentedActions(gate, runtime) }
    PartElement(
        render = render,
        state = info,
        library = modifier,
        wiring = Modifier
            .uiSlot("time-input")
            .agentActions(actions)
            .agentPart(value = text, set = { values -> runtime.agentSet(values, "HH:mm", ::parseTime) })
            .semantics {
                val names = listOfNotNull(field?.labelTarget?.text) + (field?.descriptions?.toList().orEmpty())
                if (names.isNotEmpty()) this[SemanticsProperties.ContentDescription] = names
            },
        content = {
            // First, so that it is the field's place in the Tab order, before anything else the content holds.
            if (runtime.typing) SegmentKeyboard(runtime, "time-input-ime", off, readOnly, clipboard)
            scope.content(info)
        },
    )
}
