package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class FocusRecoveryTest {
    private var first by mutableStateOf(listOf("a", "b", "c"))
    private var second by mutableStateOf(listOf<String>())
    private lateinit var recovery: FocusRecovery<String>

    private fun androidx.compose.ui.test.ComposeUiTest.scene(fallback: ((LostFocus<String>) -> String?)? = null) = setContent {
        recovery = rememberFocusRecovery(fallback)
        Column {
            for (list in listOf(first to 0, second to 100)) {
                Column {
                    list.first.forEachIndexed { i, k ->
                        key(k) { Box(Modifier.testTag(k).size(40.dp).focusRecoveryItem(recovery, k, list.second + i).focusable()) }
                    }
                }
            }
            Box(Modifier.testTag("other").size(40.dp).focusable())
        }
    }

    @Test
    fun aRemovedItemHandsFocusToTheOneInItsPlace() = runComposeUiTest {
        scene()
        onNodeWithTag("b").requestFocus()
        runOnIdle { first = listOf("a", "c") }
        onNodeWithTag("c").assertIsFocused()
        runOnIdle { first = listOf("a") }
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun theFallbackChoosesAndAnItemThatMovesKeepsFocus() = runComposeUiTest {
        scene(fallback = { "a" })
        onNodeWithTag("c").requestFocus()
        runOnIdle {
            first = listOf("a", "b")
            second = listOf("c")
        }
        onNodeWithTag("c").assertIsFocused()
        runOnIdle { second = emptyList() }
        onNodeWithTag("a").assertIsFocused()
        runOnIdle { recovery.keepFocus("b") }
        onNodeWithTag("b").assertIsFocused()
    }

    @Test
    fun focusThatMovedElsewhereStaysThere() = runComposeUiTest {
        scene()
        onNodeWithTag("b").requestFocus()
        onNodeWithTag("other").requestFocus()
        mainClock.advanceTimeBy(200)
        runOnIdle { first = listOf("a", "c") }
        onNodeWithTag("other").assertIsFocused()
    }
}
