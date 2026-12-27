package com.mikepenz.uisdk.components.colorpicker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.reportRequest
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldInvalid
import com.mikepenz.uisdk.components.field.fieldLabelText
import com.mikepenz.uisdk.components.field.invalidSemantics
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.form.resetTarget
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.color.Color
import com.mikepenz.uisdk.core.color.ColorChangeDetails
import com.mikepenz.uisdk.core.color.ColorFormat
import com.mikepenz.uisdk.core.color.ColorPickerReason
import com.mikepenz.uisdk.core.color.ColorSpace
import com.mikepenz.uisdk.core.color.Gamut
import com.mikepenz.uisdk.core.color.createColorPicker
import com.mikepenz.uisdk.core.color.formatColor
import com.mikepenz.uisdk.core.color.parseColor

/** Imperative API of a [ColorPicker] (ui-sdk `createColorPickerController`). */
@Stable
public class ColorPickerApi internal constructor(private val runtime: ColorRuntime) {
    /** The current value as CSS text in the picker's format. */
    public val value: String get() = runtime.formatted()

    /**
     * Sets the color from any CSS color text like a user change, reporting [reason] (callbacks run). `false` when the text
     * is not a color, the change was canceled, disabled/read-only, or unchanged.
     */
    public fun setValue(value: String, reason: ColorPickerReason = ColorPickerReason.Imperative): Boolean {
        val parsed = parseColor(value) ?: return false
        return runtime.mutate { it.setColor(parsed, reason) }
    }

    /** Focuses the area thumb, or the first slider thumb. */
    public fun focus() {
        runtime.thumbs.firstOrNull()?.let {
            try {
                it.requestFocus()
            } catch (_: IllegalStateException) {
                // Not composed.
            }
        }
    }
}

private fun ColorRuntime.agentSet(values: List<String>): String? {
    val color = values.singleOrNull()?.let(::parseColor) ?: return "takes one CSS color, e.g. #ff8800"
    val before = formatted()
    val changed = mutate { it.setColor(color) }
    return if (changed || formatColor(color, format) == before) null else "refused"
}

/** Creates the controller handed to a [ColorPicker]. */
@Composable
public fun rememberColorPickerController(): Controller<ColorPickerApi> = rememberController()

/**
 * ui-sdk `ColorPicker`: one color edited in the working [space] (`Hsv`, `Hsl`, `Srgb` or `Oklch`) through an area, sliders,
 * text, channel inputs and swatches. [value] (CSS text) makes it controlled; [defaultValue] seeds it. [onValueChange] fires on
 * every step of a drag or key with the value written in [format] and a cancelable
 * [ChangeDetails]; [onValueCommit] once when an interaction ends. Without a [format] the value is written as the [space]
 * is: hex for `Hsv`, `hsl()` for `Hsl`, `rgb()` for `Srgb`, `oklch()` for `Oklch`. [gamut] limits the color (`Gamut.Srgb` by default, `null`
 * allows any). There is no platform screen sampler in common Compose: pass [onRequestEyedropper], which asks the host
 * to pick a color and returns it (or `null`), to enable the eye dropper part.
 *
 * Inside a `Form` it submits the value as CSS text (in [format]) under [name] or the `Field`'s name; a reset returns to
 * [defaultValue] (reason `Reset`), a restore writes a saved value back. It always holds a color, so [required] never
 * blocks a submission.
 *
 * The root and every part that emits an element take a `render` that draws it with an element of the app (see
 * [PartRender]), and the part scopes carry the
 * [ColorPickerApi] of this instance as `api`, for parts the app writes on them.
 *
 * For agents the root declares the named action `setValue(color)` (a CSS color), off until the app's policy lists it
 * (`color-picker.setValue`). It is refused while the picker is disabled or read-only; a change reports
 * [ColorPickerReason.Imperative] and `ChangeSource.Agent` and is committed at once.
 */
@Composable
public fun ColorPicker(
    modifier: Modifier = Modifier,
    value: String? = null,
    defaultValue: String = "#000000",
    onValueChange: ((String, ColorChangeDetails) -> Unit)? = null,
    onValueCommit: ((String, ColorChangeDetails) -> Unit)? = null,
    space: ColorSpace = ColorSpace.Hsv,
    format: ColorFormat? = null,
    gamut: Gamut? = Gamut.Srgb,
    label: String? = null,
    onRequestEyedropper: (suspend () -> Color?)? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    required: Boolean = false,
    invalid: Boolean = false,
    controller: Controller<ColorPickerApi>? = null,
    name: String? = null,
    render: PartRender<ColorPickerState>? = null,
    content: @Composable ColorPickerScope.(ColorPickerState) -> Unit,
) {
    require(space in PICKER_SPACES) { "a color picker works in hsv, hsl, srgb or oklch" }
    val runtime = remember { ColorRuntime() }
    runtime.reporter = rememberChangeReporter()
    val off = fieldDisabled(disabled)
    runtime.reporter?.editable = { !off && !readOnly }
    val named = label ?: fieldLabelText()
    val config = ColorConfig(space, gamut, off, readOnly)
    runtime.onValueChange = onValueChange
    runtime.onValueCommit = onValueCommit
    runtime.eyedropper = onRequestEyedropper
    runtime.required = required
    runtime.invalid = fieldInvalid(invalid)
    runtime.rtl = isRtl()
    runtime.format = format ?: defaultFormat(space)
    if (runtime.config != config) {
        val start = if (runtime.config != null) runtime.state.color else parseColor(value ?: defaultValue) ?: Color.srgb(0.0, 0.0, 0.0)
        runtime.state = createColorPicker(
            initial = start,
            space = space,
            gamut = gamut,
            disabled = off,
            readOnly = readOnly,
            onValueChange = { c, d ->
                val previous = runtime.formatted()
                val next = formatColor(c, runtime.format)
                runtime.onValueChange?.invoke(next, d)
                runtime.reporter?.reportRequest(next, previous, d, current = runtime::formatted, apply = { t ->
                    parseColor(t)?.let { color -> runtime.mutate { it.restore(color) } } == true
                })
            },
            onValueCommit = { c, d -> runtime.onValueCommit?.invoke(formatColor(c, runtime.format), d) },
        )
        runtime.config = config
    }
    if (value != null) runtime.syncValue(value)
    runtime.revision.read()
    val api = runtime.api
    controller?.AttachEffect(api)
    FormControlEffect(
        values = {
            runtime.revision.read()
            listOf(runtime.formatted())
        },
        name = name,
        disabled = off,
        required = required,
        onReset = {
            resetTarget(value != null, defaultValue, "#000000")?.let(::parseColor)?.let { color -> runtime.mutate { it.reset(color) } }
        },
        onRestore = { values -> parseColor(values.joinToString(""))?.let { color -> runtime.mutate { it.restore(color) } } },
        focus = api::focus,
    )
    val scope = remember(runtime) { ColorPickerScope(runtime) }
    val info = runtime.info()
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    val actions = remember(runtime, gate) { colorActions(gate, runtime) }
    PartElement(
        render = render,
        state = info,
        library = modifier,
        wiring = Modifier
            .uiSlot("color-picker")
            .agentPart(value = runtime.formatted(), set = runtime::agentSet)
            .agentActions(actions)
            .invalidSemantics(runtime.invalid)
            .semantics {
                if (named != null) contentDescription = named
                if (off) disabled()
            },
        content = { scope.content(info) },
    )
}

/** The named actions of a color picker. A change is committed at once, as typing into the text input commits it. */
private fun colorActions(gate: AgentActionGate, runtime: ColorRuntime): List<AgentAction> = listOf(
    gate.action(
        "setValue",
        AgentArg("color", maxLength = 100, accepts = { parseColor(it) != null }),
        unnamedItems = true,
    ) { values ->
        val color = parseColor(values.single())
        when {
            color == null -> AgentRefusal.ARGUMENTS
            formatColor(color, runtime.format) == runtime.formatted() -> null
            runtime.mutate { it.setColor(color, ColorPickerReason.Imperative) } -> {
                runtime.commit(ColorPickerReason.Imperative, ChangeSource.Agent)
                null
            }
            else -> AgentRefusal.CANCELED
        }
    },
)

private val PICKER_SPACES = setOf(ColorSpace.Hsv, ColorSpace.Hsl, ColorSpace.Srgb, ColorSpace.Oklch)

/** How a picker working in [space] writes its value; HSV has no CSS notation and writes hex. */
private fun defaultFormat(space: ColorSpace): ColorFormat = when (space) {
    ColorSpace.Hsl -> ColorFormat.Hsl
    ColorSpace.Srgb -> ColorFormat.Srgb
    ColorSpace.Oklch -> ColorFormat.Oklch
    else -> ColorFormat.Hex
}
