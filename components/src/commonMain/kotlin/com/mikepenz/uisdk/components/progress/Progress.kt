package com.mikepenz.uisdk.components.progress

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
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.core.number.NumberFormatOptions
import com.mikepenz.uisdk.core.number.NumberStyle
import com.mikepenz.uisdk.core.number.NumberSymbols
import com.mikepenz.uisdk.core.number.ProgressState
import com.mikepenz.uisdk.core.number.ProgressStatus
import com.mikepenz.uisdk.core.number.formatNumber

/**
 * State of every [Progress] part: [value] (`null` = indeterminate), [percent] (0..100), [status] and [text], the value
 * as `format`/`formatValue` show it (empty while indeterminate). `getValueLabel` only changes what is read out.
 */
public data class ProgressRootState(
    val value: Double?,
    val percent: Double?,
    val status: ProgressStatus,
    val text: String,
    val min: Double,
    val max: Double,
    /** The `text` of the label part, set on the state that part gets. */
    val label: String? = null,
) {
    /** `value` is `null`. */
    val indeterminate: Boolean get() = value == null
}

/** Context passed to a `getValueLabel` function: [formatted] value and [percent] along with the bounds. */
public data class ValueLabelContext(val formatted: String, val percent: Double?, val min: Double, val max: Double)

/** Parts of a [Progress]. */
@UiPartScope
public class ProgressScope internal constructor(private val info: ProgressRootState, private val name: MutableState<String?>) {
    /**
     * `ProgressLabel`: the visible name; [text] also names the bar for assistive technology. [render] draws the element
     * of the part instead ([PartRender]), as on every part of a progress bar.
     */
    @Composable
    public fun ProgressLabel(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<ProgressRootState>? = null,
        content: @Composable (ProgressRootState) -> Unit = { PartText(it.label) },
    ) {
        if (text != null) {
            DisposableEffect(name, text) {
                name.value = text
                onDispose { name.value = null }
            }
        }
        val state = info.copy(label = text)
        PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("progress-label"), content = { content(state) })
    }

    /** `ProgressValue`: the formatted value; hidden from assistive technology, which reads the value from the root. */
    @Composable
    public fun ProgressValue(
        modifier: Modifier = Modifier,
        render: PartRender<ProgressRootState>? = null,
        content: @Composable (ProgressRootState) -> Unit,
    ) {
        PartElement(
            render,
            info,
            library = modifier,
            wiring = Modifier.uiSlot("progress-value").semantics(mergeDescendants = true) {}.hideSubtreeFromAccessibility(),
            content = { content(info) },
        )
    }

    /** `ProgressTrack`: the rail. Give it a width; the indicator fills a fraction of it. */
    @Composable
    public fun ProgressTrack(
        modifier: Modifier = Modifier,
        render: PartRender<ProgressRootState>? = null,
        content: @Composable (ProgressRootState) -> Unit,
    ) {
        PartElement(render, info, library = modifier, wiring = Modifier.uiSlot("progress-track"), content = { content(info) })
    }

    /** `ProgressIndicator`: fills `percent` of the track's width (unsized while indeterminate). */
    @Composable
    public fun ProgressIndicator(
        modifier: Modifier = Modifier,
        render: PartRender<ProgressRootState>? = null,
        content: @Composable (ProgressRootState) -> Unit = {},
    ) {
        val width = info.percent?.let { Modifier.fillMaxWidth((it / 100.0).toFloat()) } ?: Modifier
        PartElement(
            render,
            info,
            library = modifier.then(width),
            wiring = Modifier.uiSlot("progress-indicator"),
            content = { content(info) },
        )
    }
}

/**
 * ui-sdk `Progress` (`progressbar`): [value] `null` is indeterminate; the value is clamped to [min]..[max]. There is
 * no change callback. The value shows as [formatValue] (ui-sdk's function form of `format`, which wins), [format] or
 * the percentage has it; a percent [format] shows the position in the range (`40%`), any other style the value itself.
 * [getValueLabel] is what a screen reader reads instead, like "3 of 12 files"; [ProgressRootState.text] stays as formatted.
 *
 * The bar is named by `ProgressLabel(text = ...)`, a surrounding `Field`/`Label`, or the [labelTarget] of a `Label`.
 * [render] draws the element of the bar instead ([PartRender]).
 */
@Composable
public fun Progress(
    value: Double?,
    modifier: Modifier = Modifier,
    min: Double = 0.0,
    max: Double = 100.0,
    format: NumberFormatOptions? = null,
    symbols: NumberSymbols = NumberSymbols.Default,
    getValueLabel: ((value: Double?, context: ValueLabelContext) -> String)? = null,
    formatValue: ((Double) -> String)? = null,
    render: PartRender<ProgressRootState>? = null,
    content: @Composable ProgressScope.(ProgressRootState) -> Unit,
) {
    val model = remember(value, min, max) { ProgressState(value, min, max) }
    val info = remember(model, format, symbols, formatValue) { model.toInfo(format, symbols, formatValue) }
    val spoken = getValueLabel?.invoke(info.value, ValueLabelContext(info.text, info.percent, min, max)) ?: info.text
    val name = remember { mutableStateOf<String?>(null) }
    val scope = remember(info, name) { ProgressScope(info, name) }
    PartElement(
        render,
        info,
        library = modifier,
        wiring = Modifier
            .uiSlot("progress")
            .semantics { name.value?.let { contentDescription = it } }
            .fieldControl()
            .semantics {
                progressBarRangeInfo = model.clampedValue?.let {
                    ProgressBarRangeInfo(it.toFloat(), min.toFloat()..max.toFloat())
                } ?: ProgressBarRangeInfo.Indeterminate
                if (spoken.isNotEmpty()) stateDescription = spoken
            },
        content = { scope.content(info) },
    )
}

/**
 * The value as text, empty while indeterminate. A percent [format] shows the position of the value between min and max,
 * any other the value itself; without a [format] it is the percentage.
 */
internal fun ProgressState.formatted(format: NumberFormatOptions?, symbols: NumberSymbols): String {
    val value = clampedValue ?: return ""
    if (format == null) return valueText(symbols)
    val shown = if (format.style == NumberStyle.Percent) (value - min) / (max - min) else value
    return formatNumber(shown, symbols, format)
}

internal fun ProgressState.toInfo(
    format: NumberFormatOptions?,
    symbols: NumberSymbols,
    formatValue: ((Double) -> String)?,
): ProgressRootState {
    val text = if (formatValue != null) clampedValue?.let(formatValue).orEmpty() else formatted(format, symbols)
    return ProgressRootState(clampedValue, percent, status, text, min, max)
}
