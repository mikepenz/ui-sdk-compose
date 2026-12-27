package com.mikepenz.uisdk.components.switch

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
class SwitchPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<Boolean, SwitchReason>>()
    private var held: SwitchApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) { assertReplaceable("switch", "switch-thumb") }
    }

    @Test
    fun anOwnSwitchAndThumbAreTheSameInstance() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        slot("switch").performMouseInput { click() }
        slot("switch").focus()
        press(Key.Spacebar)
        assertEquals(listOf(true to SwitchReason.Press, false to SwitchReason.Press), heard)
        runOnIdle { val _ = held?.setChecked(true) }
        assertEquals(true to SwitchReason.Imperative, heard.last())
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Switch(
            modifier = parts.modifier("switch"),
            onCheckedChange = { checked, details -> heard += checked to details.reason },
            render = parts.render("switch"),
        ) {
            SwitchThumb(parts.modifier("switch-thumb"), render = parts.render("switch-thumb")) { thumb ->
                held = api
                BasicText(if (thumb.checked) "on" else "off")
            }
        }
    }
}
