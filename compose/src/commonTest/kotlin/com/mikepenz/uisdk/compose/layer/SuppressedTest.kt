package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.mikepenz.uisdk.compose.drag.DragPreviewHandle
import com.mikepenz.uisdk.compose.drag.DragPreviewHost
import com.mikepenz.uisdk.compose.drag.LocalDragPreview
import com.mikepenz.uisdk.compose.drag.dragPreviewSource
import com.mikepenz.uisdk.compose.platform.ShortcutHost
import com.mikepenz.uisdk.compose.platform.rememberShortcut
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.popupReturnTarget
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.popup.PopupPreset
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.popup.tooltipPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `PopupHost(suppressed = true)` hides every layer, as for a locked app, without losing or dismissing any of them. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SuppressedTest {
    private val log = mutableListOf<String>()
    private var locked by mutableStateOf(false)
    private var windowFocused by mutableStateOf(true)
    private var pageBacks = 0
    private val input = DirectNavigationEventInput()
    private val owner = object : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher()
    }
    private var host: LayerHost? = null

    private fun ComposeUiTest.show(lockTakesFocus: Boolean = true, content: @Composable () -> Unit) {
        owner.navigationEventDispatcher.addInput(input)
        owner.navigationEventDispatcher.addHandler(
            object : NavigationEventHandler<NavigationEventInfo>(NavigationEventInfo.None, true) {
                override fun onBackCompleted() {
                    pageBacks++
                }
            },
        )
        setContent {
            val window = remember {
                object : WindowInfo {
                    override val isWindowFocused: Boolean get() = windowFocused
                }
            }
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner, LocalWindowInfo provides window) {
                val layers = rememberLayerHost()
                host = layers
                PopupHost(Modifier.fillMaxSize(), host = layers, suppressed = locked) {
                    content()
                    if (locked && lockTakesFocus) LockScreen()
                }
            }
        }
        waitForIdle()
    }

    @Composable
    private fun LockScreen() {
        val requester = remember { FocusRequester() }
        LaunchedEffect(Unit) { requester.requestFocus() }
        Box(Modifier.offset(0.dp, 500.dp).size(40.dp).testTag("lock").focusRequester(requester).focusable())
    }

    private fun ComposeUiTest.setLocked(value: Boolean) {
        runOnIdle { locked = value }
        waitForIdle()
        mainClock.advanceTimeBy(500)
        waitForIdle()
    }

    private fun ComposeUiTest.exists(tag: String, unmerged: Boolean = false): Boolean =
        onAllNodes(hasTestTag(tag), useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()

    /** Gone from the semantics tree; what the unmerged tree still lists is not placed, which accessibility skips. */
    private fun ComposeUiTest.assertHidden(vararg tags: String) {
        for (tag in tags) {
            onAllNodes(hasTestTag(tag)).assertCountEquals(0)
            assertNotPlaced(tag)
        }
    }

    /** For an element whose own semantics precede the modifier that hides it: it is listed, but nowhere on screen. */
    private fun ComposeUiTest.assertNotPlaced(vararg tags: String) {
        for (tag in tags) {
            val nodes = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes()
            assertTrue(nodes.none { it.layoutInfo.isPlaced }, "$tag is still placed")
        }
    }

    @Composable
    private fun popup(name: String, preset: PopupPreset = dialogPreset, openInitially: Boolean = false): PopupHandle =
        rememberPopup(preset, defaultOpen = openInitially, onOpenChange = { o, d -> log += "$name:$o:${d.reason.id}" })

    /** A focusable that counts the keys it gets. */
    @Composable
    private fun Field(tag: String, keys: MutableList<String>, modifier: Modifier = Modifier, marked: Boolean = true) {
        Box(
            modifier.size(30.dp).testTag(tag)
                .onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.A) keys += tag
                    false
                }
                .then(if (marked) Modifier.popupReturnTarget() else Modifier)
                .focusable(),
        )
    }

    private val keys = mutableListOf<String>()

    /** A dialog with two fields, the second one nested in two focus groups. */
    @Composable
    private fun DialogWithFields(popup: PopupHandle, marked: Boolean = true) {
        PopupContent(popup) {
            Column(Modifier.testTag("dialog").size(200.dp)) {
                Field("first", keys, marked = marked)
                if (marked) {
                    Box(Modifier.focusGroup()) { Box(Modifier.focusGroup()) { Field("second", keys) } }
                } else {
                    Field("second", keys, marked = false)
                }
                Box(Modifier.testTag("action").size(40.dp).clickable { log += "action" })
                BasicText("secret balance")
            }
        }
    }

    @Test
    fun layersStayComposedButAreNotPlacedAndHaveNoSemantics() = runComposeUiTest {
        var dialog: PopupHandle? = null
        var kept: PopupHandle? = null
        var instances = 0
        show {
            val open = popup("dialog", openInitially = true)
            dialog = open
            val closed = popup("kept", popoverPreset)
            kept = closed
            PopupContent(open) {
                remember { instances++ }
                Box(Modifier.testTag("dialog").size(80.dp)) { BasicText("secret balance") }
            }
            PopupContent(closed, keepMounted = true) { Box(Modifier.testTag("kept").size(40.dp)) }
            PersistentLayer { Box(Modifier.testTag("toast").size(40.dp)) }
            Box(Modifier.testTag("player").size(40.dp).persistentLayer())
        }
        assertTrue(exists("dialog"))
        assertTrue(exists("toast"))

        setLocked(true)

        assertHidden("dialog", "kept", "toast")
        assertNotPlaced("player")
        onAllNodes(hasText("secret balance")).assertCountEquals(0)
        assertEquals(true, host?.suppressed)
        assertEquals(true, dialog?.open)

        // Opened while suppressed: composed, not shown.
        runOnIdle { kept?.setOpen(true) }
        waitForIdle()
        assertHidden("kept")
        assertEquals(true, kept?.open)

        setLocked(false)

        assertTrue(exists("dialog"))
        assertTrue(exists("kept"))
        assertTrue(exists("toast"))
        assertEquals(false, host?.suppressed)
        assertEquals(1, instances)
    }

    @Test
    fun theFirstFrameAfterLockingShowsNoLayer() = runComposeUiTest {
        show(lockTakesFocus = false) {
            val open = popup("dialog", openInitially = true)
            DialogWithFields(open)
            PersistentLayer { Box(Modifier.testTag("toast").size(40.dp)) }
        }
        mainClock.autoAdvance = false
        runOnIdle { locked = true }
        mainClock.advanceTimeByFrame()
        assertHidden("dialog", "first", "toast")
    }

    @Test
    fun contentCannotTakeFocusForItselfWhileHidden() = runComposeUiTest {
        var confirm: PopupHandle? = null
        val asked = mutableListOf<Boolean>()
        show {
            val later = popup("confirm")
            confirm = later
            PopupContent(later) { AutoFocus("confirm", asked) }
            if (locked) PersistentLayer { AutoFocus("banner", asked) }
        }
        setLocked(true)
        runOnIdle { confirm?.setOpen(true) }
        waitForIdle()
        mainClock.advanceTimeBy(500)

        onNodeWithTag("lock").assertIsFocused()
        assertEquals(2, asked.size)
        assertEquals(false, confirm?.hasFocusInside)
        onNodeWithTag("lock").performKeyInput { pressKey(Key.A) }
        assertEquals(emptyList<String>(), keys)
    }

    @Test
    fun aDragCopyOfHiddenContentIsNotShown() = runComposeUiTest {
        var preview: DragPreviewHandle? = null
        setContent {
            DragPreviewHost {
                preview = LocalDragPreview.current
                PopupHost(Modifier.fillMaxSize(), suppressed = locked) {
                    val open = popup("list", openInitially = true)
                    PopupContent(open) {
                        Box(Modifier.size(40.dp).dragPreviewSource(checkNotNull(preview), "row"))
                    }
                }
            }
        }
        runOnIdle { assertTrue(checkNotNull(preview).start("row", Offset.Zero)) }
        waitForIdle()
        runOnIdle { assertTrue(preview?.info != null) }
        setLocked(true)
        runOnIdle { assertEquals(null, preview?.info) }
    }

    /** Asks for focus as soon as it is composed, and records that it did. */
    @Composable
    private fun AutoFocus(tag: String, asked: MutableList<Boolean>) {
        val requester = remember { FocusRequester() }
        LaunchedEffect(Unit) { asked += requester.requestFocus() }
        Field(tag, keys, Modifier.focusRequester(requester))
    }

    @Test
    fun startingSuppressedShowsNothingAtAll() = runComposeUiTest {
        locked = true
        var dialog: PopupHandle? = null
        show(lockTakesFocus = false) {
            val open = popup("dialog", openInitially = true)
            dialog = open
            DialogWithFields(open)
        }
        assertHidden("dialog", "first", "second")
        assertEquals(true, dialog?.open)

        setLocked(false)

        onNodeWithTag("dialog").assertExists()
        // It never had focus, so it gets its initial focus now.
        runOnIdle { assertTrue(dialog?.hasFocusInside == true) }
    }

    @Test
    fun pressesPassOverHiddenPopupsToThePage() = runComposeUiTest {
        var dialog: PopupHandle? = null
        var pageClicks = 0
        show(lockTakesFocus = false) {
            Box(Modifier.fillMaxSize().testTag("page").clickable { pageClicks++ })
            val open = popup("dialog", openInitially = true)
            dialog = open
            DialogWithFields(open)
        }
        val action = onNodeWithTag("action").fetchSemanticsNode().boundsInRoot.center

        setLocked(true)
        onRoot().performMouseInput { click(action) }
        onRoot().performTouchInput { click(Offset(700f, 700f)) }
        waitForIdle()

        assertEquals(2, pageClicks)
        assertEquals(emptyList<String>(), log)
        assertEquals(true, dialog?.open)
    }

    @Test
    fun aPressHeldWhileTheAppLocksDoesNotClick() = runComposeUiTest {
        show {
            val open = popup("dialog", openInitially = true)
            DialogWithFields(open)
        }
        val action = onNodeWithTag("action").fetchSemanticsNode().boundsInRoot.center
        onRoot().performMouseInput {
            moveTo(action)
            press()
        }
        setLocked(true)
        onRoot().performMouseInput { release() }
        setLocked(false)

        assertEquals(emptyList<String>(), log)
    }

    @Test
    fun nothingDismissesAHiddenPopup() = runComposeUiTest {
        var dialog: PopupHandle? = null
        var popover: PopupHandle? = null
        show {
            val outer = popup("dialog", openInitially = true)
            dialog = outer
            DialogWithFields(outer)
            val inner = popup("popover", popoverPreset)
            popover = inner
            PopupContent(inner) { Box(Modifier.testTag("popover").size(40.dp)) }
        }
        runOnIdle { popover?.setOpen(true) }
        waitForIdle()
        log.clear()

        setLocked(true)
        onNodeWithTag("lock").performKeyInput { pressKey(Key.Escape) }
        onRoot().performMouseInput { click(Offset(700f, 700f)) }
        runOnIdle { windowFocused = false }
        waitForIdle()
        runOnIdle { windowFocused = true }
        runOnIdle { input.backCompleted() }
        mainClock.advanceTimeBy(1000)
        waitForIdle()

        assertEquals(emptyList<String>(), log)
        assertEquals(true, dialog?.open)
        assertEquals(true, popover?.open)
        // Back went past the hidden popups to the app.
        assertEquals(1, pageBacks)

        setLocked(false)
        assertEquals(emptyList<String>(), log)
        runOnIdle { input.backCompleted() }
        waitForIdle()
        assertEquals(listOf("popover:false:back"), log)
        assertEquals(1, pageBacks)
    }

    @Test
    fun backIsHeardThroughTheNavigationEventOwnerOnly() = runComposeUiTest {
        var dialog: PopupHandle? = null
        show {
            val open = popup("dialog", openInitially = true)
            dialog = open
            DialogWithFields(open)
        }
        log.clear()
        // What an app does to lock Back: switch off the owner it provides.
        runOnIdle { owner.navigationEventDispatcher.isEnabled = false }
        runOnIdle { input.backCompleted() }
        waitForIdle()

        assertEquals(emptyList<String>(), log)
        assertEquals(true, dialog?.open)
    }

    @Test
    fun focusReturnsToTheExactElement() = runComposeUiTest {
        show {
            val open = popup("dialog", openInitially = true)
            DialogWithFields(open)
        }
        onNodeWithTag("second").focus()
        onNodeWithTag("second").assertIsFocused()

        setLocked(true)
        onNodeWithTag("lock").assertIsFocused()
        onNodeWithTag("lock").performKeyInput {
            pressKey(Key.A)
            pressKey(Key.Tab)
            pressKey(Key.A)
            pressKey(Key.Tab)
            pressKey(Key.A)
        }
        waitForIdle()
        assertEquals(emptyList<String>(), keys)

        setLocked(false)
        onNodeWithTag("second").assertIsFocused()
        onNodeWithTag("second").performKeyInput { pressKey(Key.A) }
        assertEquals(listOf("second"), keys)
        assertEquals(emptyList<String>(), log.filter { "false" in it })
    }

    @Test
    fun focusReturnsToAnUnmarkedFieldDirectlyInTheContent() = runComposeUiTest {
        show {
            val open = popup("dialog", openInitially = true)
            DialogWithFields(open, marked = false)
        }
        onNodeWithTag("second").focus()
        onNodeWithTag("second").assertIsFocused()
        setLocked(true)
        setLocked(false)
        onNodeWithTag("second").assertIsFocused()
    }

    @Test
    fun withoutALockScreenHiddenElementsStillLoseFocusAndKeys() = runComposeUiTest {
        var dialog: PopupHandle? = null
        show(lockTakesFocus = false) {
            val open = popup("dialog", openInitially = true)
            dialog = open
            DialogWithFields(open)
        }
        onNodeWithTag("second").focus()
        setLocked(true)
        onRoot().performKeyInput {
            pressKey(Key.A)
            pressKey(Key.Tab)
            pressKey(Key.A)
            pressKey(Key.Tab)
            pressKey(Key.A)
        }
        waitForIdle()
        assertEquals(emptyList<String>(), keys)
        assertEquals(false, dialog?.hasFocusInside)
    }

    @Test
    fun aPopupOpenedWhileSuppressedTakesFocusAfterwardsAndHandsItBack() = runComposeUiTest {
        var confirm: PopupHandle? = null
        show {
            val open = popup("dialog", openInitially = true)
            DialogWithFields(open)
            val later = popup("confirm")
            confirm = later
            PopupContent(later) { Field("confirm", keys) }
        }
        onNodeWithTag("second").focus()

        setLocked(true)
        runOnIdle { confirm?.setOpen(true) }
        waitForIdle()
        mainClock.advanceTimeBy(500)
        // No initial focus and no trap while hidden: the lock screen keeps focus.
        onNodeWithTag("lock").assertIsFocused()
        assertEquals(false, confirm?.hasFocusInside)

        setLocked(false)
        runOnIdle { assertTrue(confirm?.hasFocusInside == true) }

        runOnIdle { confirm?.setOpen(false) }
        waitForIdle()
        mainClock.advanceTimeBy(500)
        onNodeWithTag("second").assertIsFocused()
    }

    @Test
    fun lockingAsAPopupOpensStillGivesItItsFocus() = runComposeUiTest {
        var popover: PopupHandle? = null
        show {
            val open = popup("popover", popoverPreset)
            popover = open
            Box(Modifier.testTag("trigger").size(40.dp).popupTrigger(open))
            PopupContent(open) { Field("inside", keys) }
        }
        onNodeWithTag("trigger").focus()
        runOnIdle {
            popover?.setOpen(true)
            locked = true
        }
        waitForIdle()
        setLocked(false)
        mainClock.advanceTimeBy(1000)
        waitForIdle()

        assertEquals(listOf("popover:true:imperative"), log)
        onNodeWithTag("inside").assertIsFocused()
    }

    @Test
    fun lockingAgainBeforeFocusIsBackKeepsTheElement() = runComposeUiTest {
        show {
            val open = popup("dialog", openInitially = true)
            DialogWithFields(open)
        }
        onNodeWithTag("second").focus()
        setLocked(true)
        mainClock.autoAdvance = false
        runOnIdle { locked = false }
        mainClock.advanceTimeByFrame()
        runOnIdle { locked = true }
        mainClock.advanceTimeByFrame()
        mainClock.autoAdvance = true
        waitForIdle()
        setLocked(false)

        onNodeWithTag("second").assertIsFocused()
    }

    @Test
    fun aPopupClosedByCodeWhileSuppressedHandsFocusBackAfterwards() = runComposeUiTest {
        var dialog: PopupHandle? = null
        show {
            val open = popup("dialog", popoverPreset)
            dialog = open
            Box(Modifier.testTag("trigger").size(40.dp).popupTrigger(open))
            DialogWithFields(open)
        }
        onNodeWithTag("trigger").performClick()
        waitForIdle()
        onNodeWithTag("second").focus()
        setLocked(true)
        runOnIdle { dialog?.setOpen(false) }
        waitForIdle()
        onNodeWithTag("lock").assertIsFocused()

        setLocked(false)
        onNodeWithTag("trigger").assertIsFocused()
    }

    @Test
    fun hoverTimersDoNotCloseAHiddenTooltip() = runComposeUiTest {
        var tip: PopupHandle? = null
        show(lockTakesFocus = false) {
            val popup = popup("tip", tooltipPreset)
            tip = popup
            Box(Modifier.offset(100.dp, 100.dp).testTag("trigger").size(40.dp).popupTrigger(popup))
            PopupContent(popup) { Box(Modifier.testTag("tip").size(40.dp)) }
        }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(2000)
        waitForIdle()
        assertEquals(true, tip?.open)
        log.clear()

        setLocked(true)
        onRoot().performMouseInput { moveTo(Offset(700f, 700f)) }
        mainClock.advanceTimeBy(2000)
        waitForIdle()

        assertHidden("tip")
        assertEquals(emptyList<String>(), log)
        assertEquals(true, tip?.open)
    }

    @Test
    fun aLayerOfYourOwnIsHiddenAndNotDismissed() = runComposeUiTest {
        var dismissed = 0
        show(lockTakesFocus = false) {
            val layer = rememberLayer(modal = true) { dismissed++ }
            Box(Modifier.testTag("panel").size(100.dp).layer(layer)) {
                Field("first", keys)
                BasicText("secret balance")
            }
        }
        onNodeWithTag("first").focus()
        setLocked(true)
        assertNotPlaced("panel")
        assertHidden("first")
        onRoot().performKeyInput {
            pressKey(Key.Escape)
            pressKey(Key.A)
        }
        onRoot().performMouseInput { click(Offset(700f, 700f)) }
        waitForIdle()
        assertEquals(0, dismissed)
        assertEquals(emptyList<String>(), keys)
        setLocked(false)
        onNodeWithTag("first").assertIsFocused()
    }

    @Test
    fun shortcutsOfAHiddenPopupRest() = runComposeUiTest {
        var page = 0
        var inPopup = 0
        setContent {
            ShortcutHost {
                PopupHost(Modifier.fillMaxSize(), suppressed = locked) {
                    rememberShortcut("p", persistent = true) { page++ }
                    val open = popup("sheet", popoverPreset, openInitially = true)
                    PopupContent(open) {
                        rememberShortcut("x") { inPopup++ }
                        Box(Modifier.testTag("sheet").size(40.dp))
                    }
                    if (locked) LockScreen()
                }
            }
        }
        waitForIdle()
        setLocked(true)
        onNodeWithTag("lock").performKeyInput {
            pressKey(Key.X)
            pressKey(Key.P)
        }
        assertEquals(0, inPopup)
        assertEquals(1, page)
        setLocked(false)
        onNodeWithTag("sheet").performKeyInput { pressKey(Key.X) }
        assertEquals(1, inPopup)
    }

    @Test
    fun aNestedHostFollowsTheOuterOne() = runComposeUiTest {
        var inner: LayerHost? = null
        var nested: PopupHandle? = null
        show(lockTakesFocus = false) {
            val layers = rememberLayerHost()
            inner = layers
            PopupHost(Modifier.size(300.dp), host = layers) {
                val open = popup("nested", openInitially = true)
                nested = open
                PopupContent(open) { Box(Modifier.testTag("nested").size(40.dp)) }
            }
        }
        setLocked(true)
        assertEquals(true, inner?.suppressed)
        assertHidden("nested")
        runOnIdle { input.backCompleted() }
        waitForIdle()
        assertEquals(true, nested?.open)
        setLocked(false)
        assertEquals(false, inner?.suppressed)
    }

    @Test
    fun onlyUserInputReasonsAreRefused() = runComposeUiTest {
        var dialog: PopupHandle? = null
        locked = true
        show(lockTakesFocus = false) {
            val popup = popup("dialog")
            dialog = popup
            PopupContent(popup) { Box(Modifier.size(40.dp)) }
        }
        runOnIdle {
            val popup = checkNotNull(dialog)
            assertFalse(popup.setOpen(true, PopupReason.TriggerPress))
            assertTrue(popup.setOpen(true))
            assertFalse(popup.setOpen(false, PopupReason.EscapeKey))
            assertFalse(popup.setOpen(false, PopupReason.OutsidePress))
            assertTrue(popup.close("done"))
        }
        assertEquals(listOf("dialog:true:imperative", "dialog:false:imperative"), log)
    }

    private fun SemanticsNodeInteraction.focus() {
        val _ = performSemanticsAction(SemanticsActions.RequestFocus)
    }
}
