package com.mikepenz.uisdk.components.contract

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.compose.change.ObserveChanges
import com.mikepenz.uisdk.core.history.HistoryRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class UndoDisabledTest {
    @Test
    fun undoLeavesADisabledControlAlone() = runComposeUiTest {
        val recorder = HistoryRecorder()
        var disabled by mutableStateOf(false)
        val values = mutableListOf<Boolean>()
        setContent {
            ObserveChanges(recorder) {
                Switch(Modifier.testTag("s").size(40.dp), disabled = disabled, onCheckedChange = { value, _ -> values += value }) {}
            }
        }
        onNodeWithTag("s").performMouseInput { click() }
        waitForIdle()
        disabled = true
        waitForIdle()
        val failures = runOnIdle {
            CoroutineScope(Dispatchers.Unconfined).async(start = CoroutineStart.UNDISPATCHED) { recorder.undo() }
        }
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        assertEquals(1, failures.getCompleted().size)
        assertEquals(listOf(true), values)
    }
}
