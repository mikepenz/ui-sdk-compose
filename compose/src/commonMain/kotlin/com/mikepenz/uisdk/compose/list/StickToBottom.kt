package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.mikepenz.uisdk.compose.nav.onPreviewNavKey
import com.mikepenz.uisdk.core.list.StickToBottomSnapshot
import com.mikepenz.uisdk.core.list.StickToBottomState
import com.mikepenz.uisdk.core.list.createStickToBottom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * `createStickToBottom` over a `LazyColumn` (chat log, terminal): follows new rows while the reader is at the end,
 * keeps their place when they scroll up and tells whether to offer a jump-to-latest button.
 *
 * Create it with [rememberStickToBottom] and apply [stickToBottom] to the list. The state reads are snapshot state.
 */
@Stable
public class StickToBottomHandle internal constructor(
    /** The wrapped list. */
    public val listState: LazyListState,
    internal val core: StickToBottomState,
    private val scope: CoroutineScope,
) {
    private var snapshotState by mutableStateOf(core.get())

    internal fun publish(next: StickToBottomSnapshot) {
        snapshotState = next
    }

    /** The current [StickToBottomSnapshot] (following / atBottom / unseen). */
    public val snapshot: StickToBottomSnapshot get() = snapshotState

    /** `true` while new rows scroll into view. */
    public val following: Boolean get() = snapshotState.following

    /** `true` while the end of the list is in view (within the threshold). */
    public val atBottom: Boolean get() = snapshotState.atBottom

    /** `true` when rows arrived below the viewport while the reader was away. */
    public val unseen: Boolean get() = snapshotState.unseen

    /** `true` when a jump-to-latest button should be shown: not following and not at the end. */
    public val showJumpButton: Boolean get() = snapshotState.showJumpButton

    /** Scrolls to the end and resumes following. */
    public suspend fun scrollToBottom() {
        scrollToBottom(smooth = false)
    }

    /** Scrolls to the end, gliding there with [smooth], and resumes following. */
    public suspend fun scrollToBottom(smooth: Boolean) {
        val last = listState.layoutInfo.totalItemsCount - 1
        core.scrollToBottom()
        if (last < 0) return
        if (smooth) listState.animateScrollToItem(last)
        scrollToEnd(listState)
    }

    /** [scrollToBottom] from a non-suspending click handler. */
    public fun jumpToBottom() {
        scope.launch { scrollToBottom() }
    }

    /** [scrollToBottom] with a glide from a non-suspending click handler. */
    public fun jumpToBottom(smooth: Boolean) {
        scope.launch { scrollToBottom(smooth) }
    }

    /**
     * Call just before adding content above what the reader sees (an older page of history): they keep their place. Rows
     * with stable `key`s keep it by themselves; this covers rows without keys and headers that grow.
     */
    public fun prepend() {
        core.prepend()
    }

    /** Stops following, as if the reader had scrolled up. */
    public fun release() {
        core.release()
    }
}

private suspend fun scrollToEnd(state: LazyListState) {
    val last = state.layoutInfo.totalItemsCount - 1
    if (last < 0) return
    state.scrollToItem(last)
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.lastOrNull { it.index == last } ?: return
    val over = item.offset + item.size - (info.viewportEndOffset - info.afterContentPadding)
    if (over > 0) state.scrollBy(over.toFloat())
}

private class Geometry(val measured: Boolean, val total: Int, val lastSize: Int, val viewport: Float, val distance: Float)

/** Samples the list: item count, size of the final row while composed (`0` otherwise), viewport and distance to the end. */
private fun geometryOf(state: LazyListState): Geometry {
    val info = state.layoutInfo
    val visible = info.visibleItemsInfo
    val viewport = (info.viewportEndOffset - info.viewportStartOffset - info.beforeContentPadding - info.afterContentPadding).toFloat()
    val total = info.totalItemsCount
    val measured = info.viewportSize.width > 0 && info.viewportSize.height > 0
    if (visible.isEmpty() || total == 0) return Geometry(measured, total, 0, viewport, 0f)
    val last = visible.last()
    val average = visible.sumOf { it.size }.toFloat() / visible.size
    val toEnd = last.offset + last.size - (info.viewportEndOffset - info.afterContentPadding)
    val distance = max(0f, toEnd + (total - 1 - last.index) * average)
    return Geometry(measured, total, if (last.index == total - 1) last.size else 0, viewport, distance)
}

/**
 * Remembers a [StickToBottomHandle] for [state]. [threshold] pixels from the end still count as at the bottom;
 * with [initial] `false` the log starts away from the end and follows once the reader reaches it.
 *
 * The distance from the end is exact while the last row is composed and estimated from the visible rows otherwise;
 * rows added or resized at the end scroll into view while following.
 */
@Composable
public fun rememberStickToBottom(
    state: LazyListState,
    threshold: Float = 24f,
    initial: Boolean = true,
): StickToBottomHandle {
    val scope = rememberCoroutineScope()
    val controller = remember(state, threshold, initial) {
        lateinit var self: StickToBottomHandle
        val core = createStickToBottom(threshold.toDouble(), initial) { self.publish(it) }
        self = StickToBottomHandle(state, core, scope)
        self
    }
    LaunchedEffect(controller) {
        var total = -1
        var lastSize = 0
        var distance = 0.0
        var content = 0.0
        var started = false
        snapshotFlow { geometryOf(state) }.collect { g ->
            if (!g.measured) return@collect
            val viewport = g.viewport.toDouble()
            val dist = g.distance.toDouble()
            val resized = lastSize != 0 && g.lastSize != 0 && g.lastSize != lastSize
            val contentChanged = total >= 0 && (g.total != total || resized)
            if (g.lastSize != 0) lastSize = g.lastSize
            if (total < 0) content = viewport + dist
            total = g.total
            if (contentChanged) {
                // Rows arrived or the final row changed: the model grows by what the end moved away.
                content += max(0.0, dist - distance)
                distance = dist
                val offset = content - viewport - dist
                val target = controller.core.onContentChange(viewport, content, offset)
                if (target != null) {
                    // Not following, the core only moves the scroller to keep the reader's place after a prepend.
                    if (controller.core.get().following) scrollToEnd(state) else state.scrollBy((target - offset).toFloat())
                }
            } else {
                distance = dist
                controller.core.onScroll(content - viewport - dist, viewport, content)
                if (total >= 0 && initial && !started) {
                    started = true
                    scrollToEnd(state)
                }
            }
        }
    }
    return controller
}

/**
 * Wires the user intents that release the follow before the scroll happens: the wheel scrolling up and the ArrowUp,
 * PageUp and Home keys. Dragging or flinging up is detected from the list's scroll position. Keys are not consumed.
 */
@Composable
public fun Modifier.stickToBottom(handle: StickToBottomHandle): Modifier =
    this
        .onPreviewNavKey { event ->
            handle.core.keydown(event)
            false
        }
        .pointerInput(handle) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Scroll) {
                        val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                        handle.core.wheel(dy.toDouble())
                    }
                }
            }
        }
