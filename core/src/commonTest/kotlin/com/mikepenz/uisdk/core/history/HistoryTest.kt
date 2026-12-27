package com.mikepenz.uisdk.core.history

import com.mikepenz.uisdk.core.change.ChangeSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HistoryTest {
    private class Controls(val values: MutableMap<Pair<String, String>, Any?> = mutableMapOf(), val refuse: MutableSet<String> = mutableSetOf()) {
        val log = mutableListOf<Triple<String, String, Any?>>()
        val restorer = HistoryRestorer { ref, key, value ->
            if (ref in refuse) {
                false
            } else {
                values[ref to key] = value
                log += Triple(ref, key, value)
                true
            }
        }
    }

    private fun change(
        ref: String = "name",
        value: Any? = "b",
        previous: Any? = "a",
        source: ChangeSource = ChangeSource.Keyboard,
        reason: String = "input",
        key: String = "value",
        label: String = "Project name",
        redacted: Boolean = false,
    ) = HistoryChange(ref, label, key, value, previous, source, reason, redacted)

    @Test
    fun recordsAndTracksPosition() {
        val h = History()
        assertEquals(0, h.position())
        val e = h.record(change())!!
        assertEquals(1, e.id)
        assertEquals(1, h.position())
        assertEquals(listOf(e), h.entries())
    }

    @Test
    fun ignoresUnknownKeys() {
        val h = History()
        assertNull(h.record(change(key = "open")))
        assertTrue(h.entries().isEmpty())
        val custom = History(keys = setOf("open"))
        assertEquals("open", custom.record(change(key = "open"))!!.key)
        assertEquals(setOf("value", "checked", "pressed"), DEFAULT_HISTORY_KEYS)
    }

    @Test
    fun coalescesSameRefKeySourceReason() {
        val h = History()
        h.record(change(value = "ab", previous = "a"))
        h.record(change(value = "abc", previous = "ab"))
        assertEquals(1, h.entries().size)
        assertEquals("abc", h.entries()[0].value)
        assertEquals("a", h.entries()[0].previous)
    }

    @Test
    fun doesNotCoalesceDifferingOrExcludedChanges() {
        val h = History()
        h.record(change())
        h.record(change(source = ChangeSource.Agent))
        h.record(change(reason = "other"))
        h.record(change(ref = "other"))
        h.record(change(reason = "item-press"))
        h.record(change(reason = "item-press"))
        h.record(change(reason = "imperative"))
        h.record(change(reason = "imperative"))
        assertEquals(8, h.entries().size)
        val off = History(coalesce = false)
        off.record(change())
        off.record(change())
        assertEquals(2, off.entries().size)
    }

    @Test
    fun seekBackRestoresPreviousAndForwardRestoresValue() = runTest {
        val c = Controls()
        val h = History()
        h.record(change(ref = "a", previous = "", value = "1"))
        h.record(change(ref = "b", previous = "x", value = "y", source = ChangeSource.Agent))
        assertTrue(h.seek(0, c.restorer).isEmpty())
        assertEquals("", c.values["a" to "value"])
        assertEquals("x", c.values["b" to "value"])
        assertEquals(0, h.position())
        assertTrue(h.seek(2, c.restorer).isEmpty())
        assertEquals("1", c.values["a" to "value"])
        assertEquals("y", c.values["b" to "value"])
        assertEquals(2, h.position())
    }

    @Test
    fun seekBackRestoresEarliestPreviousPerControl() = runTest {
        val c = Controls()
        val h = History(coalesce = false)
        h.record(change(previous = "a", value = "b"))
        h.record(change(previous = "b", value = "c"))
        h.seek(0, c.restorer)
        assertEquals(listOf(Triple("name", "value", "a" as Any?)), c.log)
        c.log.clear()
        h.seek(2, c.restorer)
        assertEquals(listOf(Triple("name", "value", "c" as Any?)), c.log)
    }

    @Test
    fun seekClampsAndNoopsAtSamePosition() = runTest {
        val c = Controls()
        val h = History()
        h.record(change())
        assertTrue(h.seek(99, c.restorer).isEmpty())
        assertEquals(1, h.position())
        h.seek(-5, c.restorer)
        assertEquals(0, h.position())
        assertTrue(c.log.size == 1)
    }

    @Test
    fun seekReportsFailuresButContinues() = runTest {
        val c = Controls()
        c.refuse += "a"
        val h = History()
        h.record(change(ref = "a", previous = "1", value = "2"))
        h.record(change(ref = "b", previous = "3", value = "4"))
        val failed = h.seek(0, c.restorer)
        assertEquals(listOf(RestoreFailure("a", "value", "1")), failed)
        assertEquals("3", c.values["b" to "value"])
        assertEquals(0, h.position()) // something went back
    }

    @Test
    fun seekKeepsPositionWhenNothingRestored() = runTest {
        val c = Controls()
        c.refuse += "a"
        val h = History()
        h.record(change(ref = "a"))
        assertEquals(1, h.seek(0, c.restorer).size)
        assertEquals(1, h.position())
    }

    @Test
    fun redactedEntriesCannotBeRestored() = runTest {
        val c = Controls()
        val h = History()
        h.record(change(ref = "pw", previous = "secret", value = "secret2", redacted = true))
        val failed = h.seek(0, c.restorer)
        assertEquals(listOf(RestoreFailure("pw", "value", REDACTED_VALUE)), failed)
        assertTrue(c.log.isEmpty())
    }

    @Test
    fun recordingAfterSeekDropsLaterEntries() = runTest {
        val c = Controls()
        val h = History(coalesce = false)
        h.record(change(ref = "a"))
        h.record(change(ref = "b"))
        h.seek(1, c.restorer)
        h.record(change(ref = "c"))
        assertEquals(listOf("a", "c"), h.entries().map { it.ref })
        assertEquals(2, h.position())
    }

    @Test
    fun restorationsAreNotRecorded() = runTest {
        val h = History()
        h.record(change(ref = "a", previous = "1", value = "2"))
        val recording = HistoryRestorer { ref, key, value ->
            h.record(change(ref = ref, key = key, value = value, previous = "2", source = ChangeSource.Programmatic))
            // changes to other controls meanwhile are still recorded
            h.record(change(ref = "other", value = "z", previous = "y"))
            true
        }
        h.seek(0, recording)
        assertEquals(listOf("a", "other"), h.entries().map { it.ref })
    }

    @Test
    fun undoSourceRestoresLatestOtherValueOrStart() = runTest {
        val c = Controls()
        val h = History(coalesce = false)
        h.record(change(ref = "a", previous = "0", value = "1", source = ChangeSource.Keyboard))
        h.record(change(ref = "a", previous = "1", value = "2", source = ChangeSource.Agent))
        h.record(change(ref = "b", previous = "p", value = "q", source = ChangeSource.Agent))
        assertTrue(h.undoSource(ChangeSource.Agent, c.restorer).isEmpty())
        assertEquals("1", c.values["a" to "value"])
        assertEquals("p", c.values["b" to "value"])
        assertEquals(listOf(false, true, true), h.entries().map { it.reverted })
    }

    @Test
    fun undoSourceKeepsLaterPersonEdit() = runTest {
        val c = Controls()
        val h = History(coalesce = false)
        h.record(change(previous = "0", value = "1", source = ChangeSource.Agent))
        h.record(change(previous = "1", value = "2", source = ChangeSource.Keyboard))
        h.undoSource(ChangeSource.Agent, c.restorer)
        assertEquals("2", c.values["name" to "value"])
    }

    @Test
    fun undoSourceFailureLeavesEntriesApplied() = runTest {
        val c = Controls()
        c.refuse += "a"
        val h = History()
        h.record(change(ref = "a", previous = "0", value = "1", source = ChangeSource.Agent))
        val failed = h.undoSource(ChangeSource.Agent, c.restorer)
        assertEquals(listOf(RestoreFailure("a", "value", "0")), failed)
        assertFalse(h.entries()[0].reverted)
    }

    @Test
    fun undoSourceRedactedFails() = runTest {
        val h = History()
        h.record(change(ref = "pw", source = ChangeSource.Agent, redacted = true))
        val failed = h.undoSource(ChangeSource.Agent) { _, _, _ -> true }
        assertEquals(REDACTED_VALUE, failed.single().value)
        assertFalse(h.entries()[0].reverted)
    }

    @Test
    fun seekSkipsRevertedEntries() = runTest {
        val c = Controls()
        val h = History()
        h.record(change(ref = "a", previous = "0", value = "1", source = ChangeSource.Agent))
        h.undoSource(ChangeSource.Agent, c.restorer)
        c.log.clear()
        assertTrue(h.seek(0, c.restorer).isEmpty())
        assertTrue(c.log.isEmpty())
        assertEquals(0, h.position())
    }

    @Test
    fun subscribeClearDestroy() {
        val h = History()
        var calls = 0
        val off = h.subscribe { calls++ }
        h.record(change())
        assertEquals(1, calls)
        h.clear()
        assertEquals(2, calls)
        assertTrue(h.entries().isEmpty())
        assertEquals(0, h.position())
        off()
        h.record(change())
        assertEquals(2, calls)
        h.subscribe { calls++ }
        h.destroy()
        assertNull(h.record(change()))
        assertEquals(2, calls)
    }

    @Test
    fun describeEntrySentences() {
        val agent = HistoryEntry(1, "name", "Project name", "value", "Atlas", "x", ChangeSource.Agent, "input")
        assertEquals("Agent set Project name to Atlas", describeEntry(agent))
        assertEquals("You set Project name to Atlas", describeEntry(agent.copy(source = ChangeSource.Mouse)))
        assertEquals("App set Project name to Atlas", describeEntry(agent.copy(source = ChangeSource.Programmatic)))
        assertEquals("You set name to true", describeEntry(agent.copy(label = " ", value = true, source = ChangeSource.Keyboard)))
        assertEquals("You set Project name to [redacted]", describeEntry(agent.copy(redacted = true, source = ChangeSource.Touch)))
    }
}
