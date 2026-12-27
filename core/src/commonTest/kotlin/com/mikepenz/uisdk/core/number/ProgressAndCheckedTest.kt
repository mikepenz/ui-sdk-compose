package com.mikepenz.uisdk.core.number

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ProgressAndCheckedTest {
    @Test fun progressStatusAndPercent() {
        assertEquals(ProgressStatus.Unknown, ProgressState(null).status)
        assertNull(ProgressState(null).percent)
        assertEquals("", ProgressState(null).valueText())
        assertEquals(ProgressStatus.Progressing, ProgressState(40.0).status)
        assertEquals(40.0, ProgressState(40.0).percent)
        assertEquals("40%", ProgressState(40.0).valueText())
        assertEquals(ProgressStatus.Complete, ProgressState(100.0).status)
        assertEquals(100.0, ProgressState(250.0).percent)
        assertEquals(0.0, ProgressState(-3.0).percent)
        assertEquals(25.0, ProgressState(5.0, 4.0, 8.0).percent)
        assertNull(ProgressState(Double.NaN).percent)
        assertFailsWith<IllegalArgumentException> { ProgressState(1.0, 5.0, 5.0) }
    }

    @Test fun triStateToggle() {
        assertEquals(CheckedState.Checked, CheckedState.Unchecked.toggled())
        assertEquals(CheckedState.Unchecked, CheckedState.Checked.toggled())
        assertEquals(CheckedState.Checked, CheckedState.Indeterminate.toggled())
        assertEquals(CheckedState.Checked, CheckedState.of(true))
        assertEquals(true, CheckedState.Checked.isChecked)
        assertEquals(false, CheckedState.Indeterminate.isChecked)
    }

    @Test fun parentCheckbox() {
        val all = listOf("a", "b", "c")
        assertEquals(CheckedState.Unchecked, CheckedState.parentOf(emptyList<String>(), all))
        assertEquals(CheckedState.Indeterminate, CheckedState.parentOf(listOf("a"), all))
        assertEquals(CheckedState.Checked, CheckedState.parentOf(all, all))
        assertEquals(CheckedState.Unchecked, CheckedState.parentOf(listOf("a"), emptyList<String>()))
        assertEquals(all, CheckedState.toggleAll(listOf("a"), all))
        assertEquals(all, CheckedState.toggleAll(emptyList(), all))
        assertEquals(emptyList(), CheckedState.toggleAll(all, all))
    }
}
