package com.mikepenz.uisdk.components.colorpicker

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartElement
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.UiTextBinding
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.rememberRovingGroup
import com.mikepenz.uisdk.components.controlsupport.rovingItem
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.slider.awaitSliderPress
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.color.Color
import com.mikepenz.uisdk.core.color.ColorChannel
import com.mikepenz.uisdk.core.color.ColorPickerReason
import com.mikepenz.uisdk.core.color.channelFraction
import com.mikepenz.uisdk.core.color.channelValue
import com.mikepenz.uisdk.core.color.colorAtArea
import com.mikepenz.uisdk.core.color.colorAtChannelFraction
import com.mikepenz.uisdk.core.color.isSimilarColor
import com.mikepenz.uisdk.core.color.parseColor
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.number.StepKey
import com.mikepenz.uisdk.core.number.StepKeyEvent
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.round

private object AreaThumbId

private object SliderThumbId

private fun Key.toStepKey(rtl: Boolean): StepKey? = when (this) {
    Key.DirectionUp -> StepKey.ArrowUp
    Key.DirectionDown -> StepKey.ArrowDown
    Key.DirectionLeft -> if (rtl) StepKey.ArrowRight else StepKey.ArrowLeft
    Key.DirectionRight -> if (rtl) StepKey.ArrowLeft else StepKey.ArrowRight
    Key.PageUp -> StepKey.PageUp
    Key.PageDown -> StepKey.PageDown
    Key.MoveHome -> StepKey.Home
    Key.MoveEnd -> StepKey.End
    else -> null
}

private fun formatHuman(value: Double): String {
    val rounded = round(value * 100.0) / 100.0
    return if (rounded == floor(rounded)) rounded.toLong().toString() else rounded.toString()
}

private fun ColorChannel.humanValue(raw: Double): Double = raw * humanScale()

/** Parts of a [ColorPicker]. */
@UiPartScope
public class ColorPickerScope internal constructor(private val runtime: ColorRuntime) {
    /** The imperative API of this picker, the one its `controller` gets. */
    public val api: ColorPickerApi get() = runtime.api

    /**
     * `ColorPickerArea`: a two-channel surface ([x] across, [y] up; defaults per space: saturation/brightness for HSV, saturation/lightness
     * for HSL, red/green for sRGB, chroma/lightness for OKLCH). A mouse press jumps the thumb there (reason `track-press`) and starts a
     * drag (`drag`, captured outside the bounds). A finger or pen changes nothing as it goes down: it drags once it moves past the touch
     * slop, either way, and a tap jumps the thumb as it lifts. [ColorPickerAreaScope.ColorPickerAreaThumb] places the thumb.
     */
    @Composable
    public fun ColorPickerArea(
        modifier: Modifier = Modifier,
        x: ColorChannel? = null,
        y: ColorChannel? = null,
        render: PartRender<ColorPickerAreaState>? = null,
        content: @Composable ColorPickerAreaScope.(ColorPickerAreaState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state
        val (dx, dy) = defaultAreaChannels(state.space)
        val xc = x ?: dx
        val yc = y ?: dy
        val area = ColorPickerAreaState(
            info = runtime.info(),
            x = xc,
            y = yc,
            xFraction = channelFraction(state.color, xc),
            yFraction = channelFraction(state.color, yc),
            dragging = state.dragging,
            colorAt = { fx, fy -> colorAtArea(state.color, xc, yc, fx, fy) },
        )
        val held = remember { mutableStateOf(false) }
        val scope = remember(runtime, xc.id, yc.id, state.space) { ColorPickerAreaScope(runtime, xc, yc, held) }
        val rtl = runtime.rtl
        val off = state.disabled || state.readOnly
        val measure = MeasurePolicy { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val others = measurables.filter { it.layoutId != AreaThumbId }.map { it.measure(loose) }
            val width = maxOf(others.maxOfOrNull { it.width } ?: 0, constraints.minWidth).coerceAtMost(constraints.maxWidth)
            val height = maxOf(others.maxOfOrNull { it.height } ?: 0, constraints.minHeight).coerceAtMost(constraints.maxHeight)
            val thumbs = measurables.filter { it.layoutId == AreaThumbId }.map { it.measure(Constraints()) }
            layout(width, height) {
                others.forEach { it.place(0, 0) }
                thumbs.forEach {
                    val cx = (if (rtl) 1.0 - area.xFraction else area.xFraction) * width
                    val cy = (1.0 - area.yFraction) * height
                    it.place(IntOffset((cx - it.width / 2.0).toInt(), (cy - it.height / 2.0).toInt()))
                }
            }
        }
        PartElement(
            render = render,
            state = area,
            library = modifier,
            wiring = Modifier
                .uiSlot("color-picker-area")
                .pointerInput(state, xc.id, yc.id, off, rtl) {
                    if (off) return@pointerInput
                    awaitEachGesture {
                        // Both axes set a channel: a finger takes the area whichever way it goes.
                        val (down, claimed) = awaitSliderPress({ null }) ?: return@awaitEachGesture
                        val source = down.type.toChangeSource()
                        fun fx(p: Offset): Double = (p.x / size.width.coerceAtLeast(1)).toDouble().coerceIn(0.0, 1.0).let { if (rtl) 1.0 - it else it }
                        fun fy(p: Offset): Double = (p.y / size.height.coerceAtLeast(1)).toDouble().coerceIn(0.0, 1.0)
                        runtime.mutate { it.pressArea(xc, yc, fx(down.position), fy(down.position), drag = false, source = source) }
                        // A finger or pen has moved on by the time it is taken.
                        if (claimed.pressed && claimed.position != down.position) {
                            runtime.mutate { it.pressArea(xc, yc, fx(claimed.position), fy(claimed.position), drag = true, source = source) }
                        }
                        claimed.consume()
                        runtime.focusFirstThumb()
                        held.value = true
                        while (claimed.pressed) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed()) break
                            if (change.positionChanged()) {
                                runtime.mutate { it.pressArea(xc, yc, fx(change.position), fy(change.position), drag = true, source = source) }
                                change.consume()
                            }
                        }
                        held.value = false
                        runtime.mutate { it.endDrag(source) }
                        runtime.focusFirstThumb() // again: Android clears focus for a mouse press after it was handled
                    }
                },
            content = { Layout(content = { scope.content(area) }, measurePolicy = measure) },
            element = { wired, _ -> Layout(content = { scope.content(area) }, modifier = wired, measurePolicy = measure) },
        )
    }

    /**
     * `ColorPickerSlider` of one [channel] (default: hue, or blue for sRGB; `ColorChannel.Alpha` for transparency). A mouse press moves
     * the thumb (reason `track-press`), a drag follows (`drag`). A finger or pen changes nothing as it goes down: it drags once it moves
     * past the touch slop along [orientation], and a tap moves the thumb as it lifts, so a scroll that starts on the slider changes
     * nothing. Vertical sliders grow upward; RTL reverses horizontal ones.
     */
    @Composable
    public fun ColorPickerSlider(
        modifier: Modifier = Modifier,
        channel: ColorChannel? = null,
        orientation: Orientation = Orientation.Horizontal,
        render: PartRender<ColorPickerSliderState>? = null,
        content: @Composable ColorPickerSliderScope.(ColorPickerSliderState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state
        val ch = channel ?: defaultSliderChannel(state.space)
        val scale = ch.humanScale()
        val fraction = channelFraction(state.color, ch)
        val slider = ColorPickerSliderState(
            info = runtime.info(),
            channel = ch,
            channelValue = channelValue(state.color, ch) * scale,
            min = ch.min * scale,
            max = ch.max * scale,
            fraction = fraction,
            orientation = orientation,
            dragging = state.dragging,
            colorAt = { f -> colorAtChannelFraction(state.color, ch, f) },
        )
        val held = remember { mutableStateOf(false) }
        val scope = remember(runtime, ch.id, state.space, orientation) { ColorPickerSliderScope(runtime, ch, orientation, held) }
        val rtl = runtime.rtl
        val horizontal = orientation == Orientation.Horizontal
        val off = state.disabled || state.readOnly
        val measure = MeasurePolicy { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val others = measurables.filter { it.layoutId != SliderThumbId }.map { it.measure(loose) }
            val width = maxOf(others.maxOfOrNull { it.width } ?: 0, constraints.minWidth).coerceAtMost(constraints.maxWidth)
            val height = maxOf(others.maxOfOrNull { it.height } ?: 0, constraints.minHeight).coerceAtMost(constraints.maxHeight)
            val thumbs = measurables.filter { it.layoutId == SliderThumbId }.map { it.measure(Constraints()) }
            layout(width, height) {
                others.forEach { it.place(0, 0) }
                thumbs.forEach {
                    if (horizontal) {
                        val cx = (if (rtl) 1.0 - fraction else fraction) * width
                        it.place(IntOffset((cx - it.width / 2.0).toInt(), (height - it.height) / 2))
                    } else {
                        val cy = (1.0 - fraction) * height
                        it.place(IntOffset((width - it.width) / 2, (cy - it.height / 2.0).toInt()))
                    }
                }
            }
        }
        PartElement(
            render = render,
            state = slider,
            library = modifier,
            wiring = Modifier
                .uiSlot("color-picker-slider")
                .pointerInput(state, ch.id, orientation, off, rtl) {
                    if (off) return@pointerInput
                    awaitEachGesture {
                        val (down, claimed) = awaitSliderPress({ orientation }) ?: return@awaitEachGesture
                        val source = down.type.toChangeSource()
                        fun at(p: Offset): Double = if (horizontal) {
                            (p.x / size.width.coerceAtLeast(1)).toDouble().coerceIn(0.0, 1.0).let { if (rtl) 1.0 - it else it }
                        } else {
                            1.0 - (p.y / size.height.coerceAtLeast(1)).toDouble().coerceIn(0.0, 1.0)
                        }
                        runtime.mutate { it.pressSlider(ch, at(down.position), drag = false, source = source) }
                        // A finger or pen has moved on by the time it is taken.
                        if (claimed.pressed && claimed.position != down.position) {
                            runtime.mutate { it.pressSlider(ch, at(claimed.position), drag = true, source = source) }
                        }
                        claimed.consume()
                        runtime.focusFirstThumb(ch)
                        held.value = true
                        while (claimed.pressed) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed()) break
                            if (change.positionChanged()) {
                                runtime.mutate { it.pressSlider(ch, at(change.position), drag = true, source = source) }
                                change.consume()
                            }
                        }
                        held.value = false
                        runtime.mutate { it.endDrag(source) }
                        runtime.focusFirstThumb(ch) // again: Android clears focus for a mouse press after it was handled
                    }
                },
            content = { Layout(content = { scope.content(slider) }, measurePolicy = measure) },
            element = { wired, _ -> Layout(content = { scope.content(slider) }, modifier = wired, measurePolicy = measure) },
        )
    }

    /** `ColorPickerSwatch`: displays the current color; [content] receives it to paint. */
    @Composable
    public fun ColorPickerSwatch(
        modifier: Modifier = Modifier,
        render: PartRender<ColorPickerSwatchState>? = null,
        content: @Composable (ColorPickerSwatchState) -> Unit,
    ) {
        runtime.revision.read()
        val info = runtime.info()
        val state = ColorPickerSwatchState(info, info.value)
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier.uiSlot("color-picker-swatch").semantics { contentDescription = info.value },
            content = { content(state) },
        )
    }

    /**
     * `ColorPickerSwatches`: a listbox of preset colors, one tab stop; arrows (and Home/End) move focus, Enter/Space/press pick
     * (reason `item-press`).
     */
    @Composable
    public fun ColorPickerSwatches(
        modifier: Modifier = Modifier,
        label: String? = null,
        render: PartRender<Unit>? = null,
        content: @Composable ColorPickerSwatchesScope.() -> Unit,
    ) {
        val roving = rememberRovingGroup(null, loop = true)
        val scope = remember(runtime, roving) { ColorPickerSwatchesScope(runtime, roving) }
        PartElement(
            render = render,
            state = Unit,
            library = modifier,
            wiring = Modifier
                .uiSlot("color-picker-swatches")
                .uiRole(UiRole.Listbox, label = label),
            content = { scope.content() },
        )
    }

    /**
     * `ColorPickerInput`: CSS color text. Enter or leaving the field reads any CSS color (reason `input-commit`); text that is not
     * a color is put back; Escape puts the current value back.
     */
    @Composable
    public fun ColorPickerInput(
        modifier: Modifier = Modifier,
        label: String? = null,
        textStyle: TextStyle = TextStyle.Default,
        render: TextPartRender? = null,
        content: @Composable (ColorPickerInputState) -> Unit = {},
    ) {
        runtime.revision.read()
        val info = runtime.info()
        val off = info.disabled
        val interaction = rememberInteractionState(disabled = off, isTextInput = true)
        val field = remember { TextFieldState(info.value) }
        LaunchedEffect(info.value) { if (field.text.toString() != info.value) field.setTextAndPlaceCursorAtEnd(info.value) }
        val commit = {
            val text = field.text.toString().trim()
            if (text != runtime.formatted()) {
                val ok = runtime.mutate { it.commitText(text) }
                if (!ok) field.setTextAndPlaceCursorAtEnd(runtime.formatted())
            }
            Unit
        }
        TextPart("color-picker-input", field, modifier, label, textStyle, render, info, null, interaction, off, commit)
        content(ColorPickerInputState(info, null, interaction.value))
    }

    /**
     * `ColorPickerChannelInput`: a number in human units (degrees, percent, 0–255) for one [channel] (default: the first channel
     * of the space). Enter or leaving the field commits (reason `input-commit`); invalid text is put back.
     */
    @Composable
    public fun ColorPickerChannelInput(
        modifier: Modifier = Modifier,
        channel: ColorChannel? = null,
        label: String? = null,
        textStyle: TextStyle = TextStyle.Default,
        render: TextPartRender? = null,
        content: @Composable (ColorPickerInputState) -> Unit = {},
    ) {
        runtime.revision.read()
        val info = runtime.info()
        val ch = channel ?: ColorChannel.of(runtime.state.space).first()
        val shown = formatHuman(ch.humanValue(channelValue(runtime.state.color, ch)))
        val off = info.disabled
        val interaction = rememberInteractionState(disabled = off, isTextInput = true)
        val field = remember { TextFieldState(shown) }
        LaunchedEffect(shown) { if (field.text.toString() != shown) field.setTextAndPlaceCursorAtEnd(shown) }
        val commit = {
            val text = field.text.toString().trim()
            val number = text.toDoubleOrNull()
            if (number == null) {
                field.setTextAndPlaceCursorAtEnd(shown)
            } else if (text != shown) {
                runtime.mutate { it.setChannel(ch, number / ch.humanScale(), ColorPickerReason.InputCommit, ChangeSource.Keyboard) }
                runtime.commit(ColorPickerReason.InputCommit, ChangeSource.Keyboard)
                field.setTextAndPlaceCursorAtEnd(formatHuman(ch.humanValue(channelValue(runtime.state.color, ch))))
            }
            Unit
        }
        TextPart("color-picker-channel-input", field, modifier, label ?: LocalScreenReaderStrings.current.colorChannel(ch), textStyle, render, info, ch, interaction, off, commit)
        content(ColorPickerInputState(info, ch, interaction.value))
    }

    @Composable
    private fun TextPart(
        slot: String,
        field: TextFieldState,
        modifier: Modifier,
        label: String?,
        textStyle: TextStyle,
        render: TextPartRender?,
        info: ColorPickerState,
        channel: ColorChannel?,
        interaction: com.mikepenz.uisdk.compose.interaction.InteractionHandle,
        off: Boolean,
        commit: () -> Unit,
    ) {
        var wasFocused = remember { booleanArrayOf(false) }
        val layers = LocalLayerHost.current
        val binding = UiTextBinding(
            state = field,
            disabled = off,
            readOnly = info.readOnly,
            inputTransformation = null,
            outputTransformation = null,
            keyboardOptions = KeyboardOptions.Default,
            onKeyboardAction = null,
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        val strings = LocalScreenReaderStrings.current
        TextPartElement(
            render = render,
            field = binding,
            library = modifier,
            wiring = Modifier
                .uiSlot(slot)
                .interactionTracking(interaction, isTextInput = true, focusable = false)
                .onFocusChanged {
                    // A locked app taking the focus commits nothing; the typed text waits.
                    if (wasFocused[0] && !it.isFocused && layers?.suppressed != true) commit()
                    wasFocused[0] = it.isFocused
                }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Enter, Key.NumPadEnter -> {
                            commit()
                            true
                        }
                        Key.Escape -> {
                            val current = if (channel == null) runtime.formatted() else formatHuman(channel.humanValue(channelValue(runtime.state.color, channel)))
                            field.setTextAndPlaceCursorAtEnd(current)
                            true
                        }
                        else -> false
                    }
                }
                .semantics {
                    if (label != null) contentDescription = label
                    if (info.outOfGamut) stateDescription = strings.outOfGamut
                },
        ) { wired ->
            BasicTextField(
                state = binding.state,
                modifier = wired,
                enabled = !binding.disabled,
                readOnly = binding.readOnly,
                lineLimits = binding.lineLimits,
                textStyle = textStyle,
            )
        }
    }

    /**
     * `ColorPickerEyeDropper`: asks the host to sample a color from the screen through `onRequestEyedropper` (reason
     * `eye-dropper-pick`). Without the hook the part is not [ColorPickerEyeDropperState.supported] and does nothing.
     */
    @Composable
    public fun ColorPickerEyeDropper(
        modifier: Modifier = Modifier,
        label: String = LocalScreenReaderStrings.current.pickColorFromScreen,
        render: PartRender<ColorPickerEyeDropperState>? = null,
        content: @Composable (ColorPickerEyeDropperState) -> Unit,
    ) {
        runtime.revision.read()
        val info = runtime.info()
        val supported = runtime.eyedropper != null
        val off = info.disabled || info.readOnly || !supported
        val interaction = rememberInteractionState(disabled = off)
        val scope = rememberCoroutineScope()
        val state = ColorPickerEyeDropperState(info, supported, interaction.value)
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier
                .uiSlot("color-picker-eye-dropper")
                .interactionTracking(interaction, focusable = false)
                .uiPress(enabled = !off) { _ ->
                    val hook = runtime.eyedropper ?: return@uiPress
                    scope.launch {
                        val picked = hook()
                        if (picked != null) runtime.mutate { it.pickWithEyeDropper(picked) }
                    }
                }
                .semantics {
                    role = Role.Button
                    contentDescription = label
                    if (off) disabled()
                },
            content = { content(state) },
        )
    }
}

/** Parts available inside a [ColorPickerScope.ColorPickerArea]. */
@UiPartScope
public class ColorPickerAreaScope internal constructor(
    private val runtime: ColorRuntime,
    private val x: ColorChannel,
    private val y: ColorChannel,
    private val held: State<Boolean>,
) {
    /** The imperative API of this picker, the one its `controller` gets. */
    public val api: ColorPickerApi get() = runtime.api

    /** `ColorPickerAreaCanvas`: the painting surface; [content] gets the area state whose `colorAt` samples the color at a place. */
    @Composable
    public fun ColorPickerAreaCanvas(
        modifier: Modifier = Modifier,
        render: PartRender<ColorPickerAreaState>? = null,
        content: @Composable (ColorPickerAreaState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state
        val area = ColorPickerAreaState(
            info = runtime.info(),
            x = x,
            y = y,
            xFraction = channelFraction(state.color, x),
            yFraction = channelFraction(state.color, y),
            dragging = state.dragging,
            colorAt = { fx, fy -> colorAtArea(state.color, x, y, fx, fy) },
        )
        PartElement(
            render = render,
            state = area,
            library = modifier,
            wiring = Modifier.uiSlot("color-picker-area-canvas"),
            content = { content(area) },
        )
    }

    /**
     * `ColorPickerAreaThumb`: the draggable thumb (a slider for both channels). Arrows move across/up (Shift ×10), PageUp/PageDown a tenth
     * of the vertical channel, Home/End its bounds; every key press commits.
     */
    @Composable
    public fun ColorPickerAreaThumb(
        modifier: Modifier = Modifier,
        render: PartRender<ColorPickerThumbState>? = null,
        content: @Composable (ColorPickerThumbState) -> Unit = {},
    ) {
        runtime.revision.read()
        val state = runtime.state
        val off = state.disabled
        val requester = remember { FocusRequester() }
        DisposableEffect(requester) {
            runtime.thumbs.add(requester)
            onDispose { runtime.thumbs.remove(requester) }
        }
        val interaction = rememberInteractionState(disabled = off)
        val shown = interaction.value.heldWhile(held.value)
        val xf = channelFraction(state.color, x)
        val yf = channelFraction(state.color, y)
        val xValue = x.humanValue(channelValue(state.color, x))
        val yValue = y.humanValue(channelValue(state.color, y))
        val strings = LocalScreenReaderStrings.current
        val xName = strings.colorChannel(x)
        val yName = strings.colorChannel(y)
        val text = "$xName ${formatHuman(xValue)}, $yName ${formatHuman(yValue)}"
        val part = ColorPickerThumbState(runtime.info(), listOf(x, y), xf, yf, state.dragging, shown)
        PartElement(
            render = render,
            state = part,
            library = modifier.layoutId(AreaThumbId),
            wiring = Modifier
                .uiSlot("color-picker-area-thumb")
                .interactionTracking(interaction, focusable = false)
                .focusRequester(requester)
                .focusable(enabled = !off)
                .onPreviewKeyEvent { event ->
                    if (off || event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    val key = event.key.toStepKey(runtime.rtl) ?: return@onPreviewKeyEvent false
                    runtime.mutate { it.onAreaKey(x, y, StepKeyEvent(key, shift = event.isShiftPressed)) }
                }
                .uiRole(
                    UiRole.Slider,
                    disabled = off,
                    valueNow = xValue.toFloat(),
                    valueRange = (x.min * x.humanScale()).toFloat()..(x.max * x.humanScale()).toFloat(),
                    stateDescription = text,
                )
                .semantics {
                    contentDescription = strings.colorChannelPair(xName, yName)
                    setProgress { target ->
                        if (off || state.readOnly) {
                            false
                        } else {
                            runtime.mutate { it.setChannel(x, target / x.humanScale(), ColorPickerReason.StepKey, ChangeSource.Virtual) }
                            true
                        }
                    }
                },
            content = { content(part) },
        )
    }
}

/** Parts available inside a [ColorPickerScope.ColorPickerSlider]. */
@UiPartScope
public class ColorPickerSliderScope internal constructor(
    private val runtime: ColorRuntime,
    private val channel: ColorChannel,
    private val orientation: Orientation,
    private val held: State<Boolean>,
) {
    /** The imperative API of this picker, the one its `controller` gets. */
    public val api: ColorPickerApi get() = runtime.api

    /** `ColorPickerSliderThumb`: arrows step the channel (Shift ×10), PageUp/PageDown a tenth of the range, Home/End its bounds; every key press commits. */
    @Composable
    public fun ColorPickerSliderThumb(
        modifier: Modifier = Modifier,
        render: PartRender<ColorPickerThumbState>? = null,
        content: @Composable (ColorPickerThumbState) -> Unit = {},
    ) {
        runtime.revision.read()
        val state = runtime.state
        val off = state.disabled
        val requester = remember { FocusRequester() }
        DisposableEffect(requester) {
            runtime.thumbs.add(requester)
            runtime.channelThumbs[channel.id] = requester
            onDispose {
                runtime.thumbs.remove(requester)
                runtime.channelThumbs.remove(channel.id)
            }
        }
        val interaction = rememberInteractionState(disabled = off)
        val shown = interaction.value.heldWhile(held.value)
        val scale = channel.humanScale()
        val value = channelValue(state.color, channel) * scale
        val fraction = channelFraction(state.color, channel)
        val part = ColorPickerThumbState(runtime.info(), listOf(channel), fraction, fraction, state.dragging, shown)
        val channelName = LocalScreenReaderStrings.current.colorChannel(channel)
        PartElement(
            render = render,
            state = part,
            library = modifier.layoutId(SliderThumbId),
            wiring = Modifier
                .uiSlot("color-picker-slider-thumb")
                .interactionTracking(interaction, focusable = false)
                .focusRequester(requester)
                .focusable(enabled = !off)
                .onPreviewKeyEvent { event ->
                    if (off || event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    val key = event.key.toStepKey(runtime.rtl && orientation == Orientation.Horizontal) ?: return@onPreviewKeyEvent false
                    runtime.mutate { it.onSliderKey(channel, StepKeyEvent(key, shift = event.isShiftPressed)) }
                }
                .uiRole(
                    UiRole.Slider,
                    disabled = off,
                    valueNow = value.toFloat(),
                    valueRange = (channel.min * scale).toFloat()..(channel.max * scale).toFloat(),
                    stateDescription = formatHuman(value),
                )
                .semantics {
                    contentDescription = channelName
                    setProgress { target ->
                        if (off || state.readOnly) {
                            false
                        } else {
                            runtime.mutate { it.setChannel(channel, target / scale, ColorPickerReason.StepKey, ChangeSource.Virtual) }
                            true
                        }
                    }
                },
            content = { content(part) },
        )
    }
}

/** Parts available inside [ColorPickerScope.ColorPickerSwatches]. */
@UiPartScope
public class ColorPickerSwatchesScope internal constructor(
    private val runtime: ColorRuntime,
    private val roving: com.mikepenz.uisdk.components.controlsupport.RovingGroup,
) {
    /** The imperative API of this picker, the one its `controller` gets. */
    public val api: ColorPickerApi get() = runtime.api

    /** `ColorPickerSwatchItem` for the CSS color [value]: a preset; [ColorPickerSwatchItemState.selected] when it equals the current color in any notation. */
    @Composable
    public fun ColorPickerSwatchItem(
        value: String,
        modifier: Modifier = Modifier,
        render: PartRender<ColorPickerSwatchItemState>? = null,
        content: @Composable (ColorPickerSwatchItemState) -> Unit,
    ) {
        runtime.revision.read()
        val color: Color? = remember(value) { parseColor(value) }
        val state = runtime.state
        val selected = color != null && isSimilarColor(color, state.color, SWATCH_MATCH)
        val off = state.disabled || state.readOnly || color == null
        val interaction = rememberInteractionState(disabled = off, selected = selected)
        val part = ColorPickerSwatchItemState(value, color, selected, off, interaction.value)
        PartElement(
            render = render,
            state = part,
            library = modifier,
            wiring = Modifier
                .uiSlot("color-picker-swatch-item")
                .interactionTracking(interaction, focusable = false)
                .rovingItem(roving, value, !off)
                .uiPress(enabled = !off, focusEnabled = !off) { _ ->
                    if (color != null) runtime.mutate { it.selectSwatch(color) }
                }
                .uiRole(UiRole.Option, selected = selected, disabled = off, label = value),
            content = { content(part) },
        )
    }
}

private const val SWATCH_MATCH = 0.002

internal fun ColorRuntime.focusFirstThumb(channel: ColorChannel? = null) {
    val target = channel?.let { channelThumbs[it.id] } ?: thumbs.firstOrNull() ?: return
    try {
        target.requestFocus()
    } catch (_: IllegalStateException) {
        // Not composed.
    }
}

/** The area or slider drags its thumb and so takes its pointer, which ends a press; the dragged thumb is still held. */
private fun InteractionState.heldWhile(dragged: Boolean): InteractionState = if (dragged) copy(pressed = true) else this
