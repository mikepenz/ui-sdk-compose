package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** A modal layer around content of the page itself (no popup) keeps that content usable. */
@OptIn(ExperimentalTestApi::class)
class InPageModalLayerTest {
    private var open by mutableStateOf(true)
    private var outsideClicks = 0

    @Composable
    private fun Page() {
        PopupHost(Modifier.fillMaxSize()) {
            Column {
                Box(Modifier.testTag("before").size(40.dp).clickable { outsideClicks++ })
                val layer = rememberLayer(active = open, modal = true) { open = false }
                Column(if (open) Modifier.layer(layer) else Modifier) {
                    Box(Modifier.testTag("a").size(40.dp).focusable())
                    Box(Modifier.testTag("b").size(40.dp).focusable())
                }
                Box(Modifier.testTag("after").size(40.dp).focusable())
            }
        }
    }

    private fun ComposeUiTest.inert(tag: String): Boolean {
        var node: SemanticsNode? = onNodeWithTag(tag).fetchSemanticsNode()
        while (node != null) {
            if (InertKey in node.config) return true
            node = node.parent
        }
        return false
    }

    private fun ComposeUiTest.tab() {
        onRoot().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
    }

    @Test
    fun theLayersOwnContentIsNotInertAndHoldsTab() = runComposeUiTest {
        setContent { Page() }
        waitForIdle()
        assertFalse(inert("a"))
        onNodeWithTag("a").performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        onNodeWithTag("a").assertIsFocused()
        tab()
        onNodeWithTag("b").assertIsFocused()
        tab()
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun pressesBesideItAreStillSwallowedAndDismiss() = runComposeUiTest {
        setContent { Page() }
        waitForIdle()
        onNodeWithTag("before").performMouseInput { click() }
        waitForIdle()
        assertFalse(open)
        assertEquals(0, outsideClicks)
    }
}
