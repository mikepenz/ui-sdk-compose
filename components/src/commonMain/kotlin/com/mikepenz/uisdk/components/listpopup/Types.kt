package com.mikepenz.uisdk.components.listpopup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.list.ListFilter
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import com.mikepenz.uisdk.core.text.MatchSegment
import com.mikepenz.uisdk.core.text.fuzzyScore

/**
 * Shared building blocks of the list-popup components (Select, Combobox, Autocomplete, Command): the item state, the
 * async status, the state of the popup content and the extra semantics.
 */

/** State of one option of a list (`data-selected`, `data-highlighted`, `data-disabled`). */
@Stable
public data class OptionState(
    /** The option is part of the value. */
    val selected: Boolean,
    /** The option holds the keyboard highlight (focus itself stays where it was, e.g. in the input). */
    val highlighted: Boolean,
    /** The option cannot be chosen (disabled itself, or the selection limit was reached). */
    val disabled: Boolean,
    /** Its position among the matching options (`aria-posinset` - 1), for virtualized and numbered lists. */
    val index: Int = -1,
    /** Hover, press and focus of the option element. */
    val interaction: InteractionState = InteractionState(),
)

/** Loading state of externally supplied options (ui-sdk `AsyncOptionsStatus`). */
public enum class OptionsStatus {
    /** Nothing is loading. */
    Idle,

    /** Options are loading; the list is `aria-busy`. */
    Loading,

    /** The last load failed. */
    Error,
}

/**
 * State of a list popup's content part: whether it is [open] (false while animating out), where it was placed
 * (side/align after flipping, `--anchor-width`, `--available-height`, in pixels) and the transition flags.
 */
@Stable
public data class ListPopupState(
    /** The popup is open; `false` during an exit transition. */
    val open: Boolean,
    /** The side the content ended up on after flipping; `null` before the first placement. */
    val side: Side?,
    /** The alignment along that side; `null` before the first placement. */
    val align: Align?,
    /** Width of the anchor in pixels (`--anchor-width`); `0` before placement. */
    val anchorWidth: Float,
    /** Height of the anchor in pixels (`--anchor-height`). */
    val anchorHeight: Float,
    /** Room to the window edge on the chosen side in pixels (`--available-width`). */
    val availableWidth: Float,
    /** Room to the window edge on the chosen side in pixels (`--available-height`). */
    val availableHeight: Float,
    /** First frame after mounting (`data-starting-style`). */
    val startingStyle: Boolean,
    /** Closing but still mounted (`data-ending-style`). */
    val endingStyle: Boolean,
    /** Presented as a bottom sheet (`data-presentation="sheet"`), see the root's `presentation`. */
    val sheet: Boolean = false,
)

/** State of an empty-result part: whether options [loading], whether the list is [empty] and the [query] that matched nothing. */
@Stable
public data class EmptyState(val loading: Boolean, val empty: Boolean, val query: String)

/** State of a status part: the async [status], [loading] and the number of matching options ([count]). */
@Stable
public data class StatusState(val status: OptionsStatus, val loading: Boolean, val count: Int)

/** State of an item's text part: the label cut into [segments] (matched parts flagged) and whether anything [matched]. */
@Stable
public data class ItemTextState(val text: String, val segments: List<MatchSegment>, val matched: Boolean)

/** A change of a list worth telling a screen reader about, handed to the `announcement` parameter of a root. */
public sealed interface ListAnnouncement {
    /** Typing paused: [count] options match [query]; [loading] while more are on the way (said again once they arrive). */
    public data class Results(val count: Int, val query: String, val loading: Boolean) : ListAnnouncement

    /** A chip with [label] was removed (Combobox). */
    public data class Removed(val label: String) : ListAnnouncement
}

/** The messages of ui-sdk, in the words of [strings], in English: `"3 results"`, `"1 result"`, `"No results"`, `"Loading"`, `"France removed"`. */
public fun defaultListAnnouncement(change: ListAnnouncement, strings: ScreenReaderStrings = ScreenReaderStrings()): String? = when (change) {
    is ListAnnouncement.Removed -> strings.removed(change.label)
    is ListAnnouncement.Results -> if (change.loading) strings.loading else strings.results(change.count)
}

/** Semantics keys of the list-popup components. */
public object PickerSemantics {
    /** `aria-activedescendant`: the label of the highlighted option while focus stays in the input. */
    public val ActiveDescendant: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSdkActiveDescendant")
}

/** Writes [PickerSemantics.ActiveDescendant]. */
public var SemanticsPropertyReceiver.activeDescendant: String by PickerSemantics.ActiveDescendant

/** Filter that ranks options by [fuzzyScore] of their label or keywords (the Command default): letters in order match, best first. */
@Suppress("UNCHECKED_CAST") // reads only the label and keywords of an option, never its key
public fun <K : Any> fuzzyFilter(): ListFilter<K> = Fuzzy as ListFilter<K>

/** One instance, for the reason `containsFilter` is one. */
private val Fuzzy = ListFilter<Any> { option, query ->
    if (query.isEmpty()) {
        1.0
    } else {
        (listOf(option.label) + option.keywords).maxOf { fuzzyScore(it, query) }
    }
}

@Composable
internal fun ((ListAnnouncement) -> String?)?.orDefault(): (ListAnnouncement) -> String? {
    val strings = LocalScreenReaderStrings.current
    return remember(this, strings) { this ?: { defaultListAnnouncement(it, strings) } }
}

/** What highlights automatically (ui-sdk `autoHighlight`). */
public enum class AutoHighlight {
    /** Nothing: the highlight only follows the keyboard and pointer. */
    Off,

    /** The first match while typing (`autoHighlight: true`), so Enter chooses it. */
    Typing,

    /** Typing as above, and on open the selected option or else the first (`"always"`). */
    Always,

    /** On open only the selected option (`"selected"`). */
    Selected,
}
