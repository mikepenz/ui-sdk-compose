@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.pagination.Pagination
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("pagination.next", "pagination.setPage")

abstract class PaginationActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<Any?, ChangeSource>>()

    @Composable
    private fun Demo() {
        Pagination(Modifier.agentLabel("Pages"), pageCount = 5, onPageChange = { next, details -> changes += next to details.source }) {}
    }

    @Test
    fun listedActionsRunAsTheAgent() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Demo() }) {
        assertTrue("run=[setPage(page)|next]" in snapshot(), snapshot())
        ok(runStep("Pages", "next"))
        ok(runStep("Pages", "setPage", "4"))
        assertEquals(listOf<Any?>(2, 4), changes.map { it.first })
        assertTrue(changes.all { it.second == ChangeSource.Agent }, "$changes")
    }
}

class SemanticsPaginationActionsTest : PaginationActionsTest(Via.Semantics)

class RegistryPaginationActionsTest : PaginationActionsTest(Via.Registry)
