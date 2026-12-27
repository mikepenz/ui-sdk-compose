package com.mikepenz.uisdk.components.radio

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class RadioActionTest {
    private val changes = mutableListOf<Triple<String?, RadioGroupReason, ChangeSource>>()

    /** `c` is disabled. */
    @Composable
    private fun Demo(disabled: Boolean = false, readOnly: Boolean = false, controlled: Boolean = false, cancel: Boolean = false) {
        RadioGroup<String>(
            value = if (controlled) Controlled("a") else null,
            defaultValue = "a",
            onValueChange = { next, details ->
                changes += Triple(next, details.reason, details.source)
                if (cancel) details.cancel()
            },
            disabled = disabled,
            readOnly = readOnly,
        ) {
            listOf("a", "b", "c").forEach { v -> Radio(v, Modifier.size(10.dp), disabled = v == "c") { BasicText(v) } }
        }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(listOf("setValue(item*)"), actionRow("radio-group"))
    }

    @Test
    fun itChecksAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("radio-group", "setValue", "a"), "already checked")
        assertNull(runAction("radio-group", "setValue", "b"))
        assertEquals(listOf(Triple<String?, _, _>("b", RadioGroupReason.Imperative, ChangeSource.Agent)), changes)
        assertEquals("an option it names is disabled", runAction("radio-group", "setValue", "c"))
        assertEquals("it has no such option", runAction("radio-group", "setValue", "z"))
    }

    private fun refused(why: String, content: @Composable RadioActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("radio-group", "setValue", "b"))
    }

    @Test
    fun aDisabledGroupRefuses() = refused("it is disabled") { Demo(disabled = true) }

    @Test
    fun aReadOnlyGroupRefuses() = refused("it is read-only") { Demo(readOnly = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(cancel = true) }

    @Test
    fun aControlledCancelRefuses() = refused("the change was refused") { Demo(cancel = true, controlled = true) }
}
