package com.mikepenz.uisdk.components.numberinput

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.ControlledEcho
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartElement
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.UiTextBinding
import com.mikepenz.uisdk.components.common.agentNumberArg
import com.mikepenz.uisdk.components.common.agentNumberOrNull
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.reportRequest
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.FormHandle
import com.mikepenz.uisdk.components.form.LocalForm
import com.mikepenz.uisdk.components.form.tryFocus
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.Revision
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.gesture.CoroutineScheduler
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.Scheduler
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.move.RepeatOptions
import com.mikepenz.uisdk.core.move.createRepeat
import com.mikepenz.uisdk.core.number.NumberFormatOptions
import com.mikepenz.uisdk.core.number.NumberInputMachine
import com.mikepenz.uisdk.core.number.NumberInputReason
import com.mikepenz.uisdk.core.number.NumberRange
import com.mikepenz.uisdk.core.number.NumberStyle
import com.mikepenz.uisdk.core.number.NumberSymbols
import com.mikepenz.uisdk.core.number.StepDirection
import com.mikepenz.uisdk.core.number.StepKey
import com.mikepenz.uisdk.core.number.StepKeyEvent
import com.mikepenz.uisdk.core.number.StepLayout
import com.mikepenz.uisdk.core.number.StepMove
import com.mikepenz.uisdk.core.number.StepSize
import com.mikepenz.uisdk.core.number.createNumberInput
import com.mikepenz.uisdk.core.number.scrubTo
import com.mikepenz.uisdk.core.number.stepBy
import kotlinx.coroutines.coroutineScope
import kotlin.math.pow
import kotlin.time.Duration.Companion.milliseconds

/** State of the [NumberInput] parts: the numeric [value] (`null` when empty), the shown [text] and the flags. */
public data class NumberInputState(
    val value: Double?,
    val text: String,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val scrubbing: Boolean,
    val invalid: Boolean = false,
)

/** State of a step button: [atBound] is `true` when the value is at the bound the button steps towards. */
public data class NumberInputStepState(
    val atBound: Boolean,
    val disabled: Boolean,
    val interaction: InteractionState,
    val value: Double? = null,
    val readOnly: Boolean = false,
    val required: Boolean = false,
    val scrubbing: Boolean = false,
) {
    /** Pressing the button would step (ui-sdk's `data-disabled` is the opposite). */
    val canStep: Boolean get() = !disabled && !readOnly && !atBound
}

/** State of the scrub area. */
public data class NumberInputScrubAreaState(val scrubbing: Boolean, val orientation: Orientation, val disabled: Boolean)

/** Imperative API of a [NumberInput] (ui-sdk `createNumberInputController`). Write methods return `false` when canceled. */
@Stable
public class NumberInputApi internal constructor(internal val runtime: NumberRuntime) {
    /** The current value, `null` when empty. */
    public val value: Double? get() = runtime.core.value

    /** Sets the value (clamped), reporting [reason]. */
    public fun setValue(value: Double?, reason: NumberInputReason = NumberInputReason.Imperative): Boolean =
        runtime.mutate { it.setValue(value, reason) }

    /** Steps up one step (a large step with [large]), reporting [reason]. */
    public fun increment(large: Boolean = false, reason: NumberInputReason = NumberInputReason.Imperative): Boolean =
        runtime.stepImperative(StepDirection.Up, large, reason)

    /** Steps down one step (a large step with [large]), reporting [reason]. */
    public fun decrement(large: Boolean = false, reason: NumberInputReason = NumberInputReason.Imperative): Boolean =
        runtime.stepImperative(StepDirection.Down, large, reason)

    /** Focuses the text field. */
    public fun focus() {
        try {
            runtime.requester.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }
}

/** Creates the controller handed to a [NumberInput]. */
@Composable
public fun rememberNumberInputController(): Controller<NumberInputApi> = rememberController()

internal data class NumberConfig(
    val range: NumberRange,
    val symbols: NumberSymbols,
    val format: NumberFormatOptions,
    val disabled: Boolean,
    val readOnly: Boolean,
    val layout: StepLayout,
)

@Stable
internal class NumberRuntime {
    val revision: Revision = Revision()
    lateinit var core: NumberInputMachine
    var config: NumberConfig? = null
    val text: TextFieldState = TextFieldState()
    val guard: BooleanArray = BooleanArray(1)
    val requester: FocusRequester = FocusRequester()
    var reporter: ChangeReporter? = null
    val echo: ControlledEcho<Double?> = ControlledEcho()
    var onChange: ((Double?, ChangeDetails<NumberInputReason>) -> Unit)? = null
    var onCommit: ((Double?, ChangeDetails<NumberInputReason>) -> Unit)? = null
    var required: Boolean = false
    var invalid: Boolean = false
    var wheel: Boolean = false
    var wasFocused: Boolean = false
    var suppressCommit: Boolean = false
    val api: NumberInputApi = NumberInputApi(this)

    fun <T> mutate(block: (NumberInputMachine) -> T): T {
        val result = block(core)
        pushText()
        revision.bump()
        return result
    }

    fun pushText() {
        if (text.text.toString() != core.text) {
            guard[0] = true
            try {
                text.setTextAndPlaceCursorAtEnd(core.text)
            } finally {
                guard[0] = false
            }
        }
    }

    /** Shows the owner's [value] (controlled). */
    fun sync(value: Double?) {
        if (core.value == value) return
        core.syncValue(value)
        revision.bump()
    }

    fun fireCommit(reason: NumberInputReason, source: ChangeSource) {
        onCommit?.invoke(core.value, ChangeDetails(reason, source))
    }

    fun stepImperative(direction: StepDirection, large: Boolean, reason: NumberInputReason): Boolean {
        val size = if (large) StepSize.Large else StepSize.Normal
        val base = core.value ?: 0.0
        val target = stepBy(base, StepMove.Step(direction, size), core.range, snap = false)
        return mutate { it.setValue(target, reason) }
    }

    fun info(disabled: Boolean, readOnly: Boolean): NumberInputState =
        NumberInputState(core.value, core.text, disabled, readOnly, required, core.scrubbing, invalid)
}

/**
 * The named actions of a [NumberInput]. A change is committed at once, as a press of a step button is, so an app that
 * saves on commit saves an agent's change too.
 */
private fun numberActions(gate: AgentActionGate, runtime: NumberRuntime): List<AgentAction> {
    fun committed(change: () -> Boolean): String? {
        if (!change()) return AgentRefusal.CANCELED
        runtime.fireCommit(NumberInputReason.Imperative, ChangeSource.Agent)
        return null
    }
    fun step(direction: StepDirection, atBound: () -> Boolean): String? =
        if (atBound()) AgentRefusal.OUT_OF_RANGE else committed { runtime.stepImperative(direction, large = false, NumberInputReason.Imperative) }
    return listOf(
        gate.action("setValue", agentNumberArg("number")) { values ->
            val number = agentNumberOrNull(values.single())
            val range = runtime.core.range
            when {
                number == null -> AgentRefusal.ARGUMENTS
                number < range.min || number > range.max -> AgentRefusal.OUT_OF_RANGE
                number == runtime.core.value -> null
                // As committing typed text does: it lands on a step, and this one would not stay what was asked for.
                number != scrubTo(number, range, snap = false).value -> AgentRefusal.OFF_STEP
                else -> committed { runtime.mutate { it.setValue(number, NumberInputReason.Imperative) } }
            }
        },
        gate.action("increment") { step(StepDirection.Up) { runtime.core.atMax } },
        gate.action("decrement") { step(StepDirection.Down) { runtime.core.atMin } },
    )
}

/** Parts of a [NumberInput]. */
@UiPartScope
public class NumberInputScope internal constructor(private val runtime: NumberRuntime, private val disabled: Boolean, private val readOnly: Boolean) {
    /** The imperative API of this input, the one its `controller` gets. */
    public val api: NumberInputApi get() = runtime.api

    /** `NumberInputGroup`: wraps the control and the step buttons. */
    @Composable
    public fun NumberInputGroup(
        modifier: Modifier = Modifier,
        render: PartRender<NumberInputState>? = null,
        content: @Composable (NumberInputState) -> Unit,
    ) {
        runtime.revision.read()
        val info = runtime.info(disabled, readOnly)
        PartElement(render, info, library = modifier, wiring = Modifier.uiSlot("number-input-group"), content = { content(info) })
    }

    /**
     * `NumberInputControl`: the text field (`BasicTextField`). Typing accepts partial or valid numbers only; Enter and
     * blur commit (clamp, format); Up/Down step, Shift or PageUp/PageDown take large steps, Alt small ones, Home/End go
     * to a finite min/max; the wheel steps while focused when `wheel` is on.
     */
    @Composable
    public fun NumberInputControl(
        modifier: Modifier = Modifier,
        textStyle: TextStyle = TextStyle.Default,
        cursorBrush: Brush = SolidColor(Color.Black),
        render: TextPartRender? = null,
        decorationBox: @Composable (inner: @Composable () -> Unit, info: NumberInputState) -> Unit = { inner, _ -> inner() },
    ) {
        runtime.revision.read()
        val form = LocalForm.current
        val interaction = rememberInteractionState(disabled = disabled, isTextInput = true)
        val transformation = remember(runtime) {
            InputTransformation {
                if (runtime.guard[0]) return@InputTransformation
                val typed = asCharSequence().toString()
                if (typed == originalText.toString()) return@InputTransformation
                if (runtime.core.typeText(typed, ChangeSource.Keyboard)) runtime.revision.bump() else revertAllChanges()
            }
        }
        val info = runtime.info(disabled, readOnly)
        val layers = LocalLayerHost.current
        val field = UiTextBinding(
            state = runtime.text,
            disabled = disabled,
            readOnly = readOnly,
            inputTransformation = transformation,
            outputTransformation = null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            onKeyboardAction = null,
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        TextPartElement(
            render = render,
            field = field,
            library = modifier,
            wiring = Modifier
                .uiSlot("number-input-control")
                .interactionTracking(interaction, isTextInput = true, focusable = false)
                .focusRequester(runtime.requester)
                .fieldControl(disabled = disabled, required = runtime.required, invalid = runtime.invalid)
                .onFocusChanged {
                    // A locked app taking the focus commits nothing; the typed text waits.
                    if (!it.isFocused && runtime.wasFocused && layers?.suppressed != true) {
                        runtime.mutate { core -> core.commit(ChangeSource.Keyboard) }
                    }
                    runtime.wasFocused = it.isFocused
                }
                .onPreviewKeyEvent { event -> handleKey(event, form) }
                .pointerInput(runtime, runtime.wheel) {
                    if (!runtime.wheel) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Scroll && runtime.wasFocused) {
                                val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                if (dy != 0f) {
                                    runtime.mutate { it.wheel(dy.toDouble()) }
                                    runtime.fireCommit(NumberInputReason.Wheel, ChangeSource.Mouse)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                },
        ) { wired ->
            BasicTextField(
                state = field.state,
                modifier = wired,
                enabled = !field.disabled,
                readOnly = field.readOnly,
                inputTransformation = field.inputTransformation,
                textStyle = textStyle,
                keyboardOptions = field.keyboardOptions,
                lineLimits = field.lineLimits,
                cursorBrush = cursorBrush,
                decorator = TextFieldDecorator { inner -> decorationBox(inner, info) },
            )
        }
    }

    private fun handleKey(event: androidx.compose.ui.input.key.KeyEvent, form: FormHandle?): Boolean {
        val stepKey = when (event.key) {
            Key.DirectionUp -> StepKey.ArrowUp
            Key.DirectionDown -> StepKey.ArrowDown
            Key.PageUp -> StepKey.PageUp
            Key.PageDown -> StepKey.PageDown
            Key.MoveHome -> StepKey.Home
            Key.MoveEnd -> StepKey.End
            Key.Enter, Key.NumPadEnter -> {
                if (event.type == KeyEventType.KeyDown) {
                    runtime.mutate { it.commit(ChangeSource.Keyboard) }
                    if (form != null) {
                        val _ = form.submit()
                        return true
                    }
                }
                return false
            }
            else -> return false
        }
        if (disabled) return false
        if (event.type == KeyEventType.KeyUp) {
            if (readOnly) return false
            runtime.fireCommit(NumberInputReason.StepKey, ChangeSource.Keyboard)
            return false
        }
        if (event.type != KeyEventType.KeyDown) return false
        val handled = runtime.mutate { it.onKey(StepKeyEvent(stepKey, shift = event.isShiftPressed, alt = event.isAltPressed)) }
        return handled
    }

    @Composable
    private fun StepButton(
        slot: String,
        increment: Boolean,
        modifier: Modifier,
        ownDisabled: Boolean,
        render: PartRender<NumberInputStepState>?,
        content: @Composable (NumberInputStepState) -> Unit,
    ) {
        runtime.revision.read()
        val off = disabled || ownDisabled
        val atBound = if (increment) runtime.core.atMax else runtime.core.atMin
        val interaction = rememberInteractionState(disabled = off)
        val reason = if (increment) NumberInputReason.IncrementPress else NumberInputReason.DecrementPress
        fun doStep(source: ChangeSource) {
            runtime.mutate { if (increment) it.increment(source) else it.decrement(source) }
        }
        val info = NumberInputStepState(atBound, off, interaction.value, runtime.core.value, readOnly, runtime.required, runtime.core.scrubbing)
        PartElement(
            render = render,
            state = info,
            library = modifier,
            wiring = Modifier
                .uiSlot(slot)
                .interactionTracking(interaction, focusable = false)
                .pointerInput(runtime, off, readOnly, increment) {
                    if (off || readOnly) return@pointerInput
                    // The timers belong to this handler: a button that is disabled or removed while held just stops.
                    coroutineScope {
                        val scheduler = CoroutineScheduler(this)
                        awaitEachGesture { stepPress(scheduler, ::doStep) { runtime.fireCommit(reason, it) } }
                    }
                }
                .semantics {
                    role = Role.Button
                    if (off) disabled()
                    onClick {
                        if (off) return@onClick false
                        doStep(ChangeSource.Virtual)
                        runtime.fireCommit(reason, ChangeSource.Virtual)
                        true
                    }
                },
            content = { content(info) },
        )
    }

    /**
     * `NumberInputIncrement`: steps up, and repeats while held; not in the tab order. A mouse steps as it presses, a finger
     * or pen when it lifts or once held, so a scroll or a parent that takes the gesture changes nothing, and neither does a
     * finger that lifts off the button or stops a fling. [disabled] turns off this direction only.
     */
    @Composable
    public fun NumberInputIncrement(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        render: PartRender<NumberInputStepState>? = null,
        content: @Composable (NumberInputStepState) -> Unit,
    ) {
        StepButton("number-input-increment", true, modifier, disabled, render, content)
    }

    /**
     * `NumberInputDecrement`: steps down, and repeats while held; not in the tab order. Presses as [NumberInputIncrement]
     * does. [disabled] turns off this direction only.
     */
    @Composable
    public fun NumberInputDecrement(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        render: PartRender<NumberInputStepState>? = null,
        content: @Composable (NumberInputStepState) -> Unit,
    ) {
        StepButton("number-input-decrement", false, modifier, disabled, render, content)
    }

    /**
     * `NumberInputScrubArea`: dragging changes the value by distance ([pixelsPerStep] pixels per step; right/up
     * increase) and commits when the drag ends. A drag without movement commits nothing.
     */
    @Composable
    public fun NumberInputScrubArea(
        modifier: Modifier = Modifier,
        orientation: Orientation = Orientation.Horizontal,
        pixelsPerStep: Double = 8.0,
        render: PartRender<NumberInputScrubAreaState>? = null,
        content: @Composable (NumberInputScrubAreaState) -> Unit,
    ) {
        runtime.revision.read()
        val info = NumberInputScrubAreaState(runtime.core.scrubbing, orientation, disabled)
        PartElement(
            render = render,
            state = info,
            library = modifier,
            wiring = Modifier
                .uiSlot("number-input-scrub-area")
                .pointerInput(runtime, disabled, readOnly, orientation, pixelsPerStep) {
                    if (disabled || readOnly) return@pointerInput
                    awaitEachGesture { scrubGesture({ runtime }, orientation, pixelsPerStep) }
                },
            content = { content(info) },
        )
    }

    /** `NumberInputScrubAreaCursor`: content shown while scrubbing (a replacement cursor); nothing otherwise. */
    @Composable
    public fun NumberInputScrubAreaCursor(
        modifier: Modifier = Modifier,
        render: PartRender<NumberInputState>? = null,
        content: @Composable (NumberInputState) -> Unit,
    ) {
        runtime.revision.read()
        if (runtime.core.scrubbing) {
            val info = runtime.info(disabled, readOnly)
            PartElement(render, info, library = modifier, wiring = Modifier.uiSlot("number-input-scrub-area-cursor"), content = { content(info) })
        }
    }
}

/**
 * One press on a step button, stepping by the rule of the core [createRepeat]: a mouse on the way down, a finger or pen when
 * it lifts or once held. [commit] runs when a press that stepped ends.
 */
private suspend fun AwaitPointerEventScope.stepPress(scheduler: Scheduler, step: (ChangeSource) -> Unit, commit: (ChangeSource) -> Unit) {
    // The initial pass, where only what is around the button can have taken the press: a list stopping its fling does.
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (down.isConsumed) return
    val source = down.type.toChangeSource()
    val kind = when (down.type) {
        PointerType.Touch -> PointerKind.Touch
        PointerType.Stylus, PointerType.Eraser -> PointerKind.Pen
        else -> PointerKind.Mouse
    }
    val press = createRepeat(
        scheduler,
        RepeatOptions(HOLD_DELAY, REPEAT_INTERVAL, onStep = { step(source); true }, onEnd = { if (it.count > 0) commit(source) }),
    )
    // A click with Alt, Control or Command steps too, so the binding is told of no modifier keys.
    val input = PointerInput(x = 0.0, y = 0.0, kind = kind)
    val _ = press.pointerDown(input)
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
        // Consumed before it got here: a parent's drag, or the release that stands for a host view taking the pointer.
        if (change.previousPressed && change.isConsumed) break
        // A finger or pen that has left the button neither repeats nor taps; a mouse repeats until it is released.
        if (kind != PointerKind.Mouse) press.setPointerOver(!change.isOutOfBounds(size, extendedTouchPadding))
        if (!change.pressed) {
            press.pointerUp(input)
            return
        }
        // The final pass: a list that starts to scroll has taken the pointer by then.
        if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.id == down.id && it.isConsumed }) break
    }
    press.pointerCancel()
}

/** One drag on a scrub area: scrubs the input of [target] (when it may be edited) and commits if the value moved. */
private suspend fun AwaitPointerEventScope.scrubGesture(
    target: () -> NumberRuntime?,
    orientation: Orientation,
    pixelsPerStep: Double,
    onScrubbing: (Boolean) -> Unit = {},
) {
    val down = awaitFirstDown(requireUnconsumed = false)
    val runtime = target() ?: return
    val config = runtime.config ?: return
    if (config.disabled || config.readOnly) return
    val start = down.position
    var moved = false
    runtime.mutate { it.startScrub() }
    onScrubbing(true)
    try {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val delta = if (orientation == Orientation.Horizontal) change.position.x - start.x else start.y - change.position.y
            if (delta != 0f) moved = true
            runtime.mutate { it.scrub(delta.toDouble(), pixelsPerStep) }
            change.consume()
        }
    } finally {
        onScrubbing(false)
        // A drag that did not move commits nothing.
        runtime.suppressCommit = !moved
        try {
            runtime.mutate { it.endScrub() }
        } finally {
            runtime.suppressCommit = false
        }
    }
}

/**
 * A `NumberInputScrubArea` outside its number input (an icon in a toolbar...), connected by the [controller] passed to
 * both. Several areas may control one input. It does nothing while the input is disabled, read-only or not composed.
 */
@Composable
public fun NumberInputScrubArea(
    controller: Controller<NumberInputApi>,
    modifier: Modifier = Modifier,
    orientation: Orientation = Orientation.Horizontal,
    pixelsPerStep: Double = 8.0,
    disabled: Boolean = false,
    render: PartRender<NumberInputScrubAreaState>? = null,
    content: @Composable (NumberInputScrubAreaState) -> Unit,
) {
    var scrubbing by remember { mutableStateOf(false) }
    val info = NumberInputScrubAreaState(scrubbing, orientation, disabled)
    PartElement(
        render = render,
        state = info,
        library = modifier,
        wiring = Modifier
            .uiSlot("number-input-scrub-area")
            .pointerInput(controller, disabled, orientation, pixelsPerStep) {
                if (disabled) return@pointerInput
                awaitEachGesture {
                    scrubGesture({ controller.target?.runtime }, orientation, pixelsPerStep) { scrubbing = it }
                }
            },
        content = { content(info) },
    )
}

private val HOLD_DELAY = 400.milliseconds
private val REPEAT_INTERVAL = 60.milliseconds

/**
 * ui-sdk `NumberInput`: a locale-aware numeric text field. [value] (`null` = empty) makes it controlled
 * (`Controlled(null)` is an empty field, see [Controlled]); [defaultValue] seeds it. [onValueChange] reports
 * every valid change with a [NumberInputReason] (callback first, cancelable), [onValueCommit] once an interaction ends
 * (typing committed with Enter/blur, step key or button released, scrub ended).
 *
 * Steps are measured from [min] (or 0): [step] (by default 1, or with a percent
 * format the smallest percent it shows: `0.01`), [largeStep] (ten steps) and [smallStep] (a tenth of a step).
 *
 * For agents the root declares the named actions `setValue(number)`, `increment` and `decrement`, off until the app's
 * policy lists them (`number-input.setValue`). They are refused while it is disabled or read-only, `setValue` outside
 * [min]..[max] or between steps (nothing is clamped or rounded) and a step at its bound. Changes report
 * [NumberInputReason.Imperative] and `ChangeSource.Agent`, and are committed at once.
 *
 * The root and every part that emits an element take a `render` that draws it with an element of the app (see
 * [PartRender]), and the part scope carries the
 * [NumberInputApi] of this instance as `api`, for parts the app writes on it.
 */
@Composable
public fun NumberInput(
    modifier: Modifier = Modifier,
    value: Controlled<Double?>? = null,
    defaultValue: Double? = null,
    onValueChange: ((Double?, ChangeDetails<NumberInputReason>) -> Unit)? = null,
    onValueCommit: ((Double?, ChangeDetails<NumberInputReason>) -> Unit)? = null,
    min: Double? = null,
    max: Double? = null,
    step: Double? = null,
    largeStep: Double? = null,
    smallStep: Double? = null,
    format: NumberFormatOptions = NumberFormatOptions(),
    symbols: NumberSymbols = NumberSymbols.Default,
    wheel: Boolean = false,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<NumberInputApi>? = null,
    name: String? = null,
    render: PartRender<NumberInputState>? = null,
    content: @Composable NumberInputScope.(NumberInputState) -> Unit,
) {
    val controlled = value != null
    val current = value?.value
    val runtime = remember { NumberRuntime() }
    runtime.reporter = rememberChangeReporter()
    val off = fieldDisabled(disabled)
    runtime.reporter?.editable = { !off && !readOnly }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val range = NumberInputMachine.withDefaultSmallStep(
        NumberRange(
            min ?: Double.NEGATIVE_INFINITY,
            max ?: Double.POSITIVE_INFINITY,
            step ?: defaultStep(format),
            largeStep,
            smallStep,
        ),
    )
    val config = NumberConfig(range, symbols, format, off, readOnly, if (rtl) StepLayout.Rtl else StepLayout.Ltr)
    runtime.onChange = onValueChange
    runtime.onCommit = onValueCommit
    runtime.required = required
    runtime.invalid = fieldInvalid(invalid)
    runtime.wheel = wheel
    if (runtime.config != config) {
        val initial = if (runtime.config != null) runtime.core.value else if (controlled) current else defaultValue
        runtime.core = createNumberInput(
            range = range,
            initialValue = initial,
            symbols = symbols,
            format = format,
            disabled = off,
            readOnly = readOnly,
            layout = config.layout,
            onValueChange = { v, d ->
                val previous = runtime.core.value
                runtime.onChange?.invoke(v, d)
                if (!d.canceled) runtime.echo.report(v)
                runtime.reporter?.reportRequest(v, previous, d, current = { runtime.core.value }, apply = { t -> runtime.mutate { it.restore(t) } })
            },
            onValueCommit = { v, d -> if (!runtime.suppressCommit) runtime.onCommit?.invoke(v, d) },
        )
        runtime.config = config
        runtime.pushText()
    }
    if (!controlled) {
        runtime.echo.release()
    } else if (runtime.echo.takes(current, runtime.core.value, restore = true)) {
        runtime.sync(current)
    }
    runtime.echo.Settle(runtime::sync)
    runtime.revision.read()
    SideEffect { runtime.pushText() }
    controller?.AttachEffect(runtime.api)
    FormControlEffect(
        values = {
            runtime.revision.read()
            listOf<Any>(runtime.core.value ?: "")
        },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            if (!controlled || defaultValue != null) runtime.mutate { it.reset(defaultValue) }
        },
        onRestore = { values -> runtime.mutate { it.restore((values.firstOrNull() as? Number)?.toDouble()) } },
        focus = { runtime.requester.tryFocus() },
    )
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    val actions = remember(runtime, gate) { numberActions(gate, runtime) }
    val scope = remember(runtime, off, readOnly) { NumberInputScope(runtime, off, readOnly) }
    val info = runtime.info(off, readOnly)
    val wiring = Modifier.uiSlot("number-input").agentActions(actions)
    PartElement(render, info, library = modifier, wiring = wiring, content = { scope.content(info) })
}

private fun defaultStep(format: NumberFormatOptions): Double {
    if (format.style != NumberStyle.Percent) return 1.0
    val digits = maxOf(format.minimumFractionDigits ?: 0, format.maximumFractionDigits ?: 0)
    return 1.0 / 10.0.pow(digits + 2)
}
