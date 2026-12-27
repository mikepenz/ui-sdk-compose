package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.layer.LayerDismissReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class LayerTest {
    @Test
    fun escapeDismissesOnlyTheTopmostLayer() = runComposeUiTest {
        val log = mutableListOf<String>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                rememberLayer { log += "bottom:${it.id}" }.also {
                    Box(Modifier.testTag("bottom").size(50.dp).layer(it))
                }
                rememberLayer { log += "top:${it.id}" }.also {
                    Box(Modifier.offset(100.dp).testTag("top").size(50.dp).layer(it).focusable())
                }
            }
        }
        onNodeWithTag("top").requestFocus()
        onNodeWithTag("top").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf("top:escape-key"), log)
    }

    @Test
    fun aPressOutsideTheMarkedElementDismissesAndAPressInsideDoesNot() = runComposeUiTest {
        val log = mutableListOf<LayerDismissReason>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val layer = rememberLayer { log += it }
                Box(Modifier.testTag("inside").size(100.dp).layer(layer))
                Box(Modifier.offset(300.dp, 300.dp).testTag("outside").size(50.dp))
            }
        }
        onNodeWithTag("inside").performMouseInput { click() }
        waitForIdle()
        assertTrue(log.isEmpty())
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(LayerDismissReason.OutsidePress), log)
    }

    @Test
    fun anInactiveLayerLeavesTheStack() = runComposeUiTest {
        var active by mutableStateOf(true)
        var bound = false
        val log = mutableListOf<LayerDismissReason>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val layer = rememberLayer(active = active) { log += it }
                bound = layer.isBound
                Box(Modifier.testTag("el").size(50.dp).layer(layer).focusable())
            }
        }
        waitForIdle()
        assertTrue(bound)
        active = false
        waitForIdle()
        assertFalse(bound)
        onNodeWithTag("el").requestFocus()
        onNodeWithTag("el").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertTrue(log.isEmpty())
    }

    @Test
    fun aModalLayerSwallowsThePressAndOnlyMakesThePageInertWhenItIsNotPartOfIt() = runComposeUiTest {
        var inPage by mutableStateOf(false)
        var clicks = 0
        val log = mutableListOf<LayerDismissReason>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("page").size(100.dp).clickableForTest { clicks++ })
                val layer = rememberLayer(modal = true) { log += it }
                if (inPage) Box(Modifier.offset(300.dp, 300.dp).testTag("modal").size(50.dp).layer(layer))
            }
        }
        onNode(SemanticsMatcher.keyIsDefined(InertKey)).assertExists()
        onNodeWithTag("page", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(0, clicks)
        assertEquals(listOf(LayerDismissReason.OutsidePress), log)
        // Its element is part of the page: inert would hide the layer itself.
        inPage = true
        waitForIdle()
        onNode(SemanticsMatcher.keyIsDefined(InertKey)).assertDoesNotExist()
        onNodeWithTag("page", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(0, clicks)
    }

    @Test
    fun withoutAHostAStandaloneLayerStillHearsEscapeWhileFocusIsInside() = runComposeUiTest {
        val log = mutableListOf<LayerDismissReason>()
        setContent {
            val layer = rememberLayer { log += it }
            Box(Modifier.testTag("el").size(50.dp).layer(layer).focusable())
        }
        onNodeWithTag("el").requestFocus()
        onNodeWithTag("el").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf(LayerDismissReason.EscapeKey), log)
    }
}

private fun Modifier.clickableForTest(onClick: () -> Unit): Modifier = clickable { onClick() }
