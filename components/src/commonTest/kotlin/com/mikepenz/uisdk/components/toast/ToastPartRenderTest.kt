package com.mikepenz.uisdk.components.toast

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.overlay.assertPassThroughChangesNothing
import com.mikepenz.uisdk.components.overlay.exists
import com.mikepenz.uisdk.components.overlay.inside
import com.mikepenz.uisdk.components.overlay.passThrough
import com.mikepenz.uisdk.components.overlay.rogue
import com.mikepenz.uisdk.components.overlay.tagged
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.semantics.AgentConfirmKey
import com.mikepenz.uisdk.compose.semantics.AgentHiddenKey
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration

private fun <S> pass(rendered: Boolean): PartRender<S>? = if (rendered) passThrough() else null

@OptIn(ExperimentalTestApi::class)
class ToastPartRenderTest {
    private class Holder {
        var toaster: Toaster? = null
        val reasons = mutableListOf<String>()

        fun show(title: String) = toaster!!.show(
            ToastOptions(
                title, "All good",
                duration = Duration.INFINITE,
                action = ToastActionSpec("Undo"),
                onDismiss = { reasons += it.reason.id },
            ),
        )
    }

    @Composable
    private fun Page(holder: Holder, content: @Composable (Toaster) -> Unit) {
        val toaster = remember { Toaster() }
        holder.toaster = toaster
        Box(Modifier.fillMaxSize()) { content(toaster) }
    }

    @Test
    fun withPassThroughElements() = assertPassThroughChangesNothing(
        "toast-region", "toast", "toast-title", "toast-description", "toast-action", "toast-close", "toast-progress",
    ) { rendered ->
        val toaster = remember { Toaster() }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            toaster.show(ToastOptions("Saved", "All good", action = ToastActionSpec("Undo"), duration = Duration.parse("1h")))
        }
        Box(Modifier.fillMaxSize()) {
            ToastRegion(toaster, render = pass(rendered)) { item, _ ->
                Toast(item, render = pass(rendered)) {
                    Column {
                        ToastTitle(render = pass(rendered)) { BasicText(it.text) }
                        ToastDescription(render = pass(rendered)) { BasicText(it.text) }
                        ToastAction(render = pass(rendered)) { BasicText(it.label) }
                        ToastClose(render = pass(rendered)) { BasicText("x") }
                        ToastProgress(render = pass(rendered)) { BasicText("progress") }
                    }
                }
            }
        }
    }

    @Test
    fun aToastOfTheAppIsSwipedDismissedAndAsksTheSameReasons() = runComposeUiTest {
        val holder = Holder()
        setContent {
            Page(holder) { toaster ->
                ToastRegion(toaster, render = tagged("region")) { item, _ ->
                    Toast(item, Modifier.size(240.dp, 60.dp), render = tagged("toast-${item.title}")) {
                        androidx.compose.foundation.layout.Row {
                            ToastClose(render = tagged("close-${item.title}")) { Box(Modifier.size(20.dp)) }
                            // The members of the scope are what a part of the app has to work with.
                            BasicText("${item.title} ${toaster === this@Toast.toaster} ${api.hasFocus}")
                        }
                    }
                }
            }
        }
        runOnIdle { holder.show("Swiped") }
        onNodeWithTag("toast-Swiped").assertWidthIsEqualTo(240.dp).assertHeightIsEqualTo(60.dp)
        assertEquals("toast", onNodeWithTag("toast-Swiped").prop(UiSlotKey))
        assertEquals("toast-region", onNodeWithTag("region").prop(UiSlotKey))
        onNodeWithTag("toast-Swiped").performTouchInput { swipe(center, center + Offset(0f, 120f), 120) }
        waitForIdle()
        runOnIdle { holder.show("Closed") }
        onNodeWithTag("close-Closed").performMouseInput { click() }
        waitForIdle()
        runOnIdle { holder.show("Escaped") }
        onNodeWithTag("toast-Escaped").focus()
        press(Key.Escape)
        waitForIdle()
        assertEquals(listOf("swipe", "close-press", "escape-key"), holder.reasons)
        assertEquals(false, exists("toast-Escaped"))
    }

    @Test
    fun aDroppedWiringCannotLeaveTheMarks() = runComposeUiTest {
        val holder = Holder()
        setContent {
            Page(holder) { toaster ->
                ToastRegion(toaster, Modifier.agentHidden()) { item, _ ->
                    Toast(item, Modifier.agentConfirm("Sure?"), render = rogue("toast")) { }
                }
            }
        }
        runOnIdle { holder.show("Saved") }
        onNode(hasTestTag("toast") and inside(AgentConfirmKey)).assertExists()
        onNode(hasTestTag("toast") and inside(AgentHiddenKey)).assertExists()
        assertEquals(null, onNodeWithTag("toast").prop(SemanticsProperties.ContentDescription))
    }
}
