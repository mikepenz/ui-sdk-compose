package com.mikepenz.uisdk.components.waterfall

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val ROWS = listOf(
    WaterfallItem("conn", "connect", 0.0, 2.0, children = listOf(WaterfallItem("tls", "tls", 0.0, 1.0))),
    WaterfallItem("resp", "response", 2.0, 1.0),
)

@OptIn(ExperimentalTestApi::class)
class WaterfallActionTest {
    private var selected: String? = null
    private var expanded = emptyList<String>()
    private val sources = mutableListOf<ChangeSource>()

    @Composable
    private fun Demo(cancel: Boolean = false) {
        Waterfall(
            ROWS,
            onValueChange = { next, details ->
                sources += details.source
                if (cancel) details.cancel() else selected = next
            },
            onExpandedChange = { next, details ->
                sources += details.source
                if (cancel) details.cancel() else expanded = next.toList()
            },
        ) { WaterfallRows { row -> WaterfallRowHeader { BasicText(row.label) } } }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(
            listOf("setValue(item*)", "setExpanded(item*...)", "expand(item*)", "collapse(item*)", "expandAll()", "collapseAll()"),
            actionRow("waterfall"),
        )
    }

    @Test
    fun itChangesAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertEquals("it has no such option", runAction("waterfall", "setValue", "tls"), "not a visible row")
        assertEquals("that is not possible now", runAction("waterfall", "expand", "resp"), "not a branch")
        assertNull(runAction("waterfall", "expand", "conn"))
        assertNull(runAction("waterfall", "setValue", "tls"))
        assertEquals("tls", selected)
        assertNull(runAction("waterfall", "collapse", "conn"))
        assertNull(runAction("waterfall", "setExpanded", "conn"))
        assertNull(runAction("waterfall", "collapseAll"))
        assertNull(runAction("waterfall", "expandAll"))
        assertEquals(listOf("conn"), expanded)
        assertEquals(List(6) { ChangeSource.Agent }, sources)
    }

    @Test
    fun aCancelRefuses() = runComposeUiTest {
        setContent { Demo(cancel = true) }
        assertEquals("the change was refused", runAction("waterfall", "setValue", "resp"))
        assertEquals("the change was refused", runAction("waterfall", "expand", "conn"))
        assertEquals("the change was refused", runAction("waterfall", "expandAll"))
    }
}
