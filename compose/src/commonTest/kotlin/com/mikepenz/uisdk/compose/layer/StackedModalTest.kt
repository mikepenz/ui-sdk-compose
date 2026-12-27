package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.popup.PopupPreset
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class StackedModalTest {
    private var popover by mutableStateOf(false)
    private var first by mutableStateOf(false)
    private var second by mutableStateOf(false)
    private var later by mutableStateOf(false)

    @androidx.compose.runtime.Composable
    private fun Popup(open: Boolean, preset: PopupPreset, text: String) {
        val handle = rememberPopup(preset, open = open)
        PopupContent(handle) { BasicText(text, Modifier.size(100.dp, 20.dp)) }
    }

    private fun ComposeUiTest.show() {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.size(10.dp)) { BasicText("page") }
                Popup(popover, popoverPreset, "popover")
                Popup(first, dialogPreset, "first")
                Popup(second, dialogPreset, "second")
                Popup(later, popoverPreset, "later")
            }
        }
    }

    /** Whether [text] is inert, and hidden from screen readers by itself or by something around it. */
    private fun ComposeUiTest.hidden(text: String): Boolean {
        val chain = generateSequence(onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()) { it.parent }.toList()
        val inert = chain.any { InertKey in it.config }
        assertEquals(inert, chain.any { SemanticsProperties.HideFromAccessibility in it.config }, text)
        return inert
    }

    @Test
    fun whatIsBelowTheTopmostModalPopupIsHiddenFromScreenReaders() = runComposeUiTest {
        show()
        // One after the other, so each is above the ones before it.
        popover = true
        waitForIdle()
        first = true
        waitForIdle()
        assertEquals(listOf(true, true, false), listOf("page", "popover", "first").map { hidden(it) })

        second = true
        waitForIdle()
        assertEquals(listOf(true, true, true, false), listOf("page", "popover", "first", "second").map { hidden(it) })

        // What opens above a modal popup stays readable.
        later = true
        waitForIdle()
        assertEquals(listOf(true, false, false), listOf("first", "second", "later").map { hidden(it) })

        second = false
        waitForIdle()
        assertEquals(listOf(true, true, false, false), listOf("page", "popover", "first", "later").map { hidden(it) })
    }

    @Test
    fun aModalLayerWithoutContentOfItsOwnLeavesThePopupsReadable() = runComposeUiTest {
        var modal by mutableStateOf(false)
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val handle = rememberPopup(popoverPreset, open = popover)
                PopupContent(handle) {
                    // Its element would be in this popup, which hiding the popups below the layer would take with it.
                    val layer = rememberLayer(active = modal, modal = true) { }
                    BasicText("popover", Modifier.size(100.dp, 20.dp).layer(layer))
                }
            }
        }
        popover = true
        waitForIdle()
        modal = true
        waitForIdle()
        assertEquals(false, hidden("popover"))
    }
}
