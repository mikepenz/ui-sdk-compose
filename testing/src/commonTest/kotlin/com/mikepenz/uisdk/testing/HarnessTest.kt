package com.mikepenz.uisdk.testing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.compose.platform.Announcer
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class HarnessTest {
    @Test
    fun onSlotAndHasSlotFindParts() = runComposeUiTest {
        setContent {
            Column {
                Checkbox { Named("One") }
                Checkbox { Named("Two") }
            }
        }
        onAllNodes(hasSlot("checkbox")).assertCountEquals(2)
        onAllNodes(hasSlot("check")).assertCountEquals(0)
        onSlot("checkbox-indicator").assertDoesNotExist()
    }

    @Test
    fun onSlotIsTheOneElementWithThatSlot() = runComposeUiTest {
        setContent { Checkbox(Modifier.testTag("box")) { Named("One") } }
        assertEquals(tagged("box").fetchSemanticsNode().id, onSlot("checkbox").fetchSemanticsNode().id)
    }

    @Test
    fun announcementsAreTheTextsOfTheLiveRegions() = runComposeUiTest {
        var announcer: Announcer? = null
        setContent {
            Page {
                announcer = LocalAnnouncer.current
                Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { BasicText("Loading") }
            }
        }
        assertEquals(listOf("Loading"), announcements())
        runOnIdle { val _ = announcer!!.announce("Saved") }
        waitForIdle()
        assertEquals(setOf("Loading", "Saved"), announcements().toSet())
    }

    @Test
    fun aPressThatNothingCountsIsNotVerified() = runComposeUiTest {
        setContent {
            var on by remember { mutableStateOf(false) }
            Box(Modifier.testTag("root").clickable { on = !on }.size(20.dp)) { BasicText("$on") }
        }
        val message = failureOf {
            PatternCheck(this, tagged("root"), "check").run {
                val id = root().id
                assertNull(countPresses("tag \"root\"", count = null) { click(id) })
            }
        }
        assertEquals("check found 1 problem:\n- tag \"root\": press NOT VERIFIED: nothing counts how often it fired", message)
    }

    @Test
    fun aCountedPressSaysHowOftenItFired() = runComposeUiTest {
        var presses = 0
        setContent { Box(Modifier.testTag("root").clickable { presses++ }.size(20.dp)) }
        PatternCheck(this, tagged("root"), "check").run {
            val id = root().id
            assertEquals(1, countPresses("tag \"root\"", { presses }) { click(id) })
        }
        assertEquals(1, presses)
    }

    @Test
    fun aCheckPutsFocusBack() = runComposeUiTest {
        setContent {
            Page {
                Column {
                    Box(Modifier.testTag("before").focusable().size(20.dp))
                    Box(Modifier.testTag("root")) { Checkbox { Named("Terms") } }
                }
            }
        }
        pressOn("before", Key.ShiftLeft)
        checkPattern(tagged("root"), UiPattern.Checkbox)
        tagged("before").assertIsFocused()
    }
}
