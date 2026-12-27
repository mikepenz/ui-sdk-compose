package com.mikepenz.uisdk.sample.custom

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.components.toast.ToastSide
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.components.toast.resolveToastSwipe
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.layer.TopLayer
import com.mikepenz.uisdk.compose.layer.focusPersistent
import com.mikepenz.uisdk.compose.layer.persistentLayer
import com.mikepenz.uisdk.compose.platform.AnnouncerRegions
import com.mikepenz.uisdk.compose.platform.ShortcutBinding
import com.mikepenz.uisdk.compose.platform.rememberAnnouncer
import com.mikepenz.uisdk.compose.platform.shortcuts
import com.mikepenz.uisdk.compose.popup.ObservePopups
import com.mikepenz.uisdk.core.position.Align

// A consumer's own toast region, on public API only: above every popup, F6, swipe, paused timers and announcements.

/** The toasts of [toaster] in the bottom end corner; [content] draws one. */
@Composable
fun ToastShelf(toaster: Toaster, content: @Composable (title: String) -> Unit) {
    TopLayer {
        val layers = LocalLayerHost.current
        val scope = rememberCoroutineScope()
        val announcer = rememberAnnouncer()
        val newest = remember { FocusRequester() }
        var pointerOnShelf by remember { mutableStateOf(false) }
        var pointerInPopup by remember { mutableStateOf(false) }
        var focusOnShelf by remember { mutableStateOf(false) }
        var focusInPopup by remember { mutableStateOf(false) }
        DisposableEffect(toaster) {
            val detach = toaster.attach(scope)
            onDispose { detach() }
        }
        LaunchedEffect(layers?.suppressed) { toaster.setSuppressed(layers?.suppressed == true) }
        LaunchedEffect(pointerOnShelf, pointerInPopup) { toaster.setPointerInside(pointerOnShelf || pointerInPopup) }
        LaunchedEffect(focusOnShelf, focusInPopup) { toaster.setFocusInside(focusOnShelf || focusInPopup) }
        LaunchedEffect(toaster.toasts) {
            toaster.drainAnnouncements().forEach { announcer.announce(it.text, it.politeness) }
        }
        val focusNewest = {
            val request = { newest.requestFocus() }
            val _ = layers?.focusPersistent(request) ?: request()
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
            Column(
                Modifier
                    .persistentLayer()
                    .semantics { contentDescription = "Shelf" }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                when (awaitPointerEvent(PointerEventPass.Initial).type) {
                                    PointerEventType.Enter -> pointerOnShelf = true
                                    PointerEventType.Exit -> pointerOnShelf = false
                                }
                            }
                        }
                    }
                    .onFocusChanged { focusOnShelf = it.hasFocus }
                    .focusGroup()
                    .shortcuts(ShortcutBinding("f6", global = true) { focusNewest() }, disabled = toaster.visible.isEmpty()),
            ) {
                ObservePopups({ pointerInPopup = it }, { focusInPopup = it }) {
                    toaster.visible.forEachIndexed { index, item ->
                        key(item.id) {
                            var drag by remember { mutableStateOf(Offset.Zero) }
                            Box(
                                (if (index == 0) Modifier.focusRequester(newest) else Modifier)
                                    .pointerInput(item.id) {
                                        detectDragGestures(
                                            onDragStart = {
                                                drag = Offset.Zero
                                                toaster.setSwiping(item.id, true)
                                            },
                                            onDragCancel = { toaster.setSwiping(item.id, false) },
                                            onDragEnd = {
                                                val direction = resolveToastSwipe(
                                                    drag.x.toDouble(), drag.y.toDouble(), 0.0, 0.0,
                                                    size.width.toDouble(), size.height.toDouble(), ToastSide.Bottom, Align.End, rtl = false,
                                                )
                                                if (direction == null || !toaster.swipeDismiss(item.id, direction)) toaster.setSwiping(item.id, false)
                                            },
                                        ) { change, amount ->
                                            change.consume()
                                            drag += amount
                                        }
                                    }
                                    .semantics { contentDescription = "Toast ${item.title}" }
                                    .focusable(),
                            ) { content(item.title.orEmpty()) }
                        }
                    }
                }
            }
        }
        AnnouncerRegions(announcer)
    }
}
