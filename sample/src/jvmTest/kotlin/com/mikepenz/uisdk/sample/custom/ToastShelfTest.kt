package com.mikepenz.uisdk.sample.custom

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.toast.ToastOptions
import com.mikepenz.uisdk.components.toast.ToastReason
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.ShortcutHost
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ToastShelfTest {
    private val toaster = Toaster()
    private val reasons = mutableListOf<ToastReason>()

    /** A modal popup on the page, and in each toast a popup of its own. */
    @Composable
    private fun Page() {
        ShortcutHost {
            PopupHost(Modifier.fillMaxSize()) {
                val dialog = rememberPopup(dialogPreset)
                Box(Modifier.testTag("page").size(50.dp).popupTrigger(dialog).focusable())
                PopupContent(dialog, backdrop = { Box(Modifier.fillMaxSize()) }) { Box(Modifier.testTag("dialog").size(80.dp).focusable()) }
                ToastShelf(toaster) { title ->
                    val more = rememberPopup(popoverPreset)
                    Box(Modifier.size(240.dp, 60.dp)) { Box(Modifier.testTag("more-$title").size(20.dp).popupTrigger(more)) }
                    PopupContent(more) { Box(Modifier.testTag("menu").size(100.dp).focusable()) }
                }
            }
        }
    }

    private fun shelf(block: ComposeUiTest.() -> Unit) = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Page() }
        mainClock.advanceTimeByFrame()
        runOnIdle { val _ = toaster.show(ToastOptions("Saved", onDismiss = { reasons += it.reason })) }
        mainClock.advanceTimeBy(100)
        block()
    }

    private fun ComposeUiTest.exists(): Boolean =
        onAllNodes(androidx.compose.ui.test.hasContentDescription("Toast Saved")).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun f6ReachesTheShelfOverAModalPopupAndTheToastStays() = shelf {
        onNodeWithTag("page").performMouseInput { click() }
        mainClock.advanceTimeBy(500)
        onNodeWithTag("dialog").performKeyInput { pressKey(Key.F6) }
        mainClock.advanceTimeBy(10_000)
        onNodeWithContentDescription("Toast Saved").assertIsFocused()
        onNodeWithTag("dialog").assertExists()
    }

    @Test
    fun aSwipeDismisses() = shelf {
        onNodeWithContentDescription("Toast Saved").performTouchInput { swipeRight() }
        mainClock.advanceTimeBy(100)
        assertEquals(listOf(ToastReason.Swipe), reasons)
    }

    @Test
    fun theTimerWaitsWhileThePointerIsInAPopupOfAToast() = shelf {
        onNodeWithTag("more-Saved").performMouseInput { click() }
        mainClock.advanceTimeBy(500)
        onNodeWithTag("menu").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(10_000)
        assert(exists())
        onNodeWithTag("page").performMouseInput { moveTo(center) }
        onNodeWithTag("page").requestFocus()
        mainClock.advanceTimeBy(10_000)
        assertEquals(listOf(ToastReason.Timeout), reasons)
    }
}
