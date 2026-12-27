package com.mikepenz.uisdk.components.separator

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class SeparatorTest {
    @Test
    fun exposesOrientation() = runComposeUiTest {
        setContent { Separator(orientation = Orientation.Vertical) }
        assertEquals("vertical", slot("separator").stateText())
    }

    @Test
    fun decorativeSeparatorHasNoSemanticsBeyondTheSlot() = runComposeUiTest {
        setContent { Separator(decorative = true) }
        assertNull(slot("separator").prop(SemanticsProperties.StateDescription))
    }

    @Test
    fun isNotFocusable() = runComposeUiTest {
        setContent { Separator() }
        assertNull(slot("separator").prop(SemanticsProperties.Focused))
    }
}
