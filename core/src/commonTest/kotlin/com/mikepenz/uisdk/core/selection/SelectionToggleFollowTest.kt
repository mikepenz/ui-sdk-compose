package com.mikepenz.uisdk.core.selection

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SelectionToggleFollowTest {
    private val keys = listOf("a", "b", "c", "d", "e")

    private fun checkboxes(
        multiple: Boolean = true,
        toggle: Boolean = true,
        selectable: (String) -> Boolean = { true },
        onChange: ((List<String>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    ) = createSelection({ keys }, { multiple }, selectable, onValueChange = onChange, toggleOnPress = { toggle })

    @Test fun defaultPlainPressStillChooses() {
        val s = checkboxes(toggle = false)
        s.press("a")
        s.press("b")
        assertEquals(listOf("b"), s.selected)
        assertFalse(s.isToggleOnPress)
    }

    @Test fun plainPressTogglesOnAndOff() {
        val s = checkboxes()
        assertTrue(s.isToggleOnPress)
        s.press("a")
        s.press("c")
        assertEquals(listOf("a", "c"), s.selected)
        s.press("a")
        assertEquals(listOf("c"), s.selected)
        s.press("c")
        assertEquals(emptyList(), s.selected)
    }

    @Test fun shiftPressStillExtendsARangeFromTheAnchor() {
        val s = checkboxes()
        s.press("b")
        s.press("d", shift = true)
        assertEquals(listOf("b", "c", "d"), s.selected)
    }

    @Test fun primaryPressStillToggles() {
        val s = checkboxes()
        s.press("a", primary = true)
        s.press("c", primary = true)
        s.press("a", primary = true)
        assertEquals(listOf("c"), s.selected)
    }

    @Test fun singleModeIsUnaffected() {
        val s = checkboxes(multiple = false)
        s.press("a")
        s.press("a")
        assertEquals(listOf("a"), s.selected, "a radio cannot be unchecked by clicking it")
        s.press("b")
        assertEquals(listOf("b"), s.selected)
    }

    @Test fun touchTapsToggle() {
        val s = checkboxes(toggle = false)
        s.press("a", touch = true)
        s.press("b", touch = true)
        s.press("a", touch = true)
        assertEquals(listOf("b"), s.selected)
    }

    @Test fun spaceTogglesTheFocusedItem() {
        val s = checkboxes()
        assertTrue(s.keydown(key(NavKey.Space), "b"))
        assertTrue(s.keydown(key(NavKey.Space), "d"))
        assertEquals(listOf("b", "d"), s.selected)
        s.keydown(key(NavKey.Space), "b")
        assertEquals(listOf("d"), s.selected)
    }

    @Test fun pressReportsItemPressWithTheMouseSource() {
        val seen = mutableListOf<Pair<SelectionReason, ChangeSource>>()
        val s = checkboxes(onChange = { _, d -> seen += d.reason to d.source })
        s.press("a")
        assertEquals(listOf(SelectionReason.ItemPress to ChangeSource.Mouse), seen)
    }

    @Test fun perCallOverrideBeatsTheStateOption() {
        val s = checkboxes(toggle = false)
        s.press("a", toggleOnPress = true)
        s.press("b", toggleOnPress = true)
        assertEquals(listOf("a", "b"), s.selected)
        val t = checkboxes(toggle = true)
        t.press("a")
        t.press("b", toggleOnPress = false)
        assertEquals(listOf("b"), t.selected)
    }

    @Test fun unselectableKeysAreNotToggled() {
        val s = checkboxes(selectable = { it != "b" })
        assertFalse(s.press("b"))
        assertEquals(emptyList(), s.selected)
        assertFalse(s.canSelect("b"))
        assertTrue(s.canSelect("a"))
    }

    @Test fun toggleOnPressIsReadLazily() {
        var on = false
        val s = createSelection({ keys }, { true }, toggleOnPress = { on })
        s.press("a")
        s.press("b")
        assertEquals(listOf("b"), s.selected)
        on = true
        s.press("c")
        assertEquals(listOf("b", "c"), s.selected)
    }

    // --- followFocus ---

    @Test fun followFocusChoosesWithListNavigationAndKeyboard() {
        val seen = mutableListOf<Pair<SelectionReason, ChangeSource>>()
        val s = createSelection({ keys }, onValueChange = { _, d -> seen += d.reason to d.source })
        assertTrue(s.followFocus("b", "a"))
        assertEquals(listOf("b"), s.selected)
        assertEquals(listOf(SelectionReason.ListNavigation to ChangeSource.Keyboard), seen)
        assertEquals("b", s.anchor())
    }

    @Test fun followFocusRejectsUnselectableKeys() {
        val s = createSelection({ keys }, selectable = { it != "b" })
        assertFalse(s.followFocus("b"))
        assertEquals(emptyList(), s.selected)
    }

    @Test fun followFocusReportsACanceledChange() {
        val s = createSelection({ keys }, defaultValue = listOf("a"), onValueChange = { _, d -> d.cancel() })
        assertFalse(s.followFocus("b", "a"))
        assertEquals(listOf("a"), s.selected)
    }

    @Test fun followFocusOnTheSelectedKeyIsAccepted() {
        val s = createSelection({ keys }, defaultValue = listOf("b"))
        assertTrue(s.followFocus("b"))
        assertEquals(listOf("b"), s.selected)
    }

    @Test fun followFocusWithShiftExtendsInMultipleMode() {
        val s = checkboxes(toggle = false)
        s.choose("b")
        assertTrue(s.followFocus("d", "b", shift = true))
        assertEquals(listOf("b", "c", "d"), s.selected)
    }

    @Test fun followFocusWithShiftChoosesInSingleMode() {
        val s = createSelection({ keys })
        assertTrue(s.followFocus("c", shift = true))
        assertEquals(listOf("c"), s.selected)
    }

    @Test fun followFocusRejectionIsPerCall() {
        var refuse = true
        val s = createSelection({ keys }, onValueChange = { _, d -> if (refuse) d.cancel() })
        assertFalse(s.followFocus("a"))
        refuse = false
        assertTrue(s.followFocus("a"))
        assertEquals(listOf("a"), s.selected)
    }
}
