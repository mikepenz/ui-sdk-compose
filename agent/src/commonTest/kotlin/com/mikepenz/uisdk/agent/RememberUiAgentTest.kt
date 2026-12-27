@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

class RememberUiAgentTest {
    @Test
    fun recomposesOnceForAChangeAndTakesTheNewPolicy() = runComposeUiTest {
        var timeout by mutableStateOf(1_000L)
        var compositions = 0
        var agent: UiAgent? = null
        mainClock.autoAdvance = false
        setContent {
            agent = rememberUiAgent(AgentPolicy(settleTimeout = timeout.milliseconds))
            compositions++
        }
        mainClock.advanceTimeByFrame()
        timeout = 2_000L
        repeat(20) { mainClock.advanceTimeByFrame() }
        assertEquals(2, compositions)
        assertEquals(2_000.milliseconds, agent?.policy?.settleTimeout)
    }
}
