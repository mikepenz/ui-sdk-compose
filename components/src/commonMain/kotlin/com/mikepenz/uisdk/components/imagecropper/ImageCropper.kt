package com.mikepenz.uisdk.components.imagecropper

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.mikepenz.uisdk.components.common.LayoutPartElement
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentNumberArg
import com.mikepenz.uisdk.components.common.agentNumberOrNull
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.AgentBusyKey
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

private object ImageId

private object SelectionId

private data class HandleId(val position: HandlePosition)

private const val KEY_STEP = 1.0
private const val KEY_LARGE_STEP = 10.0
private const val KEY_ZOOM_FACTOR = 1.1
private const val WHEEL_PAUSE_MILLIS = 250L

/** Imperative API of an [ImageCropper] (ui-sdk `createImageCropperController`). Write methods return `false` when nothing changed or the change was canceled. */
@Stable
public class ImageCropperApi internal constructor(private val runtime: CropperRuntime, private val selectionFocus: FocusRequester) {
    /** The crop, `null` until the image is known. */
    public val crop: ImageCrop? get() = runtime.crop

    /** Sets the crop like a user change, fitted to the image, the minimum size and the aspect ratio, reporting [reason]. */
    public fun setCrop(crop: ImageCrop, reason: ImageCropperReason = ImageCropperReason.Imperative): Boolean =
        runtime.report(crop, reason, ChangeSource.Programmatic)

    /** Rotates a quarter turn: [direction] 1 clockwise, -1 counterclockwise. */
    public fun rotate(direction: Int = 1, reason: ImageCropperReason = ImageCropperReason.Imperative): Boolean =
        runtime.rotate(direction, reason, ChangeSource.Programmatic)

    /** Mirrors the image. */
    public fun flip(
        direction: FlipDirection = FlipDirection.Horizontal,
        reason: ImageCropperReason = ImageCropperReason.Imperative,
    ): Boolean = runtime.flip(direction, reason, ChangeSource.Programmatic)

    /** The zoom: 1 when the crop is as large as allowed at its ratio. */
    public val zoom: Double get() = runtime.zoom()

    /** Sets the zoom (1 to `maxZoom`) about the crop's middle. */
    public fun setZoom(zoom: Double, reason: ImageCropperReason = ImageCropperReason.Imperative): Boolean =
        runtime.zoomTo(zoom, reason, ChangeSource.Programmatic, commit = false)

    /** Focuses the selection. */
    public fun focus() {
        try {
            selectionFocus.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }
}

/** Creates the controller handed to an [ImageCropper]. */
@Composable
public fun rememberImageCropperController(): Controller<ImageCropperApi> = rememberController()

private suspend fun PointerInputScope.dragGesture(
    onStart: () -> Boolean,
    onDelta: (dx: Float, dy: Float, shift: Boolean) -> Unit,
    onEnd: (ChangeSource) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val source = down.type.toChangeSource()
        if (!onStart()) return@awaitEachGesture
        var tx = 0f
        var ty = 0f
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (change.changedToUpIgnoreConsumed()) break
            if (change.positionChanged()) {
                val d = change.positionChange()
                tx += d.x
                ty += d.y
                onDelta(tx, ty, event.keyboardModifiers.isShiftPressed)
                change.consume()
            }
        }
        onEnd(source)
    }
}

/** Parts of an [ImageCropper]. */
@UiPartScope
public class ImageCropperScope internal constructor(
    private val runtime: CropperRuntime,
    private val selectionFocus: FocusRequester,
) {
    /** The controller API of this cropper, for parts of your own. */
    public val api: ImageCropperApi = ImageCropperApi(runtime, selectionFocus)

    private val enabled: Boolean get() = !runtime.disabled && runtime.crop != null

    /**
     * `ImageCropperViewport`: the frame that shows the image and the selection; give it a size (in box mode its aspect ratio is
     * [ImageCropperState.imageAspect]). In frame mode the wheel (toward the pointer, committed after a pause) and two-finger
     * pinch zoom the image. [content] holds the [ImageCropperImage], the [ImageCropperSelection] and any overlay.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ImageCropperViewport(
        modifier: Modifier = Modifier,
        render: PartRender<ImageCropperState>? = null,
        content: @Composable (ImageCropperState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state()
        val scope = rememberCoroutineScope()
        val wheelJob = remember { arrayOfNulls<Job>(1) }
        val frame = runtime.config.mode == ImageCropperMode.Frame
        // The frame: the pointer is read and the image is clipped where the two are laid out.
        val measured = Modifier
            .clipToBounds()
            .then(
                if (frame && enabled) {
                    Modifier
                        .pointerInput(runtime) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.type != PointerEventType.Scroll) continue
                                    val change = event.changes.firstOrNull() ?: continue
                                    val m = runtime.mapping ?: continue
                                    val ax = (change.position.x - m.imageLeft) / m.scale
                                    val ay = (change.position.y - m.imageTop) / m.scale
                                    val factor = 1.1.pow(-change.scrollDelta.y.toDouble())
                                    if (runtime.zoomBy(factor, ax, ay, ImageCropperReason.Wheel, ChangeSource.Mouse)) {
                                        change.consume()
                                        wheelJob[0]?.cancel()
                                        wheelJob[0] = scope.launch {
                                            delay(WHEEL_PAUSE_MILLIS)
                                            runtime.commit(ImageCropperReason.Wheel, ChangeSource.Mouse)
                                        }
                                    }
                                }
                            }
                        }
                        .pointerInput(runtime) {
                            awaitPointerEventScope {
                                var previous = 0.0
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.size >= 2) {
                                        val a = pressed[0].position
                                        val b = pressed[1].position
                                        val distance = hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())
                                        val m = runtime.mapping
                                        if (previous == 0.0) runtime.abortDrag()
                                        if (previous > 0.0 && distance > 0.0 && m != null) {
                                            val ax = ((a.x + b.x) / 2.0 - m.imageLeft) / m.scale
                                            val ay = ((a.y + b.y) / 2.0 - m.imageTop) / m.scale
                                            runtime.pinching = true
                                            runtime.zoomBy(distance / previous, ax, ay, ImageCropperReason.Pinch, ChangeSource.Touch)
                                        }
                                        previous = distance
                                        pressed.forEach { it.consume() }
                                    } else if (previous > 0.0) {
                                        previous = 0.0
                                        runtime.pinching = false
                                        runtime.commit(ImageCropperReason.Pinch, ChangeSource.Touch)
                                    }
                                }
                            }
                        }
                } else {
                    Modifier
                },
            )
        val measure = MeasurePolicy { measurables, constraints ->
            runtime.revision.read()
            val natural = runtime.geometry()
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth else (natural?.dw?.roundToInt() ?: constraints.minWidth)
            val height = if (constraints.hasBoundedHeight) constraints.maxHeight else (natural?.dh?.roundToInt() ?: constraints.minHeight)
            runtime.viewport = IntSize(width, height)
            val mapping = runtime.computeMapping(width, height)
            runtime.mapping = mapping
            val crop = runtime.crop
            val g = runtime.geometry()
            val placed = ArrayList<Pair<androidx.compose.ui.layout.Placeable, IntOffset>>()
            for (m in measurables) {
                when (m.layoutId) {
                    ImageId -> if (mapping != null && g != null && crop != null) {
                        val nw = (if (crop.rotation % 180 != 0) g.dh else g.dw) * mapping.scale
                        val nh = (if (crop.rotation % 180 != 0) g.dw else g.dh) * mapping.scale
                        val w = nw.roundToInt().coerceAtLeast(0)
                        val h = nh.roundToInt().coerceAtLeast(0)
                        val p = m.measure(Constraints.fixed(w, h))
                        val cx = mapping.imageLeft + g.dw * mapping.scale / 2.0
                        val cy = mapping.imageTop + g.dh * mapping.scale / 2.0
                        placed += p to IntOffset((cx - w / 2.0).roundToInt(), (cy - h / 2.0).roundToInt())
                    }
                    SelectionId -> if (mapping != null) {
                        val w = mapping.selWidth.roundToInt().coerceAtLeast(0)
                        val h = mapping.selHeight.roundToInt().coerceAtLeast(0)
                        val p = m.measure(Constraints.fixed(w, h))
                        placed += p to IntOffset(mapping.selLeft.roundToInt(), mapping.selTop.roundToInt())
                    }
                    else -> placed += m.measure(Constraints.fixed(width, height)) to IntOffset.Zero
                }
            }
            layout(width, height) { placed.forEach { (p, at) -> p.place(at) } }
        }
        LayoutPartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier.uiSlot("image-cropper-viewport"),
            measured = measured,
        ) { element -> Layout(content = { content(state) }, modifier = element, measurePolicy = measure) }
    }

    /**
     * `ImageCropperImage`: the image box, sized and turned like the displayed image; [content] draws the upright, unrotated image
     * (the box applies the rotation and flips). Hidden until the image is known.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ImageCropperImage(
        modifier: Modifier = Modifier,
        render: PartRender<ImageCropperState>? = null,
        content: @Composable (ImageCropperState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state()
        val crop = runtime.crop ?: return
        val quarter = crop.rotation % 180 != 0
        // Flips are applied after the rotation, so a quarter turn exchanges the axes of the mirror.
        val mirrorX = if (quarter) crop.flipY else crop.flipX
        val mirrorY = if (quarter) crop.flipX else crop.flipY
        PartElement(
            render,
            state,
            library = modifier
                .layoutId(ImageId)
                .graphicsLayer {
                    rotationZ = crop.rotation.toFloat()
                    scaleX = if (mirrorX) -1f else 1f
                    scaleY = if (mirrorY) -1f else 1f
                },
            wiring = Modifier.uiSlot("image-cropper-image"),
            content = { content(state) },
        )
    }

    /**
     * `ImageCropperSelection`: the crop rectangle, a slider over the crop. Drag it (box: moves, frame: pans the image; Escape restores),
     * arrows move it by one image pixel (Shift: ten), `+`/`-` zoom, `R` rotates (Shift: counterclockwise). Each key press commits.
     * [content] holds the [ImageCropperGrid] and the [ImageCropperHandle]s. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ImageCropperSelection(
        modifier: Modifier = Modifier,
        label: String = LocalScreenReaderStrings.current.cropSelection,
        render: PartRender<ImageCropperSelectionState>? = null,
        content: @Composable ImageCropperScope.(ImageCropperSelectionState) -> Unit = {},
    ) {
        runtime.revision.read()
        val state = runtime.state()
        val crop = runtime.crop ?: return
        val off = runtime.disabled
        val frame = runtime.config.mode == ImageCropperMode.Frame
        val interaction = rememberInteractionState(disabled = off)
        val text = LocalScreenReaderStrings.current.cropArea(crop.width.roundToInt(), crop.height.roundToInt(), crop.x.roundToInt(), crop.y.roundToInt())
        val owner = this
        val selfFocused = remember { androidx.compose.runtime.mutableStateOf(false) }
        val current = ImageCropperSelectionState(state, interaction.value)
        val wiring = Modifier
            .uiSlot("image-cropper-selection")
            .interactionTracking(interaction, focusable = false)
            .focusRequester(selectionFocus)
            .onFocusChanged { selfFocused.value = it.isFocused }
            .focusable(enabled = !off)
            .pointerInput(runtime, off, frame) {
                if (off) return@pointerInput
                dragGesture(
                    onStart = {
                        runtime.startDrag()
                        runtime.dragStart() != null
                    },
                    onDelta = { dx, dy, _ ->
                        val start = runtime.dragStart()
                        val m = runtime.mapping
                        val g = runtime.geometry()
                        if (start != null && m != null && g != null && !runtime.pinching && runtime.dragging) {
                            val k = if (frame) -1.0 else 1.0
                            runtime.report(g.move(start, k * dx / m.scale, k * dy / m.scale), ImageCropperReason.Drag, ChangeSource.Mouse)
                        }
                    },
                    onEnd = { source -> runtime.endDrag(false, ImageCropperReason.Drag, source) },
                )
            }
            .onPreviewKeyEvent { event -> selfFocused.value && onSelectionKey(event) }
            .uiRole(
                UiRole.Slider,
                disabled = off,
                valueNow = state.zoom.toFloat(),
                valueRange = 1f..runtime.maxZoom().toFloat().coerceAtLeast(1f),
                label = label,
                stateDescription = text,
            )
            .semantics {
                setProgress { target ->
                    if (off) {
                        false
                    } else {
                        runtime.zoomTo(target.toDouble(), ImageCropperReason.ZoomKey, ChangeSource.Virtual)
                        true
                    }
                }
            }
        val measure = MeasurePolicy { measurables, constraints ->
            runtime.revision.read()
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val placed = measurables.map { m ->
                val id = m.layoutId
                if (id is HandleId) m.measure(Constraints()) to id.position else m.measure(Constraints.fixed(w, h)) to null
            }
            layout(w, h) {
                placed.forEach { (p, position) ->
                    if (position == null) {
                        p.place(0, 0)
                    } else {
                        val x = when (position) {
                            HandlePosition.W, HandlePosition.NW, HandlePosition.SW -> 0
                            HandlePosition.E, HandlePosition.NE, HandlePosition.SE -> w
                            else -> w / 2
                        }
                        val y = when (position) {
                            HandlePosition.N, HandlePosition.NW, HandlePosition.NE -> 0
                            HandlePosition.S, HandlePosition.SW, HandlePosition.SE -> h
                            else -> h / 2
                        }
                        p.place(x - p.width / 2, y - p.height / 2)
                    }
                }
            }
        }
        LayoutPartElement(render, current, library = modifier.layoutId(SelectionId), wiring = wiring) { element ->
            Layout(content = { owner.content(current) }, modifier = element, measurePolicy = measure)
        }
    }

    private fun onSelectionKey(event: androidx.compose.ui.input.key.KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown || runtime.disabled) return false
        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return false
        val crop = runtime.crop ?: return false
        val g = runtime.geometry() ?: return false
        val step = if (event.isShiftPressed) KEY_LARGE_STEP else KEY_STEP
        return when (event.key) {
            Key.Escape -> runtime.dragging.also { if (it) runtime.endDrag(true, ImageCropperReason.Drag, ChangeSource.Keyboard) }
            Key.DirectionLeft -> arrow(g.move(crop, -step, 0.0))
            Key.DirectionRight -> arrow(g.move(crop, step, 0.0))
            Key.DirectionUp -> arrow(g.move(crop, 0.0, -step))
            Key.DirectionDown -> arrow(g.move(crop, 0.0, step))
            Key.Plus, Key.Equals, Key.NumPadAdd -> zoomKey(KEY_ZOOM_FACTOR)
            Key.Minus, Key.NumPadSubtract -> zoomKey(1.0 / KEY_ZOOM_FACTOR)
            Key.R -> {
                runtime.rotate(if (event.isShiftPressed) -1 else 1, ImageCropperReason.RotateKey, ChangeSource.Keyboard)
                true
            }
            else -> false
        }
    }

    private fun arrow(next: ImageCrop): Boolean {
        runtime.apply(next, ImageCropperReason.StepKey, ChangeSource.Keyboard)
        return true
    }

    private fun zoomKey(factor: Double): Boolean {
        runtime.zoomTo(runtime.zoom() * factor, ImageCropperReason.ZoomKey, ChangeSource.Keyboard)
        return true
    }

    /**
     * `ImageCropperGrid`: the thirds guide inside the selection; draws nothing itself, show it while [ImageCropperState.dragging].
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ImageCropperGrid(
        modifier: Modifier = Modifier,
        render: PartRender<ImageCropperState>? = null,
        content: @Composable (ImageCropperState) -> Unit = {},
    ) {
        runtime.revision.read()
        val state = runtime.state()
        PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("image-cropper-grid"), content = { content(state) })
    }

    /**
     * `ImageCropperHandle` on the edge or corner [position] of the selection (box mode only): drag it to resize (Shift on a corner of a
     * free crop keeps the ratio; Escape restores), or use the arrow keys along its axes (one image pixel, Shift ten).
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ImageCropperHandle(
        position: HandlePosition,
        modifier: Modifier = Modifier,
        render: PartRender<ImageCropperHandleState>? = null,
        content: @Composable (ImageCropperHandleState) -> Unit = {},
    ) {
        runtime.revision.read()
        if (runtime.config.mode == ImageCropperMode.Frame) return
        val state = runtime.state()
        val crop = runtime.crop ?: return
        val off = runtime.disabled
        val interaction = rememberInteractionState(disabled = off)
        val handle = position.handle
        val horizontal = position == HandlePosition.E || position == HandlePosition.W || position.name.length == 2
        val vertical = position == HandlePosition.N || position == HandlePosition.S || position.name.length == 2
        val current = ImageCropperHandleState(position, state, interaction.value)
        val strings = LocalScreenReaderStrings.current
        PartElement(
            render,
            current,
            library = modifier.layoutId(HandleId(position)),
            wiring = Modifier
                .uiSlot("image-cropper-handle")
                .interactionTracking(interaction, focusable = false)
                .focusable(enabled = !off)
                .pointerInput(runtime, off, position) {
                    if (off) return@pointerInput
                    dragGesture(
                        onStart = {
                            runtime.startDrag()
                            runtime.dragStart() != null
                        },
                        onDelta = { dx, dy, shift ->
                            val start = runtime.dragStart()
                            val m = runtime.mapping
                            val g = runtime.geometry()
                            if (start != null && m != null && g != null && runtime.dragging) {
                                runtime.report(g.resize(start, handle, dx / m.scale, dy / m.scale, keepRatio = shift), ImageCropperReason.Drag, ChangeSource.Mouse)
                            }
                        },
                        onEnd = { source -> runtime.endDrag(false, ImageCropperReason.Drag, source) },
                    )
                }
                .onPreviewKeyEvent { event ->
                    if (off || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    val g = runtime.geometry() ?: return@onPreviewKeyEvent false
                    val now = runtime.crop ?: return@onPreviewKeyEvent false
                    val step = if (event.isShiftPressed) KEY_LARGE_STEP else KEY_STEP
                    val move = when (event.key) {
                        Key.Escape -> return@onPreviewKeyEvent runtime.dragging.also { if (it) runtime.endDrag(true, ImageCropperReason.Drag, ChangeSource.Keyboard) }
                        Key.DirectionLeft -> if (horizontal) -step to 0.0 else null
                        Key.DirectionRight -> if (horizontal) step to 0.0 else null
                        Key.DirectionUp -> if (vertical) 0.0 to -step else null
                        Key.DirectionDown -> if (vertical) 0.0 to step else null
                        else -> null
                    } ?: return@onPreviewKeyEvent false
                    runtime.apply(g.resize(now, handle, move.first, move.second), ImageCropperReason.StepKey, ChangeSource.Keyboard)
                    true
                }
                .uiRole(
                    UiRole.Slider,
                    disabled = off,
                    valueNow = runtime.zoom().toFloat(),
                    valueRange = 1f..runtime.maxZoom().toFloat().coerceAtLeast(1f),
                    label = strings.cropHandle(position.handle),
                    stateDescription = strings.cropSize(crop.width.roundToInt(), crop.height.roundToInt()),
                ),
            content = { content(current) },
        )
    }

    /**
     * `ImageCropperZoom`: a slider from 1 to the maximum zoom. A press or drag across it sets the zoom (reason `zoom-input`), arrows step
     * by a tenth, Home/End go to the bounds; [ImageCropperZoomState.select] sets it from your own control.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ImageCropperZoom(
        modifier: Modifier = Modifier,
        label: String = LocalScreenReaderStrings.current.zoomControl,
        render: PartRender<ImageCropperZoomState>? = null,
        content: @Composable (ImageCropperZoomState) -> Unit = {},
    ) {
        runtime.revision.read()
        val off = !enabled
        val interaction = rememberInteractionState(disabled = off)
        val zoom = runtime.zoom()
        val max = runtime.maxZoom().coerceAtLeast(1.0)
        val select: (Double) -> Boolean = { value -> !off && runtime.zoomTo(value, ImageCropperReason.ZoomInput, ChangeSource.Programmatic) }
        val state = ImageCropperZoomState(zoom, 1.0, max, off, select, interaction.value)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("image-cropper-zoom")
                .interactionTracking(interaction, focusable = false)
                .focusable(enabled = !off)
                .pointerInput(runtime, off) {
                    if (off) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val source = down.type.toChangeSource()
                        fun at(x: Float): Double {
                            val fraction = (x / size.width.coerceAtLeast(1)).toDouble().coerceIn(0.0, 1.0)
                            return 1.0 + fraction * (runtime.maxZoom().coerceAtLeast(1.0) - 1.0)
                        }
                        runtime.zoomTo(at(down.position.x), ImageCropperReason.ZoomInput, source, commit = false)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed()) break
                            if (change.positionChanged()) {
                                runtime.zoomTo(at(change.position.x), ImageCropperReason.ZoomInput, source, commit = false)
                                change.consume()
                            }
                        }
                        runtime.commit(ImageCropperReason.ZoomInput, source)
                    }
                }
                .onPreviewKeyEvent { event ->
                    if (off || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val target = when (event.key) {
                        Key.DirectionRight, Key.DirectionUp -> runtime.zoom() + 0.1
                        Key.DirectionLeft, Key.DirectionDown -> runtime.zoom() - 0.1
                        Key.MoveHome -> 1.0
                        Key.MoveEnd -> runtime.maxZoom()
                        else -> return@onPreviewKeyEvent false
                    }
                    runtime.zoomTo(target, ImageCropperReason.ZoomInput, ChangeSource.Keyboard)
                    true
                }
                .uiRole(
                    UiRole.Slider,
                    disabled = off,
                    valueNow = zoom.toFloat(),
                    valueRange = 1f..max.toFloat(),
                    label = label,
                    stateDescription = "${(zoom * 100).roundToInt()}%",
                )
                .semantics {
                    setProgress { target ->
                        if (off) {
                            false
                        } else {
                            runtime.zoomTo(target.toDouble(), ImageCropperReason.ZoomInput, ChangeSource.Virtual)
                            true
                        }
                    }
                },
            content = { content(state) },
        )
    }

    /**
     * `ImageCropperRotate`: a button that turns the image a quarter clockwise (reason `rotate-press`).
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ImageCropperRotate(
        modifier: Modifier = Modifier,
        label: String = LocalScreenReaderStrings.current.rotate,
        render: PartRender<ImageCropperButtonState>? = null,
        content: @Composable (ImageCropperButtonState) -> Unit,
    ) {
        runtime.revision.read()
        val off = !enabled
        val interaction = rememberInteractionState(disabled = off)
        val state = ImageCropperButtonState(off, interaction.value)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("image-cropper-rotate")
                .interactionTracking(interaction, focusable = false)
                .uiPress(enabled = !off) { source -> runtime.rotate(1, ImageCropperReason.RotatePress, source) }
                .semantics {
                    role = Role.Button
                    contentDescription = label
                    if (off) disabled()
                },
            content = { content(state) },
        )
    }

    /**
     * `ImageCropperFlip` in [direction]: a button that mirrors the image (reason `flip-press`).
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ImageCropperFlip(
        modifier: Modifier = Modifier,
        direction: FlipDirection = FlipDirection.Horizontal,
        label: String = if (direction == FlipDirection.Horizontal) LocalScreenReaderStrings.current.flipHorizontally else LocalScreenReaderStrings.current.flipVertically,
        render: PartRender<ImageCropperButtonState>? = null,
        content: @Composable (ImageCropperButtonState) -> Unit,
    ) {
        runtime.revision.read()
        val off = !enabled
        val interaction = rememberInteractionState(disabled = off)
        val state = ImageCropperButtonState(off, interaction.value)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier
                .uiSlot("image-cropper-flip")
                .interactionTracking(interaction, focusable = false)
                .uiPress(enabled = !off) { source -> runtime.flip(direction, ImageCropperReason.FlipPress, source) }
                .semantics {
                    role = Role.Button
                    contentDescription = label
                    if (off) disabled()
                },
            content = { content(state) },
        )
    }
}

/**
 * ui-sdk `ImageCropper`. Compose has no image decoding in common code, so the host decodes the image and passes its natural
 * [imageSize] (`null` while loading, with [error] when it failed) and draws the pixels inside [ImageCropperScope.ImageCropperImage]. The
 * crop ([crop]/[defaultCrop], [ImageCrop]) is in displayed image pixels; [onCropChange] reports every step with a cancelable
 * [ChangeDetails], [onCropCommit] once an interaction ends (pointer lifted, key pressed, wheel paused). [mode] `Box` moves and resizes
 * the selection; `Frame` fixes it and pans/zooms the image. [aspectRatio] (width over height) locks the ratio, [minWidth]/[minHeight]
 * are in image pixels, [maxZoom] caps the magnification. Cropping the pixels themselves is up to the host (use the crop).
 * [render] draws the element of the cropper instead ([PartRender]).
 *
 * For agents it declares the named actions `setCrop(x, y, width, height)` (image pixels, as [ImageCrop]),
 * `rotate(direction)` (`clockwise` or `counterclockwise`), `flip(axis)` (`horizontal` or `vertical`) and `setZoom(zoom)`,
 * each off until the app's policy lists it (`image-cropper.setCrop`). They are refused while the cropper is disabled or
 * has no image, for a selection or zoom a person could not make and when the change is canceled. Changes report
 * [ImageCropperReason.Imperative] with `ChangeSource.Agent`, and an accepted one is committed (`onCropCommit`).
 */
@Composable
public fun ImageCropper(
    imageSize: ImageSize?,
    modifier: Modifier = Modifier,
    error: Boolean = false,
    crop: ImageCrop? = null,
    defaultCrop: ImageCrop? = null,
    onCropChange: ((ImageCrop, ChangeDetails<ImageCropperReason>) -> Unit)? = null,
    onCropCommit: ((ImageCrop, ChangeDetails<ImageCropperReason>) -> Unit)? = null,
    mode: ImageCropperMode = ImageCropperMode.Box,
    aspectRatio: Double? = null,
    shape: ImageCropperShape = ImageCropperShape.Rectangle,
    minWidth: Double = 1.0,
    minHeight: Double = 1.0,
    maxZoom: Double = 4.0,
    disabled: Boolean = false,
    label: String? = null,
    controller: Controller<ImageCropperApi>? = null,
    render: PartRender<ImageCropperState>? = null,
    content: @Composable ImageCropperScope.(ImageCropperState) -> Unit,
) {
    val runtime = remember { CropperRuntime() }
    val off = fieldDisabled(disabled)
    runtime.disabled = off
    runtime.error = error
    runtime.shape = shape
    runtime.onCropChange = onCropChange
    runtime.onCropCommit = onCropCommit
    runtime.configure(CropperConfig(imageSize, aspectRatio, minWidth, minHeight, maxZoom, mode), crop, defaultCrop)
    SideEffect { runtime.flush() }
    runtime.revision.read()
    val selectionFocus = remember { FocusRequester() }
    val scope = remember(runtime) { ImageCropperScope(runtime, selectionFocus) }
    controller?.AttachEffect(scope.api)
    val state = runtime.state()
    val strings = LocalScreenReaderStrings.current
    val gate = rememberAgentActionGate(disabled = off, readOnly = false)
    val actions = listOf(
        gate.action(
            "setCrop",
            agentNumberArg("x"),
            agentNumberArg("y"),
            agentNumberArg("width"),
            agentNumberArg("height"),
        ) { values ->
            val (x, y, width, height) = values.map { agentNumberOrNull(it)!! }
            runtime.agentSetCrop(x, y, width, height)
        },
        gate.action("rotate", AgentArg("direction")) { values -> runtime.agentRotate(values.single()) },
        gate.action("flip", AgentArg("axis")) { values -> runtime.agentFlip(values.single()) },
        gate.action("setZoom", agentNumberArg("zoom")) { values -> runtime.agentSetZoom(agentNumberOrNull(values.single())!!) },
    )
    PartElement(
        render,
        state,
        library = modifier,
        wiring = Modifier
            .uiSlot("image-cropper")
            .agentActions(actions)
            .semantics {
                if (label != null) contentDescription = label
                if (state.loading) {
                    stateDescription = strings.loading
                    this[AgentBusyKey] = Unit
                }
                if (off) disabled()
            },
        content = { scope.content(state) },
    )
}
