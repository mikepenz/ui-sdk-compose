package com.mikepenz.uisdk.compose.drag

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.toSize
import com.mikepenz.uisdk.compose.layer.LocalLayerHost

/** The copy being carried, for decorations such as a count badge. */
public data class DragPreviewInfo(
    /** The key of the element that was copied. */
    val key: String,
    /** The copy's top left corner now, in root pixels. */
    val position: Offset,
    /** The copy's size in pixels. */
    val size: Size,
    /** How many items the drag carries. */
    val count: Int,
)

private class Carried(
    val key: String,
    val layer: GraphicsLayer,
    val start: Offset,
    val size: Size,
    val count: Int,
    val offset: () -> Offset?,
)

private class Source(val layer: GraphicsLayer) {
    var users = 0
    var bounds = Rect.Zero
    var hidden: () -> Boolean = { false }
}

/**
 * The copy of a dragged element that follows the pointer above everything else (ui-sdk `bindDragPreview`). The element
 * stays where it is; the copy is only drawn, so it takes no input and accessibility does not see it.
 *
 * Get one from [LocalDragPreview] inside a [DragPreviewHost], mark what can be copied with [dragPreviewSource], then
 * [start], [move] and [remove] from your drag. `rememberReorder(preview = true)` and its siblings do this for you. The
 * copy keeps the look the element had before the drag restyled it.
 */
@Stable
public class DragPreviewHandle internal constructor(private val graphics: GraphicsContext) {
    private val sources = HashMap<String, Source>()
    private var carried: Carried? by mutableStateOf(null)
    private var moved by mutableStateOf(Offset.Zero)
    private var from = Offset.Zero

    /** The copy being carried, or `null`. Observable. */
    public val info: DragPreviewInfo?
        get() = carried?.takeUnless { isHidden(it.key) }
            ?.let { c -> c.offset()?.let { DragPreviewInfo(c.key, c.start + it, c.size, c.count) } }

    private fun isHidden(key: String): Boolean = sources[key]?.hidden?.invoke() == true

    /**
     * Shows a copy of the source [key] over it; [from] is the point, in root pixels, the pointer holds it by. Returns
     * `false` when there is no source with that key.
     */
    public fun start(key: String, from: Offset, count: Int = 1): Boolean {
        val source = sources[key] ?: return false
        this.from = from
        moved = Offset.Zero
        carried = Carried(key, source.layer, source.bounds.topLeft, source.bounds.size, count) { moved }
        return true
    }

    /** Moves the copy as far as [to] is from the point passed to [start]. */
    public fun move(to: Offset) {
        moved = to - from
    }

    /** Takes the copy away. Call it when the drag ends or is cut short. */
    public fun remove() {
        val c = carried ?: return
        carried = null
        release(c.key, users = 0)
    }

    internal fun carry(key: String, start: Offset?, count: Int, offset: () -> Offset?) {
        if (carried?.key == key) return
        val source = sources[key] ?: return
        carried = Carried(key, source.layer, start ?: source.bounds.topLeft, source.bounds.size, count, offset)
    }

    internal fun drop(key: String) {
        if (carried?.key == key) remove()
    }

    internal fun isCarried(key: String): Boolean = carried?.key == key

    internal fun acquire(key: String): GraphicsLayer {
        val source = sources.getOrPut(key) { Source(graphics.createGraphicsLayer()) }
        source.users++
        return source.layer
    }

    internal fun release(key: String, users: Int = 1) {
        val source = sources[key] ?: return
        source.users -= users
        // A carried copy outlives its element: an item moved to another list is recreated mid-drag.
        if (source.users <= 0 && carried?.key != key) {
            sources.remove(key)
            graphics.releaseGraphicsLayer(source.layer)
        }
    }

    /** [hidden] says whether the source's host is suppressed: its copy is then neither drawn nor reported. */
    internal fun hiddenWith(key: String, hidden: () -> Boolean) {
        sources[key]?.hidden = hidden
    }

    internal fun place(key: String, bounds: Rect) {
        sources[key]?.bounds = bounds
    }

    internal fun dispose() {
        carried = null
        sources.values.forEach { graphics.releaseGraphicsLayer(it.layer) }
        sources.clear()
    }

    internal fun DrawScope.drawCopy(hostOrigin: Offset) {
        val c = carried ?: return
        if (isHidden(c.key)) return
        val offset = c.offset() ?: return
        val at = c.start + offset - hostOrigin
        translate(at.x, at.y) { drawLayer(c.layer) }
    }
}

/** The preview of the nearest [DragPreviewHost], or `null`. */
public val LocalDragPreview: ProvidableCompositionLocal<DragPreviewHandle?> = staticCompositionLocalOf<DragPreviewHandle?> { null }

/**
 * Draws drag copies above [content] and provides [LocalDragPreview]. Place it near the root, around anything that
 * scrolls or clips the dragged items.
 */
@Composable
public fun DragPreviewHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val graphics = LocalGraphicsContext.current
    val state = remember(graphics) { DragPreviewHandle(graphics) }
    DisposableEffect(state) { onDispose { state.dispose() } }
    var origin by remember { mutableStateOf(Offset.Zero) }
    CompositionLocalProvider(LocalDragPreview provides state) {
        Box(
            modifier
                .onGloballyPositioned { origin = it.positionInRoot() }
                .drawWithContent {
                    drawContent()
                    with(state) { drawCopy(origin) }
                },
            propagateMinConstraints = true,
        ) { content() }
    }
}

/**
 * Marks this element as what [DragPreviewHandle.start] copies for [key]. The copy holds what is drawn from this modifier
 * on, so put it before backgrounds and borders that should travel with it.
 */
public fun Modifier.dragPreviewSource(state: DragPreviewHandle, key: String): Modifier = composed {
    val layer = remember(state, key) { state.acquire(key) }
    val host = LocalLayerHost.current
    SideEffect { state.hiddenWith(key) { host?.suppressed == true } }
    DisposableEffect(state, key) { onDispose { state.release(key) } }
    Modifier
        .onGloballyPositioned { state.place(key, Rect(it.positionInRoot(), it.size.toSize())) }
        .drawWithContent {
            if (state.isCarried(key)) {
                // Keep the recording from before the drag, so the copy does not take on placeholder styles.
                drawContent()
            } else {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            }
        }
}
