package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A group control of an app's own, built from the public field helpers as `RadioGroup` is. */
@Composable
private fun Stars(
    enabled: Boolean = true,
    required: Boolean = false,
    onName: (group: String?, item: String?) -> Unit = { _, _ -> },
) {
    val focus = remember { FocusRequester() }
    val outside = fieldLabelText()
    Box(
        Modifier
            .uiSlot("stars")
            .fieldGroupControl(disabled = !enabled, required = required, onPress = { focus.requestFocus() }),
    ) {
        ClaimField {
            onName(outside, fieldLabelText())
            Box(Modifier.uiSlot("star").fieldControl().focusRequester(focus).focusable().size(20.dp))
        }
    }
}

@OptIn(ExperimentalTestApi::class)
class OwnGroupControlTest {
    @Test
    fun theFieldNamesTheGroupAndNotItsItems() = runComposeUiTest {
        var groupName: String? = null
        var itemName: String? = "unset"
        var state: FieldState? = null
        setContent {
            Field(invalid = true) { current ->
                state = current
                Column {
                    FieldLabel(text = "Quality") { BasicText("Quality") }
                    Stars(required = true, onName = { group, item -> groupName = group; itemName = item })
                    FieldDescription(text = "One to five")
                    FieldError(message = "Pick one") { BasicText("Pick one") }
                }
            }
        }
        waitForIdle()
        assertEquals(listOf("Quality", "One to five"), slot("stars").prop(SemanticsProperties.ContentDescription))
        assertEquals("Pick one", slot("stars").prop(SemanticsProperties.Error))
        assertNull(slot("star").prop(SemanticsProperties.ContentDescription))
        assertNull(slot("star").prop(SemanticsProperties.Error))
        assertEquals("Quality", groupName)
        assertNull(itemName)
        assertEquals(true, state?.required)
        assertEquals(false, state?.focused)
        slot("star").focus()
        waitForIdle()
        assertEquals(true, state?.focused)
    }

    @Test
    fun pressingTheLabelRunsOnPressUnlessDisabled() = runComposeUiTest {
        var enabled by mutableStateOf(false)
        setContent {
            Field {
                Column {
                    FieldLabel(Modifier.size(80.dp, 20.dp), text = "Quality") { BasicText("Quality") }
                    Stars(enabled = enabled)
                }
            }
        }
        slot("field-label").performMouseInput { click() }
        waitForIdle()
        assertFalse(slot("star").hasFocus())
        enabled = true
        waitForIdle()
        slot("field-label").performMouseInput { click() }
        waitForIdle()
        assertTrue(slot("star").hasFocus())
    }
}
