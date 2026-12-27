package com.mikepenz.uisdk.compose.position

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.position.PositionResult
import com.mikepenz.uisdk.core.position.Side
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AnchoredBoxTest {
    private fun androidx.compose.ui.test.ComposeUiTest.place(anchor: Rect?, side: Side = Side.Bottom, report: (PositionResult) -> Unit = {}) {
        setContent {
            AnchoredBox(anchor, Modifier.fillMaxSize(), side = side, onPlaced = report) { Box(Modifier.testTag("el").size(100.dp, 60.dp)) }
        }
    }

    @Test
    fun opensOnTheRequestedSideCenteredOnTheAnchor() = runComposeUiTest {
        var result: PositionResult? = null
        place(Rect(400f, 300f, 480f, 330f)) { result = it }
        waitForIdle()
        val bounds = onNodeWithTag("el").fetchSemanticsNode().boundsInRoot
        assertEquals(334f, bounds.top, 0.5f)
        assertEquals(440f - 50f, bounds.left, 0.5f)
        assertEquals(Side.Bottom, assertNotNull(result).side)
    }

    @Test
    fun flipsAboveNearTheBottomAndShiftsInsideTheCollisionPaddingNearTheRight() = runComposeUiTest {
        var result: PositionResult? = null
        place(Rect(960f, 720f, 1020f, 750f)) { result = it }
        waitForIdle()
        val bounds = onNodeWithTag("el").fetchSemanticsNode().boundsInRoot
        assertEquals(Side.Top, assertNotNull(result).side)
        assertTrue(bounds.bottom <= 720f)
        assertTrue(bounds.right <= 1024f - 8f + 0.5f, "shifted: ${bounds.right}")
    }

    @Test
    fun aNullAnchorPlacesNothing() = runComposeUiTest {
        var placed = false
        place(null) { placed = true }
        waitForIdle()
        assertTrue(!placed)
    }

    @Test
    fun tellsOnceWhenTheAnchorLeavesTheBox() = runComposeUiTest {
        var anchor by mutableStateOf(Rect(400f, 300f, 480f, 330f))
        var hidden = 0
        setContent {
            AnchoredBox(anchor, Modifier.fillMaxSize(), onAnchorHidden = { hidden++ }) { Box(Modifier.size(100.dp, 60.dp)) }
        }
        waitForIdle()
        assertEquals(0, hidden)
        runOnIdle { anchor = Rect(400f, -300f, 480f, -270f) }
        waitForIdle()
        runOnIdle { anchor = Rect(400f, -340f, 480f, -310f) }
        waitForIdle()
        assertEquals(1, hidden)
    }
}
