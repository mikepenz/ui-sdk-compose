@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("rating.setValue")

abstract class RatingActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<Any?, ChangeSource>>()

    @Composable
    private fun Demo() {
        Rating(Modifier.agentLabel("Stars"), onValueChange = { next, details -> changes += next to details.source }) {}
    }

    @Test
    fun listedActionsRunAsTheAgent() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Demo() }) {
        assertTrue("run=[setValue(number)]" in snapshot(), snapshot())
        ok(runStep("Stars", "setValue", "4"))
        assertEquals(listOf<Any?>(4.0), changes.map { it.first })
        assertTrue(changes.all { it.second == ChangeSource.Agent }, "$changes")
    }
}

class SemanticsRatingActionsTest : RatingActionsTest(Via.Semantics)

class RegistryRatingActionsTest : RatingActionsTest(Via.Registry)
