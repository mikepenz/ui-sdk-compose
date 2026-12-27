package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentConfirmKey
import com.mikepenz.uisdk.compose.semantics.AgentHiddenKey
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey
import com.mikepenz.uisdk.compose.semantics.withAgentScope
import com.mikepenz.uisdk.core.popup.dialogPreset
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The marks of an `AgentScope` reach the app's own elements in a popup, which the SDK has no modifier on, whether a
 * `PopupHost` renders it or a window of the platform's own does.
 */
@OptIn(ExperimentalTestApi::class)
class PopupMarksTest {
    private var hidden by mutableStateOf(false)
    private var secret by mutableStateOf(false)
    private var confirm by mutableStateOf<String?>(null)

    @Composable
    private fun Subject() {
        AgentScope(hidden = hidden, secret = secret, confirm = confirm) {
            // Opened by state: no trigger whose own marks could stand in.
            val popup = rememberPopup(dialogPreset, open = true)
            PopupContent(popup) { BasicText("own", Modifier.testTag("own")) }
        }
    }

    private fun ComposeUiTest.marks(): Triple<Boolean, Boolean, String?> {
        val node = onNodeWithTag("own", useUnmergedTree = true).fetchSemanticsNode()
        val config: SemanticsConfiguration = node.config.withAgentScope(node.layoutInfo.viewConfiguration)
        return Triple(AgentHiddenKey in config, AgentSecretKey in config, config.getOrNull(AgentConfirmKey))
    }

    private fun marksArriveAndFollow(host: Boolean) = runComposeUiTest {
        setContent { if (host) PopupHost(Modifier.fillMaxSize()) { Subject() } else Subject() }
        assertEquals(Triple(false, false, null), marks())
        hidden = true
        waitForIdle()
        assertEquals(Triple(true, false, null), marks())
        secret = true
        confirm = "Deletes the account"
        waitForIdle()
        assertEquals(Triple(true, true, "Deletes the account"), marks())
    }

    @Test
    fun underAHost() = marksArriveAndFollow(host = true)

    @Test
    fun inAPlatformWindowWithoutAHost() = marksArriveAndFollow(host = false)
}
