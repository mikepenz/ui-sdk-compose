package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.hasExpandedState
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.position.Side
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A popup that code opened (`defaultOpen`, `open = true`, `open()`) belongs to a trigger all the same, as in ui-sdk: the
 * first one composed.
 */
@OptIn(ExperimentalTestApi::class)
class PopupOpenedFromCodeTest {
    private val log = ChangeLog()
    private val triggers = mutableStateListOf("a", "b")
    private var owned by mutableStateOf<Boolean?>(null)
    private lateinit var popup: PopupHandle

    private fun ComposeUiTest.scene(defaultOpen: Boolean = false) {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                popup = rememberPopup(popoverPreset, open = owned, defaultOpen = defaultOpen, onOpenChange = log::record)
                triggers.forEachIndexed { index, key ->
                    Box(Modifier.offset(100.dp, (50 + 60 * index).dp).size(80.dp, 30.dp).testTag(key).popupTrigger(popup, key, payload = key))
                }
                PopupContent(popup, sideOffset = 0.dp, side = Side.Right) {
                    Box(Modifier.testTag("content").size(40.dp))
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.press(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.shown(): Boolean = onAllNodesWithTag("content").fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.expanded(tag: String, expanded: Boolean) {
        onNodeWithTag(tag).assert(hasExpandedState(if (expanded) "Expanded" else "Collapsed", expanded))
    }

    @Test
    fun aDefaultOpenPopupExpandsTheFirstTrigger() = runComposeUiTest {
        scene(defaultOpen = true)
        expanded("a", true)
        expanded("b", false)
    }

    @Test
    fun aPressClosesADefaultOpenPopup() = runComposeUiTest {
        scene(defaultOpen = true)
        press("a")
        assertEquals(listOf("false:trigger-press"), log.entries)
        assertEquals(false, shown())
        expanded("a", false)
    }

    @Test
    fun aPressAsksToCloseAControlledOpenPopup() = runComposeUiTest {
        owned = true
        scene()
        press("a")
        assertEquals(listOf("false:trigger-press"), log.entries)
        // Until the owner passes it back.
        assertEquals(true, shown())
        expanded("a", true)
    }

    @Test
    fun aPressClosesAPopupOpenedByOpen() = runComposeUiTest {
        scene()
        val _ = runOnIdle { popup.open() }
        waitForIdle()
        press("a")
        assertEquals(listOf("true:imperative", "false:trigger-press"), log.entries)
        assertEquals(false, shown())
    }

    @Test
    fun anOwnerOpeningItExpandsTheFirstTrigger() = runComposeUiTest {
        owned = false
        scene()
        owned = true
        waitForIdle()
        expanded("a", true)
        expanded("b", false)
    }

    @Test
    fun openFromCodeExpandsTheFirstTriggerAndItsCollapseActionCloses() = runComposeUiTest {
        scene()
        val _ = runOnIdle { popup.open() }
        waitForIdle()
        expanded("a", true)
        onNodeWithTag("a").performSemanticsAction(SemanticsActions.Collapse)
        waitForIdle()
        assertEquals(listOf("true:imperative", "false:trigger-press"), log.entries)
    }

    @Test
    fun aPressOnAnotherTriggerTakesThePopupOverWithoutAChange() = runComposeUiTest {
        scene(defaultOpen = true)
        press("b")
        assertEquals(emptyList(), log.entries)
        assertEquals(true, shown())
        assertEquals("b", popup.payload)
        expanded("a", false)
        expanded("b", true)
    }

    @Test
    fun theTriggerThatOpenedItLastKeepsItWhenCodeOpensItAgain() = runComposeUiTest {
        scene()
        press("b")
        press("b")
        val _ = runOnIdle { popup.setOpen(true) }
        waitForIdle()
        expanded("a", false)
        expanded("b", true)
    }

    @Test
    fun aTriggerThatLeftWhileClosedHandsThePopupOn() = runComposeUiTest {
        scene()
        press("a")
        press("a")
        triggers.remove("a")
        waitForIdle()
        val _ = runOnIdle { popup.open() }
        waitForIdle()
        expanded("b", true)
    }

    @Test
    fun aTriggerComposedAfterThePopupOpenedTakesIt() = runComposeUiTest {
        triggers.clear()
        scene(defaultOpen = true)
        triggers.addAll(listOf("a", "b"))
        waitForIdle()
        expanded("a", true)
        expanded("b", false)
    }
}
