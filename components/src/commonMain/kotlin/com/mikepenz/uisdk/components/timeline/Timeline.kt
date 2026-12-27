package com.mikepenz.uisdk.components.timeline

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.PartText
import com.mikepenz.uisdk.components.common.StepStatus
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.roving.RovingGroup
import com.mikepenz.uisdk.components.roving.onPreviewNav
import com.mikepenz.uisdk.components.roving.rememberEntry
import com.mikepenz.uisdk.components.roving.rememberRovingGroup
import com.mikepenz.uisdk.components.roving.rovingGroup
import com.mikepenz.uisdk.components.roving.rovingItem
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.interaction.InteractionState

/** State of the [Timeline] root. */
@Immutable
public data class TimelineState(val orientation: Orientation, val feed: Boolean, val busy: Boolean)

/** State of an item and every part inside it; [index] is `-1` until the item is registered. */
@Immutable
public data class TimelineItemState(
    val status: StepStatus?,
    val orientation: Orientation,
    val index: Int,
    val count: Int,
    val first: Boolean,
    val last: Boolean,
    val interaction: InteractionState,
    /** The `text` of the title or description part, set on the state that part gets. */
    val text: String? = null,
)

/** Imperative API of a timeline (ui-sdk `createTimelineController`). */
public class TimelineApi internal constructor(private val focusValue: (String?) -> Unit) {
    /** Focuses the event with [value], or the event holding the tab stop when `null`. */
    public fun focus(value: String? = null): Unit = focusValue(value)
}

/** Creates the controller to pass to [Timeline]. */
@Composable
public fun rememberTimelineController(): Controller<TimelineApi> = rememberController()

internal class TimelineContext(val group: RovingGroup, val orientation: Orientation, val feed: Boolean)

/**
 * ui-sdk `Timeline`: a list (or [feed]) of events with one tab stop. Tab enters on the `Current` event, else the first
 * (and returns to the last focused one); arrows along [orientation] (Left/Right swap in RTL), Home and End move between
 * events, wrapping with [loop]. Arrows only act while the event itself has focus, controls inside an event keep their keys.
 * In a feed PageDown/PageUp move to the next/previous article, also from inside one (no wrap). [busy] marks a feed that is
 * loading. Slot `timeline`. [render] draws the element of the timeline instead ([PartRender]).
 */
@Composable
public fun Timeline(
    modifier: Modifier = Modifier,
    orientation: Orientation = Orientation.Vertical,
    loop: Boolean = true,
    feed: Boolean = false,
    busy: Boolean = false,
    controller: Controller<TimelineApi>? = null,
    render: PartRender<TimelineState>? = null,
    content: @Composable TimelineScope.(TimelineState) -> Unit,
) {
    val group = rememberRovingGroup(
        orientation = if (orientation == Orientation.Vertical) RovingOrientation.Vertical else RovingOrientation.Horizontal,
        loop = loop,
        remember = true,
        preferredBy = { entries -> entries.firstOrNull { (it.tag as? StepStatus) == StepStatus.Current } },
    )
    val api = remember(group) {
        TimelineApi { value ->
            group.focus(if (value == null) null else group.registry.ordered().firstOrNull { it.value == value })
        }
    }
    controller?.AttachEffect(api)
    val count = group.registry.ordered().size
    val ctx = TimelineContext(group, orientation, feed)
    val scope = remember(api, group, orientation, feed, count) { TimelineScope(api, ctx) }
    val strings = LocalScreenReaderStrings.current
    val wiring = Modifier
        .uiSlot("timeline")
        .semantics {
            collectionInfo = CollectionInfo(rowCount = count, columnCount = 1)
            if (feed && busy) stateDescription = strings.busy.lowercase()
        }
        .onPreviewNav { e ->
            if (!feed || (e.key != NavKey.PageDown && e.key != NavKey.PageUp) || e.primary || e.alt || e.shift) {
                false
            } else {
                val from = group.handle.focusedKey?.let { group.indexOf(it) } ?: -1
                val ordered = group.registry.ordered().filter { it.focusable }
                val fromEntry = ordered.indexOfFirst { it.token === group.handle.focusedKey }
                if (from < 0 || fromEntry < 0) {
                    false
                } else {
                    val target = (fromEntry + if (e.key == NavKey.PageDown) 1 else -1).coerceIn(0, ordered.lastIndex)
                    group.focus(ordered[target])
                    true
                }
            }
        }
        .rovingGroup(group)
    val state = TimelineState(orientation, feed, busy)
    PartElement(render, state, library = modifier, wiring = wiring, content = { scope.content(state) }) { element, inner ->
        if (orientation == Orientation.Vertical) Column(element) { inner() } else Row(element) { inner() }
    }
}

/** Parts of a [Timeline]. */
@UiPartScope
public class TimelineScope internal constructor(
    /** The controller API of this timeline, for parts of your own. */
    public val api: TimelineApi,
    private val ctx: TimelineContext,
) {
    /**
     * One event (`timeline-item`), identified by [value] for `controller.focus`. [status] `Current` marks it as the
     * current step (exposed to accessibility and first tab stop). The event itself is the focus target; [content] lays out
     * the parts. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun TimelineItem(
        modifier: Modifier = Modifier,
        value: String? = null,
        status: StepStatus? = null,
        render: PartRender<TimelineItemState>? = null,
        content: @Composable TimelineItemScope.(TimelineItemState) -> Unit,
    ) {
        val c = ctx
        val entry = rememberEntry(value, false, true)
        entry.tag = status
        var innerFocused by remember { mutableStateOf(false) }
        entry.keepKey = { _ -> innerFocused }
        val interaction = rememberInteractionState()
        val ordered = c.group.registry.ordered()
        val index = ordered.indexOf(entry)
        val state = TimelineItemState(status, c.orientation, index, ordered.size, index == 0, index == ordered.lastIndex && index >= 0, interaction.value)
        val names = remember { TimelineNames() }
        val scope = remember(api, state) { TimelineItemScope(api, state, names) }
        val strings = LocalScreenReaderStrings.current
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("timeline-item")
                .semantics {
                    val spoken = listOfNotNull(names.title, names.time, names.description)
                    if (spoken.isNotEmpty()) this[SemanticsProperties.ContentDescription] = spoken
                    if (index >= 0) collectionItemInfo = CollectionItemInfo(rowIndex = index, rowSpan = 1, columnIndex = 0, columnSpan = 1)
                    if (status == StepStatus.Current) stateDescription = strings.currentStep
                }
                .interactionTracking(interaction, focusable = false)
                .rovingItem(c.group, entry),
            content = { Box(Modifier.onFocusChanged { innerFocused = it.hasFocus }.focusGroup()) { scope.content(state) } },
        )
    }
}

/** The texts an item is named with. */
internal class TimelineNames {
    var title: String? by mutableStateOf(null)
    var time: String? by mutableStateOf(null)
    var description: String? by mutableStateOf(null)
}

/** Parts of a [TimelineScope.TimelineItem]; every part receives the item's state. The `text` of the time, title and description names the item. */
@UiPartScope
public class TimelineItemScope internal constructor(
    /** The controller API of the timeline this event is in, for parts of your own. */
    public val api: TimelineApi,
    private val state: TimelineItemState,
    private val names: TimelineNames,
) {
    /**
     * The dot or icon on the line (`timeline-marker`); decorative. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun TimelineMarker(
        modifier: Modifier = Modifier,
        render: PartRender<TimelineItemState>? = null,
        content: @Composable (TimelineItemState) -> Unit = {},
    ) {
        PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("timeline-marker").hideSubtreeFromAccessibility(), content = { content(state) })
    }

    /**
     * The line to the next event (`timeline-connector`); decorative. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun TimelineConnector(
        modifier: Modifier = Modifier,
        render: PartRender<TimelineItemState>? = null,
        content: @Composable (TimelineItemState) -> Unit = {},
    ) {
        PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("timeline-connector").hideSubtreeFromAccessibility(), content = { content(state) })
    }

    /**
     * The time text (`timeline-time`); [dateTime] is the machine readable date. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun TimelineTime(
        modifier: Modifier = Modifier,
        dateTime: String? = null,
        text: String? = null,
        render: PartRender<TimelineItemState>? = null,
        content: @Composable (TimelineItemState) -> Unit,
    ) {
        DisposableEffect(names, text) {
            names.time = text
            onDispose { names.time = null }
        }
        PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("timeline-time"), content = { content(state) })
    }

    /**
     * The title (`timeline-title`) of the event. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun TimelineTitle(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<TimelineItemState>? = null,
        content: @Composable (TimelineItemState) -> Unit = { PartText(it.text) },
    ) {
        DisposableEffect(names, text) {
            names.title = text
            onDispose { names.title = null }
        }
        val part = state.copy(text = text)
        PartElement(render, part, library = modifier, wiring = Modifier.uiSlot("timeline-title"), content = { content(part) })
    }

    /**
     * The description (`timeline-description`) of the event. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun TimelineDescription(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<TimelineItemState>? = null,
        content: @Composable (TimelineItemState) -> Unit = { PartText(it.text) },
    ) {
        DisposableEffect(names, text) {
            names.description = text
            onDispose { names.description = null }
        }
        val part = state.copy(text = text)
        PartElement(render, part, library = modifier, wiring = Modifier.uiSlot("timeline-description"), content = { content(part) })
    }
}
