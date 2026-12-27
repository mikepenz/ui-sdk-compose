package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.nav.onPreviewNavKey
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.list.PickerOption
import com.mikepenz.uisdk.core.list.ScrollPickerReason
import com.mikepenz.uisdk.core.list.ScrollPickerState
import com.mikepenz.uisdk.core.list.createScrollPicker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val SETTLE_DELAY_MS = 120L
private const val DRAG_SLOP = 3f

/**
 * The Compose side of ui-sdk `bindScrollPicker`: a `LazyColumn` or `LazyRow` whose centered row is the value, like a
 * wheel of hours. Rows must share one size; give the list a content padding of half the viewport minus half a row so
 * the first and last can reach the middle. Apply [scrollPicker] to the list.
 */
@Stable
public class ScrollPickerHandle internal constructor(
    /** The wrapped list. */
    public val listState: LazyListState,
    private val scope: CoroutineScope,
) {
    internal lateinit var core: ScrollPickerState
    internal var count: () -> Int = { 0 }
    internal var disabled: (Int) -> Boolean = { false }
    internal var selected: () -> Int = { 0 }
    internal var gliding = false
    internal var dragging = false
    internal var pending = ScrollPickerReason.Scroll
    private var itemSize by mutableStateOf(0)

    /** The selected row. Observable. */
    public val selectedIndex: Int get() = selected()

    /**
     * The scroll position in the core's terms: the content position at the middle of the viewport minus half a viewport,
     * with row `n` starting at `n * stride`. Lazy item offsets are measured from the start of the content area.
     */
    private fun offset(): Double? {
        val info = listState.layoutInfo
        val first = info.visibleItemsInfo.firstOrNull() ?: return null
        itemSize = first.size
        val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2.0
        val stride = first.size + info.mainAxisItemSpacing
        return first.index * stride - first.offset + middle - viewport() / 2.0
    }

    private fun options(): List<PickerOption> {
        val info = listState.layoutInfo
        val stride = (itemSize + info.mainAxisItemSpacing).toDouble()
        return List(count()) { PickerOption(it * stride, itemSize.toDouble(), disabled(it)) }
    }

    internal fun viewport(): Double = listState.layoutInfo.let { (it.viewportEndOffset - it.viewportStartOffset).toDouble() }

    internal fun createCore(onSelect: (Int, ScrollPickerReason) -> Unit) {
        core = createScrollPicker({ options() }, ::viewport, onSelect)
    }

    /**
     * How far row [index] is from the middle, in rows: `0` centered, `1` the next one, fractional while scrolling
     * (ui-sdk `--picker-offset`). Observable.
     */
    public fun offsetOf(index: Int): Float {
        listState.firstVisibleItemScrollOffset
        val at = offset() ?: return (index - selectedIndex).toFloat()
        return core.pickerOffsets(at).getOrElse(index) { 0.0 }.toFloat()
    }

    private suspend fun glideTo(target: Double) {
        val from = offset() ?: return
        gliding = true
        try {
            listState.animateScrollBy((target - from).toFloat())
        } finally {
            gliding = false
        }
    }

    /** Glides the selected row to the middle without selecting the rows passed on the way. */
    internal suspend fun reveal(index: Int, animate: Boolean) {
        offset() ?: return
        val target = core.sync(index) ?: return
        val from = offset() ?: return
        if (abs(target - from) < 1) return
        if (animate) {
            glideTo(target)
        } else {
            gliding = true
            try {
                listState.scrollBy((target - from).toFloat())
            } finally {
                gliding = false
            }
        }
    }

    /** Selects what a scroll brought to the middle. */
    internal fun scrolled() {
        if (gliding) return
        val at = offset() ?: return
        core.scroll(at, if (dragging) ScrollPickerReason.Drag else pending)
    }

    internal suspend fun settle() {
        if (gliding || dragging || listState.isScrollInProgress) return
        val at = offset() ?: return
        val target = core.settleOffset(at)
        if (abs(target - at) >= 1) glideTo(target)
    }

    internal fun page(direction: Int): Boolean {
        val next = core.page(direction)
        if (next >= 0) scope.launch { reveal(next, animate = true) }
        return true
    }

    internal fun release() {
        // The last moves may not have been sampled yet; select what the drag ended on before gliding.
        scrolled()
        dragging = false
        core.endUserScroll()
        scope.launch { settle() }
    }
}

/**
 * Creates a scroll picker over [state] (ui-sdk `bindScrollPicker`) with [count] rows. The selected row is controlled with
 * [value] or uncontrolled from [defaultValue]; [onValueChange] hears the row a scroll, drag or Page Up/Down brings to the
 * middle. [disabled] rows are passed over.
 */
@Composable
public fun rememberScrollPicker(
    state: LazyListState,
    count: Int,
    value: Int? = null,
    defaultValue: Int = 0,
    onValueChange: ((Int, ChangeDetails<ScrollPickerReason>) -> Unit)? = null,
    disabled: (Int) -> Boolean = { false },
): ScrollPickerHandle {
    val selection = rememberControllable<Int, ScrollPickerReason>(value, defaultValue, onValueChange)
    val scope = rememberCoroutineScope()
    val latestCount by rememberUpdatedState(count)
    val latestDisabled by rememberUpdatedState(disabled)
    val handle = remember(state) {
        val created = ScrollPickerHandle(state, scope)
        created.count = { latestCount }
        created.disabled = { latestDisabled(it) }
        created.selected = { selection.value }
        created.createCore { index, reason ->
            val source = if (reason == ScrollPickerReason.PageKey) ChangeSource.Keyboard else ChangeSource.Mouse
            selection.change(index, reason, source)
        }
        created
    }
    // Glides to a selection made elsewhere (a click, a key, code); the first one jumps.
    LaunchedEffect(handle) {
        var first = true
        snapshotFlow { selection.value to (state.layoutInfo.visibleItemsInfo.isNotEmpty()) }.collectLatest { (index, laidOut) ->
            if (!laidOut) return@collectLatest
            if (first || index != handle.core.selectedIndex) handle.reveal(index, animate = !first)
            first = false
        }
    }
    LaunchedEffect(handle) {
        var last: Pair<Int, Int>? = null
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }.collectLatest { position ->
            val moved = last != null && last != position
            last = position
            if (!moved) return@collectLatest
            handle.scrolled()
            delay(SETTLE_DELAY_MS)
            handle.settle()
        }
    }
    return handle
}

/**
 * Makes this list the picker: Page Up and Page Down move a screenful, a mouse drag spins it (touch scrolls it already),
 * and it settles on a row when the scroll stops. Arrow keys and clicks are the list's own to handle; change the
 * value for them and the picker glides there.
 */
public fun Modifier.scrollPicker(handle: ScrollPickerHandle, orientation: Orientation = Orientation.Vertical): Modifier = this
    .onPreviewNavKey { event ->
        when (event.key) {
            NavKey.PageUp -> handle.page(-1)
            NavKey.PageDown -> handle.page(1)
            else -> false
        }
    }
    .pointerInput(handle, orientation) {
        awaitPointerEventScope {
            var travelled = 0f
            var pressed = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull() ?: continue
                if (change.type != PointerType.Mouse) continue
                if (change.pressed && !change.previousPressed) {
                    pressed = true
                    travelled = 0f
                } else if (pressed && change.pressed) {
                    val delta = change.positionChange().let { if (orientation == Orientation.Horizontal) it.x else it.y }
                    travelled += delta
                    if (!handle.dragging && abs(travelled) > DRAG_SLOP) {
                        handle.dragging = true
                        handle.core.beginUserScroll()
                    }
                    if (handle.dragging) {
                        handle.listState.dispatchRawDelta(-delta)
                        change.consume()
                    }
                } else if (pressed) {
                    pressed = false
                    if (handle.dragging) {
                        change.consume()
                        handle.release()
                    }
                }
            }
        }
    }
