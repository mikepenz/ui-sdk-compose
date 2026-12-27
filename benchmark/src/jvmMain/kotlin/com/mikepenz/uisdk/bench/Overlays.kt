@file:OptIn(ExperimentalComposeUiApi::class)

package com.mikepenz.uisdk.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.popup.PopupPreset
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.components.dialog.Dialog as SdkDialog

private var open by mutableStateOf(false)

@Composable
private fun Page(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) { content() }
}

/** A popup or overlay box and a click: no focus handling, no Escape, no semantics. */
@Composable
private fun Minimal(dialog: Boolean) {
    Page {
        Box(Modifier.pointerInput(Unit) { detectTapGestures { open = !open } }.button())
        if (open) {
            if (dialog) {
                Box(Modifier.fillMaxSize().background(scrim), Alignment.Center) { Box(panel) { PanelBody { Box(Modifier.button()) } } }
            } else {
                Popup(offset = IntOffset(0, 34)) { Box(panel) { PanelBody { Box(Modifier.button()) } } }
            }
        }
    }
}

/**
 * Compose's focusable `Popup` / `Dialog` (Escape, outside press, focus containment), pane title, focus on the button
 * inside and back to the trigger.
 */
@Composable
private fun Hand(dialog: Boolean) {
    Page {
        val trigger = remember { FocusRequester() }
        Box(Modifier.focusRequester(trigger).clickable(role = Role.Button) { open = !open }.button())
        if (open) {
            val body = @Composable {
                val first = remember { FocusRequester() }
                val escape = Modifier.onPreviewKeyEvent {
                    if (it.key == Key.Escape) open = false
                    it.key == Key.Escape
                }
                Box(escape.then(panel).semantics { paneTitle = "Title" }) {
                    PanelBody { Box(Modifier.focusRequester(first).clickable(role = Role.Button) {}.button()) }
                }
                LaunchedEffect(Unit) { first.requestFocus() }
                DisposableEffect(Unit) { onDispose { trigger.requestFocus() } }
            }
            if (dialog) {
                Dialog(onDismissRequest = { open = false }, properties = DialogProperties(animateTransition = false)) { body() }
            } else {
                Popup(offset = IntOffset(0, 34), onDismissRequest = { open = false }, properties = PopupProperties(focusable = true)) {
                    body()
                }
            }
        }
    }
}

@Composable
private fun Behaviors(preset: PopupPreset, dialog: Boolean) {
    PopupHost {
        Page {
            val handle = rememberPopup(preset, open = open, onOpenChange = { value, _ -> open = value })
            Box(Modifier.popupTrigger(handle).button())
            PopupContent(handle, backdrop = if (dialog) ({ Box(Modifier.fillMaxSize().background(scrim)) }) else null) {
                Box(panel) { PanelBody { Box(Modifier.press {}.button()) } }
            }
        }
    }
}

@Composable
private fun PopoverComponent() {
    PopupHost {
        Page {
            Popover(open = open, onOpenChange = { value, _ -> open = value }) {
                PopoverTrigger(render = { modifier, _, content -> Box(modifier.button()) { content() } }) {}
                PopoverContent(render = { modifier, _, content -> Box(modifier.then(panel)) { content() } }) {
                    PanelBody { Box(Modifier.press {}.button()) }
                }
            }
        }
    }
}

@Composable
private fun DialogComponent() {
    PopupHost {
        Page {
            SdkDialog(open = open, onOpenChange = { value, _ -> open = value }) {
                DialogTrigger(render = { modifier, _, content -> Box(modifier.button()) { content() } }) {}
                DialogBackdrop(Modifier.fillMaxSize().background(scrim))
                DialogContent(render = { modifier, _, content -> Box(modifier.then(panel)) { content() } }) {
                    PanelBody { Box(Modifier.press {}.button()) }
                }
            }
        }
    }
}

private fun Scene.shut() {
    if (open) {
        open = false
        settle()
    }
}

private fun ops(escape: Boolean): List<Op> = listOf(
    Op("open by click", { open }, setup = { shut() }, reset = { shut() }) { click(50, 15) },
    Op(
        if (escape) "close by Escape" else "close by state write",
        { open },
        setup = { shut() },
        reset = { if (!open) click(50, 15) },
    ) {
        if (escape) {
            key(Key.Escape)
        } else {
            open = false
            settle()
        }
    },
)

private fun overlays(name: String, dialog: Boolean, component: @Composable () -> Unit): List<Case> = listOf(
    Case(name, "a minimal", ops(escape = false)) { Minimal(dialog) },
    Case(name, "b hand-written", ops(escape = true)) { Hand(dialog) },
    Case(name, "c behaviors", ops(escape = true)) { Behaviors(if (dialog) dialogPreset else popoverPreset, dialog) },
    Case(name, "d component", ops(escape = true), component),
)

fun overlayCases(): List<Case> =
    overlays("4 popover", false) { PopoverComponent() } + overlays("4d dialog", true) { DialogComponent() }
