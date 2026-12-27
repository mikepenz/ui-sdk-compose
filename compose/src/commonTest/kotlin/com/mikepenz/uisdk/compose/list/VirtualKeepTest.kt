package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class VirtualKeepTest {
    @Test
    fun aKeptRowStaysComposedAfterScrollingAway() = runComposeUiTest {
        var keep by mutableStateOf(true)
        setContent {
            LazyColumn(Modifier.size(50.dp).testTag("list")) {
                items(100) { index ->
                    if (index == 0) VirtualKeep(keep)
                    Box(Modifier.size(20.dp).testTag("row$index"))
                }
            }
        }
        onNodeWithTag("list").performScrollToIndex(60)
        onNodeWithTag("row0").assertExists()
        onNodeWithTag("row1").assertDoesNotExist()
        keep = false
        waitForIdle()
        onNodeWithTag("row0").assertDoesNotExist()
    }
}
