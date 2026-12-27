package com.mikepenz.uisdk.components.tabs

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
class TabsActionTest {
    private val changes = mutableListOf<Triple<String?, TabsReason, ChangeSource>>()

    /** `c` is disabled. */
    @Composable
    private fun Demo(controlled: Boolean = false, cancel: Boolean = false) {
        Tabs<String>(
            value = if (controlled) Controlled("a") else null,
            defaultValue = "a",
            onValueChange = { next, details ->
                changes += Triple(next, details.reason, details.source)
                if (cancel) details.cancel()
            },
        ) {
            TabsList { listOf("a", "b", "c").forEach { v -> TabsTab(v, Modifier.size(10.dp), disabled = v == "c") { BasicText(v) } } }
        }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(listOf("setValue(item*)"), actionRow("tabs"))
    }

    @Test
    fun itSelectsAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("tabs", "setValue", "a"), "already selected")
        assertNull(runAction("tabs", "setValue", "b"))
        assertEquals(listOf(Triple<String?, _, _>("b", TabsReason.Imperative, ChangeSource.Agent)), changes)
        assertEquals("an option it names is disabled", runAction("tabs", "setValue", "c"))
        assertEquals("it has no such option", runAction("tabs", "setValue", "z"))
    }

    private fun refused(content: @Composable TabsActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals("the change was refused", runAction("tabs", "setValue", "b"))
    }

    @Test
    fun aCancelRefuses() = refused { Demo(cancel = true) }

    @Test
    fun aControlledCancelRefuses() = refused { Demo(cancel = true, controlled = true) }
}
