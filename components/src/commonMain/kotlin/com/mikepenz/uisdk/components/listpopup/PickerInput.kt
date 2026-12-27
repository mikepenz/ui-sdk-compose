package com.mikepenz.uisdk.components.listpopup

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.form.LocalForm
import com.mikepenz.uisdk.components.input.InputReason
import com.mikepenz.uisdk.components.input.InputState
import com.mikepenz.uisdk.components.input.TextEntry
import com.mikepenz.uisdk.components.input.TextEntryField
import com.mikepenz.uisdk.core.change.ChangeDetails

/** State of an input part of a list popup (`open`, the flags and whether it holds text) plus pointer/keyboard interaction. */
@Stable
public data class PickerInputState(
    /** The popup is open. */
    val open: Boolean,
    /** The control is disabled. */
    val disabled: Boolean,
    /** The control is read-only. */
    val readOnly: Boolean,
    /** The control is required. */
    val required: Boolean,
    /** The input holds text. */
    val filled: Boolean,
    /** Hover/pressed/focused/focus-visible state of the input. */
    val interaction: com.mikepenz.uisdk.core.interaction.InteractionState,
)

/**
 * The text field shared by all picker inputs; [decorationBox] wraps the inner field. [modifier] is the caller's,
 * [wiring] what makes the field the part; [render] draws the field instead.
 */
@Composable
internal fun PickerTextField(
    slot: String,
    entry: TextEntry,
    modifier: Modifier,
    wiring: Modifier,
    render: TextPartRender?,
    disabled: Boolean,
    readOnly: Boolean,
    required: Boolean,
    open: Boolean,
    textStyle: TextStyle,
    cursorBrush: Brush,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    decorationBox: @Composable (inner: @Composable () -> Unit, state: PickerInputState) -> Unit,
) {
    // The picker is the form control: its search box is not submitted, not even under the Field's name.
    CompositionLocalProvider(LocalForm provides null) {
        TextEntryField(
            slot = slot,
            entry = entry,
            modifier = modifier,
            wiring = wiring,
            render = render,
            disabled = disabled,
            readOnly = readOnly,
            required = required,
            invalid = false,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = null,
            outputTransformation = null,
            inputTransformation = null,
            textStyle = textStyle,
            cursorBrush = cursorBrush,
            clearOnEscape = false,
            controller = null,
            decorationBox = { inner, s: InputState ->
                decorationBox(inner, PickerInputState(open, s.disabled, s.readOnly, s.required, s.filled, s.interaction))
            },
        )
    }
}

/** Default text style / cursor of picker inputs. */
internal val DefaultCursor: Brush = SolidColor(Color.Black)

/** Relays a text change reported with an [InputReason] to a component callback using the component's own reason. */
internal fun <R : Any> relayQuery(
    text: String,
    details: ChangeDetails<InputReason>,
    reasonOf: (InputReason) -> R,
    callback: ((String, ChangeDetails<R>) -> Unit)?,
) {
    val mapped = ChangeDetails(reasonOf(details.reason), details.source)
    callback?.invoke(text, mapped)
    if (mapped.canceled) details.cancel()
}
