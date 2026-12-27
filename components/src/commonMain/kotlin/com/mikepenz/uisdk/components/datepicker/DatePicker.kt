package com.mikepenz.uisdk.components.datepicker

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.CalendarDisplay
import com.mikepenz.uisdk.components.calendar.CalendarScope
import com.mikepenz.uisdk.components.calendar.WeekdayFormat
import com.mikepenz.uisdk.components.calendar.agentSelect
import com.mikepenz.uisdk.components.calendar.agentText
import com.mikepenz.uisdk.components.calendar.canPick
import com.mikepenz.uisdk.components.calendar.resolveToday
import com.mikepenz.uisdk.components.calendar.takeFocusOnPress
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartElement
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiGroup
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.UiTextBinding
import com.mikepenz.uisdk.components.common.detachedLocals
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiGroup
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.dateinput.DateInputScope
import com.mikepenz.uisdk.components.dateinput.DateInputState
import com.mikepenz.uisdk.components.dateinput.LocalDateInputPart
import com.mikepenz.uisdk.components.dateinput.rememberDateInputController
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.field.fieldLabelText
import com.mikepenz.uisdk.components.field.invalidSemantics
import com.mikepenz.uisdk.components.field.namedFieldControl
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.LocalForm
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.components.form.tryFocus
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.LocalChangeObserver
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentOpens
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.date.CalendarConfig
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.DatePattern
import com.mikepenz.uisdk.core.date.DatePickerOpenReason
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.MonthChangeReason
import com.mikepenz.uisdk.core.date.NameStyle
import com.mikepenz.uisdk.core.date.PageBy
import com.mikepenz.uisdk.core.date.firstDayOfWeek
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private const val FOCUS_OUT_DELAY_MILLIS = 60L

/** State of the [DatePicker] root: the [selection], [mode], whether the popup is [open] and whether it is [invalid] (typed text no date, or `invalid` set). */
public data class DatePickerRootState(
    val selection: DateSelection,
    val mode: CalendarMode,
    val open: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val invalid: Boolean,
    val required: Boolean = false,
) {
    /** A [required] picker without a value (or with half a range): the caller's submit must not go through. */
    val valueMissing: Boolean get() = required && selection == DateSelection.Empty
}

/** State of [DatePickerScope.DatePickerTrigger]. */
public data class DatePickerTriggerState(
    val open: Boolean,
    val disabled: Boolean,
    val interaction: InteractionState,
    val invalid: Boolean = false,
)

/** State of [DatePickerScope.DatePickerHint]: the typed-format [placeholder] (`MM/DD/YYYY`) and an [example] (December 31 of this year). */
public data class DatePickerHintState(val placeholder: String, val example: String)

/** State of [DatePickerScope.DatePickerClear]. */
public data class DatePickerClearState(val empty: Boolean, val disabled: Boolean, val interaction: InteractionState)

/** State of [DatePickerScope.DatePickerContent]: whether it is [open] and how it shows ([presentation]). */
public data class DatePickerContentState(val open: Boolean, val presentation: Presentation = Presentation.Popover)

/** State of [DatePickerScope.DatePickerTextInput]: the typed [text], and whether the last commit was [invalid]. */
public data class DatePickerTextInputState(
    val text: String,
    val invalid: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val focused: Boolean,
) {
    /** No text typed or selected (`data-empty`), the moment to draw a placeholder. */
    val empty: Boolean get() = text.isEmpty()
}

/** State of [DatePickerScope.DatePickerPreset]: whether its value is the [selected] one. */
public data class DatePickerPresetState(val selected: Boolean, val disabled: Boolean, val interaction: InteractionState)

/** Imperative API of a [DatePicker] (ui-sdk `createDatePickerController`). Write methods return `false` when refused or unchanged. */
@Stable
public class DatePickerApi internal constructor(private val runtime: DatePickerRuntime) {
    /** The current value. */
    public val value: DateSelection get() = runtime.picker.selection

    /** Sets the value, reporting [reason]; `false` when disabled, read-only, unpickable, canceled or unchanged. */
    public fun setValue(value: DateSelection, reason: DateValueReason = DateValueReason.Imperative): Boolean =
        runtime.picker.calendar.canPick(value) && runtime.mutate { it.calendar.setSelection(value, reason) }

    /** Clears the value (reason `clear-press`). */
    public fun clear(reason: DateValueReason = DateValueReason.Imperative): Boolean = runtime.mutate { it.clear(reason) }

    /** The first shown month. */
    public val month: IsoDate get() = runtime.picker.calendar.month

    /** Shows the month containing [month]. */
    public fun setMonth(month: IsoDate, reason: MonthChangeReason = MonthChangeReason.Imperative): Boolean =
        runtime.turnMonths { it.showMonth(month, reason) }

    /** Previous month (page). */
    public fun previous(reason: MonthChangeReason = MonthChangeReason.Imperative): Boolean =
        runtime.turnMonths { it.goPrevious(reason) }

    /** Next month (page). */
    public fun next(reason: MonthChangeReason = MonthChangeReason.Imperative): Boolean =
        runtime.turnMonths { it.goNext(reason) }

    /** Focuses [date] in the open calendar, or the date that gets focus on open. */
    public fun focus(date: IsoDate? = null) {
        if (!runtime.picker.open) return
        val target = date ?: runtime.picker.focusDate()
        runtime.mutate { it.calendar.focus(target) }
        runtime.calendar.focusDate(target)
    }

    /** Whether the popup is open. */
    public val isOpen: Boolean get() = runtime.picker.open

    /** Opens or closes the popup, reporting [reason]. */
    public fun setOpen(open: Boolean, reason: DatePickerOpenReason = DatePickerOpenReason.Imperative): Boolean =
        runtime.mutate { if (open) it.open(reason) else it.close(reason) }

    /** Opens the popup. */
    public fun open(reason: DatePickerOpenReason = DatePickerOpenReason.Imperative): Boolean = setOpen(true, reason)

    /** Closes the popup. */
    public fun close(reason: DatePickerOpenReason = DatePickerOpenReason.Imperative): Boolean = setOpen(false, reason)

    /** Toggles the popup. */
    public fun toggle(reason: DatePickerOpenReason = DatePickerOpenReason.Imperative): Boolean = setOpen(!runtime.picker.open, reason)
}

/** Creates the controller handed to a [DatePicker]. */
@Composable
public fun rememberDatePickerController(): Controller<DatePickerApi> = rememberController()

/**
 * Parts of a [DatePicker]: [DatePickerInput] (segmented text input, `end = true` for the range end), [DatePickerTrigger],
 * [DatePickerHint], [DatePickerClear], [DatePickerContent] (the popup holding the calendar parts) and [DatePickerPreset].
 */
@UiPartScope
public class DatePickerScope internal constructor(
    private val runtime: DatePickerRuntime,
    private val popup: PopupHandle,
    /** The imperative API of this picker, the one its `controller` gets. */
    public val api: DatePickerApi,
) {
    private val picker: com.mikepenz.uisdk.core.date.DatePickerState get() = runtime.picker
    private val calendar get() = runtime.calendar

    /** What the loose parts say about the picker; reading it follows the value. */
    private fun group(): UiGroup {
        calendar.revision.read()
        return UiGroup(
            "date-picker",
            popup,
            set = { values ->
                runtime.picker.calendar.agentSelect(values, runtime.calendar::hidesFromAgent) { reason, next ->
                    runtime.mutate { it.calendar.setSelection(next, reason) }
                }
            },
            valueRead = { picker.selection.agentText(runtime.calendar::hidesFromAgent) },
        )
    }

    /**
     * `DatePickerInput`: the typed date as segments (see [DateInput]); a complete date is committed with reason
     * `input-commit` (invalid or unavailable dates mark the picker invalid and are kept out). With [end] it holds the end of a
     * range. Alt+Down opens the calendar.
     */
    @Composable
    public fun DatePickerInput(
        modifier: Modifier = Modifier,
        end: Boolean = false,
        render: PartRender<DateInputState>? = null,
        content: @Composable DateInputScope.(DateInputState) -> Unit,
    ) {
        calendar.revision.read()
        val state = picker
        val config = state.calendar.config
        val controller = rememberDateInputController()
        remember(controller, end) { runtime.inputs[end] = controller }
        val text: String? = when (val s = state.selection) {
            is DateSelection.Single -> if (end) null else s.date.toString()
            is DateSelection.Span -> (if (end) s.range.end else s.range.start).toString()
            else -> null
        }
        val actions = runtime.actions.actionsFor(rank = INPUT_RANK)
        val strings = LocalScreenReaderStrings.current
        // The picker is the one form control and observed value; its typed field stays out of both.
        // What makes the date input this part, in front of what makes it a date input.
        val own = Modifier
            .uiSlot("date-picker-input")
            .uiGroup(group())
            .agentActions(actions)
            .onPreviewKeyEvent { event -> openOnAltDown(event) }
            .semantics { if (runtime.invalid || state.invalid) error(strings.invalidDate) }
        val element: PartRender<DateInputState>? = if (render == null) {
            null
        } else {
            { wiring, info, inner -> render(own.then(wiring), info, inner) }
        }
        CompositionLocalProvider(LocalForm provides null, LocalChangeObserver provides null, LocalDateInputPart provides true) {
            DateInput(
                modifier = if (render == null) modifier.then(own) else modifier,
                render = element,
                value = Controlled(text?.let { IsoDate.parse(it.substringBefore('T')) }),
                onValueChange = { date, _ ->
                    if (date != null) {
                        runtime.mutate { it.commitInput(state.pattern.format(date), end, config.today) }
                    } else if (config.mode == CalendarMode.Single) {
                        runtime.mutate { it.commitInput("", end, config.today) }
                    }
                },
                pattern = state.pattern,
                min = config.min,
                max = config.max,
                unavailable = config.unavailable,
                names = state.names,
                today = config.today,
                disabled = config.disabled,
                readOnly = config.readOnly,
                required = runtime.required,
                controller = controller,
    content = content,
            )
        }
    }

    /**
     * `DatePickerInput` as ui-sdk draws it: one text field per end that reads typed or pasted text in the pattern's order,
     * as ISO, as digits without separators (`16102026`), with two-digit years, month names and without a year (the current
     * one). Enter and leaving the field commit (reason `input-commit`); text that is no pickable date stays visible and
     * marks the picker invalid. Clearing an input clears the whole value; in range mode the value is set once both ends
     * are valid. Alt+Down opens the calendar. [decorator] draws around the text [field][it]; use it instead of
     * [DatePickerInput], not with it.
     */
    @Composable
    public fun DatePickerTextInput(
        end: Boolean = false,
        modifier: Modifier = Modifier,
        textStyle: TextStyle = TextStyle.Default,
        render: TextPartRender? = null,
        decorator: @Composable (state: DatePickerTextInputState, field: @Composable () -> Unit) -> Unit = { _, field -> field() },
    ) {
        calendar.revision.read()
        val state = picker
        val config = state.calendar.config
        val committed = state.text(end)
        val draft = remember(committed, runtime.textGeneration) {
            TextFieldState(runtime.pending[end]?.let(state.pattern::format) ?: committed)
        }
        var focused by remember { mutableStateOf(false) }
        val requester = remember { FocusRequester() }
        runtime.textInputs[end] = requester
        val commit = { if (draft.text.toString() != committed) runtime.commitText(draft.text.toString(), end) }
        val strings = LocalScreenReaderStrings.current
        val kind = if (config.mode == CalendarMode.Single) strings.dateInput else if (end) strings.endDateInput else strings.startDateInput
        val label = fieldLabelText()
        val description = when {
            label == null -> kind
            config.mode == CalendarMode.Single -> label
            else -> "$label, $kind"
        }
        val layers = LocalLayerHost.current
        val binding = UiTextBinding(
            state = draft,
            disabled = config.disabled,
            readOnly = config.readOnly,
            inputTransformation = null,
            outputTransformation = null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onKeyboardAction = { commit() },
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        val actions = runtime.actions.actionsFor(rank = INPUT_RANK)
        TextPartElement(
            render = render,
            field = binding,
            library = modifier,
            wiring = Modifier
                .uiSlot("date-picker-input")
                .uiGroup(group())
                .agentActions(actions)
                .focusRequester(requester)
                .onFocusChanged {
                    // A locked app taking the focus commits nothing; the typed text waits.
                    if (focused && !it.isFocused && layers?.suppressed != true) commit()
                    focused = it.isFocused
                }
                .onPreviewKeyEvent { event ->
                    if (openOnAltDown(event)) return@onPreviewKeyEvent true
                    val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                    if (!enter || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    commit()
                    true
                }
                .semantics {
                    contentDescription = description
                    if (runtime.invalid || state.invalid) error(strings.invalidDate)
                },
        ) { wired ->
            BasicTextField(
                state = binding.state,
                modifier = wired,
                enabled = !binding.disabled,
                readOnly = binding.readOnly,
                textStyle = textStyle,
                lineLimits = binding.lineLimits,
                keyboardOptions = binding.keyboardOptions,
                onKeyboardAction = binding.onKeyboardAction,
                decorator = { field ->
                    decorator(
                        DatePickerTextInputState(draft.text.toString(), runtime.invalid || state.invalid, config.disabled, config.readOnly, focused),
                        field,
                    )
                },
            )
        }
    }

    private fun openOnAltDown(event: androidx.compose.ui.input.key.KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown || !event.isAltPressed || event.key != Key.DirectionDown) return false
        return runtime.mutate { it.openFromKeyboard() } || picker.open
    }

    /**
     * `DatePickerTrigger`: a button that toggles the calendar popup (Enter/Space/press), named by the chosen date. Alt+Down opens it too.
     */
    @Composable
    public fun DatePickerTrigger(
        modifier: Modifier = Modifier,
        render: PartRender<DatePickerTriggerState>? = null,
        content: @Composable (DatePickerTriggerState) -> Unit,
    ) {
        calendar.revision.read()
        val off = picker.calendar.config.disabled
        val interaction = rememberInteractionState(disabled = off)
        val name = triggerName(picker.selection, picker.names, LocalScreenReaderStrings.current)
        val invalid = runtime.invalid || runtime.picker.invalid
        val state = DatePickerTriggerState(popup.open, off, interaction.value, invalid)
        val actions = runtime.actions.actionsFor(rank = TRIGGER_RANK)
        PartElement(
            render = render,
            state = state,
            library = modifier.agentOpens(popup),
            wiring = Modifier
                .namedFieldControl(name, disabled = off, required = runtime.required, invalid = invalid)
                .invalidSemantics(invalid)
                .uiSlot("date-picker-trigger")
                .uiGroup(group())
                .agentActions(actions)
                .interactionTracking(interaction, focusable = false)
                .onFocusChanged { runtime.triggerFocused = it.hasFocus }
                .popupTrigger(popup, disabled = off)
                .onPreviewKeyEvent { event -> openOnAltDown(event) }
                .semantics {
                    if (off) disabled()
                },
            content = { content(state) },
        )
    }

    /** `DatePickerHint`: describes the input format; [content] gets the placeholder (`MM/DD/YYYY`) and an example. */
    @Composable
    public fun DatePickerHint(
        modifier: Modifier = Modifier,
        render: PartRender<DatePickerHintState>? = null,
        content: @Composable (DatePickerHintState) -> Unit,
    ) {
        val state = picker
        val hint = DatePickerHintState(state.pattern.placeholder(), state.pattern.example(state.calendar.config.today.year))
        PartElement(
            render = render,
            state = hint,
            library = modifier,
            wiring = Modifier.uiSlot("date-picker-hint").uiGroup(group()),
            content = { content(hint) },
        )
    }

    /** `DatePickerClear`: clears the value (reason `clear-press`) and focuses the input. */
    @Composable
    public fun DatePickerClear(
        modifier: Modifier = Modifier,
        render: PartRender<DatePickerClearState>? = null,
        content: @Composable (DatePickerClearState) -> Unit,
    ) {
        calendar.revision.read()
        val empty = picker.selection == DateSelection.Empty
        val off = !picker.calendar.interactive
        val interaction = rememberInteractionState(disabled = off)
        val state = DatePickerClearState(empty, off, interaction.value)
        val strings = LocalScreenReaderStrings.current
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("date-picker-clear")
                .uiGroup(group())
                .interactionTracking(interaction, focusable = false)
                .uiPress(enabled = !off) { _ ->
                    runtime.mutate { it.clear() }
                    runtime.resetText()
                    runtime.inputs[false]?.target?.focus()
                    runtime.textInputs[false]?.let { requester ->
                        val _ = runCatching { requester.requestFocus() }
                    }
                }
                .semantics {
                    role = Role.Button
                    contentDescription = strings.clearDate
                    if (off) disabled()
                },
            content = { content(state) },
        )
    }

    /**
     * `DatePickerContent`: the popup placed beside the trigger while open; [content] renders the calendar parts. On open focus
     * goes to the selected date, then today, then the first focusable date. Escape cancels an unfinished range first, then closes.
     */
    @Composable
    public fun DatePickerContent(
        modifier: Modifier = Modifier,
        side: Side? = null,
        align: Align? = null,
        sideOffset: Dp = 4.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        title: String = LocalScreenReaderStrings.current.chooseDate,
        anchor: PopupAnchor = PopupAnchor.Trigger,
        arrowPadding: Dp = 6.dp,
        finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
        render: PartRender<DatePickerContentState>? = null,
        content: @Composable CalendarScope.(DatePickerContentState) -> Unit,
    ) {
        val scope = remember(runtime) { CalendarScope(runtime.calendar) }
        PopupContent(
            handle = popup,
            modifier = modifier.uiSlot("date-picker-content").agentPart(owner = popup),
            anchor = anchor,
            arrowPadding = arrowPadding,
            finalFocus = finalFocus,
            side = side,
            align = align,
            sideOffset = sideOffset,
            alignOffset = alignOffset,
            collisionPadding = collisionPadding,
            initialFocus = PopupInitialFocus.None,
            title = title,
            providers = detachedLocals(),
        ) { handle ->
            LaunchedEffect(handle.open) {
                if (handle.open) runtime.calendar.focusDate(picker.calendar.focused)
            }
            runtime.calendar.revision.read()
            Box(Modifier.onFocusChanged { runtime.contentFocused = it.hasFocus }.focusGroup()) {
                val presentation = if (handle.core.isSheet(false)) Presentation.Sheet else Presentation.Popover
                val state = DatePickerContentState(handle.open, presentation)
                // The box of the popup stays the library's; the app's element is a surface inside it.
                if (render == null) Column { scope.content(state) } else render(Modifier, state) { scope.content(state) }
            }
        }
    }

    /**
     * `DatePickerPreset` for [value] (a single date, or a range in range mode): pressing selects it (reason `preset-press`) and
     * closes the popup unless `closeOnSelect` is off.
     */
    @Composable
    public fun DatePickerPreset(
        value: DateSelection,
        modifier: Modifier = Modifier,
        render: PartRender<DatePickerPresetState>? = null,
        content: @Composable (DatePickerPresetState) -> Unit,
    ) {
        calendar.revision.read()
        val state = picker
        val off = !state.calendar.interactive || !state.calendar.canPick(value)
        val interaction = rememberInteractionState(disabled = off, selected = state.selection == value)
        val requester = remember { FocusRequester() }
        val part = DatePickerPresetState(state.selection == value, off, interaction.value)
        PartElement(
            render = render,
            state = part,
            library = modifier,
            wiring = Modifier
                .uiSlot("date-picker-preset")
                .uiGroup(group())
                .interactionTracking(interaction, focusable = false)
                .takeFocusOnPress(requester, enabled = !off)
                .uiPress(enabled = !off) { _ ->
                    runtime.resetText()
                    runtime.mutate {
                        it.applyPreset(value)
                        if (it.closeOnSelect) it.close(DatePickerOpenReason.SelectionComplete)
                    }
                }
                .semantics {
                    role = Role.Button
                    if (off) disabled()
                    this.selected = state.selection == value
                },
            content = { content(part) },
        )
    }
}

/** What a form submits for [selection]: ISO dates, two of them for a range. */
/** Which part declares the named actions: the trigger, or an input where there is none. */
private const val TRIGGER_RANK = 0
private const val INPUT_RANK = 1

private fun selectionValues(selection: DateSelection): List<String> = when (selection) {
    is DateSelection.Single -> listOf(selection.date.toString())
    is DateSelection.Span -> listOf(selection.range.start.toString(), selection.range.end.toString())
    else -> emptyList()
}

/** Reads what [selectionValues] gave (ISO text or dates); `null` when it is not a selection of [mode]. */
private fun restoredSelection(values: List<Any?>, mode: CalendarMode): DateSelection? {
    val dates = values.map { it as? IsoDate ?: IsoDate.parse(it.toString()) ?: return null }
    return when {
        dates.isEmpty() -> DateSelection.Empty
        mode == CalendarMode.Single && dates.size == 1 -> DateSelection.Single(dates[0])
        mode == CalendarMode.Range && dates.size == 2 -> DateSelection.Span(DateRange.ordered(dates[0], dates[1]))
        else -> null
    }
}

private fun triggerName(selection: DateSelection, names: DateNames, strings: ScreenReaderStrings): String = when (selection) {
    is DateSelection.Single -> strings.chosenDate(selection.date, names)
    is DateSelection.Span -> strings.chosenRange(selection.range, names)
    else -> strings.chooseDate
}

private fun PopupReason.toOpenReason(): DatePickerOpenReason = when (this) {
    PopupReason.TriggerPress -> DatePickerOpenReason.TriggerPress
    PopupReason.EscapeKey -> DatePickerOpenReason.EscapeKey
    PopupReason.OutsidePress -> DatePickerOpenReason.OutsidePress
    PopupReason.FocusOut, PopupReason.WindowBlur -> DatePickerOpenReason.FocusOut
    PopupReason.Back -> DatePickerOpenReason.Back
    PopupReason.Swipe -> DatePickerOpenReason.Swipe
    else -> DatePickerOpenReason.Imperative
}

/**
 * ui-sdk `DatePicker`: typed input ([DatePickerScope.DatePickerInput]), a trigger and a calendar in a popup. It selects one date
 * ([DateRangePicker] a range). [value] (`Controlled(null)` controls an empty picker) and [open] make it controlled; callbacks come first and `details.cancel()` refuses an uncontrolled change. With [closeOnSelect] the popup closes once
 * the value is complete. [onMonthChange] runs before the first shown month changes and may cancel it.
 * Create it below a `PopupHost`. [today] marks today and seeds typed text; it defaults to the current date on
 * the platform clock in [timeZone] (an IANA id; `null` is the system time zone), read once when first composed. [presentation]
 * shows the calendar in a popover (default), a bottom sheet, or (`Auto`) a sheet on small touch screens. [required] is
 * reported in [DatePickerRootState.valueMissing]. [invalid] (or an invalid `Field`) shows it as invalid on the trigger
 * and the inputs.
 *
 * Inside a `Form` it submits ISO dates under [name] or the `Field`'s name (two entries for a range); a reset returns to
 * [defaultValue] (reason `Reset`), a restore writes saved dates back (reason `Restore`), and [required] blocks a
 * submission while there is no complete value.
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 *
 * Every part that emits an element takes a `render` that draws it with an element of the app (see [PartRender]), and
 * the part scope carries the [DatePickerApi] of this instance as `api`, for parts the app writes on it.
 *
 * For agents the trigger (without one, the input) declares the named actions `setOpen(open)`, `setValue(date…)` (one
 * `YYYY-MM-DD` date, or the two ends of a range), `clear`, `setMonth(month)` (`YYYY-MM`), `previous` and `next`, off
 * until the app's policy lists them (`date-picker.setValue`). All are refused while it is disabled; closing when it is
 * not [dismissible]; opening, `setValue`
 * and `clear` while it is read-only; a date that cannot be picked; `clear` while a picked day is hidden from the agent
 * and `setValue` of such a day; the month actions while the popup is closed and beyond
 * [min] and [max]; and nothing opens in a suppressed `PopupHost`. Changes report `ChangeSource.Agent` with the
 * `Imperative` reasons. The value an agent is told leaves out a picked day that is hidden from it, and a range with such
 * an end altogether.
 *
 * Name the days agents must not see in [agentHidden]: it holds for any month, also if the popup was never opened. A mark
 * on a `CalendarDay`'s `modifier` holds only while that day is composed.
 */
@Composable
public fun DatePicker(
    value: Controlled<IsoDate?>? = null,
    defaultValue: IsoDate? = null,
    onValueChange: ((IsoDate?, ChangeDetails<DateValueReason>) -> Unit)? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<DatePickerOpenReason>) -> Unit)? = null,
    month: IsoDate? = null,
    defaultMonth: IsoDate? = null,
    onMonthChange: ((IsoDate, ChangeDetails<MonthChangeReason>) -> Unit)? = null,
    closeOnSelect: Boolean = true,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    min: IsoDate? = null,
    max: IsoDate? = null,
    unavailable: DateMatcher? = null,
    agentHidden: DateMatcher? = null,
    minDays: Int? = null,
    maxDays: Int? = null,
    allowUnavailable: Boolean = false,
    months: Int = 1,
    pageBy: PageBy = PageBy.Month,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    locale: String? = null,
    weekStartsOn: Int? = null,
    pattern: DatePattern = if (locale != null) com.mikepenz.uisdk.core.date.datePattern(locale) else DatePattern.MonthDayYear,
    names: DateNames = DateNames.English,
    weekdayFormat: WeekdayFormat = WeekdayFormat.Short,
    monthFormat: NameStyle = NameStyle.Long,
    fixedWeeks: Boolean = false,
    showOutsideDays: Boolean = true,
    today: IsoDate? = null,
    timeZone: String? = null,
    presentation: Presentation = Presentation.Popover,
    controller: Controller<DatePickerApi>? = null,
    name: String? = null,
    content: @Composable DatePickerScope.(DatePickerRootState) -> Unit,
) {
    DatePickerImpl(
        mode = CalendarMode.Single,
        value = value?.let { it.value?.let(DateSelection::Single) ?: DateSelection.Empty },
        defaultValue = defaultValue?.let(DateSelection::Single) ?: DateSelection.Empty,
        onValueChange = onValueChange?.let { cb -> { selection, details -> cb((selection as? DateSelection.Single)?.date, details) } },
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        month = month,
        defaultMonth = defaultMonth,
        onMonthChange = onMonthChange,
        closeOnSelect = closeOnSelect,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        min = min,
        max = max,
        unavailable = unavailable,
        agentHidden = agentHidden,
        minDays = minDays,
        maxDays = maxDays,
        allowUnavailable = allowUnavailable,
        months = months,
        pageBy = pageBy,
        disabled = disabled,
        readOnly = readOnly,
        required = required,
        invalid = invalid,
        locale = locale,
        weekStartsOn = weekStartsOn,
        pattern = pattern,
        names = names,
        weekdayFormat = weekdayFormat,
        monthFormat = monthFormat,
        fixedWeeks = fixedWeeks,
        showOutsideDays = showOutsideDays,
        today = today,
        timeZone = timeZone,
        presentation = presentation,
        controller = controller,
        name = name,
        content = content,
    )
}

/** A [DatePicker] that selects a date range; the other parameters are the ones [DatePicker] documents. */
@Composable
public fun DateRangePicker(
    value: Controlled<DateRange?>? = null,
    defaultValue: DateRange? = null,
    onValueChange: ((DateRange?, ChangeDetails<DateValueReason>) -> Unit)? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<DatePickerOpenReason>) -> Unit)? = null,
    month: IsoDate? = null,
    defaultMonth: IsoDate? = null,
    onMonthChange: ((IsoDate, ChangeDetails<MonthChangeReason>) -> Unit)? = null,
    closeOnSelect: Boolean = true,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    min: IsoDate? = null,
    max: IsoDate? = null,
    unavailable: DateMatcher? = null,
    agentHidden: DateMatcher? = null,
    minDays: Int? = null,
    maxDays: Int? = null,
    allowUnavailable: Boolean = false,
    months: Int = 1,
    pageBy: PageBy = PageBy.Month,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    locale: String? = null,
    weekStartsOn: Int? = null,
    pattern: DatePattern = if (locale != null) com.mikepenz.uisdk.core.date.datePattern(locale) else DatePattern.MonthDayYear,
    names: DateNames = DateNames.English,
    weekdayFormat: WeekdayFormat = WeekdayFormat.Short,
    monthFormat: NameStyle = NameStyle.Long,
    fixedWeeks: Boolean = false,
    showOutsideDays: Boolean = true,
    today: IsoDate? = null,
    timeZone: String? = null,
    presentation: Presentation = Presentation.Popover,
    controller: Controller<DatePickerApi>? = null,
    name: String? = null,
    content: @Composable DatePickerScope.(DatePickerRootState) -> Unit,
) {
    DatePickerImpl(
        mode = CalendarMode.Range,
        value = value?.let { it.value?.let(DateSelection::Span) ?: DateSelection.Empty },
        defaultValue = defaultValue?.let(DateSelection::Span) ?: DateSelection.Empty,
        onValueChange = onValueChange?.let { cb -> { selection, details -> cb((selection as? DateSelection.Span)?.range, details) } },
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        month = month,
        defaultMonth = defaultMonth,
        onMonthChange = onMonthChange,
        closeOnSelect = closeOnSelect,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        min = min,
        max = max,
        unavailable = unavailable,
        agentHidden = agentHidden,
        minDays = minDays,
        maxDays = maxDays,
        allowUnavailable = allowUnavailable,
        months = months,
        pageBy = pageBy,
        disabled = disabled,
        readOnly = readOnly,
        required = required,
        invalid = invalid,
        locale = locale,
        weekStartsOn = weekStartsOn,
        pattern = pattern,
        names = names,
        weekdayFormat = weekdayFormat,
        monthFormat = monthFormat,
        fixedWeeks = fixedWeeks,
        showOutsideDays = showOutsideDays,
        today = today,
        timeZone = timeZone,
        presentation = presentation,
        controller = controller,
        name = name,
        content = content,
    )
}

@Composable
private fun DatePickerImpl(
    mode: CalendarMode,
    value: DateSelection? = null,
    defaultValue: DateSelection = DateSelection.Empty,
    onValueChange: ((DateSelection, ChangeDetails<DateValueReason>) -> Unit)? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<DatePickerOpenReason>) -> Unit)? = null,
    month: IsoDate? = null,
    defaultMonth: IsoDate? = null,
    onMonthChange: ((IsoDate, ChangeDetails<MonthChangeReason>) -> Unit)? = null,
    closeOnSelect: Boolean = true,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    min: IsoDate? = null,
    max: IsoDate? = null,
    unavailable: DateMatcher? = null,
    agentHidden: DateMatcher? = null,
    minDays: Int? = null,
    maxDays: Int? = null,
    allowUnavailable: Boolean = false,
    months: Int = 1,
    pageBy: PageBy = PageBy.Month,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    locale: String? = null,
    weekStartsOn: Int? = null,
    pattern: DatePattern = if (locale != null) com.mikepenz.uisdk.core.date.datePattern(locale) else DatePattern.MonthDayYear,
    names: DateNames = DateNames.English,
    weekdayFormat: WeekdayFormat = WeekdayFormat.Short,
    monthFormat: NameStyle = NameStyle.Long,
    fixedWeeks: Boolean = false,
    showOutsideDays: Boolean = true,
    today: IsoDate? = null,
    timeZone: String? = null,
    presentation: Presentation = Presentation.Popover,
    controller: Controller<DatePickerApi>? = null,
    name: String? = null,
    content: @Composable DatePickerScope.(DatePickerRootState) -> Unit,
) {
    val runtime = remember { DatePickerRuntime() }
    runtime.reporter = rememberChangeReporter()
    val off = fieldDisabled(disabled)
    runtime.reporter?.editable = { !off && !readOnly }
    val day = remember(today, timeZone) { resolveToday(today, timeZone) }
    runtime.required = required
    runtime.invalid = fieldInvalid(invalid)
    val config = CalendarConfig(
        mode = mode,
        min = min,
        max = max,
        unavailable = unavailable,
        disabled = off,
        readOnly = readOnly,
        months = months,
        pageBy = pageBy,
        weekStartsOn = weekStartsOn ?: locale?.let(::firstDayOfWeek) ?: 0,
        fixedWeeks = fixedWeeks,
        showOutsideDays = showOutsideDays,
        today = day,
        minDays = minDays,
        maxDays = maxDays,
        allowUnavailable = allowUnavailable,
    )
    runtime.onValueChange = onValueChange
    runtime.onOpenChange = onOpenChange
    runtime.onMonthChange = onMonthChange
    runtime.calendar.rtl = isRtl()
    runtime.calendar.display = CalendarDisplay(names, weekdayFormat, monthFormat)
    runtime.calendar.agentHidden = agentHidden
    runtime.configure(PickerBuildKey(config, pattern, names, closeOnSelect), value, defaultValue, open, defaultOpen, month, defaultMonth)
    runtime.calendar.revision.read()
    // Focus-out is watched below: moving focus from one grid cell to the next is momentarily "nothing focused".
    val preset = remember { popoverPreset.copy(closesOnFocusOut = false) }
    val popup = rememberPopup(
        preset = preset,
        open = runtime.picker.open,
        onOpenChange = { isOpen, details ->
            val reason = details.reason
            val escaped = reason == PopupReason.EscapeKey || reason == PopupReason.Back
            if (!isOpen && escaped && runtime.picker.calendar.anchor != null) {
                // Escape or Back cancels an unfinished range first.
                runtime.mutate { it.calendar.cancelRange() }
                details.cancel()
            } else {
                val accepted = runtime.mutate { if (isOpen) it.open(reason.toOpenReason()) else it.close(reason.toOpenReason()) }
                if (!accepted) details.cancel()
            }
        },
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        presentation = presentation,
        // The picker reports `open` itself: it also closes without the popup asking.
        observed = false,
    )
    val layers = LocalLayerHost.current
    runtime.suppressed = layers?.suppressed == true
    runtime.dismissible = dismissible
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    runtime.actions.actions = remember(runtime, gate) { datePickerActions(gate, runtime) }
    LaunchedEffect(runtime, popup, layers) {
        var inside = false
        var wasOpen = false
        snapshotFlow {
            runtime.calendar.revision.read()
            Triple(runtime.picker.open, runtime.contentFocused, runtime.triggerFocused) to (layers?.suppressed == true)
        }.collectLatest { (focus, suppressed) ->
            val (isOpen, inContent, onTrigger) = focus
            when {
                // The host took the focus, the user didn't move it away.
                suppressed -> inside = false
                !isOpen -> {
                    val reason = runtime.lastCloseReason
                    val keepsFocusAway = reason == DatePickerOpenReason.OutsidePress || reason == DatePickerOpenReason.FocusOut
                    if (wasOpen && inside && !keepsFocusAway) popup.focusTrigger()
                    inside = false
                }
                inContent || onTrigger -> inside = true
                inside -> {
                    delay(FOCUS_OUT_DELAY_MILLIS)
                    if (runtime.mutate { it.close(DatePickerOpenReason.FocusOut) }) inside = false
                }
            }
            wasOpen = isOpen
        }
    }
    val api = remember(runtime) { DatePickerApi(runtime) }
    controller?.AttachEffect(api)
    val scope = remember(runtime, popup, api) { DatePickerScope(runtime, popup, api) }
    FormControlEffect(
        values = {
            runtime.calendar.revision.read()
            selectionValues(runtime.picker.selection)
        },
        name = name,
        disabled = off,
        required = required,
        invalid = {
            runtime.calendar.revision.read()
            val core = runtime.picker.calendar
            runtime.picker.invalid || selectionDates(runtime.picker.selection).any { core.isDisabled(it) || core.isUnavailable(it) }
        },
        onReset = {
            resetTarget(value != null, defaultValue, DateSelection.Empty)?.let { default ->
                runtime.resetText()
                val _ = runtime.mutate { it.reset(default) }
            }
        },
        onRestore = { values ->
            restoredSelection(values, mode)?.let { restored ->
                runtime.resetText()
                val _ = runtime.mutate { it.restore(restored) }
            }
        },
        focus = {
            val typed = runtime.textInputs[false]
            val segmented = runtime.inputs[false]?.target
            when {
                typed != null -> typed.tryFocus()
                segmented != null -> segmented.focus()
                else -> {
                    val _ = popup.focusTrigger()
                }
            }
        },
    )
    val picker = runtime.picker
    val info = DatePickerRootState(picker.selection, mode, picker.open, off, readOnly, runtime.invalid || picker.invalid, required)
    scope.content(info)
}

private fun selectionDates(selection: DateSelection): List<IsoDate> = when (selection) {
    is DateSelection.Single -> listOf(selection.date)
    is DateSelection.Span -> listOf(selection.range.start, selection.range.end)
    is DateSelection.Multiple -> selection.dates.toList()
    DateSelection.Empty -> emptyList()
}
