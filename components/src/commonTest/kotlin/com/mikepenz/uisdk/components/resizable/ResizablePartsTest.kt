package com.mikepenz.uisdk.components.resizable

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ResizablePartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<List<Double>, ResizableReason>>()
    private var held: ResizableApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) { assertReplaceable("resizable", "resizable-panel", "resizable-handle") }
    }

    @Test
    fun ownPartsResizeTheSameGroup() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        slot("resizable-handle").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(40.dp.toPx(), 0f))
            release()
        }
        waitForIdle()
        assertEquals(ResizableReason.Drag, heard.last().second)
        assertTrue(heard.last().first.first() > 55.0, "${heard.last()}")
        val dragged = heard.last().first.first()
        slot("resizable-handle").focus()
        press(Key.DirectionLeft)
        assertEquals(ResizableReason.StepKey, heard.last().second)
        assertEquals(dragged - 1.0, heard.last().first.first(), 1e-6)
        runOnIdle { val _ = held?.setLayout(listOf(30.0, 70.0)) }
        assertEquals(listOf(30.0, 70.0) to ResizableReason.Imperative, heard.last())
    }

    @Test
    fun anElementThatComesAndGoesKeepsTheLayout() = runComposeUiTest {
        setContent { Own() }
        runOnIdle { val _ = held?.setLayout(listOf(30.0, 70.0)) }
        parts.own = true
        waitForIdle()
        assertEquals(listOf(30.0, 70.0), held?.layout)
        parts.own = false
        waitForIdle()
        assertEquals(listOf(30.0, 70.0), held?.layout)
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Resizable(
            parts.modifier("resizable").size(400.dp, 100.dp),
            onLayoutChange = { layout, details -> heard += layout to details.reason },
            render = parts.render("resizable"),
        ) {
            held = api
            ResizablePanel(id = "a", modifier = parts.modifier("resizable-panel"), render = parts.render("resizable-panel")) {
                Box(Modifier.fillMaxSize())
            }
            ResizableHandle(parts.modifier("resizable-handle").width(8.dp), render = parts.render("resizable-handle")) {
                Box(Modifier.fillMaxSize())
            }
            ResizablePanel(id = "b", modifier = parts.modifier("resizable-panel"), render = parts.render("resizable-panel")) {
                Box(Modifier.fillMaxSize())
            }
        }
    }
}
