package com.mikepenz.uisdk.core.history

import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.ObservedChange
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryRecorderTest {
    private var name = "Ann"
    private val recorder = HistoryRecorder()

    private fun change(next: String, source: ChangeSource) {
        val previous = name
        name = next
        recorder.onChange(
            ObservedChange("name", "input", "Name", "value", next, previous, "Imperative", source) {
                name = it as String
                true
            },
        )
    }

    @Test
    fun recordsAndUndoes() = runTest {
        change("Bo", ChangeSource.Keyboard)
        change("Cy", ChangeSource.Agent)

        assertEquals("Agent set Name to Cy", describeEntry(recorder.history.entries().last()))
        assertEquals(emptyList(), recorder.undo())
        assertEquals("Bo", name)
        recorder.redo()
        assertEquals("Cy", name)
        recorder.undoSource(ChangeSource.Agent)
        assertEquals("Bo", name)
    }

    @Test
    fun aRemovedControlCannotBeRestored() = runTest {
        change("Bo", ChangeSource.Keyboard)
        recorder.onRemoved("name")

        assertEquals(1, recorder.undo().size)
        assertEquals("Bo", name)
    }
}
