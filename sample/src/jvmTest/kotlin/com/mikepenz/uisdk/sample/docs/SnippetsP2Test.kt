@file:OptIn(ExperimentalTestApi::class)

package com.mikepenz.uisdk.sample.docs

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.drawer.Drawer
import com.mikepenz.uisdk.components.drawer.DrawerOutlet
import com.mikepenz.uisdk.components.drawer.rememberDrawerController
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.toast.ToastActionSpec
import com.mikepenz.uisdk.components.toast.ToastOptions
import com.mikepenz.uisdk.components.toast.ToastRegion
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.compose.interaction.InputModalityProvider
import com.mikepenz.uisdk.compose.layer.PersistentLayer
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.ProvideIsApple
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.popupClose
import com.mikepenz.uisdk.compose.popup.popupDescription
import com.mikepenz.uisdk.compose.popup.popupTitle
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.sample.press
import com.mikepenz.uisdk.sample.slots
import com.mikepenz.uisdk.sample.textExists
import com.mikepenz.uisdk.sample.typeText
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

// Examples of the overlay pages for keepMounted, sheets, viewports, exit animations, popup part modifiers, persistent
// layers and toast part overrides. Change an example here and on its page together.

@Composable
private fun P2Root(content: @Composable () -> Unit) {
    ProvideIsApple(false) { InputModalityProvider { PopupHost(Modifier.fillMaxSize()) { content() } } }
}

private fun ComposeUiTest.p2Click(text: String) {
    onNode(hasText(text), useUnmergedTree = true).performMouseInput { click() }
    waitForIdle()
}

/** Whether [text] shows: the merged tree, which leaves out kept-mounted content that is closed. */
private fun ComposeUiTest.p2Shows(text: String): Boolean = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

private fun ComposeUiTest.p2SwipeDown(text: String) {
    onNode(hasText(text), useUnmergedTree = true).performTouchInput { swipe(center, center + Offset(0f, 200f), 80) }
    waitForIdle()
}

// region p2-popover-keep-mounted
@Composable
fun P2PopoverKeepMounted() {
    Popover {
        PopoverTrigger { BasicText("Draft") }
        PopoverContent(keepMounted = true) {
            Column {
                BasicTextField(rememberTextFieldState()) // the text is still there the next time it opens
                PopoverClose { BasicText("Close draft") }
            }
        }
    }
}
// endregion p2-popover-keep-mounted

// region p2-popup-parts
@Composable
fun P2PopupParts() {
    val popup = rememberPopup(popoverPreset)
    BasicText("About", Modifier.popupTrigger(popup))
    PopupContent(popup) {
        Column {
            BasicText("About this file", Modifier.popupTitle(popup, "About this file"))
            BasicText("Edited today", Modifier.popupDescription(popup, "Edited today"))
            BasicText("Got it", Modifier.popupClose(popup))
        }
    }
}
// endregion p2-popup-parts

// region p2-dialog-sheet
@Composable
fun P2DialogSheet() {
    Dialog(presentation = Presentation.Sheet) {
        DialogTrigger { BasicText("Share") }
        DialogBackdrop { backdrop -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f * backdrop.dim))) }
        DialogContent(Modifier.width(320.dp).height(240.dp).background(Color.White)) {
            BasicText("Drag down to close") // reason `swipe`
        }
    }
}
// endregion p2-dialog-sheet

// region p2-dialog-viewport
@Composable
fun P2DialogViewport() {
    Dialog {
        DialogTrigger { BasicText("Terms") }
        DialogViewport(Modifier.verticalScroll(rememberScrollState())) {
            DialogContent(Modifier.width(320.dp).background(Color.White)) {
                Column {
                    repeat(60) { BasicText("Clause ${it + 1}") }
                    DialogClose { BasicText("Accept") }
                }
            }
        }
    }
}
// endregion p2-dialog-viewport

// region p2-dialog-animated
@Composable
fun P2DialogAnimated() {
    Dialog(animated = true) {
        DialogTrigger { BasicText("Animate") }
        DialogContent { state ->
            val progress = remember { Animatable(0f) }
            LaunchedEffect(state.endingStyle) {
                progress.animateTo(if (state.endingStyle) 0f else 1f)
                completeTransition() // after a close this removes the content
            }
            Box(
                Modifier.graphicsLayer {
                    alpha = progress.value
                    transformOrigin = state.transformOrigin
                },
            ) {
                DialogClose { BasicText("Fade out") }
            }
        }
    }
}
// endregion p2-dialog-animated

// region p2-persistent-layer
@Composable
fun P2PersistentLayer() {
    var calls by remember { mutableIntStateOf(0) }
    PersistentLayer(alignment = Alignment.BottomEnd) {
        BasicText("Call support ($calls)", Modifier.clickable { calls++ }) // usable even over a modal dialog
    }
    Dialog {
        DialogTrigger { BasicText("Open checkout") }
        DialogContent { BasicText("Checkout") }
    }
}
// endregion p2-persistent-layer

// region p2-drawer-outlet
@Composable
fun P2DrawerOutletOutside() {
    val controller = rememberDrawerController()
    Box(Modifier.fillMaxSize()) {
        // The app shell shrinks while the drawer (declared elsewhere) slides in.
        DrawerOutlet(controller) { outlet ->
            BasicText(
                if (outlet.open) "Shell behind the drawer" else "Shell",
                Modifier.graphicsLayer {
                    scaleX = 1f - 0.05f * outlet.expand
                    scaleY = 1f - 0.05f * outlet.expand
                },
            )
        }
        Drawer(controller = controller) {
            DrawerTrigger(Modifier.align(Alignment.Center)) { BasicText("Open filters") }
            DrawerContent(Modifier.fillMaxSize(0.5f).background(Color.White)) {
                DrawerClose { BasicText("Close filters") }
            }
        }
    }
}
// endregion p2-drawer-outlet

// region p2-hover-card-keep-mounted
@Composable
fun P2HoverCardKeepMounted() {
    com.mikepenz.uisdk.components.hovercard.HoverCard(delay = 0.milliseconds) {
        HoverCardTrigger(href = "https://ui-sdk.dev") { BasicText("ui-sdk") }
        HoverCardContent(keepMounted = true) {
            Column { BasicTextField(rememberTextFieldState("Notes"), Modifier.size(120.dp, 20.dp)) }
        }
    }
}
// endregion p2-hover-card-keep-mounted

// region p2-toast-parts
@Composable
fun P2ToastParts() {
    val toaster = remember { Toaster() }
    var log by remember { mutableStateOf("nothing yet") }
    Column {
        BasicText(
            "Archive",
            Modifier.clickable { toaster.show(ToastOptions(title = "Archived", action = ToastActionSpec("Undo"))) },
        )
        BasicText(log)
    }
    ToastRegion(toaster) { item, _ ->
        Toast(item) {
            Column {
                ToastTitle { BasicText(it.text) }
                // Overrides what a press runs for this part and keeps the toast.
                ToastAction(onAction = { source -> log = "undone by ${source.name}" }, dismiss = false) { BasicText(it.label) }
                ToastClose(onAction = { log = "closed" }) { BasicText("Dismiss") }
            }
        }
    }
}
// endregion p2-toast-parts

class SnippetsP2Test {
    @Test
    fun popoverKeepMounted() = runComposeUiTest {
        setContent { P2Root { P2PopoverKeepMounted() } }
        p2Click("Draft")
        typeText("hello")
        p2Click("Close draft")
        assertFalse(p2Shows("Close draft"))
        p2Click("Draft")
        assertTrue(p2Shows("hello"))
    }

    @Test
    fun popupParts() = runComposeUiTest {
        setContent { P2Root { P2PopupParts() } }
        p2Click("About")
        assertTrue(textExists("Edited today"))
        p2Click("Got it")
        assertFalse(textExists("Edited today"))
    }

    @Test
    fun dialogSheet() = runComposeUiTest {
        setContent { P2Root { P2DialogSheet() } }
        p2Click("Share")
        p2SwipeDown("Drag down to close")
        assertFalse(textExists("Drag down to close"))
    }

    @Test
    fun dialogViewport() = runComposeUiTest {
        setContent { P2Root { P2DialogViewport() } }
        p2Click("Terms")
        onNode(hasText("Accept"), useUnmergedTree = true).performScrollTo()
        p2Click("Accept")
        assertFalse(textExists("Accept"))
    }

    @Test
    fun dialogAnimated() = runComposeUiTest {
        setContent { P2Root { P2DialogAnimated() } }
        p2Click("Animate")
        assertTrue(textExists("Fade out"))
        p2Click("Fade out")
        assertFalse(textExists("Fade out"))
    }

    @Test
    fun persistentLayer() = runComposeUiTest {
        setContent { P2Root { P2PersistentLayer() } }
        p2Click("Open checkout")
        p2Click("Call support (0)")
        assertTrue(textExists("Call support (1)"))
        assertTrue(textExists("Checkout"))
        press(Key.Escape)
        assertFalse(textExists("Checkout"))
    }

    @Test
    fun drawerOutlet() = runComposeUiTest {
        setContent { P2Root { P2DrawerOutletOutside() } }
        p2Click("Open filters")
        assertTrue(textExists("Shell behind the drawer"))
        press(Key.Escape)
        assertTrue(textExists("Shell"))
    }

    @Test
    fun hoverCardKeepMounted() = runComposeUiTest {
        setContent { P2Root { P2HoverCardKeepMounted() } }
        assertFalse(p2Shows("Notes"))
        onNode(hasText("ui-sdk"), useUnmergedTree = true).performMouseInput { moveTo(center) }
        waitForIdle()
        assertTrue(p2Shows("Notes"))
    }

    @Test
    fun toastParts() = runComposeUiTest {
        setContent { P2Root { P2ToastParts() } }
        p2Click("Archive")
        p2Click("Undo")
        assertTrue(textExists("undone by Mouse"))
        assertTrue(textExists("Archived"))
        p2Click("Dismiss")
        assertTrue(textExists("closed"))
        assertTrue(slots("toast").isEmpty())
    }
}
