package com.mikepenz.uisdk.components.checkbox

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
import com.mikepenz.uisdk.core.number.CheckedState
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CheckboxPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<CheckedState, CheckboxReason>>()
    private val groupHeard = mutableListOf<Set<String>>()
    private var held: CheckboxApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) { assertReplaceable("checkbox-group", "checkbox", "checkbox-indicator") }
    }

    @Test
    fun ownElementsAreTheSameInstances() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        slot("checkbox").performMouseInput { click() }
        slot("checkbox").focus()
        press(Key.Spacebar)
        assertEquals(listOf(CheckedState.Unchecked to CheckboxReason.Press, CheckedState.Checked to CheckboxReason.Press), heard)
        assertEquals(listOf(emptySet(), setOf("a")), groupHeard)
    }

    @Test
    fun theApiOfTheScopeIsTheOneOfTheCheckbox() = runComposeUiTest {
        parts.own = true
        setContent {
            Checkbox(onCheckedChange = { checked, details -> heard += checked to details.reason }, render = parts.render("checkbox")) {
                CheckboxIndicator(keepMounted = true, render = parts.render("checkbox-indicator")) {
                    held = api
                    BasicText("x")
                }
            }
        }
        runOnIdle { val _ = held?.toggle() }
        assertEquals(listOf(CheckedState.Checked to CheckboxReason.Imperative), heard)
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        CheckboxGroup(
            modifier = parts.modifier("checkbox-group"),
            defaultValue = setOf("a"),
            onValueChange = { value, _ -> groupHeard += value },
            render = parts.render("checkbox-group"),
        ) {
            Checkbox(
                modifier = parts.modifier("checkbox"),
                value = "a",
                onCheckedChange = { checked, details -> heard += checked to details.reason },
                render = parts.render("checkbox"),
            ) {
                CheckboxIndicator(parts.modifier("checkbox-indicator"), keepMounted = true, render = parts.render("checkbox-indicator")) {
                    BasicText("x")
                }
            }
        }
    }
}
