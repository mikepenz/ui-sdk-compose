@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.carousel.Carousel
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("carousel.next")

abstract class CarouselActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<Any?, ChangeSource>>()

    @Composable
    private fun Demo() {
        Carousel(Modifier.agentLabel("Slides"), onPageChange = { next, details -> changes += next to details.source }) {
            CarouselViewport(Modifier.size(100.dp, 100.dp)) {
                CarouselContent { repeat(3) { CarouselItem { Box(Modifier.fillMaxSize()) } } }
            }
        }
    }

    @Test
    fun listedActionsRunAsTheAgent() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Demo() }) {
        assertTrue("run=[next]" in snapshot(), snapshot())
        ok(runStep("Slides", "next"))
        assertEquals(listOf<Any?>(2), changes.map { it.first })
        assertTrue(changes.all { it.second == ChangeSource.Agent }, "$changes")
    }
}

class SemanticsCarouselActionsTest : CarouselActionsTest(Via.Semantics)

class RegistryCarouselActionsTest : CarouselActionsTest(Via.Registry)
