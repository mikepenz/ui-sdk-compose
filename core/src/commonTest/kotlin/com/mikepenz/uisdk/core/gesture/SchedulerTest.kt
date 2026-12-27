package com.mikepenz.uisdk.core.gesture

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SchedulerTest {
    @Test
    fun tasksRunInTimeOrderWhenTheClockAdvances() {
        val s = ManualScheduler()
        val log = mutableListOf<String>()
        s.schedule(200) { log += "b" }
        s.schedule(100) { log += "a" }
        s.advanceBy(99)
        assertEquals(emptyList(), log)
        s.advanceBy(1)
        assertEquals(listOf("a"), log)
        s.advanceBy(500)
        assertEquals(listOf("a", "b"), log)
        assertEquals(600, s.nowMillis())
    }

    @Test
    fun canceledTasksNeverRun() {
        val s = ManualScheduler()
        var ran = false
        val task = s.schedule(10) { ran = true }
        task.cancel()
        task.cancel()
        s.advanceBy(100)
        assertFalse(ran)
        assertEquals(0, s.pendingCount)
    }

    @Test
    fun tasksScheduledByTasksRunInTheSameAdvance() {
        val s = ManualScheduler()
        var count = 0
        fun again() {
            count++
            if (count < 3) s.schedule(10) { again() }
        }
        s.schedule(10) { again() }
        s.advanceBy(100)
        assertEquals(3, count)
    }

    @Test
    fun keyInputHelpers() {
        assertTrue(KeyInput("a", alt = true).hasShortcutModifier)
        assertFalse(KeyInput("a", shift = true).hasShortcutModifier)
        assertTrue(KeyInput(" ").isActivation)
        assertTrue(KeyInput("Enter").isActivation)
        assertFalse(KeyInput("x").isActivation)
    }
}
