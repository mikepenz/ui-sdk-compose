package com.mikepenz.uisdk.components.rating

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.rating.RatingReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class RatingActionTest {
    private val changes = mutableListOf<Triple<Double?, RatingReason, ChangeSource>>()

    @Composable
    private fun Demo(disabled: Boolean = false, readOnly: Boolean = false, controlled: Boolean = false, cancel: Boolean = false) {
        Rating(
            value = if (controlled) Controlled(1.0) else null,
            defaultValue = 1.0,
            onValueChange = { next, details ->
                changes += Triple(next, details.reason, details.source)
                if (cancel) details.cancel()
            },
            step = 0.5,
            disabled = disabled,
            readOnly = readOnly,
        ) {}
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(listOf("setValue(number)"), actionRow("rating"))
    }

    @Test
    fun itRatesAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("rating", "setValue", "1"), "already there")
        assertNull(runAction("rating", "setValue", "3.5"))
        assertEquals(listOf(Triple<Double?, _, _>(3.5, RatingReason.Imperative, ChangeSource.Agent)), changes)
        assertEquals("the value is out of range", runAction("rating", "setValue", "6"))
        assertEquals("the value is out of range", runAction("rating", "setValue", "0"))
        assertEquals("the value is not on a step", runAction("rating", "setValue", "3.2"))
        assertEquals("it does not take these arguments", runAction("rating", "setValue", "NaN"))
        assertEquals(1, changes.size)
    }

    private fun refused(why: String, content: @Composable RatingActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("rating", "setValue", "4"))
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { Demo(disabled = true) }

    @Test
    fun aReadOnlyOneRefuses() = refused("it is read-only") { Demo(readOnly = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(cancel = true) }

    @Test
    fun aControlledCancelRefuses() = refused("the change was refused") { Demo(cancel = true, controlled = true) }
}
