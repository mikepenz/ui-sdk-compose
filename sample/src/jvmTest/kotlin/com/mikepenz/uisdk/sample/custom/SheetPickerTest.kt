package com.mikepenz.uisdk.sample.custom

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SheetPickerTest {
    private var selected by mutableStateOf(setOf("Red"))
    private val reasons = mutableListOf<PopupReason>()
    private val payloads = mutableListOf<Any?>()

    private fun picker(block: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                SheetPicker(
                    listOf("Red", "Green"), selected, { selected = it },
                    onOpenChange = { _, details -> reasons += details.reason },
                    onPayload = { payloads += it },
                )
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        block()
    }

    @Test
    fun itPicksAndASwipeClosesTheSheet() = picker {
        assertEquals(listOf<Any?>("all"), payloads)
        onNodeWithTag("Green").performMouseInput { click() }
        assertEquals(setOf("Red", "Green"), selected)
        onNodeWithTag("clear").performMouseInput { click() }
        waitForIdle()
        assertEquals(emptySet(), selected)
        onNodeWithTag("panel").performTouchInput { swipeDown() }
        waitForIdle()
        onNodeWithTag("panel").assertDoesNotExist()
        assertEquals(listOf(PopupReason.TriggerPress, PopupReason.Swipe), reasons)
    }
}
