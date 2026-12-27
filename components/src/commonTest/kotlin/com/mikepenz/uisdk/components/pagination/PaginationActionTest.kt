package com.mikepenz.uisdk.components.pagination

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class PaginationActionTest {
    private var shown = 1
    private val changes = mutableListOf<Pair<PaginationReason, ChangeSource>>()

    @Composable
    private fun Demo(disabled: Boolean = false, controlled: Boolean = false, cancel: Boolean = false) {
        var page by remember { mutableStateOf(1) }
        Pagination(
            page = if (controlled) page else null,
            onPageChange = { next, details ->
                changes += details.reason to details.source
                if (cancel) {
                    details.cancel()
                } else {
                    shown = next
                    page = next
                }
            },
            pageCount = 5,
            disabled = disabled,
        ) {}
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(listOf("setPage(page)", "next()", "previous()", "first()", "last()"), actionRow("pagination"))
    }

    @Test
    fun itMovesAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("pagination", "next"))
        assertEquals(2, shown)
        assertNull(runAction("pagination", "last"))
        assertNull(runAction("pagination", "previous"))
        assertEquals(4, shown)
        assertNull(runAction("pagination", "first"))
        assertNull(runAction("pagination", "first"), "already there")
        assertNull(runAction("pagination", "setPage", "3"))
        assertEquals(3, shown)
        assertEquals(List(5) { PaginationReason.Imperative to ChangeSource.Agent }, changes)
    }

    @Test
    fun itDoesNotLeaveThePages() = runComposeUiTest {
        setContent { Demo() }
        assertEquals("that is not possible now", runAction("pagination", "previous"))
        assertEquals("the value is out of range", runAction("pagination", "setPage", "6"))
        assertEquals("the value is out of range", runAction("pagination", "setPage", "0"))
        assertEquals("the value is not on a step", runAction("pagination", "setPage", "1.5"))
        assertEquals("it does not take these arguments", runAction("pagination", "setPage", "two"))
        assertEquals(emptyList(), changes)
    }

    private fun refused(why: String, content: @Composable PaginationActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("pagination", "next"))
        assertEquals(1, shown)
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { Demo(disabled = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(cancel = true) }

    @Test
    fun aControlledCancelRefuses() = refused("the change was refused") { Demo(cancel = true, controlled = true) }
}
