package com.mikepenz.uisdk.core.list

import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScrollPickerTest {
    // 10 options of 40px, the viewport is 120px tall, padding 40 at both ends so first/last can reach the center.
    private fun options(disabled: Set<Int> = emptySet()) = (0 until 10).map { PickerOption(40.0 + it * 40.0, 40.0, it in disabled) }

    private fun picker(disabled: Set<Int> = emptySet(), onSelect: ((Int, ScrollPickerReason) -> Unit)? = null) =
        bindScrollPicker({ options(disabled) }, { 120.0 }, onSelect)

    @Test fun centerIndexIsTheNearestToTheViewportCenter() {
        val p = picker()
        assertEquals(0, p.centerIndex(0.0)) // center 60 -> option 0 (center 60)
        assertEquals(1, p.centerIndex(40.0))
        assertEquals(1, p.centerIndex(55.0)) // center 115 -> option1(100) closer than option2(140)
        assertEquals(9, p.centerIndex(10000.0))
        assertEquals(-1, bindScrollPicker({ emptyList() }, { 100.0 }).centerIndex(0.0))
    }

    @Test fun offsetForCentersTheOptionAndClamps() {
        val p = picker()
        assertEquals(0.0, p.offsetFor(0))
        assertEquals(40.0, p.offsetFor(1))
        assertEquals(360.0, p.offsetFor(9))
        assertEquals(360.0, p.offsetFor(50))
        assertEquals(0.0, p.offsetFor(-3))
    }

    @Test fun scrollingSelectsEachNewCenteredOptionOnce() {
        val seen = mutableListOf<Pair<Int, ScrollPickerReason>>()
        val p = picker(onSelect = { i, r -> seen.add(i to r) })
        assertEquals(0, p.scroll(0.0))
        assertEquals(-1, p.scroll(10.0)) // still option 0
        assertEquals(1, p.scroll(40.0))
        assertEquals(2, p.scroll(80.0, ScrollPickerReason.Drag))
        assertEquals(listOf(0 to ScrollPickerReason.Scroll, 1 to ScrollPickerReason.Scroll, 2 to ScrollPickerReason.Drag), seen)
        assertEquals(2, p.selectedIndex)
    }

    @Test fun disabledOptionsArePassedOverAndSettleToTheNearestEnabled() {
        val seen = mutableListOf<Int>()
        val p = picker(disabled = setOf(2, 3), onSelect = { i, _ -> seen.add(i) })
        p.scroll(0.0)
        p.scroll(40.0)
        assertEquals(-1, p.scroll(80.0)) // option 2 disabled: not selected on the way
        assertEquals(-1, p.scroll(120.0))
        assertEquals(listOf(0, 1), seen)
        // stopping on a disabled option settles to the nearest enabled one (option 1 at offset 40 or option 4 at 160)
        assertEquals(40.0, p.settleOffset(70.0))
        assertEquals(160.0, p.settleOffset(110.0))
        assertEquals(40.0, p.settleOffset(40.0))
        // nothing enabled: stays where it is
        assertEquals(12.0, picker(disabled = (0 until 10).toSet()).settleOffset(12.0))
    }

    @Test fun listboxDrivenSelectionGlidesWithoutSelectingTheWay() {
        val seen = mutableListOf<Int>()
        val p = picker(onSelect = { i, _ -> seen.add(i) })
        assertEquals(200.0, p.sync(5))
        assertEquals(5, p.selectedIndex)
        assertTrue(seen.isEmpty())
        assertEquals(200.0, p.glideOffset(5))
        assertNull(p.sync(99))
        // the user's own scroll has priority
        p.beginUserScroll()
        assertNull(p.sync(7))
        assertEquals(7, p.selectedIndex)
        p.endUserScroll()
        assertEquals(120.0, p.sync(3))
    }

    @Test fun pickerOffsetsAreDistancesFromTheCenterInOptions() {
        val p = picker()
        val atTwo = p.pickerOffsets(80.0) // option 2 centered
        assertEquals(-2.0, atTwo[0])
        assertEquals(0.0, atTwo[2])
        assertEquals(1.0, atTwo[3])
        val between = p.pickerOffsets(100.0) // halfway between options 2 and 3
        assertEquals(-1.5, between[1])
        assertEquals(-0.5, between[2])
        assertEquals(0.5, between[3])
        val before = p.pickerOffsets(-40.0) // one option before the first
        assertEquals(1.0, before[0])
        assertEquals(10.0, before[9])
        val after = p.pickerOffsets(440.0) // two options past the last
        assertEquals(-2.0, after[9])
        assertEquals(emptyList(), bindScrollPicker({ emptyList() }, { 100.0 }).pickerOffsets(0.0))
    }

    @Test fun pageStepIsOneScreenfulMinusOneOption() {
        assertEquals(2, picker().pageStep()) // 120/40 = 3 - 1
        assertEquals(1, bindScrollPicker({ options() }, { 40.0 }).pageStep())
        assertEquals(1, bindScrollPicker({ emptyList() }, { 40.0 }).pageStep())
    }

    @Test fun pageKeysStopAtEndsSkipDisabledAndReport() {
        val seen = mutableListOf<Pair<Int, ScrollPickerReason>>()
        val p = picker(disabled = setOf(4), onSelect = { i, r -> seen.add(i to r) })
        p.sync(0)
        assertEquals(2, p.page(1))
        assertEquals(3, p.page(1)) // 4 would be 4 -> disabled, falls back toward the origin (3)
        assertEquals(3, p.selectedIndex)
        p.sync(9)
        assertEquals(-1, p.page(1)) // already at the end
        assertEquals(7, p.page(-1))
        assertEquals(listOf(2 to ScrollPickerReason.PageKey, 3 to ScrollPickerReason.PageKey, 7 to ScrollPickerReason.PageKey), seen)
    }

    @Test fun keydownHandlesOnlyPageKeys() {
        val seen = mutableListOf<Int>()
        val p = picker(onSelect = { i, _ -> seen.add(i) })
        p.sync(0)
        assertTrue(p.keydown(key(NavKey.PageDown)))
        assertTrue(p.keydown(key(NavKey.PageUp)))
        assertEquals(listOf(2, 0), seen)
        assertFalse(p.keydown(key(NavKey.ArrowDown)))
        assertFalse(p.keydown(key(NavKey.PageDown, prevented = true)))
        assertFalse(p.keydown(key(NavKey.PageDown, ctrl = true)))
    }
}
