package com.mikepenz.uisdk.core.history

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StageChangesTest {
    private class Bridge : StageBridge {
        val state = mutableMapOf(
            ("region" to "value") to StageRead("europe"),
            ("terms" to "checked") to StageRead(false),
            ("pw" to "value") to StageRead("hunter2", redacted = true),
            ("locked" to "value") to StageRead("l"),
        )
        val refused = setOf("locked")
        val acted = mutableListOf<Triple<String, String, Any?>>()

        override suspend fun read(ref: String, key: String): StageRead? = state[ref to key]

        override suspend fun act(ref: String, key: String, value: Any?): Boolean {
            if (ref in refused) return false
            acted += Triple(ref, key, value)
            state[ref to key] = StageRead(value, state[ref to key]?.redacted == true)
            return true
        }
    }

    @Test
    fun appliesAndSkipsMissingAndRefused() = runTest {
        val b = Bridge()
        val staged = stageChanges(
            b,
            listOf(
                StageChange("region", "north-america"),
                StageChange("missing", "x"),
                StageChange("locked", "y"),
                StageChange("terms", true, key = "checked"),
                StageChange("region", "z", key = "nokey"),
            ),
        )
        assertEquals(
            listOf(
                AppliedChange("region", "value", "europe", "north-america"),
                AppliedChange("terms", "checked", false, true),
            ),
            staged.applied,
        )
    }

    @Test
    fun revertRunsInReverseOnceAndOnlyOnce() = runTest {
        val b = Bridge()
        val staged = stageChanges(b, listOf(StageChange("region", "na"), StageChange("terms", true, "checked")))
        b.acted.clear()
        assertTrue(staged.revert().isEmpty())
        assertEquals(listOf("terms", "region"), b.acted.map { it.first })
        assertEquals("europe", b.state["region" to "value"]!!.value)
        b.acted.clear()
        assertTrue(staged.revert().isEmpty())
        assertTrue(b.acted.isEmpty())
    }

    @Test
    fun revertOverridesPersonEditsMadeSinceThePreview() = runTest {
        val b = Bridge()
        val staged = stageChanges(b, listOf(StageChange("region", "na")))
        b.state["region" to "value"] = StageRead("edited-by-person")
        staged.revert()
        assertEquals("europe", b.state["region" to "value"]!!.value)
    }

    @Test
    fun redactedFieldsStayStagedAndReportedOnRevert() = runTest {
        val b = Bridge()
        val staged = stageChanges(b, listOf(StageChange("pw", "new")))
        assertEquals(REDACTED_VALUE, staged.applied.single().before)
        val failed = staged.revert()
        assertEquals(staged.applied, failed)
        assertEquals("new", b.state["pw" to "value"]!!.value)
    }
}
