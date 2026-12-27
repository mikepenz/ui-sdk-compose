package com.mikepenz.uisdk.compose.change

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.core.change.DevelopmentWarnings
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ControlledSwitchWarningTest {
    @Test
    fun switchingBetweenControlledAndUncontrolledWarns() = runComposeUiTest {
        val before = DevelopmentWarnings.handler
        val warnings = mutableListOf<String>()
        DevelopmentWarnings.handler = { warnings += it }
        try {
            var value by mutableStateOf<Int?>(1)
            setContent { val _ = rememberControllable<Int, String>(value, 0) }
            waitForIdle()
            assertEquals(0, warnings.size)
            value = null
            waitForIdle()
            assertEquals(1, warnings.size)
        } finally {
            DevelopmentWarnings.handler = before
        }
    }
}
