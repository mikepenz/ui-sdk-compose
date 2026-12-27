package com.mikepenz.uisdk.components.a11y

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.clickable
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
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.compose.layer.PersistentLayer
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.Announcer
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import com.mikepenz.uisdk.compose.platform.rememberAnnouncer
import com.mikepenz.uisdk.core.platform.Politeness
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What a screen reader is given on Android: the `AccessibilityNodeInfo` tree of the window, read as an accessibility
 * service reads it. The Compose semantics tree says more than arrives there.
 */
@OptIn(ExperimentalTestApi::class)
class AccessibilityTreeTest {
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

    private fun AccessibilityNodeInfo.says(): String? = (text ?: contentDescription)?.toString()?.takeIf { it.isNotEmpty() }

    private fun said(): List<String> = nodes().filter { it.isVisibleToUser }.mapNotNull { it.says() }

    private fun node(text: String): AccessibilityNodeInfo? = nodes().firstOrNull { it.says() == text }

    /** The tree of a window that just changed is not there at once. */
    private fun ComposeUiTest.awaitTree(what: String, condition: () -> Boolean) {
        waitForIdle()
        try {
            waitUntil(what, timeoutMillis = 10_000) { condition() }
        } catch (e: Throwable) {
            val tree = nodes().joinToString("\n") {
                val bounds = android.graphics.Rect().also(it::getBoundsInScreen)
                "${it.className} ${it.says()} live=${it.liveRegion} visible=${it.isVisibleToUser} $bounds"
            }
            throw AssertionError("$what; the tree is\n$tree", e)
        }
    }

    /**
     * The node is all there is to assert: Compose sends the change event that has it spoken only while an accessibility
     * service is enabled, which the `UiAutomation` reading the tree here does not count as.
     */
    @Test
    fun announcementsAreInTheTree() = runComposeUiTest {
        var open by mutableStateOf(false)
        lateinit var announcer: Announcer
        setContent {
            announcer = rememberAnnouncer()
            // Inside the host: the place where a modal layer would hide the regions with the page.
            PopupHost(Modifier.fillMaxSize()) {
                AnnouncerHost(announcer) {
                    BasicText("Behind the dialog")
                    Dialog(open = open) { DialogContent { BasicText("Inside the dialog") } }
                }
            }
        }
        awaitTree("the page") { node("Behind the dialog") != null }
        // An empty region is no stop on the way through the screen.
        fun blankStops() = nodes().filter { it.liveRegion != 0 && it.says() == null && it.isVisibleToUser }
        assertEquals(emptyList(), blankStops())
        runOnIdle { val _ = announcer.announce("Saved") }
        awaitTree("the announcement") { node("Saved")?.liveRegion == 1 }
        runOnIdle { val _ = announcer.announce("Lost", Politeness.Assertive) }
        awaitTree("both regions") { node("Saved")?.liveRegion == 1 && node("Lost")?.liveRegion == 2 }

        runOnIdle { open = true }
        awaitTree("the dialog") { node("Inside the dialog") != null }
        runOnIdle { val _ = announcer.announce("Saved in the dialog") }
        awaitTree("the announcement over a modal") { node("Saved in the dialog")?.liveRegion == 1 }
    }

    @Test
    fun thePageBehindAModalIsNotInTheTree() = runComposeUiTest {
        var open by mutableStateOf(false)
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    BasicText("Behind the dialog")
                    Box(Modifier.size(100.dp, 40.dp).clickable { }) { BasicText("Page button") }
                }
                PersistentLayer(alignment = Alignment.BottomEnd) { Box(Modifier.size(100.dp, 40.dp).clickable { }) { BasicText("Kept usable") } }
                Dialog(open = open) { DialogContent { BasicText("Inside the dialog") } }
            }
        }
        awaitTree("the page") { "Page button" in said() }
        runOnIdle { open = true }
        awaitTree("the dialog") { "Inside the dialog" in said() }
        awaitTree("no page") { nodes().none { it.says() == "Page button" || it.says() == "Behind the dialog" } }
        assertTrue("Kept usable" in said(), said().toString())
        // Nothing of what hides the page is a stop of its own.
        val stops = nodes().filter { it.isScreenReaderFocusable && it.says() == null && it.childCount == 0 }
        assertEquals(emptyList(), stops)
        runOnIdle { open = false }
        awaitTree("the page again") { "Page button" in said() && "Behind the dialog" in said() }
    }

    @Test
    fun aListboxOptionKeepsItsSelectedStateAndEveryAnnouncementRegionIsThere() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    for (items in listOf(listOf("Copy", "Paste"), listOf("Undo", "Redo"))) {
                        Command(items = items.map { CommandAction(it, it) }) {
                            Column { CommandList { o -> CommandItem(o.value, Modifier.size(100.dp, 48.dp)) { BasicText(o.label) } } }
                        }
                    }
                }
            }
        }
        awaitTree("the options") { "Copy" in said() && "Undo" in said() }
        // The first option is highlighted; a state description would be said in place of "not selected".
        assertEquals(emptyList(), nodes().mapNotNull { it.stateDescription?.toString() }.filter { it == "highlighted" })
        // Each command has one for its matches and one for its highlighted option.
        awaitTree("all announcement regions") { nodes().count { it.liveRegion == 1 } == 4 }
        // None has anything to say yet, so none is a stop on the way through the screen.
        assertEquals(emptyList(), nodes().filter { it.liveRegion == 1 && it.isVisibleToUser })
    }

    @Test
    fun menuItemsSayTheirPosition() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Menu(open = true) {
                    MenuTrigger(Modifier.size(80.dp, 30.dp)) { }
                    MenuContent {
                        Column {
                            MenuItem("new", Modifier.size(120.dp, 48.dp)) { BasicText("New") }
                            MenuItem("open", Modifier.size(120.dp, 48.dp)) { BasicText("Open") }
                        }
                    }
                }
            }
        }
        fun item(text: String) = nodes().firstOrNull { n -> n.collectionItemInfo != null && n.childNamed(text) }
        awaitTree("the menu") { item("Open") != null }
        assertEquals(0, assertNotNull(item("New")).collectionItemInfo.rowIndex)
        assertEquals(1, assertNotNull(item("Open")).collectionItemInfo.rowIndex)
        assertTrue(nodes().any { it.collectionInfo?.rowCount == 2 })
    }

    private fun AccessibilityNodeInfo.childNamed(text: String): Boolean =
        says() == text || (0 until childCount).any { getChild(it)?.childNamed(text) == true }

    @Test
    fun anExpandableTriggerSaysItsStateOnce() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Popover {
                    PopoverTrigger(Modifier.size(120.dp, 48.dp)) { BasicText("Settings") }
                    PopoverContent { BasicText("Inside") }
                }
            }
        }
        fun trigger() = nodes().firstOrNull { it.isClickable && it.childNamed("Settings") }
        fun offers(action: AccessibilityNodeInfo.AccessibilityAction) = trigger()?.actionList?.any { it.id == action.id } == true
        awaitTree("closed") { offers(AccessibilityNodeInfo.AccessibilityAction.ACTION_EXPAND) }
        assertNull(trigger()?.stateDescription)
        val expand = AccessibilityNodeInfo.AccessibilityAction.ACTION_EXPAND
        assertTrue(assertNotNull(trigger()).performAction(expand.id))
        awaitTree("open") { offers(AccessibilityNodeInfo.AccessibilityAction.ACTION_COLLAPSE) }
        assertNull(trigger()?.stateDescription)
    }
}
