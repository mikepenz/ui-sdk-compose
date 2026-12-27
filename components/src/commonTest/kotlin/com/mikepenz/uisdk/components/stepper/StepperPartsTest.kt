package com.mikepenz.uisdk.components.stepper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class StepperPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<String?, StepperReason>>()
    private var held: StepperApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) {
            assertReplaceable(
                "stepper", "stepper-list", "stepper-item", "stepper-trigger", "stepper-indicator", "stepper-separator",
                "stepper-title", "stepper-description", "stepper-panel", "stepper-previous", "stepper-next",
            )
        }
    }

    @Test
    fun ownPartsMoveTheSameStepper() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        slot("stepper-next").performMouseInput { click() }
        slot("stepper-previous").focus()
        press(Key.Enter)
        runOnIdle { val _ = held?.next() }
        assertEquals(
            listOf<Pair<String?, StepperReason>>(
                "b" to StepperReason.NextPress,
                "a" to StepperReason.PreviousPress,
                "b" to StepperReason.Imperative,
            ),
            heard,
        )
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Stepper(
            parts.modifier("stepper"),
            defaultValue = "a",
            onValueChange = { value, details -> heard += value to details.reason },
            render = parts.render("stepper"),
        ) {
            held = api
            Column {
                StepperList(parts.modifier("stepper-list"), render = parts.render("stepper-list")) {
                    Row {
                        for (value in listOf("a", "b")) {
                            StepperItem(value, parts.modifier("stepper-item"), render = parts.render("stepper-item")) {
                                Row {
                                    StepperTrigger(parts.modifier("stepper-trigger"), render = parts.render("stepper-trigger")) {
                                        BasicText(value)
                                    }
                                    StepperIndicator(parts.modifier("stepper-indicator"), render = parts.render("stepper-indicator")) {
                                        BasicText("i")
                                    }
                                    StepperSeparator(parts.modifier("stepper-separator"), render = parts.render("stepper-separator")) {
                                        Box(Modifier.size(4.dp))
                                    }
                                    StepperTitle(parts.modifier("stepper-title"), render = parts.render("stepper-title")) {
                                        BasicText("title")
                                    }
                                    StepperDescription(parts.modifier("stepper-description"), render = parts.render("stepper-description")) {
                                        BasicText("more")
                                    }
                                }
                            }
                        }
                    }
                }
                StepperPanel("a", parts.modifier("stepper-panel"), render = parts.render("stepper-panel")) { BasicText("first") }
                StepperPanel("b", parts.modifier("stepper-panel"), keepMounted = true, render = parts.render("stepper-panel")) {
                    BasicText("second")
                }
                Row {
                    StepperPrevious(parts.modifier("stepper-previous").size(20.dp), render = parts.render("stepper-previous")) {
                        BasicText("<")
                    }
                    StepperNext(parts.modifier("stepper-next").size(20.dp), render = parts.render("stepper-next")) { BasicText(">") }
                }
            }
        }
    }
}
