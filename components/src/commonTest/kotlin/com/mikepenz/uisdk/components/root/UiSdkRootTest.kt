package com.mikepenz.uisdk.components.root

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.overlay.ConfirmOptions
import com.mikepenz.uisdk.components.overlay.OverlayHost
import com.mikepenz.uisdk.components.overlay.Overlays
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.toast.ToastRegion
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.compose.platform.rememberShortcut
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration

@OptIn(ExperimentalTestApi::class)
class UiSdkRootTest {
    private fun ComposeUiTest.press(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.count(tag: String): Int =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun shortcutsUseTheGivenPrimaryModifierWithoutAClick() = runComposeUiTest {
        var runs = 0
        setContent { UiSdkRoot(isApple = true) { rememberShortcut("mod+k") { runs++ } } }
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.MetaLeft) { pressKey(Key.K) } }
        waitForIdle()
        assertEquals(1, runs)
    }

    @Test
    fun toastsStayAboveAModalDialogAndTheOverlayHostAnswers() = runComposeUiTest {
        var toaster: Toaster? = null
        var pagePresses = 0
        var answer: Boolean? = null
        val overlays = Overlays()
        var ask: () -> Unit = {}
        val dialogChanges = mutableListOf<Boolean>()
        setContent {
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            val own = androidx.compose.runtime.remember { Toaster() }
            toaster = own
            ask = { scope.launch { answer = overlays.confirm(ConfirmOptions("Delete?")) } }
            UiSdkRoot(
                overlayHost = {
                    OverlayHost(overlays) {
                        AlertDialogContent { AlertDialogClose(value = com.mikepenz.uisdk.components.alertdialog.CONFIRM_VALUE) { Box(Modifier.testTag("yes").size(40.dp)) } }
                    }
                },
                toastRegion = {
                    ToastRegion(own) { item, _ -> Toast(item) { ToastClose(Modifier.testTag("toast-close").size(40.dp)) { } } }
                },
            ) {
                Column {
                    Box(Modifier.testTag("page").size(40.dp).clickable { pagePresses++ })
                    Dialog(onOpenChange = { open, _ -> dialogChanges += open }) {
                        DialogTrigger(Modifier.testTag("open").size(40.dp)) { }
                        DialogContent { Box(Modifier.testTag("body").size(100.dp)) }
                    }
                }
            }
        }
        press("page")
        assertEquals(1, pagePresses)
        press("open")
        runOnIdle { val _ = toaster!!.show("Saved") }
        waitForIdle()
        press("toast-close")
        assertEquals(0, toaster!!.toasts.size)
        assertEquals(listOf(true), dialogChanges)
        onNodeWithTag("body").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf(true, false), dialogChanges)
        runOnIdle { ask() }
        waitForIdle()
        press("yes")
        assertEquals(true, answer)
    }

    private fun ComposeUiTest.toastPage(own: Toaster, content: @Composable () -> Unit) {
        setContent {
            UiSdkRoot(
                toastRegion = {
                    ToastRegion(own) { item, _ ->
                        Toast(item) {
                            Column {
                                Popover {
                                    PopoverTrigger(Modifier.testTag("more-${item.title}").size(40.dp)) { }
                                    PopoverContent { Box(Modifier.testTag("menu").size(30.dp).clickable { own.dismiss() }) }
                                }
                                ToastClose(Modifier.testTag("close-${item.title}").size(40.dp)) { }
                            }
                        }
                    }
                },
                content = content,
            )
        }
    }

    @Test
    fun pressingAToastKeepsANonModalPopoverOpen() = runComposeUiTest {
        val own = Toaster(defaultDuration = Duration.INFINITE)
        val changes = mutableListOf<Boolean>()
        toastPage(own) {
            Popover(onOpenChange = { open, _ -> changes += open }) {
                PopoverTrigger(Modifier.testTag("open").size(40.dp)) { }
                PopoverContent { Box(Modifier.testTag("body").size(40.dp).focusable()) }
            }
        }
        press("open")
        onNodeWithTag("body").performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        runOnIdle { val _ = own.show("a") }
        waitForIdle()
        // What F6, Tab or a screen reader does: focus moves into the toast.
        onNodeWithTag("close-a").performSemanticsAction(SemanticsActions.RequestFocus)
        mainClock.advanceTimeBy(500)
        assertEquals(listOf(true), changes, "focus in a toast is no focus-out")
        press("close-a")
        mainClock.advanceTimeBy(500)
        assertEquals(0, own.toasts.size)
        assertEquals(listOf(true), changes)
    }

    @Test
    fun aPopupOpenedInAToastDrawsAboveTheToasts() = runComposeUiTest {
        val own = Toaster(defaultDuration = Duration.INFINITE)
        toastPage(own) { Box(Modifier.size(40.dp)) }
        runOnIdle {
            val _ = own.show("a")
            val _ = own.show("b")
        }
        waitForIdle()
        // The newest toast is at the bottom: its popup opens upwards, over the older one.
        press("more-b")
        press("menu")
        assertEquals(0, own.toasts.size, "the press reached the popup, not the toast under it")
    }

    @Test
    fun f6ReachesTheToastsFromAModalDialog() = runComposeUiTest {
        val own = Toaster(defaultDuration = Duration.INFINITE)
        val changes = mutableListOf<Boolean>()
        toastPage(own) {
            Dialog(onOpenChange = { open, _ -> changes += open }) {
                DialogTrigger(Modifier.testTag("open").size(40.dp)) { }
                DialogContent { Box(Modifier.testTag("body").size(100.dp).focusable()) }
            }
        }
        press("open")
        runOnIdle { val _ = own.show("a") }
        waitForIdle()
        onNodeWithTag("body").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag("body").performKeyInput { pressKey(Key.F6) }
        waitForIdle()
        onNodeWithTag("body").assertIsNotFocused()
        onNode(hasAnyDescendant(hasTestTag("close-a")) and isFocused()).assertExists()
        assertEquals(listOf(true), changes)
    }
}
