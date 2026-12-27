package com.mikepenz.uisdk.components.button

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ButtonPartsTest {
    private val parts = ReplacedParts()
    private var presses = 0

    @Test
    fun theButtonTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) { assertReplaceable("button") }
    }

    @Test
    fun anOwnElementIsPressedByPointerAndKeys() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        slot("button").performMouseInput { click() }
        slot("button").focus()
        press(Key.Enter)
        press(Key.Spacebar)
        assertEquals(3, presses)
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Button(onClick = { presses++ }, modifier = parts.modifier("button"), render = parts.render("button")) { BasicText("Go") }
    }
}
