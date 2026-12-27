package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.interaction.InteractionState

/**
 * What a `FieldLabel` and its control share: pressing the label focuses the control, or activates it (toggles a
 * checkbox/switch) when the control registered an [onPress] handler. Controls bind to it with [labelledBy].
 */
@Stable
internal class LabelTarget {
    /** Focus requester the control attaches to its focus target. */
    val focusRequester: FocusRequester = FocusRequester()

    /** The labeled control is disabled: pressing the label does nothing. */
    var disabled: Boolean by mutableStateOf(false)
        set

    /** Plain text of the label, used as the accessible name of the control (`null` when no text was given). */
    var text: String? by mutableStateOf(null)
        set

    internal var onPress: (() -> Unit)? = null

    /** The current pointer gesture started on the control: a label wrapping it must not press it a second time. */
    internal var controlHit: Boolean = false

    private fun requestFocusSafely() {
        try {
            focusRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // The control is not attached (yet): nothing to focus.
        }
    }

    /** Presses the label: does nothing while the control is disabled. */
    fun press() {
        if (disabled) return
        val handler = onPress
        if (handler != null) handler() else requestFocusSafely()
    }
}

/** The [LabelTarget] of the enclosing `Field`. */
internal val LocalLabelTarget: ProvidableCompositionLocal<LabelTarget?> = staticCompositionLocalOf { null }

/**
 * Binds a control to [target]: attaches its focus requester, registers [onPress] (what pressing the label does besides
 * focusing), mirrors [enabled] and (with [name]) exposes the label text as the control's accessible name.
 */
@Composable
internal fun Modifier.labelledBy(
    target: LabelTarget?,
    disabled: Boolean = false,
    onPress: (() -> Unit)? = null,
    name: Boolean = true,
): Modifier {
    if (target == null) return this
    DisposableEffect(target, disabled, onPress) {
        target.disabled = disabled
        target.onPress = onPress
        onDispose { target.onPress = null }
    }
    val text = target.text
    return this
        .labelHit(target)
        .focusRequester(target.focusRequester)
        .semantics { if (name && text != null) this[SemanticsProperties.ContentDescription] = listOf(text) }
}

/** The target of the `FieldLabel` this composable is nested in. */
private val LocalWrappingLabel: ProvidableCompositionLocal<LabelTarget?> = staticCompositionLocalOf { null }

/**
 * Marks pointer presses on the element as presses on the control of [target] rather than on the label wrapping it, so
 * the label does not press it a second time. Only a wrapped control gets a pointer handler: one elsewhere would change
 * hit testing where it overlaps its label.
 */
@Composable
internal fun Modifier.labelHit(target: LabelTarget?): Modifier =
    if (target == null || LocalWrappingLabel.current !== target) {
        this
    } else {
        pointerInput(target) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                target.controlHit = true
            }
        }
    }

/** What a `FieldLabel` builds its state from. */
internal data class LabelState(val disabled: Boolean, val interaction: InteractionState, val text: String? = null)

/**
 * The element of a `FieldLabel`: a pressable caption. A control inside [content] is labelled by it. [render] draws the
 * label with an element of the app.
 */
@Composable
internal fun <S> LabelPart(
    modifier: Modifier,
    wiring: Modifier,
    render: PartRender<S>?,
    bound: LabelTarget,
    text: String?,
    toState: (LabelState) -> S,
    content: @Composable (S) -> Unit,
) {
    DisposableEffect(bound, text) {
        bound.text = text
        onDispose { bound.text = null }
    }
    val interaction = rememberInteractionState(disabled = bound.disabled)
    val state = toState(LabelState(bound.disabled, interaction.value, text))
    // Around the element, so that a control inside an element of the app is labelled by this label too.
    CompositionLocalProvider(LocalLabelTarget provides bound, LocalWrappingLabel provides bound) {
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = wiring
                .agentPart(name = text)
                .interactionTracking(interaction, focusable = false)
                // Initial pass runs parent first: forget the last gesture before the control may claim this one.
                .pointerInput(bound) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        bound.controlHit = false
                    }
                }
                .pointerInput(bound) { detectTapGestures { if (!bound.controlHit) bound.press() } },
            content = { content(state) },
        )
    }
}
