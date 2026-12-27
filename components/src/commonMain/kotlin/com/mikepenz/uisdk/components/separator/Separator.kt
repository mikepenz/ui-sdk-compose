package com.mikepenz.uisdk.components.separator

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings

/** State of a [Separator]. */
public data class SeparatorState(val orientation: Orientation, val decorative: Boolean)

/**
 * ui-sdk `Separator`: a divider, not focusable. A [decorative] separator is hidden from assistive technology (ARIA
 * `role="none"`); otherwise its [orientation] is exposed as the state description. [render] draws the element instead
 * ([PartRender]).
 */
@Composable
public fun Separator(
    modifier: Modifier = Modifier,
    orientation: Orientation = Orientation.Horizontal,
    decorative: Boolean = false,
    render: PartRender<SeparatorState>? = null,
    content: @Composable (SeparatorState) -> Unit = {},
) {
    val strings = LocalScreenReaderStrings.current
    val semanticsModifier = if (decorative) {
        Modifier.clearAndSetSemantics { uiSlot = "separator" }
    } else {
        Modifier.uiSlot("separator").semantics {
            stateDescription = if (orientation == Orientation.Horizontal) strings.horizontal else strings.vertical
        }
    }
    val state = SeparatorState(orientation, decorative)
    PartElement(render, state, library = modifier, wiring = semanticsModifier, content = { content(state) })
}
