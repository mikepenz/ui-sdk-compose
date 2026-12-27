package com.mikepenz.uisdk.components.carousel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.compose.semantics.AgentActionsKey
import com.mikepenz.uisdk.core.carousel.CarouselPageReason
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class CarouselActionTest {
    private var shown = 1
    private var playing = false
    private val changes = mutableListOf<Pair<CarouselPageReason, ChangeSource>>()
    private val plays = mutableListOf<Pair<Boolean, ChangeSource>>()

    @Composable
    private fun Demo(disabled: Boolean = false, controlled: Boolean = false, cancel: Boolean = false, loop: Boolean = false) {
        var page by remember { mutableStateOf(1) }
        var rotating by remember { mutableStateOf(false) }
        Carousel(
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
            playing = if (controlled) rotating else null,
            onPlayingChange = { next, details ->
                plays += next to details.source
                if (cancel) {
                    details.cancel()
                } else {
                    playing = next
                    rotating = next
                }
            },
            loop = loop,
            disabled = disabled,
        ) {
            CarouselViewport(Modifier.size(100.dp, 100.dp)) {
                CarouselContent { repeat(3) { CarouselItem { Box(Modifier.fillMaxSize()) } } }
            }
        }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(
            listOf("setPage(page)", "next()", "previous()", "setPlaying(playing)", "play()", "pause()"),
            actionRow("carousel"),
        )
    }

    private fun moves(controlled: Boolean) = runComposeUiTest {
        setContent { Demo(controlled = controlled) }
        waitForIdle()
        assertNull(runAction("carousel", "next"))
        assertEquals(2, shown)
        assertNull(runAction("carousel", "setPage", "3"))
        assertNull(runAction("carousel", "setPage", "3"), "already there")
        assertNull(runAction("carousel", "previous"))
        assertEquals(2, shown)
        assertEquals(List(3) { CarouselPageReason.Imperative to ChangeSource.Agent }, changes)
    }

    @Test
    fun itTurnsPagesAsTheAgent() = moves(controlled = false)

    @Test
    fun aControlledOneTakesTheSameActions() = moves(controlled = true)

    @Test
    fun itStartsAndStopsRotationAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        waitForIdle()
        val actions = slot("carousel").prop(AgentActionsKey).orEmpty().associateBy { it.spec.name }
        // Started and stopped in one go: a playing carousel keeps the clock busy.
        runOnIdle {
            assertNull(actions.getValue("play").run(emptyList()))
            assertEquals(true, playing)
            assertNull(actions.getValue("pause").run(emptyList()))
        }
        assertEquals(listOf(true to ChangeSource.Agent, false to ChangeSource.Agent), plays)
    }

    @Test
    fun itDoesNotLeaveThePages() = runComposeUiTest {
        setContent { Demo() }
        waitForIdle()
        assertEquals("that is not possible now", runAction("carousel", "previous"))
        assertEquals("the value is out of range", runAction("carousel", "setPage", "4"))
        assertEquals("the value is not on a step", runAction("carousel", "setPage", "1.5"))
        assertEquals(emptyList(), changes)
    }

    @Test
    fun aLoopingOneGoesAround() = runComposeUiTest {
        setContent { Demo(loop = true) }
        waitForIdle()
        assertNull(runAction("carousel", "previous"))
        assertEquals(3, shown)
    }

    private fun refused(why: String, content: @Composable CarouselActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        waitForIdle()
        assertEquals(why, runAction("carousel", "next"))
        assertEquals(1, shown)
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { Demo(disabled = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(cancel = true) }

    @Test
    fun aControlledCancelRefuses() = refused("the change was refused") { Demo(cancel = true, controlled = true) }
}
