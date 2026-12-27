package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.PartText
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.form.FormControlEntry
import com.mikepenz.uisdk.components.form.LocalForm
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.interaction.InteractionState

/**
 * State of a `Field` (ui-sdk Field state): [invalid] is `true` when the field was marked invalid, [valid] when it was
 * explicitly marked valid; [message] is the text of the visible error and [text] that of the `FieldDescription` drawing
 * it.
 */
public data class FieldState(
    val disabled: Boolean,
    val required: Boolean,
    val focused: Boolean,
    val invalid: Boolean,
    val valid: Boolean,
    val message: String? = null,
    val text: String? = null,
)

/**
 * What a control inside a [Field] shares with the field: the label target, descriptions, error and flags. Controls read
 * it with [LocalFieldContext] (or through [fieldControl]).
 */
@Stable
public class FieldContext internal constructor() {
    /** Target of the field's `FieldLabel`; every control of the field binds to it. */
    internal val labelTarget: LabelTarget = LabelTarget()

    /** The field (or a surrounding `FieldSet`) is disabled. */
    public var disabled: Boolean by mutableStateOf(false)
        internal set

    /** `invalid` as passed to the field: `null` leaves validity to the app. */
    public var invalid: Boolean? by mutableStateOf(null)
        internal set

    /** The control has focus. */
    public var focused: Boolean by mutableStateOf(false)
        internal set

    /** The control is required (set by the control). */
    public var required: Boolean by mutableStateOf(false)
        internal set

    /** Name given to the field (form key). */
    public var name: String? by mutableStateOf(null)
        internal set

    internal val descriptions = mutableStateListOf<String>()
    internal var errorText: String? by mutableStateOf(null)
    internal val controls = mutableStateListOf<FormControlEntry>()
    internal var validate: ((FieldValue) -> String?)? = null

    /** What `validate` answered in the last composition, once errors show. */
    internal var error: String? by mutableStateOf(null)

    /** Focus left the control once; what shows errors outside a `Form`. */
    internal var visited: Boolean by mutableStateOf(false)

    /** `validate` over the values the field's enabled controls hold now. */
    internal fun validationError(): String? {
        val rule = validate ?: return null
        val enabled = controls.filter { !it.disabled }
        return if (enabled.isEmpty()) null else rule(FieldValue(enabled.flatMap { it.values() }))
    }

    internal fun focusChanged(focus: Boolean) {
        if (focused && !focus) visited = true
        focused = focus
    }

    /** The snapshot passed to the parts. */
    public val state: FieldState
        get() = FieldState(disabled, required, focused, invalid == true, invalid == false, errorText)
}

/** The enclosing field, `null` outside a [Field]. */
public val LocalFieldContext: ProvidableCompositionLocal<FieldContext?> = staticCompositionLocalOf { null }

/** What a `FieldSet` shares with the groups inside it: the legend and description text that name and describe them. */
@Stable
internal class FieldSetContext {
    var legend: String? by mutableStateOf(null)
    val descriptions = mutableStateListOf<String>()
}

internal val LocalFieldSetDisabled: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

private val LocalFieldSetContext: ProvidableCompositionLocal<FieldSetContext?> = staticCompositionLocalOf { null }

/** The field whose label, description and error a group control (radio group...) took: its items do not bind to it. */
private val LocalClaimedField: ProvidableCompositionLocal<FieldContext?> = staticCompositionLocalOf { null }

/** The enclosing field, unless a surrounding group control claimed it. */
@Composable
internal fun unclaimedField(): FieldContext? {
    val field = LocalFieldContext.current
    return if (field != null && field === LocalClaimedField.current) null else field
}

/** Whether a control is disabled: its own [disabled] flag, its field or a surrounding `FieldSet`. */
@Composable
public fun fieldDisabled(disabled: Boolean): Boolean =
    disabled || LocalFieldContext.current?.disabled == true || LocalFieldSetDisabled.current

/** Whether a control must show its invalid state: [invalid] or the field's `invalid`. */
@Composable
public fun fieldInvalid(invalid: Boolean = false): Boolean = invalid || LocalFieldContext.current?.invalid == true

/**
 * Wires a control to its enclosing [Field] (or the `FieldLabel` wrapping it): focus requester + label
 * text as the accessible name, descriptions appended to it, the error text as the semantics `error`, focus reporting,
 * required. [onPress] is what pressing the label does for activatable controls (toggle); `null` focuses the control.
 *
 * An item of a group control (a radio of a `RadioGroup`...) does not bind to the field around the group: the group
 * takes the field's label, the item keeps a `Field` of its own.
 */
@Composable
public fun Modifier.fieldControl(
    disabled: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    onPress: (() -> Unit)? = null,
): Modifier = namedFieldControl(valueName = null, disabled, required, invalid, onPress)

/** [fieldControl] for a control whose name also says its value: [valueName] stands between the label and the descriptions. */
@Composable
internal fun Modifier.namedFieldControl(
    valueName: String?,
    disabled: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    onPress: (() -> Unit)? = null,
): Modifier {
    val field = unclaimedField()
    DisposableEffect(field, required) {
        if (required) field?.required = true
        onDispose { if (required) field?.required = false }
    }
    val target = LocalLabelTarget.current ?: field?.labelTarget
    val errorText = field?.errorText ?: field?.error ?: LocalScreenReaderStrings.current.invalid
    val showError = invalid || field?.invalid == true
    val labelText = target?.text
    val descriptions = field?.descriptions?.toList().orEmpty()
    return this
        .labelledBy(target, disabled, onPress, name = false)
        .onFocusChanged { field?.focusChanged(it.isFocused) }
        .semantics {
            val names = listOfNotNull(labelText, valueName) + descriptions
            if (names.isNotEmpty()) this[SemanticsProperties.ContentDescription] = names
            if (showError) error(errorText)
        }
}

/**
 * The text a control here is named with: that of the enclosing field's `FieldLabel`; `null` when it gives none, and
 * inside [ClaimField] the label of the claimed field does not count.
 *
 * [fieldControl] and [fieldGroupControl] already name their element with it. Read it for what needs the name as a
 * string: a second element (the thumbs of a slider), a popup's title, an announcement.
 */
@Composable
public fun fieldLabelText(): String? = (LocalLabelTarget.current ?: unclaimedField()?.labelTarget)?.text

/**
 * The [fieldControl] of a group control (a radio group, a checkbox group, one of your own): put it on the group root and
 * wrap the items in [ClaimField]. The root is named by the field's `FieldLabel`, else by
 * the legend of a surrounding `FieldSet`; it carries the descriptions of the field and the set and the field's error,
 * and pressing the label runs [onPress] (focus the group).
 *
 * The group keeps its own focus targets: unlike [fieldControl] this attaches no focus requester, and the field counts as
 * focused while focus is anywhere inside.
 *
 * @param enabled whether pressing the label does anything.
 * @param required marks the enclosing field required.
 * @param invalid shows the control as invalid (the field's `invalid` counts too).
 * @param onPress what pressing the label does.
 */
@Composable
public fun Modifier.fieldGroupControl(
    disabled: Boolean,
    required: Boolean,
    invalid: Boolean = false,
    onPress: () -> Unit,
): Modifier {
    val field = unclaimedField()
    val set = LocalFieldSetContext.current
    DisposableEffect(field, required) {
        if (required) field?.required = true
        onDispose { if (required) field?.required = false }
    }
    val target = LocalLabelTarget.current ?: field?.labelTarget
    DisposableEffect(target, !disabled, onPress) {
        target?.disabled = disabled
        target?.onPress = onPress
        onDispose { target?.onPress = null }
    }
    val name = target?.text ?: set?.legend
    val descriptions = field?.descriptions?.toList().orEmpty() + set?.descriptions?.toList().orEmpty()
    val showError = invalid || field?.invalid == true
    val errorText = field?.errorText ?: field?.error ?: LocalScreenReaderStrings.current.invalid
    return this
        .labelHit(target)
        .onFocusChanged { field?.focusChanged(it.hasFocus) }
        .semantics {
            val names = listOfNotNull(name) + descriptions
            if (names.isNotEmpty()) this[SemanticsProperties.ContentDescription] = names
            if (showError) error(errorText)
        }
}

/**
 * Wraps the items of a group control (see [fieldGroupControl]): [fieldControl] on an item no longer binds to the field,
 * label or field set around the group, whose name, descriptions and error belong to the group. An item keeps a
 * `Field` of its own, and a disabled field or field set still disables it (see [fieldDisabled]).
 */
@Composable
public fun ClaimField(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalClaimedField provides LocalFieldContext.current,
        LocalLabelTarget provides null,
        LocalFieldSetContext provides null,
        content = content,
    )
}

/** State of a [FieldScope.FieldLabel]: the field's flags plus the label's own [interaction]. */
public data class FieldLabelState(
    val disabled: Boolean,
    val required: Boolean,
    val focused: Boolean,
    val invalid: Boolean,
    val valid: Boolean,
    val interaction: InteractionState,
    val text: String? = null,
)

/** State of a `FieldSet`'s `FieldLegend` and `FieldDescription`: the set is [disabled]; [text] is the part's own. */
public data class FieldSetPartState(val disabled: Boolean, val text: String? = null)

/** Parts of a [Field]. */
@UiPartScope
public class FieldScope internal constructor(private val context: FieldContext) {
    /** `FieldLabel`: names the control; pressing it focuses or toggles it. [text] is the accessible name, and what the
     * default [content] draws, unstyled. */
    @Composable
    public fun FieldLabel(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<FieldLabelState>? = null,
        content: @Composable (FieldLabelState) -> Unit = { PartText(it.text) },
    ) {
        val field = context.state
        LabelPart(modifier, Modifier.uiSlot("field-label"), render, context.labelTarget, text, { label ->
            FieldLabelState(label.disabled, field.required, field.focused, field.invalid, field.valid, label.interaction, label.text)
        }, content)
    }

    /**
     * `FieldControl`: the field's control. [content] receives the [Modifier] that wires a custom control
     * (focus, label, description, error) and the field state; apply it to the control.
     */
    @Composable
    public fun FieldControl(
        modifier: Modifier = Modifier,
        content: @Composable (controlModifier: Modifier, state: FieldState) -> Unit,
    ) {
        content(modifier.uiSlot("field-control").fieldControl(), context.state)
    }

    /**
     * `FieldDescription`: help text; [text] is appended to the control's accessible description, and the default
     * [content] draws it, unstyled.
     */
    @Composable
    public fun FieldDescription(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<FieldState>? = null,
        content: @Composable (FieldState) -> Unit = { PartText(it.text) },
    ) {
        if (text != null) {
            DisposableEffect(context, text) {
                context.descriptions.add(text)
                onDispose { context.descriptions.remove(text) }
            }
        }
        val state = context.state.copy(text = text)
        PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("field-description"), content = { content(state) })
    }

    /**
     * `FieldError`: shown when [match] is `true`, or, when unset, when the field is invalid. `false` never shows it.
     * [message], or without one what the field's `validate` returned (for a required control a `Form` found empty,
     * `ScreenReaderStrings.valueMissing`), is exposed as the control's semantics `error` and
     * in [FieldState.message]; the default [content] draws it, unstyled.
     */
    @Composable
    public fun FieldError(
        modifier: Modifier = Modifier,
        match: Boolean? = null,
        message: String? = null,
        render: PartRender<FieldState>? = null,
        content: @Composable (FieldState) -> Unit = { PartText(it.message) },
    ) {
        val visible = match ?: (context.invalid == true)
        val shown = message ?: context.error
        DisposableEffect(context, visible, shown) {
            if (visible) context.errorText = shown
            onDispose { if (context.errorText == shown) context.errorText = null }
        }
        if (visible) {
            val state = context.state.copy(message = shown)
            PartElement(
                render = render,
                state = state,
                library = modifier,
                wiring = Modifier
                    .uiSlot("field-error")
                    .semantics { liveRegion = LiveRegionMode.Polite },
                content = { content(state) },
            )
        }
    }
}

/**
 * ui-sdk `Field`: wraps one control and wires its label, descriptions and error. Draws nothing; it stacks its children in
 * a `Column`, or `render` lays them out in an element of the app.
 *
 * @param name form key of the control (see `Form`).
 * @param disabled disables the control (merged with a surrounding [FieldSet]).
 * @param invalid `true` shows errors and marks the control invalid, `false` marks it valid, `null` leaves it to the app
 *   (and to [validate], and to a surrounding `Form` after a submission with a required value missing).
 * @param validate the error of the value the field's control holds, `null` when it is fine. It gets what a form would
 *   submit, controlled or not; a control of your own takes part through `FormControlEffect`. A `Form` does not submit
 *   while it returns an error, whatever [invalid] says. The error shows after a submission attempt and then follows
 *   the value; outside a `Form`, once focus has left the control.
 *
 * `render`, here and on the parts, draws the element with an element of the app (see [PartRender]).
 */
@Composable
public fun Field(
    modifier: Modifier = Modifier,
    disabled: Boolean = false,
    invalid: Boolean? = null,
    name: String? = null,
    validate: ((value: FieldValue) -> String?)? = null,
    render: PartRender<FieldState>? = null,
    content: @Composable FieldScope.(FieldState) -> Unit,
) {
    val context = remember { FieldContext() }
    val form = LocalForm.current
    context.disabled = disabled || LocalFieldSetDisabled.current
    context.validate = validate
    // Without an explicit `invalid`, a form shows what blocks it once it was submitted.
    val show = if (form != null) form.submitAttempted else context.visited
    val enabled = context.controls.filter { !it.disabled }
    val values = enabled.flatMap { it.current }
    val error = if ((show || invalid == true) && enabled.isNotEmpty()) validate?.invoke(FieldValue(values)) else null
    val missing = show && form != null && enabled.any { it.required && it.isMissing() }
    context.error = error ?: LocalScreenReaderStrings.current.valueMissing.takeIf { missing }
    context.invalid = invalid ?: if (error != null || (form != null && show && enabled.any { it.blocks() })) true else null
    context.name = name
    val scope = remember(context) { FieldScope(context) }
    CompositionLocalProvider(LocalFieldContext provides context, LocalLabelTarget provides context.labelTarget) {
        val state = context.state
        PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("field"), content = { scope.content(state) }) { element, inner ->
            Column(element) { inner() }
        }
    }
}

/** Parts of a [FieldSet]. */
@UiPartScope
public class FieldSetScope internal constructor(private val disabled: Boolean, private val context: FieldSetContext) {
    /** `FieldLegend`: heading of the set. [text] also names a radio, checkbox or toggle group inside the set. */
    @Composable
    public fun FieldLegend(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<FieldSetPartState>? = null,
        content: @Composable (FieldSetPartState) -> Unit = { PartText(it.text) },
    ) {
        if (text != null) {
            DisposableEffect(context, text) {
                context.legend = text
                onDispose { context.legend = null }
            }
        }
        val state = FieldSetPartState(disabled, text)
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier.uiSlot("field-legend").semantics { heading() },
            content = { content(state) },
        )
    }

    /** `FieldDescription` of the whole set; [text] also describes a group inside the set. */
    @Composable
    public fun FieldDescription(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<FieldSetPartState>? = null,
        content: @Composable (FieldSetPartState) -> Unit = { PartText(it.text) },
    ) {
        if (text != null) {
            DisposableEffect(context, text) {
                context.descriptions.add(text)
                onDispose { context.descriptions.remove(text) }
            }
        }
        val state = FieldSetPartState(disabled, text)
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier.uiSlot("field-description"),
            content = { content(state) },
        )
    }
}

/**
 * ui-sdk `FieldSet`: groups fields; [disabled] disables every field and control inside.
 *
 * `render`, here and on the parts, draws the element with an element of the app (see [PartRender]).
 */
@Composable
public fun FieldSet(
    modifier: Modifier = Modifier,
    disabled: Boolean = false,
    render: PartRender<Unit>? = null,
    content: @Composable FieldSetScope.() -> Unit,
) {
    val inherited = LocalFieldSetDisabled.current
    val effective = disabled || inherited
    val context = remember { FieldSetContext() }
    val scope = remember(effective, context) { FieldSetScope(effective, context) }
    CompositionLocalProvider(LocalFieldSetDisabled provides effective, LocalFieldSetContext provides context) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("field-set"), content = { scope.content() })
    }
}

/**
 * ui-sdk `FieldGroup`: stacks fields; no role, no state.
 *
 * `render`, here and on the parts, draws the element with an element of the app (see [PartRender]).
 */
@Composable
public fun FieldGroup(
    modifier: Modifier = Modifier,
    render: PartRender<Unit>? = null,
    content: @Composable () -> Unit,
) {
    PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("field-group"), content = content)
}

/** The `error` semantics of a control that no [fieldControl] wires. */
@Composable
internal fun Modifier.invalidSemantics(invalid: Boolean): Modifier {
    val field = LocalFieldContext.current
    val text = field?.errorText ?: field?.error ?: LocalScreenReaderStrings.current.invalid
    return if (invalid) semantics { error(text) } else this
}
