package com.mikepenz.uisdk.sample.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.field.FieldScope
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.progress.Progress
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.number.CheckedState

/** Text in the design system's type scale. */
@Composable
fun DsText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Ds.type.body,
    color: Color = Ds.colors.text,
    maxLines: Int = Int.MAX_VALUE,
) {
    GlyphText(text, modifier, style.copy(color = color), maxLines)
}

/** Visual weight of a [DsButton]. */
enum class DsButtonKind { Primary, Quiet, Outline, Danger }

/** A button: the SDK `Button` supplies press/focus/pending, the design system paints from [InteractionSpec]. */
@Composable
fun DsButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: DsButtonKind = DsButtonKind.Primary,
    disabled: Boolean = false,
    contentDescription: String? = null,
) {
    val spec = when (kind) {
        DsButtonKind.Primary -> DsSpecs.primary()
        DsButtonKind.Danger -> DsSpecs.danger()
        DsButtonKind.Quiet, DsButtonKind.Outline -> DsSpecs.quiet()
    }
    val fg = when (kind) {
        DsButtonKind.Primary -> Ds.colors.onAccent
        DsButtonKind.Danger -> Ds.colors.onDanger
        else -> Ds.colors.text
    }
    val shape = RoundedCornerShape(Ds.radii.md)
    Button(
        onClick = { onClick() },
        modifier = modifier.then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier),
        disabled = disabled,
    ) { state ->
        Box(
            Modifier
                .dsInteractive(spec, state.interaction, shape)
                .then(if (kind == DsButtonKind.Outline) Modifier.border(1.dp, Ds.colors.border, shape) else Modifier)
                .heightIn(min = 32.dp)
                .padding(horizontal = Ds.spacing.md, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) { DsText(text, style = Ds.type.label, color = fg) }
    }
}

/** A square icon-only button (glyph [icon]); [label] is its accessible name and tooltip text. */
@Composable
fun DsIconButton(
    icon: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    disabled: Boolean = false,
    tooltip: Boolean = true,
) {
    val body: @Composable () -> Unit = {
        Button(
            onClick = { onClick() },
            modifier = Modifier.semantics { contentDescription = label },
            disabled = disabled,
        ) { state ->
            Box(
                Modifier.size(32.dp).dsInteractive(DsSpecs.quiet(), state.interaction, RoundedCornerShape(Ds.radii.md)),
                contentAlignment = Alignment.Center,
            ) { DsText(icon, style = Ds.type.title, color = Ds.colors.text) }
        }
    }
    Box(modifier) { if (tooltip) DsTooltip(label) { body() } else body() }
}

/** A labelled field: wires label, description and error to the single control inside through the SDK `Field`. */
@Composable
fun DsField(
    label: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    error: String? = null,
    invalid: Boolean? = if (error != null) true else null,
    inline: Boolean = false,
    control: @Composable FieldScope.() -> Unit,
) {
    Field(modifier.fillMaxWidth(), invalid = invalid) {
        val labelPart: @Composable () -> Unit = {
            FieldLabel(text = label) { DsText(label, style = Ds.type.label) }
        }
        // Field stacks its children: lay them out in one Column.
        Column(verticalArrangement = Arrangement.spacedBy(Ds.spacing.xs)) {
            if (inline) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Ds.spacing.md)) {
                    Box(Modifier.weight(1f)) { labelPart() }
                    control()
                }
            } else {
                labelPart()
                control()
            }
            if (description != null) {
                FieldDescription(text = description) { DsText(description, style = Ds.type.caption, color = Ds.colors.textMuted) }
            }
            if (error != null) {
                FieldError(message = error) { DsText(error, style = Ds.type.caption, color = Ds.colors.danger) }
            }
        }
    }
}

// region link-switch-design
/** On/off switch. Name it with an enclosing [DsField]. */
@Composable
fun DsSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, disabled: Boolean = false) {
    Switch(
        modifier = modifier,
        checked = checked,
        onCheckedChange = { value, _ -> onCheckedChange(value) },
        disabled = disabled,
    ) { state ->
        val track = InteractionSpec(
            base = if (state.checked) Ds.colors.accent else Ds.colors.border,
            hover = Ds.colors.hover,
            pressed = Ds.colors.pressed,
            selected = Ds.colors.accent,
            focusRing = Ds.colors.focusRing,
        )
        Box(
            Modifier.size(40.dp, 22.dp).dsInteractive(track, state.interaction, RoundedCornerShape(Ds.radii.pill), selected = state.checked),
        ) {
            SwitchThumb(Modifier.offset(x = if (state.checked) 20.dp else 2.dp, y = 2.dp)) {
                Box(Modifier.size(18.dp).background(Color.White, RoundedCornerShape(Ds.radii.pill)))
            }
        }
    }
}
// endregion link-switch-design

/** Tri-state checkbox. Name it with an enclosing [DsField] or the SDK `Label`. */
@Composable
fun DsCheckbox(
    checked: CheckedState,
    onCheckedChange: (CheckedState) -> Unit,
    modifier: Modifier = Modifier,
    disabled: Boolean = false,
) {
    Checkbox(
        modifier = modifier,
        checked = checked,
        onCheckedChange = { value, _ -> onCheckedChange(value) },
        disabled = disabled,
    ) { state ->
        val on = state.checked != CheckedState.Unchecked
        val spec = InteractionSpec(
            base = if (on) Ds.colors.accent else Ds.colors.surface,
            hover = Ds.colors.hover,
            pressed = Ds.colors.pressed,
            selected = Ds.colors.accent,
            focusRing = Ds.colors.focusRing,
        )
        Box(
            Modifier
                .size(18.dp)
                .dsInteractive(spec, state.interaction, RoundedCornerShape(Ds.radii.sm), selected = on)
                .border(1.dp, if (on) Ds.colors.accent else Ds.colors.border, RoundedCornerShape(Ds.radii.sm)),
            contentAlignment = Alignment.Center,
        ) {
            CheckboxIndicator { s ->
                DsText(if (s.checked == CheckedState.Indeterminate) "–" else "✓", style = Ds.type.label, color = Ds.colors.onAccent)
            }
        }
    }
}

/** Single-thumb slider. */
@Composable
fun DsSlider(
    value: Double,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    min: Double = 0.0,
    max: Double = 100.0,
    step: Double = 1.0,
    disabled: Boolean = false,
) {
    Slider(
        modifier = modifier.fillMaxWidth(),
        value = value,
        onValueChange = { v, _ -> onValueChange(v) },
        min = min,
        max = max,
        step = step,
        disabled = disabled,
    ) {
        SliderControl(Modifier.fillMaxWidth().height(24.dp)) {
          Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(6.dp).background(Ds.colors.border, RoundedCornerShape(Ds.radii.pill)))
            SliderTrack(Modifier.fillMaxWidth()) {
                SliderIndicator(Modifier.height(6.dp).background(Ds.colors.accent, RoundedCornerShape(Ds.radii.pill)))
                SliderThumb { thumb ->
                    Box(
                        Modifier
                            .size(18.dp)
                            .dsInteractive(
                                InteractionSpec(Ds.colors.surface, Ds.colors.hover, Ds.colors.pressed, Ds.colors.surface, Ds.colors.focusRing),
                                thumb.interaction,
                                RoundedCornerShape(Ds.radii.pill),
                            )
                            .border(2.dp, Ds.colors.accent, RoundedCornerShape(Ds.radii.pill)),
                    )
                }
            }
          }
        }
    }
}

private val InputShape = RoundedCornerShape(8.dp)

/** Text input: SDK `Input` supplies text state, field wiring and `focusVisible`; the box is the design system's. */
@Composable
fun DsInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    disabled: Boolean = false,
    onSubmit: (() -> Unit)? = null,
) {
    Input(
        modifier = modifier,
        value = value,
        onValueChange = { v, _ -> onValueChange(v) },
        disabled = disabled,
        onSubmit = onSubmit?.let { submit -> { _: String -> submit() } },
        textStyle = Ds.type.body.copy(color = Ds.colors.text),
        cursorBrush = SolidColor(Ds.colors.text),
        decorationBox = { inner, state ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .dsInteractive(DsSpecs.surface(), state.interaction, InputShape)
                    .border(1.dp, if (state.invalid) Ds.colors.danger else Ds.colors.border, InputShape)
                    .padding(horizontal = Ds.spacing.md, vertical = 7.dp),
            ) {
                if (!state.filled && placeholder.isNotEmpty()) DsText(placeholder, color = Ds.colors.textMuted)
                inner()
            }
        },
    )
}

/** Multi-line text input. */
@Composable
fun DsTextarea(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, rows: Int = 3) {
    Input(
        modifier = modifier,
        value = value,
        onValueChange = { v, _ -> onValueChange(v) },
        multiline = true,
        rows = rows,
        textStyle = Ds.type.body.copy(color = Ds.colors.text),
        cursorBrush = SolidColor(Ds.colors.text),
        decorationBox = { inner, state ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .dsInteractive(DsSpecs.surface(), state.interaction, InputShape)
                    .border(1.dp, Ds.colors.border, InputShape)
                    .padding(horizontal = Ds.spacing.md, vertical = 7.dp),
            ) { inner() }
        },
    )
}

/** Numeric input with step buttons. */
@Composable
fun DsNumberInput(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    modifier: Modifier = Modifier,
    min: Double? = null,
    max: Double? = null,
    step: Double = 1.0,
) {
    NumberInput(
        modifier = modifier,
        value = Controlled(value),
        onValueChange = { v, _ -> onValueChange(v) },
        min = min,
        max = max,
        step = step,
    ) {
        NumberInputGroup(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                NumberInputDecrement(Modifier.semantics { contentDescription = "Decrease" }) { s ->
                    Box(
                        Modifier.size(30.dp).dsInteractive(DsSpecs.quiet(), s.interaction, InputShape),
                        contentAlignment = Alignment.Center,
                    ) { DsText("−", style = Ds.type.title) }
                }
                NumberInputControl(
                    Modifier.width(72.dp),
                    textStyle = Ds.type.body.copy(color = Ds.colors.text),
                    cursorBrush = SolidColor(Ds.colors.text),
                    decorationBox = { inner, _ ->
                        Box(
                            Modifier.fillMaxWidth().border(1.dp, Ds.colors.border, InputShape).padding(horizontal = Ds.spacing.sm, vertical = 6.dp),
                        ) { inner() }
                    },
                )
                NumberInputIncrement(Modifier.semantics { contentDescription = "Increase" }) { s ->
                    Box(
                        Modifier.size(30.dp).dsInteractive(DsSpecs.quiet(), s.interaction, InputShape),
                        contentAlignment = Alignment.Center,
                    ) { DsText("+", style = Ds.type.title) }
                }
            }
        }
    }
}

/** Segmented ISO date input (month/day/year). */
@Composable
fun DsDateInput(value: String?, onValueChange: (String?) -> Unit, modifier: Modifier = Modifier) {
    DateInput(
        modifier = modifier,
        value = Controlled(value?.let { IsoDate.parse(it) }),
        onValueChange = { v, _ -> onValueChange(v?.toString()) },
    ) { info ->
        Row(
            Modifier.border(1.dp, if (info.invalid) Ds.colors.danger else Ds.colors.border, InputShape).padding(horizontal = Ds.spacing.sm, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            info.segments.forEachIndexed { index, segment ->
                if (segment.editable) {
                    DateInputSegment(index) { s ->
                        DsText(
                            s.segment.text,
                            Modifier.dsInteractive(DsSpecs.quiet(), s.interaction, RoundedCornerShape(Ds.radii.sm)).padding(horizontal = 2.dp),
                            color = if (s.empty) Ds.colors.textMuted else Ds.colors.text,
                        )
                    }
                } else {
                    DsText(segment.text, color = Ds.colors.textMuted)
                }
            }
        }
    }
}

/** Determinate progress bar with a visible percentage. */
@Composable
fun DsProgress(value: Double, label: String, modifier: Modifier = Modifier) {
    Progress(value, modifier.fillMaxWidth()) { info ->
        Column(verticalArrangement = Arrangement.spacedBy(Ds.spacing.xs)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ProgressLabel { DsText(label, style = Ds.type.caption, color = Ds.colors.textMuted) }
                ProgressValue { DsText(info.text, style = Ds.type.caption, color = Ds.colors.textMuted) }
            }
            ProgressTrack(Modifier.fillMaxWidth().height(6.dp).background(Ds.colors.border, RoundedCornerShape(Ds.radii.pill))) { p ->
                ProgressIndicator(
                    Modifier.fillMaxHeight().fillMaxWidth(((p.percent ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f))
                        .background(Ds.colors.accent, RoundedCornerShape(Ds.radii.pill)),
                )
            }
        }
    }
}

/** A hairline divider. */
@Composable
fun DsDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Ds.colors.border))
}

/** A small rounded chip. */
@Composable
fun DsChip(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier.background(Ds.colors.accentSoft, RoundedCornerShape(Ds.radii.pill)).padding(horizontal = Ds.spacing.sm, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Ds.spacing.xs),
    ) {
        DsText(text, style = Ds.type.caption, color = Ds.colors.text)
        trailing?.invoke()
    }
}

/** A raised card surface. */
@Composable
fun DsCard(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable () -> Unit) {
    Box(
        modifier
            .background(Ds.colors.surface, RoundedCornerShape(Ds.radii.lg))
            .border(1.dp, Ds.colors.border, RoundedCornerShape(Ds.radii.lg))
            .padding(padding),
    ) { content() }
}
