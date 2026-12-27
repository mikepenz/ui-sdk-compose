package com.mikepenz.uisdk.sample.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.interaction.InteractionState

/**
 * The style hook of the design system: how an element looks for each interaction state. It is *only* data; the SDK
 * part states (`InteractionState`, `selected`, `disabled`) decide which entry applies.
 */
data class InteractionSpec(
    val base: Color,
    val hover: Color,
    val pressed: Color,
    val selected: Color,
    val focusRing: Color,
    val ringWidth: Dp = 2.dp,
    val disabledAlpha: Float = 0.45f,
)

/** The visual state name [dsInteractive] resolved, exposed in semantics so tests can assert the contract. */
val DsVisualStateKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("DsVisualState")

/** Writes [DsVisualStateKey]. */
var SemanticsPropertyReceiver.dsVisualState: String by DsVisualStateKey

/** `"dark"` or `"light"`: the theme a root surface was painted with. */
val DsThemeKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("DsTheme")

/** Writes [DsThemeKey]. */
var SemanticsPropertyReceiver.dsTheme: String by DsThemeKey

/** The painted background colour (ARGB), exposed in semantics so tests can assert that tokens changed. */
val DsPaintKey: SemanticsPropertyKey<Long> = SemanticsPropertyKey("DsPaint")

/** Writes [DsPaintKey]. */
var SemanticsPropertyReceiver.dsPaint: Long by DsPaintKey

/** The state name for [state] with the precedence disabled > pressed > hovered > selected > rest. */
fun visualState(state: InteractionState, selected: Boolean = state.selected): String = when {
    state.disabled -> "disabled"
    state.pressed -> "pressed"
    state.hovered -> "hovered"
    selected -> "selected"
    else -> "rest"
}

/** The background [spec] paints for [state]. */
fun InteractionSpec.colorFor(state: InteractionState, selected: Boolean = state.selected): Color = when (visualState(state, selected)) {
    "pressed" -> pressed.compositeOver(base)
    "hovered" -> hover.compositeOver(if (selected) this.selected else base)
    "selected" -> this.selected
    else -> base
}

/**
 * Styles an element from its SDK [InteractionState]: background by hover/press/selected, a focus ring while
 * `focusVisible` (keyboard focus only), reduced opacity when disabled. This is the whole contract the design system
 * needs from the SDK; the SDK itself never draws.
 */
@Composable
fun Modifier.dsInteractive(
    spec: InteractionSpec,
    state: InteractionState,
    shape: Shape,
    selected: Boolean = state.selected,
): Modifier {
    val paint = spec.colorFor(state, selected)
    val ring = if (state.focusVisible && !state.disabled) Modifier.border(spec.ringWidth, spec.focusRing, shape) else Modifier
    return this
        .semantics {
            dsVisualState = visualState(state, selected) + if (state.focusVisible) "+ring" else ""
            dsPaint = paint.toArgbLong()
        }
        .alpha(if (state.disabled) spec.disabledAlpha else 1f)
        .clip(shape)
        .background(paint, shape)
        .then(ring)
}

internal fun Color.toArgbLong(): Long {
    val a = (alpha * 255f + 0.5f).toInt()
    val r = (red * 255f + 0.5f).toInt()
    val g = (green * 255f + 0.5f).toInt()
    val b = (blue * 255f + 0.5f).toInt()
    return (a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
}

/** Ready-made specs for the common surfaces, built from the tokens. */
object DsSpecs {
    /** Filled accent button. */
    @Composable
    fun primary(): InteractionSpec = Ds.colors.let {
        InteractionSpec(it.accent, Color.White.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.25f), it.accent, it.focusRing)
    }

    /** Quiet button / row. */
    @Composable
    fun quiet(): InteractionSpec = Ds.colors.let { InteractionSpec(Color.Transparent, it.hover, it.pressed, it.selected, it.focusRing) }

    /** Bordered field/option surface. */
    @Composable
    fun surface(): InteractionSpec = Ds.colors.let { InteractionSpec(it.surface, it.hover, it.pressed, it.selected, it.focusRing) }

    /** Destructive button. */
    @Composable
    fun danger(): InteractionSpec = Ds.colors.let {
        InteractionSpec(it.danger, Color.White.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.25f), it.danger, it.focusRing)
    }
}

/**
 * Styles an option of a list popup (select, combobox, command): the SDK reports `highlighted` (a virtual focus that
 * never moves real focus) and `selected`; both are mapped onto the same style hook as hover/selected.
 */
@Composable
fun Modifier.dsOption(
    highlighted: Boolean,
    selected: Boolean = false,
    disabled: Boolean = false,
    shape: Shape = RoundedCornerShape(Ds.radii.sm),
): Modifier = dsInteractive(DsSpecs.quiet(), InteractionState(hovered = highlighted, disabled = disabled), shape, selected)
