package com.mikepenz.uisdk.components.stepper

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class StepperActionTest {
    private val changes = mutableListOf<Triple<String?, StepperReason, ChangeSource>>()

    /** `pay` is disabled and `done` is past the next step, so a linear stepper does not reach it. */
    @Composable
    private fun Demo(cancel: Boolean = false) {
        Stepper(
            defaultValue = "cart",
            onValueChange = { next, details ->
                changes += Triple(next, details.reason, details.source)
                if (cancel) details.cancel()
            },
        ) {
            StepperList {
                listOf("cart", "address", "pay", "done").forEach { v ->
                    StepperItem(v, disabled = v == "pay") { StepperTrigger(Modifier.size(10.dp)) { BasicText(v) } }
                }
            }
        }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(listOf("setValue(item*)"), actionRow("stepper"))
    }

    @Test
    fun itOpensAReachableStepAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("stepper", "setValue", "cart"), "already there")
        assertEquals("that is not possible now", runAction("stepper", "setValue", "done"))
        assertEquals("an option it names is disabled", runAction("stepper", "setValue", "pay"))
        assertEquals("it has no such option", runAction("stepper", "setValue", "z"))
        assertNull(runAction("stepper", "setValue", "address"))
        assertEquals(listOf(Triple<String?, _, _>("address", StepperReason.Imperative, ChangeSource.Agent)), changes)
    }

    @Test
    fun aCancelRefuses() = runComposeUiTest {
        setContent { Demo(cancel = true) }
        assertEquals("the change was refused", runAction("stepper", "setValue", "address"))
    }
}
