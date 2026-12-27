package com.mikepenz.uisdk.compose.interaction

import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.keys.isKeyUp
import com.mikepenz.uisdk.compose.keys.isModifierKey
import com.mikepenz.uisdk.compose.keys.isPressKey
import com.mikepenz.uisdk.compose.popup.popupReturnTarget
import com.mikepenz.uisdk.core.interaction.InputModalityTracker
import com.mikepenz.uisdk.core.interaction.InteractionEvent
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.interaction.InteractionTracker
import com.mikepenz.uisdk.core.interaction.LastInput
import com.mikepenz.uisdk.core.interaction.PointerKind
import com.mikepenz.uisdk.core.interaction.PressPoint

/**
 * Compose-observable holder of the core [InteractionTracker]: hover, press, focus, `focusVisible`, selected, disabled
 * and dragging as an immutable [InteractionState] exposed as a [State]. It never draws anything; design systems read
 * [value] and style from it.
 *
 * Create it with [rememberInteractionState] and feed it with [interactionTracking] (raw input) and/or an
 * [InteractionSource].
 */
@Stable
public class InteractionHandle internal constructor(private val sharedModality: InputModalityTracker?) :
    State<InteractionState> {
    private val tracker = InteractionTracker()
    private var current: InteractionState by mutableStateOf(InteractionState())
    private var enabledApplied = true
    private var selectedApplied = false

    /** The current immutable interaction state (observable). */
    override val value: InteractionState get() = current

    /** Hovered by a mouse/pen pointer. */
    public val hovered: Boolean get() = current.hovered

    /** A pointer or Enter/Space is held down. */
    public val pressed: Boolean get() = current.pressed

    /** The element has focus. */
    public val focused: Boolean get() = current.focused

    /** Focus arrived from the keyboard (or a text input): show a focus ring. */
    public val focusVisible: Boolean get() = current.focusVisible

    /**
     * Where the current pointer press happened, relative to the element's top-left corner in px (ripple origin), or
     * `null` when not pressed or pressed with the keyboard.
     */
    public val pressOffset: PressPoint? get() = current.pressOffset

    /** The last input observed by this element's own tracker. */
    public val lastInput: LastInput? get() = tracker.lastInput

    /** Feeds [event] into the core tracker and publishes the resulting state. */
    public fun send(event: InteractionEvent) {
        if (event is InteractionEvent.FocusGained) adoptSharedModality()
        val next = tracker.send(event)
        if (next != current) current = next
    }

    internal fun update(enabled: Boolean, selected: Boolean) {
        if (enabled != enabledApplied) {
            enabledApplied = enabled
            send(InteractionEvent.SetDisabled(!enabled))
        }
        if (selected != selectedApplied) {
            selectedApplied = selected
            send(InteractionEvent.SetSelected(selected))
        }
    }

    private fun adoptSharedModality() {
        val last = sharedModality?.lastInput ?: return
        val model = tracker.model
        if (model.lastInput != last) tracker.reset(model.copy(lastInput = last))
    }

    internal fun pointerKindOrMouse(): PointerKind =
        (sharedModality?.lastInput as? LastInput.Pointer ?: tracker.lastInput as? LastInput.Pointer)?.kind
            ?: PointerKind.Mouse

    internal fun lastWasKeyboard(): Boolean =
        sharedModality?.lastInput == LastInput.Keyboard ||
            (sharedModality?.lastInput == null && tracker.lastInput == LastInput.Keyboard)
}

/**
 * Remembers an [InteractionHandle]. [enabled] and [selected] are mirrored into the state (disabled elements
 * ignore all input). When [interactionSource] is given, its hover/press/focus/drag interactions (as emitted by
 * `clickable`, `hoverable`, `focusable`, `draggable`...) are translated into tracker events; combine with
 * [interactionTracking] for elements that do not publish interactions. [isTextInput] makes focus always visible.
 *
 * Keyboard-vs-pointer focus is decided with the [LocalInputModality] of an enclosing [InputModalityProvider] when
 * present, otherwise only from input this element saw itself.
 */
@Composable
public fun rememberInteractionState(
    interactionSource: InteractionSource? = null,
    disabled: Boolean = false,
    selected: Boolean = false,
    isTextInput: Boolean = false,
): InteractionHandle {
    val modality = LocalInputModality.current
    val state = remember(modality) { InteractionHandle(modality) }
    state.update(!disabled, selected)
    if (interactionSource != null) {
        LaunchedEffect(state, interactionSource, isTextInput) {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is HoverInteraction.Enter -> state.send(InteractionEvent.PointerEnter(PointerKind.Mouse))
                    is HoverInteraction.Exit -> state.send(InteractionEvent.PointerExit(PointerKind.Mouse))
                    is PressInteraction.Press -> state.send(
                        if (state.lastWasKeyboard()) {
                            InteractionEvent.KeyDown(isPress = true)
                        } else {
                            InteractionEvent.PointerDown(
                                state.pointerKindOrMouse(),
                                PressPoint(interaction.pressPosition.x, interaction.pressPosition.y),
                            )
                        },
                    )
                    is PressInteraction.Release -> state.send(
                        if (state.lastWasKeyboard()) {
                            InteractionEvent.KeyUp(isPress = true)
                        } else {
                            InteractionEvent.PointerUp(state.pointerKindOrMouse())
                        },
                    )
                    is PressInteraction.Cancel -> state.send(InteractionEvent.PointerCancel)
                    is FocusInteraction.Focus -> state.send(InteractionEvent.FocusGained(isTextInput))
                    is FocusInteraction.Unfocus -> state.send(InteractionEvent.FocusLost)
                    is DragInteraction.Start -> state.send(InteractionEvent.DragStart)
                    is DragInteraction.Stop, is DragInteraction.Cancel -> state.send(InteractionEvent.DragEnd)
                }
            }
        }
    }
    return state
}

/**
 * Tracks focus and keyboard for [state] without pointer input: reports focus gained/lost, turning on `focusVisible`
 * when the focus came from the keyboard (see [InputModalityProvider]) or [isTextInput], and key down/up so that
 * Enter/Space set `pressed`. Nothing is consumed or drawn.
 *
 * A popup opened while the element has focus can hand focus back to it ([popupReturnTarget] is applied).
 *
 * The element is made focusable when [focusable] is `true` (default). Pass `false` when something later in the chain
 * (e.g. `clickable`, `focusable`, a text field) already provides the focus target; this modifier must then come
 * *before* it.
 */
public fun Modifier.focusVisibleAware(
    state: InteractionHandle,
    isTextInput: Boolean = false,
    focusable: Boolean = true,
): Modifier = this
    .onPreviewKeyEvent { event ->
        if (event.isKeyDown) {
            state.send(InteractionEvent.KeyDown(isModifier = event.isModifierKey, isPress = event.isPressKey))
        } else if (event.isKeyUp) {
            state.send(InteractionEvent.KeyUp(isPress = event.isPressKey))
        }
        false
    }
    .onFocusChanged { focus ->
        state.send(if (focus.isFocused) InteractionEvent.FocusGained(isTextInput) else InteractionEvent.FocusLost)
    }
    .popupReturnTarget()
    .then(if (focusable) Modifier.focusable() else Modifier)

/**
 * Feeds [state] with everything this element can observe: hover enter/exit, pointer press/release (with the pointer
 * type, so touch never hovers; the press position, relative to this element, is published as
 * [InteractionState.pressOffset]) and focus/keyboard via [focusVisibleAware]. Pointer events are observed and never
 * consumed, so `clickable` and friends keep working.
 *
 * Presses follow foundation's `clickable`:
 * - A press ends when something around the element takes the pointer by consuming its movement: a list that starts to
 *   scroll, a sheet or a toast that starts to swipe. Movement this element or one inside it consumes leaves it pressed.
 * - Inside a scrollable container (anything with `nestedScroll`, and on Android a scrolling `ViewGroup` around the
 *   composition) a touch shows as pressed only after the tap timeout, so a scroll that starts on the element shows
 *   nothing. A tap shorter than that still shows as pressed, briefly, as it lifts. Mouse and pen show at once.
 */
public fun Modifier.interactionTracking(
    state: InteractionHandle,
    isTextInput: Boolean = false,
    focusable: Boolean = true,
): Modifier = this
    .then(PressTrackingElement(state))
    .focusVisibleAware(state, isTextInput, focusable)
