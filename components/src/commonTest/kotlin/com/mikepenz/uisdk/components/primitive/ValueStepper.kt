package com.mikepenz.uisdk.components.primitive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavKey
import kotlin.math.roundToInt

// A component of a consumer's own, written with public API only.

internal class ValueStepperParts(name: String, secret: Boolean = false) {
    private val builder = PrimitiveBuilder(name, secret)
    val root: UiPart = builder.part(
        role = UiRole.Spinner,
        focus = PartFocus.TabStop,
        keys = PartKeys.Handled(
            setOf(
                NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowLeft, NavKey.ArrowRight,
                NavKey.PageUp, NavKey.PageDown, NavKey.Home, NavKey.End,
            ),
        ),
        reads = PartReading.Range,
        labelRequired = true,
    )
    val value: UiPart = builder.part("value", agent = AgentPartRole.Skip)
    val decrement: UiPart = builder.part(
        "decrement", role = UiRole.Button, focus = PartFocus.Owner(root), press = PartPress.Repeat(), labelRequired = true,
    )
    val increment: UiPart = builder.part(
        "increment", role = UiRole.Button, focus = PartFocus.Owner(root), press = PartPress.Repeat(), labelRequired = true,
    )
    val definition: PrimitiveDefinition = builder.build()
}

internal val Stepper = ValueStepperParts("value-stepper")

internal enum class ValueStepperReason { IncrementPress, DecrementPress, Key, Reset, Imperative }

@Composable
internal fun ValueStepper(
    label: String?,
    decreaseLabel: String,
    increaseLabel: String,
    modifier: Modifier = Modifier,
    value: Int? = null,
    defaultValue: Int = 0,
    onValueChange: ((Int, ChangeDetails<ValueStepperReason>) -> Unit)? = null,
    range: IntRange = 0..100,
    step: Int = 1,
    pageStep: Int = step * 10,
    disabled: Boolean = false,
    valueText: ((Int) -> String)? = null,
    parts: ValueStepperParts = Stepper,
    decreaseContent: @Composable () -> Unit,
    increaseContent: @Composable () -> Unit,
    content: @Composable (text: String) -> Unit,
) {
    UiPrimitive(parts.definition) {
        val state = rememberControllable(value, defaultValue, onValueChange)
        val off = fieldDisabled(disabled)
        val current = state.value.coerceIn(range)
        val text = valueText?.invoke(current) ?: current.toString()
        val forward = if (isRtl()) NavKey.ArrowLeft else NavKey.ArrowRight
        val back = if (isRtl()) NavKey.ArrowRight else NavKey.ArrowLeft

        // false: disabled, no change, or refused by the owner (also when controlled)
        fun go(target: Int, reason: ValueStepperReason, source: ChangeSource? = null): Boolean =
            !off && state.change(target.coerceIn(range), reason, source)

        // Read at event time: a held button keeps stepping.
        fun by(delta: Int, reason: ValueStepperReason, source: ChangeSource): Boolean =
            go(state.value.coerceIn(range) + delta, reason, source)

        FormControlEffect(
            values = { listOf<Any>(state.value) },
            disabled = off,
            onReset = {
                val _ = go(defaultValue, ValueStepperReason.Reset)
            },
        )
        Row(
            modifier
                .fieldControl(disabled = off)
                .uiPart(
                    parts.root,
                    disabled = off,
                    label = label,
                    value = PartValue.Range(
                        current = current.toFloat(),
                        range = range.first.toFloat()..range.last.toFloat(),
                        text = text,
                        onSet = { go(it.roundToInt(), ValueStepperReason.Imperative) },
                    ),
                    onKey = { event ->
                        val delta = when (event.key) {
                            NavKey.ArrowUp, forward -> step
                            NavKey.ArrowDown, back -> -step
                            NavKey.PageUp -> pageStep
                            NavKey.PageDown -> -pageStep
                            NavKey.Home -> range.first - state.value
                            NavKey.End -> range.last - state.value
                            else -> null
                        }
                        if (delta != null) {
                            val _ = by(delta, ValueStepperReason.Key, ChangeSource.Keyboard)
                        }
                        delta != null
                    },
                ),
        ) {
            Box(
                Modifier.uiPart(
                    parts.decrement,
                    disabled = !(!off && current > range.first),
                    label = decreaseLabel,
                    onStep = { by(-step, ValueStepperReason.DecrementPress, it) },
                ),
            ) { decreaseContent() }
            Box(Modifier.uiPart(parts.value)) { content(text) }
            Box(
                Modifier.uiPart(
                    parts.increment,
                    disabled = !(!off && current < range.last),
                    label = increaseLabel,
                    onStep = { by(step, ValueStepperReason.IncrementPress, it) },
                ),
            ) { increaseContent() }
        }
    }
}
