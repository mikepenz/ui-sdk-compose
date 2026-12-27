package com.mikepenz.uisdk.components.a11y

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.menu.MenuLog
import com.mikepenz.uisdk.components.menu.StandardMenu
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.ASSERTIVE_REGION_TAG
import com.mikepenz.uisdk.compose.platform.Announcer
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import com.mikepenz.uisdk.compose.platform.AnnouncerRegions
import com.mikepenz.uisdk.compose.platform.POLITE_REGION_TAG
import com.mikepenz.uisdk.compose.platform.rememberAnnouncer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * What screen readers depend on, as far as the Compose semantics tree shows it. What each platform makes of it is checked
 * on the platform: `AccessibilityTreeTest` (Android) and `AccessibilityDomTest` (web).
 */
@OptIn(ExperimentalTestApi::class)
class AccessibilitySemanticsTest {
    private fun ComposeUiTest.node(tag: String): SemanticsNode = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()

    private fun SemanticsNode.isInInertPage(): Boolean = generateSequence(this) { it.parent }.any { InertKey in it.config }

    /** A node without bounds is not in the accessibility tree of Android or iOS, so it is never announced. */
    @Test
    fun liveRegionsHaveBoundsAndTakeNoRoom() = runComposeUiTest {
        setContent {
            val announcer = rememberAnnouncer()
            Column {
                AnnouncerRegions(announcer)
                Box(Modifier.testTag("page").size(10.dp))
            }
        }
        for (tag in listOf(POLITE_REGION_TAG, ASSERTIVE_REGION_TAG)) assertEquals(IntSize(1, 1), node(tag).size, tag)
        // Android reads only the last of nodes on the same pixel.
        assertNotEquals(node(POLITE_REGION_TAG).positionInRoot, node(ASSERTIVE_REGION_TAG).positionInRoot)
        assertEquals(0f, node("page").positionInRoot.y)
    }

    @Test
    fun announcementRegionsOfSeveralListsHaveBoundsOfTheirOwn() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    repeat(2) {
                        Command(items = listOf(CommandAction("copy", "Copy"))) {
                            Column { CommandList { option -> CommandItem(option.value, Modifier.size(100.dp, 24.dp)) { } } }
                        }
                    }
                }
            }
        }
        val regions = onAllNodes(hasSlot("command-announcement"), useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(listOf(IntSize(1, 1), IntSize(1, 1)), regions.map { it.size })
        assertNotEquals(regions[0].positionInRoot, regions[1].positionInRoot)
    }

    @Test
    fun aRegionWithoutAMessageIsHiddenFromScreenReaders() = runComposeUiTest {
        lateinit var announcer: Announcer
        setContent {
            announcer = rememberAnnouncer()
            AnnouncerRegions(announcer)
        }
        fun hidden(tag: String) = node(tag).config.contains(SemanticsProperties.HideFromAccessibility)
        assertTrue(hidden(POLITE_REGION_TAG))
        runOnIdle { val _ = announcer.announce("Saved") }
        assertTrue(!hidden(POLITE_REGION_TAG))
        assertTrue(hidden(ASSERTIVE_REGION_TAG))
    }

    /** A modal layer hides the page from screen readers: a region composed in it has to be elsewhere to be heard. */
    @Test
    fun announcementsStayOutsideAnInertPage() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                AnnouncerHost {
                    Box(Modifier.testTag("page").size(10.dp))
                    Dialog(open = true) { DialogContent { BasicText("Inside") } }
                }
            }
        }
        assertTrue(node("page").isInInertPage())
        assertTrue(!node(POLITE_REGION_TAG).isInInertPage())
        assertTrue(!node(ASSERTIVE_REGION_TAG).isInInertPage())
    }

    @Test
    fun aModalPopupSaysItIsADialog() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Dialog(open = true) { DialogContent { BasicText("Inside") } }
            }
        }
        onAllNodes(isDialog()).assertCountEquals(1)
    }

    @Test
    fun aPopupThatIsNotModalSaysNothingOfTheKind() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Popover(open = true) {
                    PopoverTrigger(Modifier.size(20.dp)) { }
                    PopoverContent { BasicText("Inside") }
                }
            }
        }
        slot("popover-content")
        onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Test
    fun menuItemsSayTheirPosition() = runComposeUiTest {
        setContent { StandardMenu(MenuLog(), open = true) }
        waitForIdle()
        val count = slot("menu-content").fetchSemanticsNode().config[SemanticsProperties.CollectionInfo]
        assertEquals(5, count.rowCount)
        val positions = listOf("new", "open", "archive", "delete", "share").map {
            node(it).config.getOrNull(SemanticsProperties.CollectionItemInfo)?.rowIndex
        }
        assertEquals<List<Int?>>(listOf(0, 1, 2, 3, 4), positions)
    }

    /** A state description is said in place of "selected" or "not selected". */
    @Test
    fun aHighlightedOptionHasNoStateDescription() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Command(items = listOf(CommandAction("copy", "Copy"), CommandAction("paste", "Paste"))) {
                    Column {
                        CommandInput(Modifier.testTag("input").size(160.dp, 28.dp))
                        CommandList { option -> CommandItem(option.value, Modifier.testTag(option.value).size(100.dp, 24.dp)) { } }
                    }
                }
            }
        }
        slot("command-input").focus()
        press(Key.DirectionDown)
        // Only iOS has a state description here: the position, which is a value there and leaves "selected" alone.
        val said = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.StateDescription] }
        assertEquals(emptyList(), said.filterNot { Regex("\\d+ of \\d+").matches(it) })
    }
}
