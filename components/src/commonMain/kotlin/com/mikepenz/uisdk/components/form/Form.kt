package com.mikepenz.uisdk.components.form

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.field.FieldContext
import com.mikepenz.uisdk.components.field.FieldValue
import com.mikepenz.uisdk.components.field.unclaimedField
import com.mikepenz.uisdk.components.fileinput.FileEntry
import com.mikepenz.uisdk.core.date.IsoDate

/** One submitted value: a control's [name] and one of its values. */
public data class FormEntry(val name: String, val value: Any)

/**
 * What a form submits (ui-sdk/DOM `FormData`): the values of every named, enabled control, in the order the controls
 * joined the form (composition order, except that a control added later comes last).
 *
 * Values keep their Kotlin type: text is a `String`, a slider or rating a `Double` (one entry per thumb), a radio group
 * or segmented control its value, a select or combobox one key per selection, a file input one `FileEntry` per file.
 * Dates and times are ISO text (two entries for a date range) and a color is CSS text. An unchecked checkbox or switch
 * submits nothing, a checked one its `value` (`"on"` without one); an empty number, date or time input submits `""`.
 */
public data class FormData(val entries: List<FormEntry>) {
    /** The first value submitted under [name], `null` when there is none. */
    public operator fun get(name: String): Any? = entries.firstOrNull { it.name == name }?.value

    /** Every value submitted under [name]. */
    public fun getAll(name: String): List<Any> = entries.filter { it.name == name }.map { it.value }

    /** Whether anything was submitted under [name]. */
    public operator fun contains(name: String): Boolean = entries.any { it.name == name }

    /** Everything submitted under [name], to read by type. */
    public fun value(name: String): FieldValue = FieldValue(getAll(name))

    /** The text under [name], `null` when nothing or no text was submitted. */
    public fun text(name: String): String? = get(name) as? String

    /** Every text under [name]. */
    public fun texts(name: String): List<String> = value(name).texts

    /** The number under [name]; `null` for an empty number input. */
    public fun number(name: String): Double? = value(name).number

    /** Every number under [name]. */
    public fun numbers(name: String): List<Double> = value(name).numbers

    /** Whether the checkbox or switch named [name] is on. */
    public fun checked(name: String): Boolean = value(name).checked

    /** The date under [name]. */
    public fun date(name: String): IsoDate? = value(name).date

    /** Every date under [name]. */
    public fun dates(name: String): List<IsoDate> = value(name).dates

    /** The files under [name]. */
    public fun files(name: String): List<FileEntry> = value(name).files
}

internal class FormControlEntry {
    var name: String? = null
    var field: FieldContext? = null
    var disabled: Boolean by mutableStateOf(false)
    var required: Boolean by mutableStateOf(false)
    var values: () -> List<Any> = { emptyList() }

    /** [values] as of the control's last composition, so that a field recomposes with its value. */
    var current: List<Any> by mutableStateOf(emptyList())
    var missing: (() -> Boolean)? = null
    var invalid: () -> Boolean = { false }
    var onReset: () -> Unit = {}
    var onRestore: (List<Any?>) -> Unit = {}
    var onSubmit: () -> Unit = {}
    var focus: () -> Unit = {}

    fun effectiveName(): String? = name ?: field?.name

    fun isMissing(): Boolean = missing?.invoke() ?: values().all { it == "" }

    fun blocks(): Boolean = (required && isMissing()) || invalid()
}

/**
 * State of a [Form], also the handle to drive it from outside: [submit], [reset], [restore] and [data]. Every control
 * composed inside the form registers itself.
 */
@Stable
public class FormHandle internal constructor() {
    private val controls = mutableStateListOf<FormControlEntry>()

    /** A submit was attempted since the last [reset]: missing required fields show as invalid. */
    public var submitAttempted: Boolean by mutableStateOf(false)
        private set

    internal var onSubmit: ((FormData) -> Unit)? = null
    internal var onInvalid: ((List<String>) -> Unit)? = null
    internal var onReset: (() -> Unit)? = null

    internal fun add(entry: FormControlEntry) {
        controls.add(entry)
    }

    internal fun remove(entry: FormControlEntry) {
        controls.remove(entry)
    }

    /** The values the form would submit now. */
    public fun data(): FormData = FormData(
        controls.filter { !it.disabled }.flatMap { control ->
            val name = control.effectiveName()
            if (name == null) emptyList() else control.values().map { FormEntry(name, it) }
        },
    )

    /**
     * Submits the form (ui-sdk/DOM `requestSubmit`): a required control without a value, an invalid one or one failing its field's
     * `validate` blocks it, takes focus and is reported to `onInvalid`; otherwise `onSubmit` receives [data]. [validate] `false` skips the check
     * (`formNoValidate`). Returns whether the form was submitted.
     */
    public fun submit(validate: Boolean = true): Boolean {
        submitAttempted = true
        val enabled = controls.filter { !it.disabled }
        if (validate) {
            val missing = enabled.filter { it.blocks() || it.field?.validationError() != null }
            if (missing.isNotEmpty()) {
                missing.first().focus()
                onInvalid?.invoke(missing.mapNotNull { it.effectiveName() })
                return false
            }
        }
        val data = data()
        enabled.forEach { it.onSubmit() }
        onSubmit?.invoke(data)
        return true
    }

    /**
     * Returns every control to its default and hides the validation errors. Each one reports the change through its
     * value callback with the `Reset` reason; a controlled control given no default value is left as it is.
     */
    public fun reset() {
        onReset?.invoke()
        submitAttempted = false
        controls.toList().forEach { it.onReset() }
    }

    /**
     * Writes saved [values] back into the controls named in the map (reason `Restore`, `Imperative` for controls whose
     * reasons have no `Restore`). A value is what [data] gave for that name: a single value, or a list for several.
     * A checkbox or switch also accepts `true`/`false`.
     */
    public fun restore(values: Map<String, Any?>) {
        controls.toList().forEach { control ->
            val name = control.effectiveName() ?: return@forEach
            if (name !in values) return@forEach
            val value = values[name]
            control.onRestore(if (value is List<*>) value else listOfNotNull(value))
        }
    }
}

/** Creates and remembers a [FormHandle] to pass to [Form]. */
@Composable
public fun rememberForm(): FormHandle = remember { FormHandle() }

/** The enclosing form, `null` outside a [Form]. */
public val LocalForm: ProvidableCompositionLocal<FormHandle?> = staticCompositionLocalOf { null }

/** Scope of a [Form]'s content. */
@UiPartScope
public class FormScope internal constructor(
    /** The form's state. */
    public val form: FormHandle,
)

/**
 * The form of ui-sdk's forms guide, standing in for the DOM `<form>`: it collects the values of the named controls
 * inside, submits and resets them. Draws nothing.
 *
 * A control is submitted under its own `name`, or the name of its `Field`. Submit with a `Button(type =
 * ButtonType.Submit)`, Enter in a single-line text control without an `onSubmit` of its own (an autocomplete submits after its `onSubmit` unless that prevents it), or [FormHandle.submit];
 * reset with `Button(type = ButtonType.Reset)` or [FormHandle.reset]. A required control without a value, or an invalid
 * one (a date or time out of range or partly typed), or a `Field` whose `validate` returns an error, blocks the
 * submission, and its `Field` shows as invalid (unless the field sets `invalid` itself). Slot `form`.
 *
 * @param onSubmit receives the submitted values.
 * @param onInvalid receives the names of the controls that are missing or invalid when a submission is blocked.
 * @param onReset runs before the controls reset.
 *
 * [render] draws the form's element with an element of the app (see [PartRender]).
 */
@Composable
public fun Form(
    modifier: Modifier = Modifier,
    state: FormHandle = rememberForm(),
    onSubmit: ((FormData) -> Unit)? = null,
    onInvalid: ((missing: List<String>) -> Unit)? = null,
    onReset: (() -> Unit)? = null,
    render: PartRender<Unit>? = null,
    content: @Composable FormScope.() -> Unit,
) {
    state.onSubmit = onSubmit
    state.onInvalid = onInvalid
    state.onReset = onReset
    val scope = remember(state) { FormScope(state) }
    CompositionLocalProvider(LocalForm provides state) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("form"), content = { scope.content() })
    }
}

/**
 * Makes a control part of the surrounding [Form] and `Field` (a no-op outside both). The components of this library
 * call it; use it for a control of your own, which `Field(validate)` then checks too.
 *
 * @param values what the control submits now, empty for nothing. Read observable state in it, so a `Field` follows the
 *   value.
 * @param name the submitted name; the `Field`'s name without one.
 * @param disabled a disabled control is neither submitted nor validated.
 * @param required blocks submission while [missing].
 * @param missing whether a required value is absent; by default no value, or only empty strings.
 * @param onReset returns the control to its default.
 * @param onRestore writes saved values back.
 * @param onSubmit runs when the form is submitted.
 * @param focus focuses the control, for the first invalid one.
 * @param invalid whether the value it holds blocks submission, required or not.
 */
@Composable
public fun FormControlEffect(
    values: () -> List<Any>,
    name: String? = null,
    disabled: Boolean = false,
    required: Boolean = false,
    missing: (() -> Boolean)? = null,
    onReset: () -> Unit = {},
    onRestore: (List<Any?>) -> Unit = {},
    onSubmit: () -> Unit = {},
    focus: () -> Unit = {},
    invalid: () -> Boolean = { false },
) {
    val form = LocalForm.current
    val field = unclaimedField()
    if (form == null && field == null) return
    val entry = remember { FormControlEntry() }
    entry.name = name
    entry.field = field
    entry.values = values
    entry.missing = missing
    entry.invalid = invalid
    entry.onReset = onReset
    entry.onRestore = onRestore
    entry.onSubmit = onSubmit
    entry.focus = focus
    entry.disabled = disabled
    entry.required = required
    val current = values()
    SideEffect { entry.current = current }
    DisposableEffect(form, field, entry) {
        form?.add(entry)
        field?.controls?.add(entry)
        onDispose {
            form?.remove(entry)
            field?.controls?.remove(entry)
        }
    }
}

/**
 * What a form reset returns a control to: its [defaultValue], or `null` to leave it alone, which is what happens to a
 * controlled control that was given no default of its own (the [neutral] value).
 */
internal fun <T> resetTarget(controlled: Boolean, defaultValue: T, neutral: T): T? =
    if (controlled && defaultValue == neutral) null else defaultValue

/** Focuses the control holding this requester, if it is composed. */
internal fun androidx.compose.ui.focus.FocusRequester.tryFocus() {
    try {
        requestFocus()
    } catch (_: IllegalStateException) {
        // Not composed.
    }
}

/** A native control leaves Enter to its form, which submits it. Goes before the focus target in the chain. */
@Composable
internal fun Modifier.submitFormOnEnter(): Modifier {
    val form = LocalForm.current ?: return this
    return onKeyEvent { event ->
        val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
        if (!enter || event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val _ = form.submit()
        true
    }
}
