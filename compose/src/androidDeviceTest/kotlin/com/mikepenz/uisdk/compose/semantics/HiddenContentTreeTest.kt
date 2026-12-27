package com.mikepenz.uisdk.compose.semantics

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.motion.PanelHandle
import com.mikepenz.uisdk.compose.motion.panelPresence
import com.mikepenz.uisdk.compose.motion.rememberPanel
import com.mikepenz.uisdk.compose.move.SwipeHandle
import com.mikepenz.uisdk.compose.move.rememberSwipeActions
import com.mikepenz.uisdk.compose.move.swipeActions
import com.mikepenz.uisdk.compose.move.swipeRow
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.move.SwipeSide
import com.mikepenz.uisdk.core.popup.dialogPreset
import kotlin.test.Test

/** What TalkBack is given of containers the library hides, read from the `AccessibilityNodeInfo` tree of the window. */
@OptIn(ExperimentalTestApi::class)
class HiddenContentTreeTest {
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

    private fun said(): Set<String> {
        val _ = automation.clearCache()
        val out = mutableSetOf<String>()
        fun walk(node: AccessibilityNodeInfo) {
            (node.contentDescription ?: node.text)?.let { out += it.toString() }
            for (i in 0 until node.childCount) node.getChild(i)?.let(::walk)
        }
        automation.rootInActiveWindow?.let(::walk)
        return out
    }

    /** The tree of a window that just changed is not there at once. */
    private fun ComposeUiTest.awaitSaid(what: String, condition: (Set<String>) -> Boolean) {
        waitForIdle()
        waitUntil(what, timeoutMillis = 10_000) { condition(said()) }
    }

    @Test
    fun aClosingPanelAndClosedSwipeActionsAreNotInTheTree() = runComposeUiTest {
        lateinit var panel: PanelHandle<String>
        lateinit var swipe: SwipeHandle
        setContent {
            panel = rememberPanel(initialOpen = listOf("a"), animate = true)
            PopupHost(Modifier.fillMaxSize()) {
                swipe = rememberSwipeActions()
                Column {
                    BasicText("Page")
                    if (panel.isPresent("a")) Box(Modifier.panelPresence(panel, "a")) { BasicText("In the panel") }
                    Box(Modifier.size(300.dp, 50.dp).swipeRow(swipe, "r")) {
                        Box(Modifier.align(Alignment.CenterEnd).size(80.dp, 50.dp).swipeActions(swipe, "r", SwipeSide.End)) {
                            BasicText("Delete")
                        }
                    }
                }
            }
        }
        awaitSaid("the open panel, without the closed actions") { "In the panel" in it && "Delete" !in it }
        runOnIdle { val _ = swipe.show("r", SwipeSide.End) }
        awaitSaid("the open actions") { "Delete" in it }
        runOnIdle {
            val _ = panel.close("a")
            val _ = swipe.close()
        }
        awaitSaid("neither the closing panel nor the closed actions") { "Page" in it && "In the panel" !in it && "Delete" !in it }
    }

    @Test
    fun aDialogUnderASecondOneIsNotInTheTree() = runComposeUiTest {
        var second by mutableStateOf(false)
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                PopupContent(rememberPopup(dialogPreset, open = true)) { BasicText("First dialog") }
                PopupContent(rememberPopup(dialogPreset, open = second)) { BasicText("Second dialog") }
            }
        }
        awaitSaid("the first dialog") { "First dialog" in it }
        runOnIdle { second = true }
        awaitSaid("only the second dialog") { "Second dialog" in it && "First dialog" !in it }
        runOnIdle { second = false }
        awaitSaid("the first dialog again") { "First dialog" in it && "Second dialog" !in it }
    }
}
