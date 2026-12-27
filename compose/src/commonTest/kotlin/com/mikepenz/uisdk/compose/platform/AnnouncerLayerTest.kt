package com.mikepenz.uisdk.compose.platform

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PersistentLayer
import com.mikepenz.uisdk.compose.layer.PopupHost
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AnnouncerLayerTest {
    /** The tags from the back to the front: Android drops a node that what comes later covers. */
    private fun SemanticsNode.tags(): List<String> =
        listOfNotNull(config.getOrNull(SemanticsProperties.TestTag)) + children.flatMap { it.tags() }

    @Test
    fun aPersistentLayerComposedLaterStaysBelowTheRegionsAndKeepsItsPresses() = runComposeUiTest {
        var shown by mutableStateOf(false)
        var clicks = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                AnnouncerHost {
                    // A toast at the top start corner, on the pixels the regions are on.
                    if (shown) PersistentLayer { Box(Modifier.testTag("toast").size(60.dp).clickable { clicks++ }) }
                }
            }
        }
        shown = true
        waitForIdle()
        val order = onRoot(useUnmergedTree = true).fetchSemanticsNode().tags()
        assertEquals(listOf("toast", POLITE_REGION_TAG, ASSERTIVE_REGION_TAG), order)

        onNodeWithTag("toast").performMouseInput { click(topLeft) }
        onNodeWithTag("toast").performTouchInput { click(topLeft) }
        waitForIdle()
        assertEquals(2, clicks)
    }

    @Test
    fun aRegionOfAPartStaysAboveALaterPersistentLayerOnAPixelOfItsOwn() = runComposeUiTest {
        var shown by mutableStateOf(false)
        var said by mutableStateOf("")
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                AnnouncerHost {
                    AnnouncementRegion("", Modifier.testTag("first"))
                    AnnouncementRegion(said, Modifier.testTag("second"))
                    if (shown) PersistentLayer { Box(Modifier.testTag("toast").size(60.dp).clickable {}) }
                }
            }
        }
        shown = true
        said = "Banana"
        waitForIdle()
        val order = onRoot(useUnmergedTree = true).fetchSemanticsNode().tags()
        // The toast is behind every region, whichever was composed first.
        assertEquals("toast", order.first())
        assertEquals(setOf("first", "second", POLITE_REGION_TAG, ASSERTIVE_REGION_TAG), order.drop(1).toSet())

        val regions = listOf("first", "second", POLITE_REGION_TAG, ASSERTIVE_REGION_TAG)
            .map { onNodeWithTag(it, useUnmergedTree = true).fetchSemanticsNode() }
        assertEquals(4, regions.map { it.boundsInRoot.topLeft }.toSet().size)
        assertEquals(listOf("Banana"), regions[1].config[SemanticsProperties.ContentDescription])
        assertEquals(LiveRegionMode.Polite, regions[1].config[SemanticsProperties.LiveRegion])
    }
}
