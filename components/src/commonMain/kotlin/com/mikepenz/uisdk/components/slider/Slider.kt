package com.mikepenz.uisdk.components.slider

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.LayoutPartElement
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.agentNumberArg
import com.mikepenz.uisdk.components.common.agentNumberOrNull
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.reportRequest
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.field.fieldLabelText
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.compose.change.Revision
import com.mikepenz.uisdk.compose.change.observedControl
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.number.NumberFormatOptions
import com.mikepenz.uisdk.core.number.NumberRange
import com.mikepenz.uisdk.core.number.NumberSymbols
import com.mikepenz.uisdk.core.number.SliderMachine
import com.mikepenz.uisdk.core.number.SliderReason
import com.mikepenz.uisdk.core.number.StepKey
import com.mikepenz.uisdk.core.number.StepKeyEvent
import com.mikepenz.uisdk.core.number.StepLayout
import com.mikepenz.uisdk.core.number.ThumbAlignment
import com.mikepenz.uisdk.core.number.createSlider
import com.mikepenz.uisdk.core.number.formatNumber
import com.mikepenz.uisdk.core.number.fractionAtPosition
import com.mikepenz.uisdk.core.number.scrubTo
import com.mikepenz.uisdk.core.number.thumbPosition
import kotlin.math.abs
import kotlin.math.roundToInt

/** State of the slider root and its [SliderScope.SliderValue]: the [values], whether a thumb is [dragging] and the [text]. */
public data class SliderState(
    val values: List<Double>,
    val dragging: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val orientation: Orientation,
    val text: String,
    val invalid: Boolean = false,
)

/** State of one [SliderScope.SliderThumb]: [index], its [thumbValue] and [percent] (0..100) along the track. */
public data class SliderThumbState(
    val index: Int,
    val thumbValue: Double,
    val percent: Double,
    val dragging: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
    val orientation: Orientation,
    val interaction: InteractionState,
)

/** Imperative API of a [Slider]. */
@Stable
public class SliderApi internal constructor(private val range: RangeSliderApi) {
    /** The current value. */
    public val value: Double get() = range.value.first()

    /** Sets the value, reporting [reason]; `false` when canceled or unchanged. */
    public fun setValue(value: Double, reason: SliderReason = SliderReason.Imperative): Boolean = range.setValue(listOf(value), reason)

    /** Focuses the thumb. */
    public fun focus() {
        range.focus()
    }
}

/** Imperative API of a [RangeSlider]. */
@Stable
public class RangeSliderApi internal constructor(private val runtime: SliderRuntime) {
    /** Current values, one per thumb. */
    public val value: List<Double> get() = runtime.state.values

    /** Replaces all values, reporting [reason]; `false` when canceled or unchanged. */
    public fun setValue(value: List<Double>, reason: SliderReason = SliderReason.Imperative): Boolean =
        runtime.mutate { it.setValues(value, reason) }

    /** Focuses the thumb at [index]. */
    public fun focus(index: Int = 0) {
        runtime.requesters.getOrNull(index)?.let {
            try {
                it.requestFocus()
            } catch (_: IllegalStateException) {
                // Not composed.
            }
        }
    }
}

/** Creates the controller handed to a [Slider]. */
@Composable
public fun rememberSliderController(): Controller<SliderApi> = rememberController()

/** A controller for one [RangeSlider]. */
@Composable
public fun rememberRangeSliderController(): Controller<RangeSliderApi> = rememberController()

private data class SliderConfig(
    val range: NumberRange,
    val thumbs: Int,
    val minSteps: Int,
    val orientation: Orientation,
    val rtl: Boolean,
    val alignment: ThumbAlignment,
    val disabled: Boolean,
    val readOnly: Boolean,
    val symbols: NumberSymbols,
    val format: NumberFormatOptions,
)

/** Mutable runtime of a slider: the core state plus geometry reported by the parts. */
@Stable
internal class SliderRuntime {
    val revision: Revision = Revision()
    lateinit var state: SliderMachine
    var config: Any? = null
    var syncedInput: List<Double>? = null
    var syncedResult: List<Double>? = null
    var orientation: Orientation = Orientation.Horizontal
    var rtl: Boolean = false
    var alignment: ThumbAlignment = ThumbAlignment.Center
    var symbols: NumberSymbols = NumberSymbols.Default
    var format: NumberFormatOptions = NumberFormatOptions()
    var formatValue: ((Double) -> String)? = null
    var required: Boolean = false
    var invalid: Boolean = false
    var label: String? by mutableStateOf(null)
    var requesters: List<FocusRequester> = emptyList()
    var trackRoot: Offset2 = Offset2(0f, 0f)
    var trackSize: IntSize = IntSize.Zero
    var controlRoot: Offset2 = Offset2(0f, 0f)
    var controlSize: IntSize = IntSize.Zero
    var thumbSizes: MutableMap<Int, IntSize> = HashMap()
    var onChange: ((List<Double>, ChangeDetails<SliderReason>, Int) -> Unit)? = null
    var reporter: ChangeReporter? = null

    /** Tells observers about a requested change: a `Double` for one thumb, a list for several. */
    fun report(values: List<Double>, previous: List<Double>, details: ChangeDetails<SliderReason>) {
        fun shown(list: List<Double>): Any = list.singleOrNull() ?: list
        reporter?.reportRequest(shown(values), shown(previous), details, current = { shown(state.values) }, apply = { target ->
            val list = if (target is Double) listOf(target) else (target as List<*>).filterIsInstance<Double>()
            mutate { it.restore(list) }
        })
    }
    var onCommit: ((List<Double>, ChangeDetails<SliderReason>) -> Unit)? = null

    val horizontal: Boolean get() = orientation == Orientation.Horizontal

    /** A step key commits once, on key up. */
    var keyHeld: Boolean = false
    var heldCommit: Pair<List<Double>, ChangeDetails<SliderReason>>? = null

    fun commitHeld(): Boolean {
        val (values, details) = heldCommit ?: return false
        heldCommit = null
        onCommit?.invoke(values, details)
        return true
    }

    fun <T> mutate(block: (SliderMachine) -> T): T {
        val result = block(state)
        revision.bump()
        return result
    }

    fun info(disabled: Boolean, readOnly: Boolean): SliderState = SliderState(
        values = state.values,
        dragging = state.dragging,
        disabled = disabled,
        readOnly = readOnly,
        required = required,
        orientation = orientation,
        text = formatValue?.let { custom -> state.values.joinToString(" \u2013 ", transform = custom) }
            ?: state.valueText(symbols, format),
        invalid = invalid,
    )

    fun thumbText(value: Double): String = formatValue?.invoke(value) ?: formatNumber(value, symbols, format)

    private fun along(rootX: Float, rootY: Float): Float {
        val trackAvailable = trackSize.width > 0 && trackSize.height > 0
        val originX = if (trackAvailable) trackRoot.x else controlRoot.x
        val originY = if (trackAvailable) trackRoot.y else controlRoot.y
        val width = if (trackAvailable) trackSize.width else controlSize.width
        return if (horizontal) {
            val x = rootX - originX
            if (rtl) width - x else x
        } else {
            rootY - originY
        }
    }

    private fun length(): Double {
        val size = if (trackSize.width > 0 && trackSize.height > 0) trackSize else controlSize
        return (if (horizontal) size.width else size.height).toDouble()
    }

    private fun thumbExtent(index: Int): Double {
        val size = thumbSizes[index] ?: return 0.0
        return (if (horizontal) size.width else size.height).toDouble()
    }

    /** Fraction along the track (0 = start side) of a pointer at control-local ([x], [y]). */
    fun fractionAt(x: Float, y: Float, thumb: Int, grabOffset: Double = 0.0): Double =
        fractionAtPosition(along(controlRoot.x + x, controlRoot.y + y).toDouble() - grabOffset, length(), thumbExtent(thumb), alignment)

    /** Pointer offset from the centre of thumb [thumb], or `null` when the pointer is not over it. */
    fun grabOffset(x: Float, y: Float): Pair<Int, Double>? {
        val pos = along(controlRoot.x + x, controlRoot.y + y).toDouble()
        for (i in state.values.indices.reversed()) {
            val centre = thumbPosition(state.fraction(i), length(), thumbExtent(i), alignment)
            val half = thumbExtent(i) / 2.0
            if (half > 0.0 && abs(pos - centre) <= half) return i to (pos - centre)
        }
        return null
    }
}

/** Plain pair of floats (keeps `Offset` boxing out of the hot path). */
internal data class Offset2(val x: Float, val y: Float)

private sealed interface TrackItem {
    data class Thumb(val index: Int) : TrackItem
    data object Indicator : TrackItem
}

/** Parts of a [Slider]. */
@UiPartScope
public class SliderScope internal constructor(
    private val runtime: SliderRuntime,
    private val disabled: Boolean,
    private val readOnly: Boolean,
) {
    /** The controller API over every thumb (one for a [Slider]), for parts of your own. */
    public val api: RangeSliderApi = RangeSliderApi(runtime)

    /**
     * `SliderValue`: the formatted value (`"20 – 80"` with an en dash for ranges). [render] draws its element instead
     * ([PartRender]).
     */
    @Composable
    public fun SliderValue(
        modifier: Modifier = Modifier,
        render: PartRender<SliderState>? = null,
        content: @Composable (SliderState) -> Unit,
    ) {
        runtime.revision.read()
        val info = runtime.info(disabled, readOnly)
        PartElement(render, info, library = modifier, wiring = Modifier.uiSlot("slider-value"), content = { content(info) })
    }

    /**
     * `SliderControl`: the press target. A mouse press moves the nearest thumb there and starts a drag (captured until
     * release, also outside the bounds); pressing a thumb itself grabs it without jumping. A finger or pen changes nothing as
     * it goes down: it drags once it moves past the touch slop along the slider's axis, and a tap sets the value as it lifts,
     * so a scroll that starts on the control changes nothing. [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun SliderControl(
        modifier: Modifier = Modifier,
        render: PartRender<SliderState>? = null,
        content: @Composable (SliderState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state
        val info = runtime.info(disabled, readOnly)
        PartElement(
            render,
            info,
            library = modifier,
            wiring = Modifier
                .uiSlot("slider-control")
                .onGloballyPositioned {
                    val p = it.positionInRoot()
                    runtime.controlRoot = Offset2(p.x, p.y)
                    runtime.controlSize = it.size
                }
                .pointerInput(state, disabled, readOnly) {
                    if (disabled || readOnly) return@pointerInput
                    awaitEachGesture {
                        val (down, claimed) = awaitSliderPress({ runtime.orientation }) ?: return@awaitEachGesture
                        val source = down.type.toChangeSource()
                        val before = state.values
                        val grabbed = runtime.grabOffset(down.position.x, down.position.y)
                        val thumb: Int
                        val grab: Double
                        if (grabbed != null) {
                            thumb = grabbed.first
                            grab = grabbed.second
                            state.startDrag(thumb)
                        } else {
                            thumb = runtime.mutate { it.pressAt(runtime.fractionAt(down.position.x, down.position.y, 0), source) }
                            grab = 0.0
                        }
                        // A finger or pen has moved on by the time it is taken.
                        if (claimed.pressed && claimed.position != down.position) {
                            runtime.mutate { it.dragTo(runtime.fractionAt(claimed.position.x, claimed.position.y, thumb, grab), source) }
                        }
                        claimed.consume()
                        runtime.revision.bump()
                        runtime.requesters.getOrNull(thumb)?.let {
                            try {
                                it.requestFocus()
                            } catch (_: IllegalStateException) {
                                // Not composed.
                            }
                        }
                        while (claimed.pressed) {
                            val event = awaitPointerEvent()
                            if (!state.dragging) break
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed()) break
                            if (change.positionChanged()) {
                                runtime.mutate { it.dragTo(runtime.fractionAt(change.position.x, change.position.y, thumb, grab), source) }
                                change.consume()
                            }
                        }
                        if (state.dragging) {
                            runtime.mutate { if (it.values == before) it.cancelDrag() else it.endDrag(source) }
                        }
                        // Android clears focus for a mouse press outside the focused element's bounds, after the press
                        // was handled above (the thumb has not moved under the pointer yet), so ask again.
                        runtime.requesters.getOrNull(thumb)?.let {
                            try {
                                it.requestFocus()
                            } catch (_: IllegalStateException) {
                                // Not composed.
                            }
                        }
                    }
                },
            content = { content(info) },
        )
    }

    /**
     * `SliderTrack`: the rail; positions thumbs and the indicator along it. Give it a size along the slider axis.
     * [render] draws an element around that layout instead ([PartRender]).
     */
    @Composable
    public fun SliderTrack(
        modifier: Modifier = Modifier,
        render: PartRender<SliderState>? = null,
        content: @Composable (SliderState) -> Unit,
    ) {
        runtime.revision.read()
        val info = runtime.info(disabled, readOnly)
        LayoutPartElement(
            render,
            info,
            library = modifier,
            wiring = Modifier.uiSlot("slider-track"),
            // Where the thumbs are placed, so also where the pointer is measured from.
            measured = Modifier.onGloballyPositioned {
                val p = it.positionInRoot()
                runtime.trackRoot = Offset2(p.x, p.y)
                runtime.trackSize = it.size
            },
        ) { element -> Track(element) { content(info) } }
    }

    @Composable
    private fun Track(modifier: Modifier, content: @Composable () -> Unit) {
        val horizontal = runtime.horizontal
        Layout(content = content, modifier = modifier) { measurables, constraints ->
            runtime.revision.read()
            val state = runtime.state
            val fixedMain = if (horizontal) constraints.minWidth == constraints.maxWidth else constraints.minHeight == constraints.maxHeight
            val loose = Constraints()
            val placeables = measurables.map { it to it.layoutId as? TrackItem }
            var crossMax = if (horizontal) constraints.minHeight else constraints.minWidth
            var mainMax = if (horizontal) constraints.minWidth else constraints.minHeight
            val measuredThumbs = HashMap<Int, androidx.compose.ui.layout.Placeable>()
            val others = ArrayList<androidx.compose.ui.layout.Placeable>()
            val indicators = ArrayList<androidx.compose.ui.layout.Measurable>()
            for ((m, item) in placeables) {
                when (item) {
                    is TrackItem.Thumb -> {
                        val p = m.measure(loose)
                        measuredThumbs[item.index] = p
                        runtime.thumbSizes[item.index] = IntSize(p.width, p.height)
                        crossMax = maxOf(crossMax, if (horizontal) p.height else p.width)
                        mainMax = maxOf(mainMax, if (horizontal) p.width else p.height)
                    }
                    TrackItem.Indicator -> indicators += m
                    null -> {
                        val p = m.measure(loose)
                        others += p
                        crossMax = maxOf(crossMax, if (horizontal) p.height else p.width)
                        mainMax = maxOf(mainMax, if (horizontal) p.width else p.height)
                    }
                }
            }
            val main = if (fixedMain) {
                if (horizontal) constraints.maxWidth else constraints.maxHeight
            } else {
                mainMax
            }
            val cross = if (horizontal) crossMax.coerceIn(constraints.minHeight, constraints.maxHeight) else crossMax.coerceIn(constraints.minWidth, constraints.maxWidth)
            val width = if (horizontal) main else cross
            val height = if (horizontal) cross else main
            val start = state.indicatorStart
            val end = state.indicatorEnd
            val indicatorPlaceables = indicators.map { m ->
                val length = ((end - start) * main).roundToInt().coerceAtLeast(0)
                m to m.measure(
                    if (horizontal) Constraints(minWidth = length, maxWidth = length, minHeight = 0, maxHeight = cross) else Constraints(minWidth = 0, maxWidth = cross, minHeight = length, maxHeight = length),
                )
            }
            layout(width, height) {
                others.forEach { it.place(0, 0) }
                indicatorPlaceables.forEach { (_, p) ->
                    val offset = (start * main).roundToInt()
                    val startPx = if (horizontal && runtime.rtl) main - offset - p.width else offset
                    if (horizontal) p.place(startPx, (height - p.height) / 2) else p.place((width - p.width) / 2, startPx)
                }
                for ((index, p) in measuredThumbs) {
                    val extent = if (horizontal) p.width else p.height
                    val centre = thumbPosition(state.fraction(index), main.toDouble(), extent.toDouble(), runtime.alignment)
                    val offset = (centre - extent / 2.0).roundToInt()
                    if (horizontal) {
                        val x = if (runtime.rtl) main - offset - p.width else offset
                        p.place(IntOffset(x, (height - p.height) / 2))
                    } else {
                        p.place(IntOffset((width - p.width) / 2, offset))
                    }
                }
            }
        }
    }

    /**
     * `SliderIndicator`: fills from the first to the last thumb (or from the start for a single thumb). [render] draws its
     * element instead ([PartRender]).
     */
    @Composable
    public fun SliderIndicator(
        modifier: Modifier = Modifier,
        render: PartRender<SliderState>? = null,
        content: @Composable (SliderState) -> Unit = {},
    ) {
        runtime.revision.read()
        val info = runtime.info(disabled, readOnly)
        PartElement(
            render,
            info,
            library = modifier.layoutId(TrackItem.Indicator),
            wiring = Modifier.uiSlot("slider-indicator"),
            content = { content(info) },
        )
    }

    /**
     * `SliderThumb` number [index]: focusable; arrows step (flipped for RTL), PageUp/PageDown or Shift+arrow take large
     * steps, Home/End go to the bounds, Escape during a drag restores the starting value. Place it inside the track.
     * [render] draws the element of the thumb instead ([PartRender]).
     */
    @Composable
    public fun SliderThumb(
        modifier: Modifier = Modifier,
        index: Int = 0,
        render: PartRender<SliderThumbState>? = null,
        content: @Composable (SliderThumbState) -> Unit = {},
    ) {
        runtime.revision.read()
        val state = runtime.state
        val value = state.values.getOrElse(index) { state.range.min }
        val thumbInteraction = rememberInteractionState(disabled = disabled)
        val steps = if (state.range.step > 0.0 && state.range.max.isFinite() && state.range.min.isFinite()) {
            ((state.range.max - state.range.min) / state.range.step).toInt() - 1
        } else {
            0
        }
        val dragging = state.dragging && state.activeThumb == index
        // The control drags the thumb and so takes its pointer, which ends a press; the dragged thumb is still held.
        val interaction = thumbInteraction.value.let { if (dragging) it.copy(pressed = true) else it }
        val current = SliderThumbState(
            index = index,
            thumbValue = value,
            percent = state.percent(index.coerceIn(0, state.thumbCount - 1)),
            dragging = dragging,
            disabled = disabled,
            readOnly = readOnly,
            orientation = runtime.orientation,
            interaction = interaction,
        )
        PartElement(
            render,
            current,
            library = modifier.layoutId(TrackItem.Thumb(index)),
            wiring = Modifier
                .uiSlot("slider-thumb")
                .observedControl(runtime.reporter)
                .agentOption(runtime, index)
                .interactionTracking(thumbInteraction, focusable = false)
                .focusRequester(runtime.requesters.getOrElse(index) { FocusRequester() })
                // A key released after focus left never arrives here.
                .onFocusChanged { if (!it.isFocused) runtime.commitHeld() }
                .focusable(enabled = !disabled)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyUp && event.key.toStepKey() != null) {
                        return@onPreviewKeyEvent runtime.commitHeld()
                    }
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (disabled) return@onPreviewKeyEvent false
                    if (event.key == Key.Escape) {
                        return@onPreviewKeyEvent if (state.dragging) {
                            runtime.mutate { it.cancelDrag() }
                            true
                        } else {
                            false
                        }
                    }
                    val stepKey = event.key.toStepKey() ?: return@onPreviewKeyEvent false
                    runtime.keyHeld = true
                    val handled = runtime.mutate { it.onKey(index, StepKeyEvent(stepKey, shift = event.isShiftPressed, alt = event.isAltPressed)) }
                    runtime.keyHeld = false
                    handled
                }
                .uiRole(
                    UiRole.Slider,
                    disabled = disabled,
                    valueNow = value.toFloat(),
                    valueRange = state.range.min.toFloat()..state.range.max.toFloat(),
                    steps = steps.coerceAtLeast(0),
                )
                .semantics {
                    runtime.label?.let { contentDescription = it }
                    stateDescription = runtime.thumbText(value)
                    if (disabled) disabled()
                    setProgress { target ->
                        if (disabled || readOnly || state.range.step <= 0.0) {
                            false
                        } else {
                            val delta = ((target.toDouble() - state.values[index]) / state.range.step).roundToInt()
                            runtime.mutate { it.adjust(index, delta) }
                            true
                        }
                    }
                },
            content = { content(current) },
        )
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

/** `setValue` of an agent: every thumb at once, only to values a person could drag them to. */
private fun SliderRuntime.agentSetValues(next: List<Double>): String? {
    val slider = state
    val range = slider.range
    return when {
        // Every value is set at once, so none is while a thumb is hidden from the agent.
        (0 until slider.thumbCount).any { agentHides(this, it) } -> AgentRefusal.UNAVAILABLE
        next.size != slider.thumbCount -> AgentRefusal.ARGUMENTS
        next.any { it < range.min || it > range.max } -> AgentRefusal.OUT_OF_RANGE
        next.any { scrubTo(it, range, snap = false).value != it } -> AgentRefusal.OFF_STEP
        next.zipWithNext().any { (low, high) -> high - low < slider.minGap - GAP_EPSILON } -> AgentRefusal.UNAVAILABLE
        next == slider.values -> null
        !mutate { it.setValues(next, SliderReason.Imperative) } -> AgentRefusal.CANCELED
        else -> {
            onCommit?.invoke(next, ChangeDetails(SliderReason.Imperative, ChangeSource.Agent))
            null
        }
    }
}

private const val GAP_EPSILON = 1e-9

/**
 * ui-sdk `Slider` with one thumb. [value] makes it controlled; [onValueChange] reports every drag/key step with a
 * [SliderReason] (callback first, cancelable); [onValueCommit] fires once when an interaction ends
 * (a held step key: on key up). Values lie on
 * the `min + n * step` grid and are clamped to `[min, max]`. [formatValue] is ui-sdk's function form of `format` and
 * wins over it. [render] draws the element of the slider instead ([PartRender]).
 */
@Composable
public fun Slider(
    modifier: Modifier = Modifier,
    value: Double? = null,
    defaultValue: Double = 0.0,
    onValueChange: ((Double, ChangeDetails<SliderReason>) -> Unit)? = null,
    onValueCommit: ((Double, ChangeDetails<SliderReason>) -> Unit)? = null,
    min: Double = 0.0,
    max: Double = 100.0,
    step: Double = 1.0,
    largeStep: Double? = null,
    orientation: Orientation = Orientation.Horizontal,
    thumbAlignment: ThumbAlignment = ThumbAlignment.Center,
    format: NumberFormatOptions = NumberFormatOptions(),
    symbols: NumberSymbols = NumberSymbols.Default,
    formatValue: ((Double) -> String)? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<SliderApi>? = null,
    name: String? = null,
    render: PartRender<SliderState>? = null,
    content: @Composable SliderScope.(SliderState) -> Unit,
) {
    SliderRoot(
        modifier = modifier,
        values = value?.let { listOf(it) },
        defaultValues = listOf(defaultValue),
        onValueChange = onValueChange?.let { cb -> { v, d -> cb(v.first(), d) } },
        onValueCommit = onValueCommit?.let { cb -> { v, d -> cb(v.first(), d) } },
        min = min,
        max = max,
        step = step,
        largeStep = largeStep,
        orientation = orientation,
        thumbAlignment = thumbAlignment,
        format = format,
        symbols = symbols,
        disabled = disabled,
        minStepsBetweenThumbs = 0,
        readOnly = readOnly,
        required = required,
        invalid = invalid,
        attach = { range -> controller?.AttachEffect(remember(range) { SliderApi(range) }) },
        name = name,
        formatValue = formatValue,
        render = render,
        content = content,
    )
}

/** Details of a [RangeSlider] change. */
public class RangeSliderChangeDetails(
    reason: SliderReason,
    source: ChangeSource,
    /** The index of the thumb that moved. */
    public val thumb: Int,
) : ChangeDetails<SliderReason>(reason, source)

/**
 * ui-sdk `Slider` with one or more thumbs (a range). [value] holds one value per thumb (ascending); the number of
 * thumbs is fixed by its size. [onValueChange] additionally receives the index of the thumb that moved
 * (ui-sdk `details.thumb`). Thumbs never cross and keep [minStepsBetweenThumbs] steps apart. [render] draws the element
 * of the slider instead ([PartRender]).
 *
 * For agents it declares the named action `setValue(number…)`, one number per thumb, off until the app's policy lists
 * `slider.setValue`. It is refused when the slider is disabled or read-only, for numbers out of range, off a step or
 * closer than the thumbs may be, while a thumb is hidden from the agent, and when the change is canceled. It reports [SliderReason.Imperative] with
 * `ChangeSource.Agent`, and an accepted change is committed (`onValueCommit`) as the end of a drag is.
 */
@Composable
public fun RangeSlider(
    modifier: Modifier = Modifier,
    value: List<Double>? = null,
    defaultValue: List<Double> = listOf(0.0, 100.0),
    onValueChange: ((List<Double>, RangeSliderChangeDetails) -> Unit)? = null,
    onValueCommit: ((List<Double>, ChangeDetails<SliderReason>) -> Unit)? = null,
    min: Double = 0.0,
    max: Double = 100.0,
    step: Double = 1.0,
    largeStep: Double? = null,
    minStepsBetweenThumbs: Int = 0,
    orientation: Orientation = Orientation.Horizontal,
    thumbAlignment: ThumbAlignment = ThumbAlignment.Center,
    format: NumberFormatOptions = NumberFormatOptions(),
    symbols: NumberSymbols = NumberSymbols.Default,
    formatValue: ((Double) -> String)? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<RangeSliderApi>? = null,
    name: String? = null,
    render: PartRender<SliderState>? = null,
    content: @Composable SliderScope.(SliderState) -> Unit,
) {
    SliderRoot(
        modifier = modifier,
        values = value,
        defaultValues = defaultValue,
        onValueChange = onValueChange,
        onValueCommit = onValueCommit,
        min = min,
        max = max,
        step = step,
        largeStep = largeStep,
        minStepsBetweenThumbs = minStepsBetweenThumbs,
        orientation = orientation,
        thumbAlignment = thumbAlignment,
        format = format,
        symbols = symbols,
        disabled = disabled,
        readOnly = readOnly,
        required = required,
        invalid = invalid,
        attach = { controller?.AttachEffect(it) },
        name = name,
        formatValue = formatValue,
        render = render,
        content = content,
    )
}

@Composable
private fun SliderRoot(
    modifier: Modifier,
    values: List<Double>?,
    defaultValues: List<Double>,
    onValueChange: ((List<Double>, RangeSliderChangeDetails) -> Unit)?,
    onValueCommit: ((List<Double>, ChangeDetails<SliderReason>) -> Unit)?,
    min: Double,
    max: Double,
    step: Double,
    largeStep: Double?,
    minStepsBetweenThumbs: Int,
    orientation: Orientation,
    thumbAlignment: ThumbAlignment,
    format: NumberFormatOptions,
    symbols: NumberSymbols,
    disabled: Boolean,
    readOnly: Boolean,
    required: Boolean,
    invalid: Boolean,
    attach: @Composable (RangeSliderApi) -> Unit,
    name: String?,
    formatValue: ((Double) -> String)?,
    render: PartRender<SliderState>?,
    content: @Composable SliderScope.(SliderState) -> Unit,
) {
    val runtime = remember { SliderRuntime() }
    val off = fieldDisabled(disabled)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val thumbs = (values ?: defaultValues).size
    val config = SliderConfig(
        NumberRange(min, max, step, largeStep),
        thumbs,
        minStepsBetweenThumbs,
        orientation,
        rtl,
        thumbAlignment,
        off,
        readOnly,
        symbols,
        format,
    )
    runtime.onChange = onValueChange?.let { callback ->
        { values, details, thumb ->
            val out = RangeSliderChangeDetails(details.reason, details.source, thumb)
            callback(values, out)
            if (out.canceled) details.cancel()
        }
    }
    runtime.onCommit = onValueCommit
    runtime.reporter = rememberChangeReporter()
    runtime.reporter?.editable = { !disabled && !readOnly }
    if (runtime.config != config) {
        val initial = if (runtime.config != null && (runtime.state.thumbCount == thumbs)) runtime.state.values else values ?: defaultValues
        val reverse = orientation == Orientation.Vertical // RTL is mirrored by the layout and pointer mapping below.
        runtime.state = createSlider(
            range = config.range,
            initialValues = initial,
            minStepsBetweenThumbs = minStepsBetweenThumbs,
            reverse = reverse,
            layout = if (rtl) StepLayout.Rtl else StepLayout.Ltr,
            disabled = off,
            readOnly = readOnly,
            onValueChange = { v, thumb, d ->
                val previous = runtime.state.values
                runtime.onChange?.invoke(v, d, thumb)
                runtime.report(v, previous, d)
            },
            onValueCommit = { v, d -> if (runtime.keyHeld) runtime.heldCommit = v to d else runtime.onCommit?.invoke(v, d) },
        )
        runtime.requesters = List(thumbs) { FocusRequester() }
        // Parts read the runtime's plain fields: tell them (and the track's measure pass) that those changed.
        if (runtime.config != null) runtime.revision.bump()
        runtime.config = config
    }
    runtime.orientation = orientation
    runtime.rtl = rtl
    runtime.alignment = thumbAlignment
    runtime.symbols = symbols
    runtime.format = format
    runtime.formatValue = formatValue
    runtime.required = required
    runtime.invalid = fieldInvalid(invalid)
    runtime.label = fieldLabelText()
    if (values != null &&
        values != runtime.state.values &&
        !(values == runtime.syncedInput && runtime.state.values == runtime.syncedResult)
    ) {
        runtime.state.syncValues(values)
        runtime.syncedInput = values
        runtime.syncedResult = runtime.state.values
        runtime.revision.bump()
    }
    runtime.revision.read()
    val scope = remember(runtime, off, readOnly) { SliderScope(runtime, off, readOnly) }
    val api = remember(runtime) { scope.api }
    attach(api)
    FormControlEffect(
        values = {
            runtime.revision.read()
            runtime.state.values
        },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            resetTarget(values != null, defaultValues, if (thumbs == 1) listOf(0.0) else listOf(0.0, 100.0))?.let { d -> runtime.mutate { it.reset(d) } }
        },
        onRestore = { restored -> runtime.mutate { it.restore(restored.filterIsInstance<Number>().map(Number::toDouble)) } },
        focus = { api.focus() },
    )
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    val actions = listOf(
        gate.action("setValue", agentNumberArg("number", rest = true)) { values ->
            runtime.agentSetValues(values.map { agentNumberOrNull(it)!! })
        },
    )
    val info = runtime.info(off, readOnly)
    PartElement(
        render,
        info,
        library = modifier,
        wiring = Modifier
            .uiSlot("slider")
            .agentActions(actions)
            // The thumbs, not this unfocusable root, carry the label's name.
            .fieldControl(disabled = off, required = required, invalid = runtime.invalid),
        content = { scope.content(info) },
    )
}
