package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.mikepenz.uisdk.compose.semantics.agentNode

/**
 * The element of one part, drawn by the app: what a part's `render` parameter takes. Put [modifier] on exactly one element
 * and call [content] inside it; [state] is the part's state.
 *
 * [modifier] is what makes the element the part (its slot, role, state, keys, press and focus), so an element without it
 * is not the part. Do not give the element a click or focus of its own (a design system `Button(onClick)` makes a second
 * Tab stop): use its surface. The part's `modifier` parameter, and the marks in it (`agentSecret`, `agentConfirm`,
 * `agentHidden`), go on a node around the element, which `render` can neither see nor drop; a name or test tag given
 * there stays on that node, so name the element instead.
 */
public typealias PartRender<S> = @Composable (modifier: Modifier, state: S, content: @Composable () -> Unit) -> Unit

/**
 * What the text field of a part is made with: pass all of it to the `BasicTextField` (or design system field on top of
 * one) that a [TextPartRender] draws.
 *
 * @property state the field's text. Writing it in code skips value ownership: change values through the component's `api`.
 * @property disabled whether the field is disabled.
 * @property readOnly whether the text can be edited.
 * @property inputTransformation how typed text is filtered and reported; without it the component hears nothing.
 * @property outputTransformation how the text is shown, password masking included: a field that ignores it shows the
 *   plain text.
 * @property keyboardOptions the software keyboard the part asks for.
 * @property onKeyboardAction what the keyboard's action button does.
 * @property lineLimits single line or how many lines.
 */
public class UiTextBinding internal constructor(
    public val state: TextFieldState,
    public val disabled: Boolean,
    public val readOnly: Boolean,
    public val inputTransformation: InputTransformation?,
    public val outputTransformation: OutputTransformation?,
    public val keyboardOptions: KeyboardOptions,
    public val onKeyboardAction: KeyboardActionHandler?,
    public val lineLimits: TextFieldLineLimits,
)

/**
 * [PartRender] for a part whose element is a text field: put [modifier] on the text field and give it everything in
 * [field].
 */
public typealias TextPartRender = @Composable (modifier: Modifier, field: UiTextBinding) -> Unit

/**
 * The caller's modifier, reported to the agent registry when it clears semantics. [agentNode] sees a clearing in its own
 * chain only, and the part's wiring is another one.
 */
internal fun Modifier.reportingClears(): Modifier = if (any { it::class == clearingElement }) agentNode() else this

private val clearingElement by lazy { Modifier.clearAndSetSemantics { }::class }

/**
 * Emits the element of a part that takes a [PartRender].
 *
 * [library] is what `render` must not be able to lose: the caller's `modifier` with the marks in it, `agentOpens` of a
 * trigger or anchor, and whatever else says what may be done with what is inside. [wiring] is what makes the element the
 * part: slot, role, state, keys, press, focus. Never a mark: the app can drop [wiring].
 *
 * Without `render` the part is one [element] with both. With it, [library] is a node of its own around the app's element,
 * which hands the constraints on, so that a size asked of the part is the size of that element. Parent data (`weight`,
 * `align`, `layoutId`) and positioning belong in [library].
 */
@Composable
internal fun <S> PartElement(
    render: PartRender<S>?,
    state: S,
    library: Modifier,
    wiring: Modifier,
    content: @Composable () -> Unit,
    element: @Composable (modifier: Modifier, content: @Composable () -> Unit) -> Unit = { modifier, inner ->
        Box(modifier) { inner() }
    },
) {
    val caller = library.reportingClears()
    if (render == null) {
        element(caller.then(wiring), content)
    } else {
        Box(caller, propagateMinConstraints = true) { render(wiring, state, content) }
    }
}

/** [PartElement] of a text field: [element] is the field the part draws itself, made from [field]. */
@Composable
internal fun TextPartElement(
    render: TextPartRender?,
    field: UiTextBinding,
    library: Modifier,
    wiring: Modifier,
    element: @Composable (modifier: Modifier) -> Unit,
) {
    val caller = library.reportingClears()
    if (render == null) {
        element(caller.then(wiring))
    } else {
        Box(caller, propagateMinConstraints = true) { render(wiring, field) }
    }
}
