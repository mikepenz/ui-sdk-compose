package com.mikepenz.uisdk.components.avatar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.slot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalTestApi::class)
class AvatarTest {
    @Test
    fun loadsThenShowsTheImageAndHidesTheFallback() = runComposeUiTest {
        val events = mutableListOf<Pair<AvatarLoadingStatus, AvatarReason>>()
        val reports = mutableListOf<AvatarImageScope>()
        setContent {
            Avatar(onLoadingStatusChange = { s, d -> events += s to d.reason }) {
                AvatarImage("a.png") {
                    reports += this
                    Box(Modifier.size(10.dp).testTag("img"))
                }
                AvatarFallback { Box(Modifier.size(10.dp).testTag("fb")) }
            }
        }
        waitForIdle()
        onNodeWithTag("img").assertExists()
        onNodeWithTag("fb").assertExists()
        reports.last().onLoad()
        waitForIdle()
        onNodeWithTag("fb").assertDoesNotExist()
        assertEquals(
            listOf(
                AvatarLoadingStatus.Loading to AvatarReason.SrcChange,
                AvatarLoadingStatus.Loaded to AvatarReason.ImageLoad,
            ),
            events,
        )
    }

    @Test
    fun errorKeepsTheFallback() = runComposeUiTest {
        val events = mutableListOf<Pair<AvatarLoadingStatus, AvatarReason>>()
        val reports = mutableListOf<AvatarImageScope>()
        setContent {
            Avatar(onLoadingStatusChange = { s, d -> events += s to d.reason }) {
                AvatarImage("a.png") {
                    reports += this
                    Box(Modifier.size(10.dp))
                }
                AvatarFallback { Box(Modifier.size(10.dp).testTag("fb")) }
            }
        }
        waitForIdle()
        reports.last().onError()
        waitForIdle()
        onNodeWithTag("fb").assertExists()
        assertEquals(AvatarLoadingStatus.Error to AvatarReason.ImageError, events.last())
    }

    @Test
    fun missingSourceIsAnErrorAndRemovesTheImage() = runComposeUiTest {
        val events = mutableListOf<Pair<AvatarLoadingStatus, AvatarReason>>()
        setContent {
            Avatar(onLoadingStatusChange = { s, d -> events += s to d.reason }) {
                AvatarImage(null) { Box(Modifier.size(10.dp).testTag("img")) }
                AvatarFallback { Box(Modifier.size(10.dp).testTag("fb")) }
            }
        }
        waitForIdle()
        onNodeWithTag("img").assertDoesNotExist()
        onNodeWithTag("fb").assertExists()
        assertEquals(listOf(AvatarLoadingStatus.Error to AvatarReason.ImageError), events)
    }

    @Test
    fun loadedImageStaysVisibleWhileAReplacementLoads() = runComposeUiTest {
        var src by mutableStateOf("a")
        val visible = mutableListOf<Boolean>()
        val reports = mutableListOf<AvatarImageScope>()
        setContent {
            Avatar {
                AvatarImage(src) { state ->
                    reports += this
                    visible += state.visible
                    Box(Modifier.size(10.dp))
                }
                AvatarFallback { Box(Modifier.size(10.dp).testTag("fb")) }
            }
        }
        waitForIdle()
        reports.last().onLoad()
        waitForIdle()
        src = "b"
        waitForIdle()
        assertEquals(true, visible.last())
        onNodeWithTag("fb").assertDoesNotExist()
        reports.last().onError()
        waitForIdle()
        onNodeWithTag("fb").assertExists()
    }

    @Test
    fun fallbackDelayHoldsTheFallbackBack() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            Avatar { AvatarFallback(delay = 500.milliseconds) { Box(Modifier.size(10.dp).testTag("fb")) } }
        }
        mainClock.advanceTimeBy(200)
        onNodeWithTag("fb").assertDoesNotExist()
        mainClock.advanceTimeBy(400)
        onNodeWithTag("fb").assertExists()
        slot("avatar").assertExists()
    }
}
