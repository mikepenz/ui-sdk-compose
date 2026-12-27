package com.mikepenz.uisdk.compose.number

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.layer.LayerHost
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.layer.bindEscape
import com.mikepenz.uisdk.compose.popup.popupReturnTarget
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.number.NumberRange
import com.mikepenz.uisdk.core.number.SliderMachine
import com.mikepenz.uisdk.core.number.SliderReason
import com.mikepenz.uisdk.core.number.StepKey
import com.mikepenz.uisdk.core.number.StepKeyEvent
import com.mikepenz.uisdk.core.number.StepLayout
import com.mikepenz.uisdk.core.number.ThumbAlignment
import com.mikepenz.uisdk.core.number.createSlider
import com.mikepenz.uisdk.core.number.formatNumber
import com.mikepenz.uisdk.core.number.fractionAtPosition
import com.mikepenz.uisdk.core.number.thumbPosition
import kotlin.math.abs
import kotlin.math.roundToInt

private data class SliderConfig(
    val range: NumberRange,
    val orientation: Orientation,
    val rtl: Boolean,
    val minStepsBetweenThumbs: Int,
    val disabled: Boolean,
    val readOnly: Boolean,
    val thumbs: Int,
)

/**
 * The Compose side of ui-sdk `createSlider` (core [SliderMachine]) for a slider you lay out yourself. Create it with
 * [rememberSlider] and apply [sliderControl] to the press area, [sliderThumb] to each thumb and, when the rail is
 * smaller than the press area, [sliderTrack] to the rail. It draws and places nothing: put thumb `i` at [fraction]`(i)`
 * of the track, measured from its start (top when vertical), and fill from [indicatorStart] to [indicatorEnd]. The
 * library's `Slider` component does that placement for you.
 */
@Stable
public class SliderHandle internal constructor() {
    private var version by mutableIntStateOf(0)
    internal lateinit var state: SliderMachine
    internal var config: Any? = null
    internal var orientation by mutableStateOf(Orientation.Horizontal)
    internal var rtl = false
    internal var alignment = ThumbAlignment.Center
    internal var formatValue: ((Double) -> String)? = null
    internal var host: LayerHost? = null

    private var trackRoot: Offset? = null
    private var trackSize = IntSize.Zero
    private var controlRoot = Offset.Zero
    private var controlSize = IntSize.Zero
    private val thumbSizes = HashMap<Int, IntSize>()
    private val requesters = HashMap<Int, FocusRequester>()

    private val observed: SliderMachine
        get() {
            @Suppress("UNUSED_VARIABLE")
            val read = version
            return state
        }

    /** The values, one per thumb, ascending. Observable. */
    public val values: List<Double> get() = observed.values

    /** Whether a thumb is being dragged. Observable. */
    public val dragging: Boolean get() = observed.dragging

    /** The thumb being dragged or used last. Observable. */
    public val activeThumb: Int get() = observed.activeThumb

    /** Where the filled part of the track begins, 0..1 from the start. Observable. */
    public val indicatorStart: Double get() = observed.indicatorStart

    /** Where the filled part of the track ends, 0..1 from the start. Observable. */
    public val indicatorEnd: Double get() = observed.indicatorEnd

    /** Where thumb [index] sits, 0..1 from the start of the track (the top of a vertical one). Observable. */
    public fun fraction(index: Int = 0): Double = observed.fraction(index)

    /** Sets all values with [reason]; `false` when refused or unchanged. */
    public fun setValues(values: List<Double>, reason: SliderReason = SliderReason.Imperative): Boolean =
        mutate { it.setValues(values, reason) }

    /** Moves focus to thumb [index]. */
    public fun focus(index: Int = 0) {
        val _ = runCatching { requesters[index]?.requestFocus() }
    }

    internal fun <T> mutate(block: (SliderMachine) -> T): T = block(state).also { touch() }

    internal fun touch() {
        version++
    }

    internal fun requester(index: Int): FocusRequester = requesters.getOrPut(index) { FocusRequester() }

    internal fun thumbSized(index: Int, size: IntSize) {
        thumbSizes[index] = size
    }

    internal fun controlPlaced(root: Offset, size: IntSize) {
        controlRoot = root
        controlSize = size
    }

    internal fun trackPlaced(root: Offset?, size: IntSize) {
        trackRoot = root
        trackSize = size
    }

    private val horizontal: Boolean get() = orientation == Orientation.Horizontal

    private val length: Double
        get() = (if (trackRoot != null) trackSize else controlSize).let { if (horizontal) it.width else it.height }.toDouble()

    private fun thumbExtent(index: Int): Double =
        thumbSizes[index]?.let { if (horizontal) it.width else it.height }?.toDouble() ?: 0.0

    /** Pixels from the start of the track to a pointer at [local] in the press area. */
    private fun along(local: Offset): Double {
        val track = trackRoot
        val point = controlRoot + local - (track ?: controlRoot)
        val width = (if (track != null) trackSize else controlSize).width
        return when {
            !horizontal -> point.y
            rtl -> width - point.x
            else -> point.x
        }.toDouble()
    }

    internal fun fractionAt(local: Offset, thumb: Int, grab: Double): Double =
        fractionAtPosition(along(local) - grab, length, thumbExtent(thumb), alignment)

    /** The thumb under a pointer at [local] and how far from its centre it was grabbed, or null. */
    internal fun grab(local: Offset): Pair<Int, Double>? {
        val position = along(local)
        for (i in state.values.indices.reversed()) {
            val centre = thumbPosition(state.fraction(i), length, thumbExtent(i), alignment)
            val half = thumbExtent(i) / 2.0
            if (half > 0.0 && abs(position - centre) <= half) return i to (position - centre)
        }
        return null
    }

    internal fun text(value: Double): String = formatValue?.invoke(value) ?: formatNumber(value)
}

/**
 * Creates a [SliderHandle]. [values] makes it controlled; every drag, key and accessibility step calls [onValueChange]
 * first (cancel refuses it), [onValueCommit] once an interaction ends. The number of values is the number of thumbs.
 * Values lie on the grid of [range]. Right-to-left layouts put the minimum on the right and flip the arrow keys; a
 * vertical slider has its minimum at the bottom. [thumbAlignment] is how you place thumbs, so a press lands on them:
 * `Center` puts a thumb's centre on the track's ends, `Edge` keeps it inside the track (what
 * `BiasAlignment(2 * fraction - 1, 0f)` does). [formatValue] is read out to assistive technology.
 */
@Composable
public fun rememberSlider(
    values: List<Double>? = null,
    defaultValues: List<Double> = listOf(0.0),
    onValueChange: ((List<Double>, ChangeDetails<SliderReason>) -> Unit)? = null,
    onValueCommit: ((List<Double>, ChangeDetails<SliderReason>) -> Unit)? = null,
    range: NumberRange = NumberRange(0.0, 100.0),
    orientation: Orientation = Orientation.Horizontal,
    thumbAlignment: ThumbAlignment = ThumbAlignment.Center,
    minStepsBetweenThumbs: Int = 0,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    formatValue: ((Double) -> String)? = null,
): SliderHandle {
    val handle = remember { SliderHandle() }
    val latestChange by rememberUpdatedState(onValueChange)
    val latestCommit by rememberUpdatedState(onValueCommit)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val config = SliderConfig(range, orientation, rtl, minStepsBetweenThumbs, disabled, readOnly, (values ?: defaultValues).size)
    if (handle.config != config) {
        val rebuilt = handle.config != null
        val kept = if (handle.config != null) handle.state.values.takeIf { it.size == config.thumbs } else null
        handle.state = createSlider(
            range = range,
            initialValues = kept ?: values ?: defaultValues,
            minStepsBetweenThumbs = minStepsBetweenThumbs,
            // Start-relative positions already mirror in right-to-left; only a vertical slider runs bottom-up.
            reverse = orientation == Orientation.Vertical,
            layout = if (rtl) StepLayout.Rtl else StepLayout.Ltr,
            disabled = disabled,
            readOnly = readOnly,
            onValueChange = { next, _, details -> latestChange?.invoke(next, details) },
            onValueCommit = { next, details -> latestCommit?.invoke(next, details) },
        )
        handle.config = config
        // Thumbs read the handle, not the parameters: tell them.
        if (rebuilt) SideEffect { handle.touch() }
    }
    handle.orientation = orientation
    handle.rtl = rtl
    handle.alignment = thumbAlignment
    handle.formatValue = formatValue
    handle.host = LocalLayerHost.current
    // Controlled: the caller's value wins again after each change it did or did not take over.
    if (values != null) {
        val before = handle.values // also observes, so a refused change is reverted
        handle.state.syncValues(values)
        if (handle.state.values != before) SideEffect { handle.touch() }
    }
    return handle
}

/**
 * The press area of [slider]: a mouse press moves the nearest thumb there and drags it until release, also outside the
 * bounds; pressing a thumb grabs it without a jump; Escape during the drag restores the value from before. A finger or pen
 * changes nothing as it goes down: it drags once it moves past the touch slop along the slider's axis, and a tap sets the
 * value as it lifts. So a scroll that starts on the area changes nothing.
 */
public fun Modifier.sliderControl(slider: SliderHandle): Modifier = this
    .onGloballyPositioned { slider.controlPlaced(it.positionInRoot(), it.size) }
    .pointerInput(slider) {
        awaitEachGesture {
            val (down, claimed) = awaitSliderPress({ slider.orientation }) ?: return@awaitEachGesture
            val state = slider.state
            if (state.disabled || state.readOnly) return@awaitEachGesture
            val source = down.type.toChangeSource()
            val before = state.values
            val grabbed = slider.grab(down.position)
            val thumb: Int
            val grab: Double
            if (grabbed != null) {
                thumb = grabbed.first
                grab = grabbed.second
                slider.mutate { it.startDrag(thumb) }
            } else {
                grab = 0.0
                thumb = slider.mutate { it.pressAt(slider.fractionAt(down.position, 0, 0.0), source) }
            }
            // A finger or pen has moved on by the time it is taken.
            if (claimed.pressed && claimed.position != down.position) {
                slider.mutate { it.dragTo(slider.fractionAt(claimed.position, thumb, grab), source) }
            }
            claimed.consume()
            slider.focus(thumb)
            val unbind = slider.host?.bindEscape { val _ = slider.mutate { it.cancelDrag() } }
            try {
                while (claimed.pressed && state.dragging) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!state.dragging || change.changedToUpIgnoreConsumed()) break
                    if (change.positionChanged()) {
                        slider.mutate { it.dragTo(slider.fractionAt(change.position, thumb, grab), source) }
                        change.consume()
                    }
                }
            } finally {
                unbind?.invoke()
                if (state.dragging) {
                    slider.mutate {
                        if (it.values == before) {
                            val _ = it.cancelDrag()
                        } else {
                            it.endDrag(source)
                        }
                    }
                }
            }
            // Android clears focus for a mouse press outside the focused element's bounds, after the press was handled
            // above (the thumb has not moved under the pointer yet), so ask again.
            slider.focus(thumb)
        }
    }

/**
 * The rail thumbs travel along, when it is not the whole press area ([sliderControl]): positions are measured on it.
 */
public fun Modifier.sliderTrack(slider: SliderHandle): Modifier =
    onGloballyPositioned { slider.trackPlaced(it.positionInRoot(), it.size) }

/**
 * Thumb [index] of [slider]: focusable, with the slider semantics (value, range, set progress) and [label] as its name.
 * Arrows step, PageUp/PageDown or Shift+arrow take large steps, Home/End go to the bounds. Its size is used to grab it.
 */
public fun Modifier.sliderThumb(slider: SliderHandle, index: Int = 0, label: String? = null): Modifier {
    val state = slider.state
    val value = slider.values.getOrElse(index) { state.range.min }
    val range = state.range
    val steps = if (range.step > 0.0 && range.max.isFinite() && range.min.isFinite()) ((range.max - range.min) / range.step).toInt() - 1 else 0
    return this
        .onSizeChanged { slider.thumbSized(index, it) }
        .popupReturnTarget()
        .focusRequester(slider.requester(index))
        .focusable(enabled = !state.disabled)
        .onPreviewKeyEvent { event ->
            val current = slider.state
            if (event.type != KeyEventType.KeyDown || current.disabled) return@onPreviewKeyEvent false
            if (event.key == Key.Escape) {
                return@onPreviewKeyEvent current.dragging.also { if (it) slider.mutate { s -> val _ = s.cancelDrag() } }
            }
            val stepKey = event.key.toStepKey() ?: return@onPreviewKeyEvent false
            slider.mutate { it.onKey(index, StepKeyEvent(stepKey, shift = event.isShiftPressed, alt = event.isAltPressed)) }
        }
        .uiRole(
            UiRole.Slider,
            disabled = state.disabled,
            valueNow = value.toFloat(),
            valueRange = range.min.toFloat()..range.max.toFloat(),
            steps = steps.coerceAtLeast(0),
        )
        .semantics {
            label?.let { contentDescription = it }
            stateDescription = slider.text(value)
            if (state.disabled) disabled()
            setProgress { target ->
                if (state.disabled || state.readOnly || range.step <= 0.0) {
                    false
                } else {
                    val delta = ((target.toDouble() - slider.state.values[index]) / range.step).roundToInt()
                    slider.mutate { it.adjust(index, delta) }
                }
            }
        }
}

private fun Key.toStepKey(): StepKey? = when (this) {
    Key.DirectionUp -> StepKey.ArrowUp
    Key.DirectionDown -> StepKey.ArrowDown
    Key.DirectionLeft -> StepKey.ArrowLeft
    Key.DirectionRight -> StepKey.ArrowRight
    Key.PageUp -> StepKey.PageUp
    Key.PageDown -> StepKey.PageDown
    Key.MoveHome -> StepKey.Home
    Key.MoveEnd -> StepKey.End
    else -> null
}
