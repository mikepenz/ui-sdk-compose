package com.mikepenz.uisdk.sample.custom

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.primitive.PartFocus
import com.mikepenz.uisdk.components.primitive.PartKeys
import com.mikepenz.uisdk.components.primitive.PartPress
import com.mikepenz.uisdk.components.primitive.PartReading
import com.mikepenz.uisdk.components.primitive.PartValue
import com.mikepenz.uisdk.components.primitive.PrimitiveBuilder
import com.mikepenz.uisdk.components.primitive.UiPrimitive
import com.mikepenz.uisdk.components.primitive.uiPart
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavKey
import kotlin.math.roundToInt

// A consumer's own stepper, written with public API only: one Tab stop, two buttons that repeat while held, and an
// optional wrap from one end of the range to the other.

// region link-stepper-definition
object ValueStepperParts {
    private val builder = PrimitiveBuilder("value-stepper")
    val root = builder.part(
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
    val value = builder.part("value", agent = AgentPartRole.Skip)
    val decrement = builder.part(
        "decrement", role = UiRole.Button, focus = PartFocus.Owner(root), press = PartPress.Repeat(), labelRequired = true,
    )
    val increment = builder.part(
        "increment", role = UiRole.Button, focus = PartFocus.Owner(root), press = PartPress.Repeat(), labelRequired = true,
    )
    val definition = builder.build()
}
// endregion link-stepper-definition

enum class ValueStepperReason { IncrementPress, DecrementPress, Key, Reset, Imperative }

/** With [wrap], a step past one end of the grid of [step] in [range] lands on the other. */
@Composable
fun ValueStepper(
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
    wrap: Boolean = false,
    disabled: Boolean = false,
    valueText: ((Int) -> String)? = null,
    decreaseContent: @Composable () -> Unit,
    increaseContent: @Composable () -> Unit,
    content: @Composable (text: String) -> Unit,
) {
    UiPrimitive(ValueStepperParts.definition) {
        val state = rememberControllable(value, defaultValue, onValueChange)
        val off = fieldDisabled(disabled)
        val current = state.value.coerceIn(range)
        val text = valueText?.invoke(current) ?: current.toString()
        val last = range.first + (range.last - range.first) / step * step
        val forward = if (isRtl()) NavKey.ArrowLeft else NavKey.ArrowRight
        val back = if (isRtl()) NavKey.ArrowRight else NavKey.ArrowLeft

        // false: disabled, no change, or refused by the owner (also when controlled)
        fun go(target: Int, reason: ValueStepperReason, source: ChangeSource? = null): Boolean =
            !off && state.change(target.coerceIn(range), reason, source)

        // Read at event time: a held button keeps stepping.
        fun by(delta: Int, reason: ValueStepperReason, source: ChangeSource): Boolean {
            val from = state.value.coerceIn(range)
            val to = from + delta
            val target = when {
                !wrap -> to.coerceAtMost(last)
                to > last -> range.first
                to < range.first -> last
                else -> to
            }
            return go(target, reason, source)
        }

        FormControlEffect(
            values = { listOf<Any>(state.value) },
            disabled = off,
            onReset = {
                val _ = go(defaultValue, ValueStepperReason.Reset)
            },
        )
        // region link-stepper-wiring
        Row(
            modifier
                .fieldControl(disabled = off)
                .uiPart(
                    ValueStepperParts.root,
                    disabled = off,
                    label = label,
                    value = PartValue.Range(
                        current = current.toFloat(),
                        range = range.first.toFloat()..last.toFloat(),
                        text = text,
                        onSet = { go(it.roundToInt(), ValueStepperReason.Imperative) },
                    ),
                    onKey = { event ->
                        val delta = when (event.key) {
                            NavKey.ArrowUp, forward -> step
                            NavKey.ArrowDown, back -> -step
                            NavKey.PageUp -> pageStep
                            NavKey.PageDown -> -pageStep
                            else -> null
                        }
                        when {
                            delta != null -> {
                                val _ = by(delta, ValueStepperReason.Key, ChangeSource.Keyboard)
                            }
                            event.key == NavKey.Home -> {
                                val _ = go(range.first, ValueStepperReason.Key, ChangeSource.Keyboard)
                            }
                            event.key == NavKey.End -> {
                                val _ = go(last, ValueStepperReason.Key, ChangeSource.Keyboard)
                            }
                        }
                        delta != null || event.key == NavKey.Home || event.key == NavKey.End
                    },
                ),
        ) {
        // endregion link-stepper-wiring
            Box(
                Modifier.uiPart(
                    ValueStepperParts.decrement,
                    disabled = !(!off && (wrap || current > range.first)),
                    label = decreaseLabel,
                    onStep = { by(-step, ValueStepperReason.DecrementPress, it) },
                ),
            ) { decreaseContent() }
            Box(Modifier.uiPart(ValueStepperParts.value)) { content(text) }
            Box(
                Modifier.uiPart(
                    ValueStepperParts.increment,
                    disabled = !(!off && (wrap || current < last)),
                    label = increaseLabel,
                    onStep = { by(step, ValueStepperReason.IncrementPress, it) },
                ),
            ) { increaseContent() }
        }
    }
}
