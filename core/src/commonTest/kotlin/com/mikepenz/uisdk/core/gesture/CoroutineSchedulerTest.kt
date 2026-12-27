package com.mikepenz.uisdk.core.gesture

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CoroutineSchedulerTest {
    @Test
    fun runsTasksAfterTheirDelayOnTheCoroutineClock() = runTest {
        val scheduler = CoroutineScheduler(this)
        var ran = 0
        scheduler.schedule(100) { ran++ }
        advanceTimeBy(99)
        runCurrent()
        assertEquals(0, ran)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, ran)
    }

    @Test
    fun canceledTasksNeverRunAndTheClockIsMonotonic() = runTest {
        val scheduler = CoroutineScheduler(this)
        var ran = 0
        scheduler.schedule(100) { ran++ }.cancel()
        advanceTimeBy(500)
        runCurrent()
        assertEquals(0, ran)
        val a = scheduler.nowMillis()
        val b = scheduler.nowMillis()
        assertTrue(b >= a)
    }
}
