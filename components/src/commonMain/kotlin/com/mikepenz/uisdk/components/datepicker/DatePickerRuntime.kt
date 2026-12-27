package com.mikepenz.uisdk.components.datepicker

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import com.mikepenz.uisdk.components.calendar.CalendarRuntime
import com.mikepenz.uisdk.components.calendar.syncControlled
import com.mikepenz.uisdk.components.common.reportRequest
import com.mikepenz.uisdk.components.dateinput.DateInputApi
import com.mikepenz.uisdk.components.listpopup.ActionHost
import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.date.CalendarConfig
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.CalendarState
import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.DatePattern
import com.mikepenz.uisdk.core.date.DatePickerOpenReason
import com.mikepenz.uisdk.core.date.DatePickerState
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.MonthChangeReason
import com.mikepenz.uisdk.core.date.addMonths
import com.mikepenz.uisdk.core.date.clampDate
import com.mikepenz.uisdk.core.date.createDatePicker
import com.mikepenz.uisdk.core.date.endOfMonth
import com.mikepenz.uisdk.core.date.monthsBetween
import com.mikepenz.uisdk.core.date.parseDate

/** Text no pattern reads: committing it marks the picker invalid. */
private const val INVALID = "?"

/** Everything that forces the core [DatePickerState] to be rebuilt. */
internal data class PickerBuildKey(
    val config: CalendarConfig,
    val pattern: DatePattern,
    val names: DateNames,
    val closeOnSelect: Boolean,
)

/** Mutable runtime of a date picker: the core state, the calendar runtime of its popup and the latest callbacks. */
internal class DatePickerRuntime {
    val calendar: CalendarRuntime = CalendarRuntime()
    lateinit var picker: DatePickerState
    var builtKey: PickerBuildKey? = null
    var controlledOpen: Boolean = false
    var syncing: Boolean = false
    val inputs: MutableMap<Boolean, Controller<DateInputApi>> = HashMap()
    val textInputs: MutableMap<Boolean, FocusRequester> = HashMap()
    var required: Boolean = false

    /** `invalid` of the root or its field, read by the parts. */
    var invalid: Boolean by mutableStateOf(false)

    /** The named agent actions and the part that declares them. */
    val actions: ActionHost = ActionHost()

    /** The `dismissible` of the picker, which an agent's closing follows. */
    var dismissible: Boolean = true

    /** Whether the `PopupHost` around the picker hides its popups. */
    var suppressed: Boolean = false

    /** Set when the last `open` change was taken by the callbacks, also where a controlled picker then waits for its owner. */
    var openAccepted: Boolean = false

    /** Typed range ends waiting for the other end (a range is set once both are valid). */
    val pending: MutableMap<Boolean, IsoDate> = HashMap()

    /** Bumped to make text inputs drop what they hold and show the value again. */
    var textGeneration: Int by mutableStateOf(0)
        private set

    fun resetText() {
        pending.clear()
        textGeneration++
    }

    /** Commits the text of the text input of one [end]; see `DatePickerTextInput`. */
    fun commitText(text: String, end: Boolean) {
        val config = picker.calendar.config
        if (config.mode == CalendarMode.Single) {
            val _ = mutate { it.commitInput(text, end, config.today) }
            return
        }
        if (text.isBlank()) {
            resetText()
            val _ = mutate { it.calendar.setSelection(DateSelection.Empty, DateValueReason.InputCommit) }
            return
        }
        val date = parseDate(text, picker.pattern, picker.names, config.today)
        val current = (picker.selection as? DateSelection.Span)?.range
        if (date == null || !picker.calendar.isSelectable(date) || current != null) {
            // An existing range, and anything invalid, is the core's business.
            val order = current == null || date == null || (if (end) date >= current.start else date <= current.end)
            val _ = mutate { it.commitInput(if (order) text else INVALID, end, config.today) }
            return
        }
        pending[end] = date
        val from = pending[false]
        val to = pending[true]
        if (from == null || to == null) return
        if (from <= to) pending.clear()
        val _ = mutate { it.commitRange(from, to) }
    }

    /** Whether focus is inside the popup content / on the trigger (snapshot state, watched by the root). */
    var contentFocused: Boolean by mutableStateOf(false)
    var triggerFocused: Boolean by mutableStateOf(false)

    /** Why the popup last closed; outside presses and focus-out must not pull focus back to the trigger. */
    var lastCloseReason: DatePickerOpenReason? = null

    var onValueChange: ((DateSelection, ChangeDetails<DateValueReason>) -> Unit)? = null
    var onOpenChange: ((Boolean, ChangeDetails<DatePickerOpenReason>) -> Unit)? = null
    var onMonthChange: ((IsoDate, ChangeDetails<MonthChangeReason>) -> Unit)? = null
    var reporter: ChangeReporter? = null

    /** Runs [block] on the picker and invalidates everything that renders it. */
    fun <T> mutate(block: (DatePickerState) -> T): T = calendar.mutate { block(picker) }

    /**
     * Runs [change], which shows other months. A focused day that leaves the screen with its month would leave nothing
     * focused, which closes the popup, so the focus moves to the same place in the months shown now.
     */
    fun turnMonths(change: (CalendarState) -> Boolean): Boolean {
        val focused = calendar.dayFocus.focusedDate
        val before = picker.calendar.month
        val changed = mutate { change(it.calendar) }
        val state = picker.calendar
        if (changed && focused != null) {
            val shown = state.month
            val moved = addMonths(focused, monthsBetween(before, shown))
            val last = endOfMonth(addMonths(shown, state.config.months - 1))
            val target = clampDate(if (moved < shown || moved > last) shown else moved, state.config.min, state.config.max)
            mutate { it.calendar.focus(target) }
            calendar.focusDate(target)
        }
        return changed
    }

    fun configure(
        key: PickerBuildKey,
        value: DateSelection?,
        defaultValue: DateSelection,
        open: Boolean?,
        defaultOpen: Boolean,
        month: IsoDate?,
        defaultMonth: IsoDate?,
    ) {
        controlledOpen = open != null
        if (builtKey != key) {
            val keep = builtKey != null
            picker = createDatePicker(
                config = key.config,
                pattern = key.pattern,
                names = key.names,
                closeOnSelect = key.closeOnSelect,
                initialSelection = value ?: if (keep) picker.selection else defaultValue,
                initialOpen = open ?: if (keep) picker.open else defaultOpen,
                onValueChange = { v, d ->
                    val previous = picker.selection
                    onValueChange?.invoke(v, d)
                    reporter?.reportRequest(v, previous, d, current = { picker.selection }, apply = { t -> mutate { it.restore(t) } })
                },
                onMonthChange = { m, d -> onMonthChange?.invoke(m, d) },
                onOpenChange = { o, d ->
                    if (!o) lastCloseReason = d.reason
                    if (!syncing) {
                        onOpenChange?.invoke(o, d)
                        reporter?.reportRequest(o, !o, d, current = { picker.open }, key = "open", apply = { t ->
                            mutate { if (t) it.open() else it.close() }
                        })
                        openAccepted = !d.canceled
                        // A controlled picker only opens or closes once the owner passes the new value back.
                        if (controlledOpen) d.cancel()
                    }
                },
            )
            calendar.state = picker.calendar
            calendar.builtKey = key
            (month ?: defaultMonth)?.let { picker.calendar.syncMonth(it) }
            builtKey = key
            calendar.selectHandler = { date, source -> picker.selectDate(date, source) }
            calendar.focusAllowed = { picker.open }
        }
        calendar.syncControlled(value, month)
        if (open != null && open != picker.open) {
            syncing = true
            try {
                if (open) picker.open() else picker.close()
            } finally {
                syncing = false
            }
            calendar.revision.bump()
        }
    }
}
