package com.mikepenz.uisdk.compose.semantics

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import com.mikepenz.uisdk.core.color.ColorChannel
import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSegmentType
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.formatDate
import com.mikepenz.uisdk.core.date.formatDateRange
import com.mikepenz.uisdk.core.drag.ReorderMessage
import com.mikepenz.uisdk.core.drag.TransferMessage
import com.mikepenz.uisdk.core.drag.TreeReorderMessage
import com.mikepenz.uisdk.core.drag.reorderMessage
import com.mikepenz.uisdk.core.drag.transferMessage
import com.mikepenz.uisdk.core.drag.treeReorderMessage
import com.mikepenz.uisdk.core.move.MoveMessage
import com.mikepenz.uisdk.core.move.ResizeEdge
import com.mikepenz.uisdk.core.move.ResizeMessage
import com.mikepenz.uisdk.core.move.SpansMessage
import com.mikepenz.uisdk.core.move.moveMessage
import com.mikepenz.uisdk.core.move.resizeMessage
import com.mikepenz.uisdk.core.selection.CellBounds
import com.mikepenz.uisdk.core.selection.cellRangeMessage
import com.mikepenz.uisdk.core.selection.lassoMessage

/**
 * The words the SDK itself gives a screen reader, to translate or reword through [LocalScreenReaderStrings]: state
 * text, the names it gives parts that have no text of yours, and the errors of the date fields. Agents do not read state
 * text, except as the value of an element that has a range; the names they read like any other name.
 *
 * A part or `rememberX` that takes such words as a parameter (a `label`, an `announcement` or a `message`) reads them
 * from here while the parameter is `null`. A word that
 * takes [DateNames] gets the `names` of the calendar, date picker or date field that says it.
 *
 * Which of the first words are read depends on the platform: [expanded] and [collapsed] everywhere but Android (which
 * says them from the `expand` and `collapse` actions; where there is no such action, as on a `UiRole.TreeItem` given to
 * `uiRole` or a collapsible's trigger, they are read on Android too), [level] on a `uiRole` tree item everywhere and on
 * an iOS tree row below the first level, and [checked], [notChecked], [mixed] and [position] on iOS only, where the
 * platform has no role that says it. The rest are read everywhere.
 *
 * Where a part reads a word in lower case (tree rows, accordion, waterfall and navigation menu triggers for [expanded]
 * and [collapsed]; tree rows for [loading], [failedToLoad] and [pending]; an avatar's image for [idle], [loading],
 * [loaded] and [error]; a busy feed for [busy]), it lowers the word given here.
 *
 * Keep one instance: a new one on every recomposition makes everything that reads it update.
 */
@Immutable
public class ScreenReaderStrings(
    /** A popup trigger, a section, a tree row or a `UiRole.TreeItem` that is open. */
    public val expanded: String = "Expanded",
    /** The counterpart of [expanded]. */
    public val collapsed: String = "Collapsed",
    /** A checked checkbox or checkable menu item. */
    public val checked: String = "Checked",
    /** An unchecked one. */
    public val notChecked: String = "Not checked",
    /** A checkbox that is partly checked. */
    public val mixed: String = "Mixed",
    /** The depth of a tree item, `1` for the top. */
    public val level: (level: Int) -> String = { "Level $it" },
    /** Where an item is among its siblings, [position] counted from `1`. */
    public val position: (position: Int, count: Int) -> String = { position, count -> "$position of $count" },
    /** A button whose action is running, and a feed timeline that is loading more. */
    public val busy: String = "Busy",
    /** A menu item, toast, tree row or image that is loading. */
    public val loading: String = "Loading",
    /** A tree row whose children could not be loaded. */
    public val failedToLoad: String = "Failed to load",
    /** A tree row whose children are still to be loaded. */
    public val pending: String = "Pending",
    /** The pagination or navigation menu link of the page shown. */
    public val currentPage: String = "current page",
    /** The step of a stepper or timeline in progress. */
    public val currentStep: String = "current step",
    /** A step of a stepper that is done. */
    public val completed: String = "completed",
    /** A step of a stepper that is still to come. */
    public val upcoming: String = "upcoming",
    /** The orientation of a separator. */
    public val horizontal: String = "horizontal",
    /** The counterpart of [horizontal]. */
    public val vertical: String = "vertical",
    /** A listbox option or sortable item that was picked up to be moved. */
    public val pickedUp: String = "Picked up",
    /** Today in a calendar. */
    public val today: String = "Today",
    /** A calendar day that cannot be chosen. */
    public val unavailable: String = "Unavailable",
    /** The first day of a selected range. */
    public val rangeStart: String = "Range start",
    /** The last day of a selected range. */
    public val rangeEnd: String = "Range end",
    /** A color field whose color is outside the gamut it is shown in. */
    public val outOfGamut: String = "Out of gamut",
    /** The size of an image cropper's selection, in image pixels. */
    public val cropSize: (width: Int, height: Int) -> String = { width, height -> "Crop $width by $height" },
    /** A toast without a type. */
    public val defaultToast: String = "Default",
    /** A success toast. */
    public val success: String = "Success",
    /** An info toast. */
    public val info: String = "Info",
    /** A warning toast. */
    public val warning: String = "Warning",
    /** An error toast, and an avatar image that failed. */
    public val error: String = "Error",
    /** An avatar image that has not started to load. */
    public val idle: String = "Idle",
    /** An avatar image that is shown. */
    public val loaded: String = "Loaded",
    /** The name of a day in a calendar or date picker: `Friday, October 16, 2026`. */
    public val calendarDay: (date: IsoDate, names: DateNames) -> String = { date, names -> formatDate(date, "EEEE, MMMM d, yyyy", names) },
    /** The error of a required field of a form that is left empty, when it has no text of its own. */
    public val valueMissing: String = "This field is required",
    /** A date picker's popup, unless it has a `title`, and its trigger while nothing is chosen. */
    public val chooseDate: String = "Choose date",
    /** A date picker's trigger once a day is chosen: `Choose date, October 16, 2026`. */
    public val chosenDate: (date: IsoDate, names: DateNames) -> String = { date, names ->
        "Choose date, ${formatDate(date, "MMMM d, yyyy", names)}"
    },
    /** A date picker's trigger once a range is chosen: `Choose date, Oct 16 – 20, 2026`. */
    public val chosenRange: (range: DateRange, names: DateNames) -> String = { range, names ->
        "Choose date, ${formatDateRange(range.start, range.end, names)}"
    },
    /** The input of a date picker for one date. */
    public val dateInput: String = "Date",
    /** The first input of a date picker for a range. */
    public val startDateInput: String = "Start date",
    /** The second input of a date picker for a range. */
    public val endDateInput: String = "End date",
    /** The button that clears a date picker. */
    public val clearDate: String = "Clear date",
    /** The error of a date picker's input whose text is no date that can be picked. */
    public val invalidDate: String = "Enter a valid date.",
    /** The name of a segment of a date or time field; a literal between segments has none. */
    public val dateSegment: (type: DateSegmentType) -> String = { type ->
        when (type) {
            DateSegmentType.Year -> "year"
            DateSegmentType.Month -> "month"
            DateSegmentType.Day -> "day"
            DateSegmentType.Hour -> "hour"
            DateSegmentType.Minute -> "minute"
            DateSegmentType.Second -> "second"
            DateSegmentType.DayPeriod -> "AM/PM"
            DateSegmentType.Literal -> ""
        }
    },
    /** The error of the segments of a date or time field whose value is not valid. */
    public val invalidValue: String = "Invalid value",
    /** The zoom of a viewport, in percent: its state text and what a zoom key announces. */
    public val zoom: (percent: Int) -> String = { "Zoom $it%" },
    /** The port a connection is being drawn from. */
    public val connecting: String = "Connecting",
    /** The port a connection would end at now. */
    public val connectHere: String = "Connect here",
    /** A port the connection being drawn can end at. */
    public val canConnect: String = "Can connect",
    /** A resizable group of panels. */
    public val resizablePanels: String = "Resizable panels",
    /** The button that removes a file of a file input, named after it. */
    public val removeFile: (name: String) -> String = { "Remove $it" },
    /** Where an image cropper's selection is and how large, in image pixels. */
    public val cropArea: (width: Int, height: Int, x: Int, y: Int) -> String = { width, height, x, y -> "Crop $width by $height at $x, $y" },
    /** The name of a handle of an image cropper's selection. */
    public val cropHandle: (handle: ResizeEdge) -> String = { "Resize ${it.name.lowercase()}" },
    /** The name of a color channel, by its [ColorChannel.id]: the thumbs and the channel inputs of a color picker. */
    public val colorChannel: (channel: ColorChannel) -> String = { channel -> channel.id.replaceFirstChar { it.uppercase() } },
    /** The name of the thumb of a color area, from the [colorChannel] of its two axes. */
    public val colorChannelPair: (x: String, y: String) -> String = { x, y -> "$x and $y" },
    /** A tree row whose children are being loaded, by its label. */
    public val loadingItem: (label: String) -> String = { "Loading $it" },
    /** A tree row whose children could not be loaded, by its label. */
    public val itemFailedToLoad: (label: String) -> String = { "$it failed to load" },
    /** The button that shows the month before in a calendar. */
    public val previousMonth: String = "Previous month",
    /** The button that shows the month after. */
    public val nextMonth: String = "Next month",
    /** The region toasts are shown in. */
    public val notifications: String = "Notifications",
    /** The button that picks a color from the screen. */
    public val pickColorFromScreen: String = "Pick color from screen",
    /** An image cropper's selection. */
    public val cropSelection: String = "Crop selection",
    /** An image cropper's zoom slider. */
    public val zoomControl: String = "Zoom",
    /** An image cropper's rotate button. */
    public val rotate: String = "Rotate",
    /** An image cropper's button that mirrors left to right. */
    public val flipHorizontally: String = "Flip horizontally",
    /** An image cropper's button that mirrors top to bottom. */
    public val flipVertically: String = "Flip vertically",
    /** An invalid field without an error text of its own. */
    public val invalid: String = "Invalid",
    /** How many matches a list's filter left. */
    public val results: (count: Int) -> String = { count ->
        when (count) {
            0 -> "No results"
            1 -> "1 result"
            else -> "$count results"
        }
    },
    /** A selected value that was removed, by its label. */
    public val removed: (label: String) -> String = { "$it removed" },
    /** What follows the selected labels that fit, for the rest. */
    public val moreValues: (count: Int) -> String = { "and $it more" },
    /** Files a file input took in. */
    public val filesAdded: (count: Int) -> String = { if (it == 1) "1 file added." else "$it files added." },
    /** Files a file input refused. */
    public val filesRejected: (count: Int) -> String = { if (it == 1) "1 file rejected." else "$it files rejected." },
    /** Several files removed from a file input. */
    public val filesRemoved: (count: Int) -> String = { "$it files removed." },
    /** One file removed from a file input, by name. */
    public val fileRemoved: (name: String) -> String = { "Removed $it." },
    /** What [rememberMove][com.mikepenz.uisdk.compose.move.rememberMove] announces. */
    public val moveMessage: (MoveMessage) -> String = ::moveMessage,
    /** What a resize announces. */
    public val resizeMessage: (ResizeMessage) -> String = ::resizeMessage,
    /** What a preview announces. */
    public val previewMessage: (name: String) -> String = { "Previewing $it. Enter to keep it." },
    /** What spans announce. */
    public val spansMessage: (SpansMessage<*>) -> String = { com.mikepenz.uisdk.core.move.spansMessage(it) },
    /** What a reorder announces. */
    public val reorderMessage: (ReorderMessage) -> String = ::reorderMessage,
    /** What a tree reorder announces. */
    public val treeReorderMessage: (TreeReorderMessage) -> String = ::treeReorderMessage,
    /** What a transfer announces. */
    public val transferMessage: (TransferMessage) -> String = ::transferMessage,
    /** What a lasso announces, for the number of items selected. */
    public val lassoMessage: (count: Int) -> String = ::lassoMessage,
    /** What a cell range announces. */
    public val cellRangeMessage: (CellBounds) -> String = ::cellRangeMessage,
)

/** The [ScreenReaderStrings] in use below. Provide your own to localize them. */
public val LocalScreenReaderStrings: ProvidableCompositionLocal<ScreenReaderStrings> = compositionLocalOf { ScreenReaderStrings() }
