package com.mikepenz.uisdk.compose.platform

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.mikepenz.uisdk.compose.layer.PersistentLayer
import com.mikepenz.uisdk.compose.layer.PopupHost
import kotlin.test.Test

/** The announcement regions in the `AccessibilityNodeInfo` tree of the window. */
@OptIn(ExperimentalTestApi::class)
class AnnouncerTreeTest {
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

    private fun nodes(): List<AccessibilityNodeInfo> {
        val _ = automation.clearCache()
        val out = mutableListOf<AccessibilityNodeInfo>()
        fun walk(node: AccessibilityNodeInfo) {
            out += node
            for (i in 0 until node.childCount) node.getChild(i)?.let(::walk)
        }
        automation.rootInActiveWindow?.let(::walk)
        return out
    }

    private fun says(text: String): Boolean = nodes().any { (it.contentDescription ?: it.text)?.toString() == text }

    @Test
    fun aToastOverTheTopStartCornerLeavesTheAnnouncementsInTheTree() = runComposeUiTest {
        var shown by mutableStateOf(false)
        lateinit var announcer: Announcer
        setContent {
            announcer = rememberAnnouncer()
            PopupHost(Modifier.fillMaxSize()) {
                AnnouncerHost(announcer) {
                    if (shown) PersistentLayer { Box(Modifier.size(200.dp)) { BasicText("Toast") } }
                }
            }
        }
        runOnIdle { shown = true }
        waitForIdle()
        waitUntil("the toast", timeoutMillis = 10_000) { says("Toast") }
        runOnIdle { val _ = announcer.announce("Saved") }
        waitForIdle()
        waitUntil("the announcement", timeoutMillis = 10_000) { nodes().any { it.liveRegion == 1 && it.contentDescription == "Saved" } }
    }
}
