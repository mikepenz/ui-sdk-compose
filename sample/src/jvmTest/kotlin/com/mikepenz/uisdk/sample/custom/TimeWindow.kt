package com.mikepenz.uisdk.sample.custom

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.primitive.PartFocus
import com.mikepenz.uisdk.components.primitive.PartKeys
import com.mikepenz.uisdk.components.primitive.PartReading
import com.mikepenz.uisdk.components.primitive.PrimitiveBuilder
import com.mikepenz.uisdk.components.primitive.UiPrimitive
import com.mikepenz.uisdk.components.primitive.uiPart
import com.mikepenz.uisdk.components.primitive.uiPartDeclared
import com.mikepenz.uisdk.compose.number.rememberSlider
import com.mikepenz.uisdk.compose.number.sliderControl
import com.mikepenz.uisdk.compose.number.sliderThumb
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.number.NumberRange

// A consumer's own two-thumb slider: the slider behavior drives the thumbs, the definition names and checks them.

object TimeWindowParts {
    private val builder = PrimitiveBuilder("time-window")
    val root = builder.part(role = UiRole.Group, labelRequired = true)
    val thumb = builder.part(
        "thumb",
        role = UiRole.Slider,
        focus = PartFocus.TabStopEach,
        keys = PartKeys.Handled(
            setOf(
                NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowLeft, NavKey.ArrowRight,
                NavKey.PageUp, NavKey.PageDown, NavKey.Home, NavKey.End,
            ),
        ),
        reads = PartReading.Range,
        repeated = true,
        labelRequired = true,
    )
    val definition = builder.build()
}

/** An opening and a closing hour; [labels] name the two thumbs. */
@Composable
fun TimeWindow(
    label: String,
    labels: List<String>,
    modifier: Modifier = Modifier,
    disabled: Boolean = false,
) {
    UiPrimitive(TimeWindowParts.definition) {
        val slider = rememberSlider(
            defaultValues = listOf(8.0, 18.0),
            range = NumberRange(0.0, 24.0),
            disabled = disabled,
            formatValue = { "${it.toInt()}:00" },
        )
        Box(
            modifier
                .uiPart(TimeWindowParts.root, disabled = disabled, label = label)
                .width(240.dp)
                .height(24.dp)
                .sliderControl(slider),
        ) {
            for ((index, name) in labels.withIndex()) {
                Box(
                    Modifier
                        .offset(x = (slider.fraction(index) * 220).dp)
                        .size(20.dp)
                        .sliderThumb(slider, index)
                        .uiPartDeclared(TimeWindowParts.thumb, key = index, label = name),
                )
            }
        }
    }
}
