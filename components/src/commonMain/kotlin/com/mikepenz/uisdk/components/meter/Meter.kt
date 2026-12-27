package com.mikepenz.uisdk.components.meter

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.PartText
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.progress.ValueLabelContext
import com.mikepenz.uisdk.components.progress.formatted
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.core.number.NumberFormatOptions
import com.mikepenz.uisdk.core.number.NumberSymbols
import com.mikepenz.uisdk.core.number.ProgressState

/**
 * State of every [Meter] part: the clamped [value] in [min]..[max], its [percent] (0..100) and [text], the value as
 * `format`/`formatValue` show it. `getValueLabel` only changes what is read out.
 */
public data class MeterState(
    val value: Double,
    val percent: Double,
    val text: String,
    val min: Double,
    val max: Double,
    /** The `text` of the label part, set on the state that part gets. */
    val label: String? = null,
)

/** Parts of a [Meter]. */
@UiPartScope
public class MeterScope internal constructor(private val info: MeterState, private val name: MutableState<String?>) {
    /**
     * `MeterLabel`: the visible name; [text] also names the meter for assistive technology. [render] draws the element
     * of the part instead ([PartRender]), as on every part of a meter.
     */
    @Composable
    public fun MeterLabel(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<MeterState>? = null,
        content: @Composable (MeterState) -> Unit = { PartText(it.label) },
    ) {
        if (text != null) {
            DisposableEffect(name, text) {
                name.value = text
                onDispose { name.value = null }
            }
        }
        val state = info.copy(label = text)
        PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("meter-label"), content = { content(state) })
    }

    /** `MeterValue`: the formatted value; hidden from assistive technology, which reads it from the root. */
    @Composable
    public fun MeterValue(
        modifier: Modifier = Modifier,
        render: PartRender<MeterState>? = null,
        content: @Composable (MeterState) -> Unit,
    ) {
        PartElement(
            render,
            info,
            library = modifier,
            wiring = Modifier.uiSlot("meter-value").semantics(mergeDescendants = true) {}.hideSubtreeFromAccessibility(),
            content = { content(info) },
        )
    }

    /** `MeterTrack`: the rail; give it a width. */
    @Composable
    public fun MeterTrack(
        modifier: Modifier = Modifier,
        render: PartRender<MeterState>? = null,
        content: @Composable (MeterState) -> Unit,
    ) {
        PartElement(render, info, library = modifier, wiring = Modifier.uiSlot("meter-track"), content = { content(info) })
    }

    /** `MeterIndicator`: fills `percent` of the track's width (the `--meter-value` of ui-sdk). */
    @Composable
    public fun MeterIndicator(
        modifier: Modifier = Modifier,
        render: PartRender<MeterState>? = null,
        content: @Composable (MeterState) -> Unit = {},
    ) {
        PartElement(
            render,
            info,
            library = modifier.fillMaxWidth((info.percent / 100.0).toFloat()),
            wiring = Modifier.uiSlot("meter-indicator"),
            content = { content(info) },
        )
    }
}

/**
 * ui-sdk `Meter` (`meter` role): a non-interactive scalar [value] within [min]..[max] (clamped). [format] shapes the
 * text; the default is the percentage. A percent [format] shows the position in the range, any other style the value
 * itself. [formatValue] is ui-sdk's function form of `format` and wins over it. [getValueLabel] is what a screen reader
 * reads instead; [MeterState.text] stays as formatted.
 *
 * The meter is named by `MeterLabel(text = ...)`, a surrounding `Field`/`Label`, or the [labelTarget] of a `Label`.
 * [render] draws the element of the meter instead ([PartRender]).
 */
@Composable
public fun Meter(
    value: Double,
    modifier: Modifier = Modifier,
    min: Double = 0.0,
    max: Double = 100.0,
    format: NumberFormatOptions? = null,
    symbols: NumberSymbols = NumberSymbols.Default,
    getValueLabel: ((value: Double, context: ValueLabelContext) -> String)? = null,
    formatValue: ((Double) -> String)? = null,
    render: PartRender<MeterState>? = null,
    content: @Composable MeterScope.(MeterState) -> Unit,
) {
    val info = remember(value, min, max, format, symbols, formatValue) {
        val model = ProgressState(value, min, max)
        val clamped = model.clampedValue ?: min
        val text = formatValue?.invoke(clamped) ?: model.formatted(format, symbols)
        MeterState(clamped, model.percent ?: 0.0, text, min, max)
    }
    val spoken = getValueLabel?.invoke(info.value, ValueLabelContext(info.text, info.percent, min, max)) ?: info.text
    val name = remember { mutableStateOf<String?>(null) }
    val scope = remember(info, name) { MeterScope(info, name) }
    PartElement(
        render,
        info,
        library = modifier,
        wiring = Modifier
            .uiSlot("meter")
            .semantics { name.value?.let { contentDescription = it } }
            .fieldControl()
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(info.value.toFloat(), min.toFloat()..max.toFloat())
                stateDescription = spoken
            },
        content = { scope.content(info) },
    )
}
