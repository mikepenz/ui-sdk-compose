package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.LocalPinnableContainer
import com.mikepenz.uisdk.core.list.ScrollAlign

/**
 * Adapter that gives a `LazyColumn`/`LazyRow` the vocabulary of `createVirtualizer`: which rows are rendered, how
 * large the scroller is and `scrollToIndex` with an alignment. The lazy list does the windowing; this adapter only
 * reports and moves it. All reads are snapshot state, so composables that read them recompose on scroll.
 */
@Stable
public class LazyListVirtualizer internal constructor(
    /** The wrapped list state, for anything this adapter does not cover. */
    public val listState: LazyListState,
) {
    private val info get() = listState.layoutInfo

    private val horizontal get() = info.orientation == Orientation.Horizontal

    /** `true` for a `LazyRow`. */
    public val isHorizontal: Boolean get() = horizontal

    /** Total number of rows in the list (rendered or not). */
    public val count: Int get() = info.totalItemsCount

    /** Visible length of the scroller along the scroll axis in pixels, without content padding. */
    public val viewportSize: Int
        get() = (info.viewportEndOffset - info.viewportStartOffset - info.beforeContentPadding - info.afterContentPadding).coerceAtLeast(0)

    /** The indexes of the rows intersecting the viewport (partially visible rows included), or `null` for an empty list. */
    public val visibleRange: IntRange?
        get() {
            val visible = info.visibleItemsInfo.filter { it.end() > info.viewportStartOffset && it.offset < info.viewportEndOffset }
            return if (visible.isEmpty()) null else visible.first().index..visible.last().index
        }

    /** The indexes of rows that are rendered now (a lazy list also composes rows just outside the viewport). */
    public val renderedRange: IntRange?
        get() = info.visibleItemsInfo.let { if (it.isEmpty()) null else it.first().index..it.last().index }

    /** Whether row [index] is at least partly visible. */
    public fun isVisible(index: Int): Boolean = visibleRange?.let { index in it } == true

    private fun LazyListItemInfo.end() = offset + size

    private fun find(index: Int): LazyListItemInfo? = info.visibleItemsInfo.firstOrNull { it.index == index }

    /**
     * Scrolls row [index] into view with [align] (like `scrollToIndex`): `Start`/`End`/`Center` place it on that edge
     * of the viewport; `Auto` (default) scrolls only as far as needed and does nothing when the row is fully visible.
     * Suspends until the list has settled; the row is composed afterwards.
     */
    public suspend fun scrollToIndex(index: Int, align: ScrollAlign = ScrollAlign.Auto) {
        if (count == 0) return
        val target = index.coerceIn(0, count - 1)
        val now = find(target)
        val effective = if (align != ScrollAlign.Auto) {
            align
        } else {
            when {
                now == null -> if (target < (renderedRange?.first ?: 0)) ScrollAlign.Start else ScrollAlign.End
                now.offset < info.viewportStartOffset + info.beforeContentPadding -> ScrollAlign.Start
                now.end() > info.viewportEndOffset - info.afterContentPadding -> ScrollAlign.End
                else -> return
            }
        }
        if (now == null) listState.scrollToItem(target)
        val item = find(target) ?: return
        val startEdge = 0
        val endEdge = info.viewportEndOffset - info.afterContentPadding
        val delta = when (effective) {
            ScrollAlign.Start, ScrollAlign.Auto -> item.offset - startEdge
            ScrollAlign.End -> item.end() - endEdge
            ScrollAlign.Center -> item.offset + item.size / 2 - (startEdge + endEdge) / 2
        }
        if (delta != 0) listState.scrollBy(delta.toFloat())
    }
}

/**
 * Remembers the [LazyListVirtualizer] of [state]. [onEnd] fires once per item count when the last visible row comes
 * within [endThreshold] rows of the end of the list (load the next page), like `createVirtualizer`'s `onEnd`.
 */
@Composable
public fun rememberVirtualizer(
    state: LazyListState,
    onEnd: (() -> Unit)? = null,
    endThreshold: Int = 10,
): LazyListVirtualizer {
    val virtualizer = remember(state) { LazyListVirtualizer(state) }
    val onEndNow by rememberUpdatedState(onEnd)
    LaunchedEffect(virtualizer, endThreshold) {
        var firedFor = -1
        snapshotFlow { virtualizer.count to (virtualizer.renderedRange?.last ?: -1) }.collect { (count, last) ->
            if (count > 0 && count != firedFor && last >= count - 1 - endThreshold) {
                firedFor = count
                onEndNow?.invoke()
            }
        }
    }
    return virtualizer
}

/**
 * ui-sdk `createVirtualizer`'s `keep` for a lazy list: call it in the content of a row and, while [keep] is `true`, the
 * row stays composed after it scrolls away, with what it remembers. A focused row is kept by Compose itself. It keeps a
 * row that has been composed; it cannot compose one that was never shown. Outside a lazy list it does nothing.
 */
@Composable
public fun VirtualKeep(keep: Boolean = true) {
    val container = LocalPinnableContainer.current
    DisposableEffect(container, keep) {
        val pinned = if (keep) container?.pin() else null
        onDispose { pinned?.release() }
    }
}
