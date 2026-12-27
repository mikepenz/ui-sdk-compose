@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.mikepenz.uisdk.components.toast

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.gesture.ManualScheduler
import com.mikepenz.uisdk.core.platform.Politeness
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class ToasterTest {
    private fun TestScope.make(
        exit: Duration = Duration.ZERO,
        max: Int = 3,
    ): Pair<Toaster, ManualScheduler> {
        val clock = ManualScheduler()
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + SupervisorJob())
        val toaster = Toaster(scheduler = clock, scope = scope, exitDuration = exit)
        toaster.maxVisible = max
        return toaster to clock
    }

    private fun Toaster.titles() = toasts.map { it.title }

    @Test
    fun aToastTimesOutAfterFiveSecondsWithReasonTimeout() = runTest {
        val (toaster, clock) = make()
        val reasons = mutableListOf<String>()
        toaster.show(ToastOptions("Saved", onDismiss = { reasons += it.reason.id }))
        clock.advanceBy(4_999)
        assertEquals(listOf<String?>("Saved"), toaster.titles())
        clock.advanceBy(1)
        assertTrue(toaster.toasts.isEmpty())
        assertEquals(listOf("timeout"), reasons)
    }

    @Test
    fun infiniteAndLoadingToastsStayUntilDismissed() = runTest {
        val (toaster, clock) = make()
        toaster.show(ToastOptions("a", duration = Duration.INFINITE))
        toaster.loading("b")
        clock.advanceBy(60_000)
        assertEquals(2, toaster.toasts.size)
        assertNull(toaster.remaining(toaster.toasts[0].id))
    }

    @Test
    fun toastsListNewestFirstAndConveniencesSetTheType() = runTest {
        val (toaster, _) = make()
        toaster.success("one")
        toaster.info("two")
        toaster.warning("three")
        assertEquals(listOf<String?>("three", "two", "one"), toaster.titles())
        assertEquals(listOf(ToastType.Warning, ToastType.Info, ToastType.Success), toaster.toasts.map { it.type })
        toaster.error("four")
        assertEquals(ToastType.Error, toaster.toasts.first { it.title == "four" }.type)
    }

    @Test
    fun beyondMaxVisibleTheNewestShowAndOlderOnesWaitWithStoppedTimers() = runTest {
        val (toaster, clock) = make(max = 2)
        val a = toaster.show(ToastOptions("a", duration = 4.seconds))
        clock.advanceBy(1_000)
        toaster.show(ToastOptions("b", duration = 10.seconds))
        val c = toaster.show(ToastOptions("c", duration = 4.seconds))
        assertEquals(listOf<String?>("c", "b"), toaster.visible.map { it.title })
        assertTrue(toaster.queued(a))
        clock.advanceBy(4_000)
        assertFalse(toaster.toasts.any { it.id == c })
        assertEquals(listOf<String?>("b", "a"), toaster.visible.map { it.title }, "a took the free place")
        clock.advanceBy(2_999)
        assertTrue(toaster.toasts.any { it.id == a }, "a had 3 s left when it was pushed out")
        clock.advanceBy(1)
        assertFalse(toaster.toasts.any { it.id == a })
    }

    @Test
    fun hoverPausesTimersAndTheyResumeWithTheRemainingTime() = runTest {
        val (toaster, clock) = make()
        toaster.show("a")
        clock.advanceBy(2_000)
        toaster.setPointerInside(true)
        assertTrue(toaster.paused && toaster.expanded)
        clock.advanceBy(60_000)
        assertEquals(1, toaster.toasts.size)
        toaster.setPointerInside(false)
        clock.advanceBy(2_999)
        assertEquals(1, toaster.toasts.size)
        clock.advanceBy(1)
        assertTrue(toaster.toasts.isEmpty())
    }

    @Test
    fun pauseOnHoverFalseIgnoresThePointerButFocusAlwaysPauses() = runTest {
        val (toaster, clock) = make()
        toaster.pauseOnHover = false
        toaster.show("a")
        toaster.setPointerInside(true)
        assertFalse(toaster.paused)
        clock.advanceBy(5_000)
        assertTrue(toaster.toasts.isEmpty())
        toaster.show("b")
        toaster.setFocusInside(true)
        clock.advanceBy(60_000)
        assertEquals(1, toaster.toasts.size)
        toaster.setFocusInside(false)
        clock.advanceBy(5_000)
        assertTrue(toaster.toasts.isEmpty())
    }

    @Test
    fun windowBlurPausesUnlessTurnedOff() = runTest {
        val (toaster, clock) = make()
        toaster.show("a")
        toaster.setWindowActive(false)
        clock.advanceBy(60_000)
        assertEquals(1, toaster.toasts.size)
        toaster.setWindowActive(true)
        clock.advanceBy(5_000)
        assertTrue(toaster.toasts.isEmpty())
        toaster.pauseOnWindowBlur = false
        toaster.show("b")
        toaster.setWindowActive(false)
        clock.advanceBy(5_000)
        assertTrue(toaster.toasts.isEmpty())
    }

    @Test
    fun aSwipedToastDoesNotTimeOutAndSwipeDismissRecordsTheDirection() = runTest {
        val (toaster, clock) = make()
        val reasons = mutableListOf<String>()
        val id = toaster.show(ToastOptions("a", onDismiss = { reasons += it.reason.id }))
        toaster.setSwiping(id, true)
        assertTrue(toaster.isPaused(id) && toaster.swiping(id))
        clock.advanceBy(60_000)
        assertEquals(1, toaster.toasts.size)
        assertTrue(toaster.swipeDismiss(id, ToastSwipeDirection.Down))
        assertEquals(listOf("swipe"), reasons)
        assertTrue(toaster.toasts.isEmpty())
    }

    @Test
    fun aNotDismissibleToastRefusesSwipeAndEscapeButCloseAndImperativeStillWork() = runTest {
        val (toaster, _) = make()
        val id = toaster.show(ToastOptions("a", dismissible = false, duration = Duration.INFINITE))
        assertFalse(toaster.swipeDismiss(id, ToastSwipeDirection.Up))
        assertFalse(toaster.dismiss(id, ToastReason.EscapeKey))
        assertEquals(1, toaster.toasts.size)
        toaster.pressClose(id)
        assertTrue(toaster.toasts.isEmpty())
        val id2 = toaster.show(ToastOptions("b", dismissible = false, duration = Duration.INFINITE))
        assertTrue(toaster.dismiss(id2))
    }

    @Test
    fun onDismissCanCancelAndACanceledTimeoutRestartsTheCountdown() = runTest {
        val (toaster, clock) = make()
        var calls = 0
        val id = toaster.show(
            ToastOptions("a", onDismiss = { details: ChangeDetails<ToastReason> ->
                calls++
                if (calls == 1) details.cancel()
            }),
        )
        clock.advanceBy(5_000)
        assertEquals(1, toaster.toasts.size, "the canceled timeout keeps it")
        clock.advanceBy(4_999)
        assertEquals(1, toaster.toasts.size, "the full duration runs again")
        clock.advanceBy(1)
        assertTrue(toaster.toasts.isEmpty())
        assertEquals(2, calls)
        assertFalse(toaster.dismiss(id))
    }

    @Test
    fun aSecondShowWithTheSameIdUpdatesInsteadOfDuplicating() = runTest {
        val (toaster, clock) = make()
        toaster.show(ToastOptions("first", id = "sync"))
        clock.advanceBy(3_000)
        toaster.show(ToastOptions("second", id = "sync", type = ToastType.Success))
        assertEquals(1, toaster.toasts.size)
        assertEquals("second", toaster.toasts.single().title)
        assertEquals(ToastType.Success, toaster.toasts.single().type)
        clock.advanceBy(4_999)
        assertEquals(1, toaster.toasts.size, "the timer restarted")
        clock.advanceBy(1)
        assertTrue(toaster.toasts.isEmpty())
    }

    @Test
    fun updateChangesFieldsAndReportsAbsentToasts() = runTest {
        val (toaster, _) = make()
        val id = toaster.loading("Working")
        assertTrue(toaster.update(id, ToastPatch(title = "Done", type = ToastType.Success, duration = 2.seconds)))
        val item = toaster.toasts.single()
        assertEquals("Done", item.title)
        assertEquals(ToastType.Success, item.type)
        assertEquals(2.seconds, item.duration)
        toaster.dismiss(id)
        assertFalse(toaster.update(id, ToastPatch(title = "x")))
    }

    @Test
    fun promiseShowsLoadingThenSuccessOrError() = runTest {
        val (toaster, _) = make()
        val gate = CompletableDeferred<Int>()
        val id = toaster.promise(
            block = { gate.await() },
            loading = ToastMessage.Text("Saving"),
            success = { ToastMessage.Text("Saved $it") },
            error = { ToastMessage.Text("Failed") },
        )
        advanceUntilIdle()
        assertEquals(ToastType.Loading, toaster.toasts.single().type)
        gate.complete(7)
        advanceUntilIdle()
        assertEquals("Saved 7", toaster.toasts.single().title)
        assertEquals(ToastType.Success, toaster.toasts.single().type)
        toaster.dismiss(id)

        val failing = toaster.promise<Unit>(
            block = { error("nope") },
            loading = ToastMessage.Text("Saving"),
            success = { ToastMessage.Text("ok") },
            error = { ToastMessage.Text("Failed: ${it.message}") },
        )
        advanceUntilIdle()
        assertEquals(ToastType.Error, toaster.toasts.single().type)
        assertEquals("Failed: nope", toaster.toasts.single().title)
        assertEquals(failing, toaster.toasts.single().id)
    }

    @Test
    fun aToastDismissedWhileLoadingStaysClosed() = runTest {
        val (toaster, _) = make()
        val gate = CompletableDeferred<Unit>()
        val id = toaster.promise(
            block = { gate.await() },
            loading = ToastMessage.Text("Saving"),
            success = { ToastMessage.Text("Saved") },
            error = { ToastMessage.Text("Failed") },
        )
        advanceUntilIdle()
        toaster.dismiss(id)
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(toaster.toasts.isEmpty())
    }

    @Test
    fun aPendingActionKeepsTheToastAndPausesItThenDismissesWithAction() = runTest {
        val (toaster, clock) = make()
        val gate = CompletableDeferred<Unit>()
        val reasons = mutableListOf<String>()
        val id = toaster.show(
            ToastOptions("Undo?", action = ToastActionSpec("Undo", onAction = { gate.await() }), onDismiss = { reasons += it.reason.id }),
        )
        toaster.pressAction(id)
        advanceUntilIdle()
        assertTrue(toaster.actionState(id).pending)
        assertTrue(toaster.isPaused(id))
        clock.advanceBy(60_000)
        assertEquals(1, toaster.toasts.size)
        toaster.pressAction(id)
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(toaster.toasts.isEmpty())
        assertEquals(listOf("action"), reasons)
    }

    @Test
    fun aFailingActionKeepsTheToastAndRecordsTheErrorUntilPressedAgain() = runTest {
        val (toaster, _) = make()
        var attempts = 0
        val id = toaster.show(
            ToastOptions(
                "x", duration = Duration.INFINITE,
                action = ToastActionSpec("Retry", onAction = {
                    attempts++
                    if (attempts == 1) error("boom")
                }),
            ),
        )
        toaster.pressAction(id)
        advanceUntilIdle()
        assertEquals("boom", assertNotNull(toaster.actionState(id).error).message)
        assertEquals(1, toaster.toasts.size)
        toaster.pressAction(id)
        advanceUntilIdle()
        assertTrue(toaster.toasts.isEmpty())
    }

    @Test
    fun anActionWithDismissOffKeepsTheToast() = runTest {
        val (toaster, _) = make()
        var ran = 0
        val id = toaster.show(
            ToastOptions("x", duration = Duration.INFINITE, action = ToastActionSpec("Go", onAction = { ran++ }, dismiss = false)),
        )
        toaster.pressAction(id)
        advanceUntilIdle()
        assertEquals(1, ran)
        assertEquals(1, toaster.toasts.size)
        assertFalse(toaster.actionState(id).pending)
    }

    @Test
    fun anActionHrefIsHandedToTheLinkOpener() = runTest {
        val (toaster, _) = make()
        val opened = mutableListOf<String>()
        val id = toaster.show(ToastOptions("x", action = ToastActionSpec("Open", href = "https://example.com")))
        toaster.pressAction(id, openLink = { opened += it })
        advanceUntilIdle()
        assertEquals(listOf("https://example.com"), opened)
        assertTrue(toaster.toasts.isEmpty())
    }

    @Test
    fun closeRunsTheCancelHandlerFirst() = runTest {
        val (toaster, _) = make()
        val gate = CompletableDeferred<Unit>()
        val reasons = mutableListOf<String>()
        val id = toaster.show(
            ToastOptions(
                "x", duration = Duration.INFINITE, cancel = ToastCancelSpec("Cancel", onAction = { gate.await() }),
                onDismiss = { reasons += it.reason.id },
            ),
        )
        toaster.pressClose(id)
        advanceUntilIdle()
        assertTrue(toaster.closeState(id).pending)
        assertEquals(1, toaster.toasts.size)
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(toaster.toasts.isEmpty())
        assertEquals(listOf("close-press"), reasons)
    }

    @Test
    fun closeWithoutCancelDismissesAtOnce() = runTest {
        val (toaster, _) = make()
        val id = toaster.show(ToastOptions("x", duration = Duration.INFINITE))
        toaster.pressClose(id)
        assertTrue(toaster.toasts.isEmpty())
    }

    @Test
    fun errorsAreAnnouncedAssertivelyAndTheRestPolitely() = runTest {
        val (toaster, _) = make()
        toaster.success("Saved", "All good")
        toaster.error("Failed")
        toaster.show(ToastOptions("Heads up", priority = ToastPriority.Assertive))
        assertEquals(
            listOf(
                ToastAnnouncement("Saved. All good", Politeness.Polite),
                ToastAnnouncement("Failed", Politeness.Assertive),
                ToastAnnouncement("Heads up", Politeness.Assertive),
            ),
            toaster.drainAnnouncements(),
        )
        assertTrue(toaster.drainAnnouncements().isEmpty())
    }

    @Test
    fun aDismissedToastLeavesForTheExitDurationThenIsRemoved() = runTest {
        val (toaster, clock) = make(exit = 300.milliseconds)
        val id = toaster.show(ToastOptions("a", duration = Duration.INFINITE))
        toaster.dismiss(id)
        assertTrue(toaster.leaving(id))
        assertEquals(1, toaster.toasts.size)
        clock.advanceBy(299)
        assertEquals(1, toaster.toasts.size)
        clock.advanceBy(1)
        assertTrue(toaster.toasts.isEmpty())
    }

    @Test
    fun dismissWithoutAnIdClosesEveryToast() = runTest {
        val (toaster, _) = make()
        toaster.show("a")
        toaster.show("b")
        assertTrue(toaster.dismiss())
        assertTrue(toaster.toasts.isEmpty())
        assertFalse(toaster.dismiss())
    }

    @Test
    fun remainingMillisCountsDownWhileRunningAndFreezesWhilePaused() = runTest {
        val (toaster, clock) = make()
        val id = toaster.show("a")
        assertEquals(5_000.milliseconds, toaster.remaining(id))
        clock.advanceBy(1_500)
        assertEquals(3_500.milliseconds, toaster.remaining(id))
        toaster.setPointerInside(true)
        clock.advanceBy(10_000)
        assertEquals(3_500.milliseconds, toaster.remaining(id))
    }

    @Test
    fun expandedFollowsTheOptionPointerAndFocus() = runTest {
        val (toaster, _) = make()
        assertFalse(toaster.expanded)
        toaster.keepExpanded = true
        assertTrue(toaster.expanded)
        toaster.keepExpanded = false
        toaster.setFocusInside(true)
        assertTrue(toaster.expanded)
        toaster.setFocusInside(false)
        assertFalse(toaster.expanded)
    }

    @Test
    fun reasonsUseUiSdkIds() {
        assertEquals(listOf("timeout", "close-press", "swipe", "escape-key", "action", "imperative"), ToastReason.entries.map { it.id })
    }
}
