@file:OptIn(ExperimentalTestApi::class)

package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.toast.ToastItem
import com.mikepenz.uisdk.components.toast.ToastOptions
import com.mikepenz.uisdk.components.toast.ToastSide
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.components.toast.resolveToastSwipe
import com.mikepenz.uisdk.compose.platform.rememberAnnouncer
import com.mikepenz.uisdk.core.position.Align
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration

// region toast-own-region
@Composable
private fun OwnToastRegion(toaster: Toaster) {
    val announcer = rememberAnnouncer()
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val host = rememberCoroutineScope()
    DisposableEffect(toaster, host) {
        val detach = toaster.attach(host) // timers and promise work run here
        onDispose { detach() }
    }
    LaunchedEffect(windowFocused) { toaster.setWindowActive(windowFocused) }
    LaunchedEffect(toaster.toasts) {
        toaster.drainAnnouncements().forEach { announcer.announce(it.text, it.politeness) }
    }
    Column(
        Modifier
            .pointerInput(toaster) {
                awaitPointerEventScope {
                    while (true) {
                        when (awaitPointerEvent().type) {
                            PointerEventType.Enter -> toaster.setPointerInside(true)
                            PointerEventType.Exit -> toaster.setPointerInside(false)
                        }
                    }
                }
            }
            .onFocusChanged { toaster.setFocusInside(it.hasFocus) },
    ) {
        toaster.visible.forEach { item -> key(item.id) { OwnToast(toaster, item) } }
    }
}

@Composable
private fun OwnToast(toaster: Toaster, item: ToastItem) {
    Column(
        Modifier.pointerInput(item.id) {
            var moved = Offset.Zero
            detectDragGestures(
                onDragStart = {
                    moved = Offset.Zero
                    toaster.setSwiping(item.id, true)
                },
                onDragEnd = {
                    val direction = resolveToastSwipe(
                        dx = moved.x.toDouble(), dy = moved.y.toDouble(), vx = 0.0, vy = 0.0,
                        width = size.width.toDouble(), height = size.height.toDouble(),
                        side = ToastSide.Bottom, align = Align.End, rtl = false,
                    )
                    if (direction == null || !toaster.swipeDismiss(item.id, direction)) toaster.setSwiping(item.id, false)
                },
                onDragCancel = { toaster.setSwiping(item.id, false) },
            ) { _, amount -> moved += amount }
        },
    ) {
        BasicText(item.title.orEmpty(), Modifier.size(200.dp, 40.dp))
        item.action?.let { action -> Button(onClick = { toaster.pressAction(item.id) }) { BasicText(action.label) } }
        Button(onClick = { toaster.pressClose(item.id) }) { BasicText("Close ${item.title}") }
    }
}
// endregion toast-own-region

class SnippetsToastTest {
    @Test
    fun ownRegionDismissesByButtonAndSwipe() = runComposeUiTest {
        lateinit var toaster: Toaster
        setContent {
            toaster = remember { Toaster(defaultDuration = Duration.INFINITE) }
            OwnToastRegion(toaster)
        }
        runOnIdle {
            val _ = toaster.show(ToastOptions("One"))
            val _ = toaster.show(ToastOptions("Two"))
        }
        onNodeWithText("Close One").performClick()
        runOnIdle { assertEquals(listOf("Two"), toaster.toasts.map { it.title }) }
        onNodeWithText("Two").performTouchInput { swipeRight() }
        runOnIdle { assertEquals(emptyList(), toaster.toasts.map { it.title }) }
    }
}
