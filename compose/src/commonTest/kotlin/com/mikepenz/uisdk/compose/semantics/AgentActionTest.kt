package com.mikepenz.uisdk.compose.semantics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(ExperimentalTestApi::class)
class AgentActionTest {
    @Test
    fun actionsAndThePartSpecArePublishedOnTheElement() = runComposeUiTest {
        val calls = mutableListOf<List<String>>()
        val spec = AgentActionSpec("moveCard", listOf(AgentArg("card", item = true), AgentArg("column")), confirm = true)
        setContent {
            Box(
                Modifier.testTag("board").size(20.dp)
                    .semantics { this[AgentPartKey] = AgentPartSpec(AgentPartRole.Group, "sprint-board") }
                    .agentActions(listOf(AgentAction(spec, "Move card") { calls += it; null })),
            )
        }
        val config = onNodeWithTag("board").fetchSemanticsNode().config
        val part = config[AgentPartKey]
        assertEquals(listOf<Any>(AgentPartRole.Group, "sprint-board", "sprint-board"), listOf(part.role, part.component, part.kind))
        val action = config.getOrNull(AgentActionsKey)!!.single()
        assertEquals(spec, action.spec)
        assertEquals("Move card", action.label)
        assertEquals(null, runOnIdle { action.run(listOf("fix", "done")) })
        assertEquals(listOf(listOf("fix", "done")), calls)
    }

    @Test
    fun specsRefuseNamesAndArgumentListsTheBridgeCannotOffer() {
        for (bad in listOf("", "Move", "move_card", "move card", "1move", "m".repeat(41))) {
            assertFailsWith<IllegalArgumentException>(bad) { AgentActionSpec(bad) }
            assertFailsWith<IllegalArgumentException>(bad) { AgentArg(bad) }
        }
        AgentActionSpec("m".repeat(40), List(4) { AgentArg("a$it") })
        assertFailsWith<IllegalArgumentException> { AgentActionSpec("move", List(5) { AgentArg("a$it") }) }
        AgentActionSpec("move", listOf(AgentArg("a"), AgentArg("b", rest = true)))
        assertFailsWith<IllegalArgumentException> { AgentActionSpec("move", listOf(AgentArg("a", rest = true), AgentArg("b"))) }
        assertFailsWith<IllegalArgumentException> { AgentActionSpec("move", listOf(AgentArg("a"), AgentArg("a"))) }
        assertFailsWith<IllegalArgumentException> { AgentArg("a", maxLength = 0) }
    }

    @Test
    fun specsWithTheSameContentAreEqual() {
        fun spec(confirm: Boolean) = AgentActionSpec("open", listOf(AgentArg("item", item = true)), confirm = confirm)
        assertEquals(spec(false), spec(false))
        assertEquals(spec(false).hashCode(), spec(false).hashCode())
        assertEquals(false, spec(false) == spec(true))
    }
}
