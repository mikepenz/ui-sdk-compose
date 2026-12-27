@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.mikepenz.uisdk.components.toast.ToastRegion
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.core.gesture.ManualScheduler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private fun pause(paused: Boolean): String = runStep("Notifications", "pause", paused.toString())

/** `toast.pause`, through the bridge. */
abstract class ToastActionsTest(private val via: Via) {
    private val scheduler = ManualScheduler()
    private lateinit var toaster: Toaster
    private val listed = AgentPolicy(actions = setOf("toast.pause"))

    @Composable
    private fun Toasts() {
        toaster = remember { Toaster(scheduler = scheduler) }
        ToastRegion(toaster) { item, _ -> Toast(item) { ToastTitle { BasicText(it.text) } } }
    }

    private suspend fun AgentHarness.show(title: String) {
        test.runOnUiThread {
            val _ = toaster.show(title)
        }
        test.waitForIdle()
    }

    private fun AgentHarness.wait(millis: Long) {
        test.runOnUiThread { scheduler.advanceBy(millis) }
        test.waitForIdle()
    }

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { Toasts() }) {
        show("Saved")
        assertFalse("run=" in snapshot(), snapshot())
        refusedStep(pause(true), "nothing is called")
        assertFalse(toaster.paused)
    }

    @Test
    fun aPauseHoldsTheTimersUntilItIsReleased() = agentTest(via, listed, content = { Toasts() }) {
        show("Saved")
        ok(pause(true))
        wait(60_000)
        assertEquals(1, toaster.toasts.size)
        ok(pause(false))
        wait(60_000)
        assertEquals(0, toaster.toasts.size)
    }

    @Test
    fun aPauseEndsWithTheLastToast() = agentTest(via, listed, content = { Toasts() }) {
        show("Saved")
        ok(pause(true))
        test.runOnUiThread {
            val _ = toaster.dismiss()
        }
        test.waitForIdle()
        // Nothing to hold, so nothing offers it.
        assertFalse("run=" in snapshot(), snapshot())
        show("Sent")
        assertFalse(toaster.paused)
        wait(60_000)
        assertEquals(0, toaster.toasts.size)
    }

    @Test
    fun releasingDoesNotEndAPauseOfThePerson() = agentTest(via, listed, content = { Toasts() }) {
        show("Saved")
        test.runOnUiThread { toaster.setPointerInside(true) }
        ok(pause(false))
        assertTrue(toaster.paused)
    }
}

class SemanticsToastActionsTest : ToastActionsTest(Via.Semantics)

class RegistryToastActionsTest : ToastActionsTest(Via.Registry)
