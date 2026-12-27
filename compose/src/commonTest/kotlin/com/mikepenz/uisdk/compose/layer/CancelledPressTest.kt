package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.popup.dialogPreset
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A touch the system takes over (Android's back gesture) is not an outside press. It arrives as a release that is already
 * consumed; desktop tests cannot cancel a pointer, so an ancestor consumes the release here.
 */
@OptIn(ExperimentalTestApi::class)
class CancelledPressTest {
    @Test
    fun aCancelledTouchOutsideDoesNotDismiss() = runComposeUiTest {
        val log = mutableListOf<String>()
        var takeOver = true
        val cancel = Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (takeOver) event.changes.filter { it.previousPressed && !it.pressed }.forEach { it.consume() }
                }
            }
        }
        setContent {
            Box(cancel) {
                PopupHost(Modifier.fillMaxSize().testTag("host")) {
                    val popup = rememberPopup(dialogPreset, defaultOpen = true, onOpenChange = { o, d -> log += "$o:${d.reason.id}" })
                    PopupContent(popup) { Box(Modifier.size(40.dp)) }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("host").performTouchInput {
            down(Offset(5f, 5f))
            up()
        }
        waitForIdle()
        assertEquals(emptyList<String>(), log)
        takeOver = false
        onNodeWithTag("host").performTouchInput {
            down(Offset(5f, 5f))
            up()
        }
        waitForIdle()
        assertEquals(listOf("false:outside-press"), log)
    }
}
