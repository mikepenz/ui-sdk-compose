package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.compose.change.ObserveChanges
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeObserver
import com.mikepenz.uisdk.core.change.ObservedChange
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ObservedRefTest {
    private val seen = mutableListOf<ObservedChange>()

    @Test
    fun aUsersChangeCarriesTheRefAndLabelTheAgentKnows() = agentTest(
        Via.Semantics,
        content = {
            ObserveChanges(object : ChangeObserver {
                override fun onChange(change: ObservedChange) {
                    seen += change
                }
            }) { Switch(Modifier.testTag("wifi").size(40.dp).agentLabel("Wifi")) {} }
        },
    ) {
        val ref = ref("Wifi")
        test.onNodeWithTag("wifi").performMouseInput { click() }
        test.waitForIdle()
        assertEquals(ref, seen.single().ref)
        assertEquals("Wifi", seen.single().label)
    }
}
