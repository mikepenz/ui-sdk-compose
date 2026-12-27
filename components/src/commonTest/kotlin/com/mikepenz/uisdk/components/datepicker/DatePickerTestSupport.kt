package com.mikepenz.uisdk.components.datepicker

import androidx.compose.runtime.Composable
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DatePickerOpenReason
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.MonthChangeReason

internal fun IsoDate?.sel(): DateSelection = this?.let(DateSelection::Single) ?: DateSelection.Empty

internal fun DateRange?.sel(): DateSelection = this?.let(DateSelection::Span) ?: DateSelection.Empty

/** [DatePicker] or [DateRangePicker], by [mode]. */
@Composable
internal fun TestDatePicker(
    mode: CalendarMode,
    today: IsoDate? = null,
    min: IsoDate? = null,
    max: IsoDate? = null,
    unavailable: DateMatcher? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    open: Boolean? = null,
    onOpenChange: ((Boolean, ChangeDetails<DatePickerOpenReason>) -> Unit)? = null,
    onMonthChange: ((IsoDate, ChangeDetails<MonthChangeReason>) -> Unit)? = null,
    onValueChange: (DateSelection, ChangeDetails<DateValueReason>) -> Unit,
    content: @Composable DatePickerScope.(DatePickerRootState) -> Unit,
) {
    if (mode == CalendarMode.Range) {
        DateRangePicker(
            today = today,
            min = min,
            max = max,
            unavailable = unavailable,
            disabled = disabled,
            readOnly = readOnly,
            open = open,
            onOpenChange = onOpenChange,
            onMonthChange = onMonthChange,
            onValueChange = { v, d -> onValueChange(v.sel(), d) },
            content = content,
        )
    } else {
        DatePicker(
            today = today,
            min = min,
            max = max,
            unavailable = unavailable,
            disabled = disabled,
            readOnly = readOnly,
            open = open,
            onOpenChange = onOpenChange,
            onMonthChange = onMonthChange,
            onValueChange = { v, d -> onValueChange(v.sel(), d) },
            content = content,
        )
    }
}
