package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.key
import com.mikepenz.uisdk.core.drag.ptr
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.PointerKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AreaTest {
    private val sets = mutableListOf<Pair<AreaValue, ChangeDetails<AreaReason>>>()
    private val commits = mutableListOf<Pair<AreaValue, ChangeDetails<AreaReason>>>()
    private var accept = true
    private var disabled = false
    private var rtl = false
    private val surface = Rect(100.0, 100.0, 300.0, 200.0) // 200 x 100

    private fun area(
        initial: AreaValue = AreaValue(30.0, 70.0),
        x: AreaAxis = AreaAxis(0.0, 100.0, 1.0, "Warmth"),
        y: AreaAxis = AreaAxis(0.0, 100.0, 1.0, "Energy"),
        valueText: ((AreaValue) -> String)? = null,
    ) = AreaState(
        initial,
        AreaOptions(
            set = { v, d -> sets += v to d; accept },
            x = { x }, y = { y }, valueText = valueText,
            onCommit = { v, d -> commits += v to d },
            disabled = { disabled }, rtl = { rtl },
        ),
    )

    @Test
    fun aPressJumpsTheValueUnderThePointerWithYFromTheBottom() {
        val a = area()
        val drag = assertNotNull(a.pointerDown(ptr(200.0, 175.0), surface))
        assertEquals(AreaValue(50.0, 25.0), a.value)
        assertEquals(AreaReason.TrackPress, sets.single().second.reason)
        drag.up(ptr(200.0, 175.0))
        assertEquals(1, commits.size)
        assertEquals(AreaValue(50.0, 25.0), commits.single().first)
        assertEquals(AreaReason.TrackPress, commits.single().second.reason)
    }

    @Test
    fun dragFollowsEvenPastTheEdgesAndCommitsOnLift() {
        val a = area()
        val drag = assertNotNull(a.pointerDown(ptr(200.0, 150.0), surface))
        drag.move(ptr(250.0, 120.0))
        assertEquals(AreaValue(75.0, 80.0), a.value)
        assertEquals(AreaReason.Drag, sets.last().second.reason)
        drag.move(ptr(900.0, -500.0))
        assertEquals(AreaValue(100.0, 100.0), a.value)
        drag.move(ptr(-900.0, 900.0))
        assertEquals(AreaValue(0.0, 0.0), a.value)
        assertTrue(commits.isEmpty())
        drag.up(ptr(-900.0, 900.0))
        assertEquals(AreaValue(0.0, 0.0), commits.single().first)
        assertEquals(AreaReason.Drag, commits.single().second.reason)
    }

    @Test
    fun aPressThatLeavesTheValueWhereItWasStillCommitsOnLift() {
        val a = area(initial = AreaValue(50.0, 50.0))
        val drag = assertNotNull(a.pointerDown(ptr(200.0, 150.0), surface))
        assertTrue(sets.isEmpty())
        drag.up(ptr(200.0, 150.0))
        assertEquals(1, commits.size)
    }

    @Test
    fun valuesSnapToTheStepWithinTheAxisRange() {
        val a = area(x = AreaAxis(0.0, 100.0, 10.0, "X"), y = AreaAxis(-1.0, 1.0, 0.25, "Y"))
        a.pointerDown(ptr(100.0 + 200.0 * 0.37, 100.0 + 100.0 * 0.5), surface)
        assertEquals(40.0, a.value.x)
        assertEquals(0.0, a.value.y)
        a.pointerDown(ptr(100.0 + 200.0 * 0.5, 100.0 + 100.0 * 0.21), surface) // y fraction .79 -> -1 + 1.58 = .58 -> .5
        assertEquals(0.5, a.value.y)
    }

    @Test
    fun rtlMirrorsTheXAxisForThePointerAndTheKeys() {
        rtl = true
        val a = area()
        a.pointerDown(ptr(280.0, 150.0), surface) // near the right edge = start in rtl
        assertEquals(10.0, a.value.x)
        a.keydown(key("ArrowRight"))
        assertEquals(9.0, a.value.x)
        a.keydown(key("ArrowLeft"))
        assertEquals(10.0, a.value.x)
    }

    @Test
    fun arrowsStepEachAxisAndShiftStepsTen() {
        val a = area()
        assertTrue(a.keydown(key("ArrowRight")))
        assertEquals(AreaValue(31.0, 70.0), a.value)
        a.keydown(key("ArrowLeft"))
        a.keydown(key("ArrowUp"))
        a.keydown(key("ArrowDown", shift = true))
        assertEquals(AreaValue(30.0, 61.0), a.value)
        assertEquals(AreaReason.StepKey, sets.last().second.reason)
        assertEquals(ChangeSource.Keyboard, sets.last().second.source)
        assertEquals(AreaValue(30.0, 61.0), commits.last().first)
        assertEquals(4, commits.size)
    }

    @Test
    fun pageHomeAndEndJump() {
        val a = area()
        a.keydown(key("PageUp"))
        assertEquals(80.0, a.value.y)
        a.keydown(key("PageDown"))
        a.keydown(key("PageDown"))
        assertEquals(60.0, a.value.y)
        a.keydown(key("Home"))
        assertEquals(0.0, a.value.x)
        a.keydown(key("End"))
        assertEquals(100.0, a.value.x)
    }

    @Test
    fun keysWithShortcutModifiersAndOtherKeysAreLeftToTheApp() {
        val a = area()
        assertFalse(a.keydown(key("ArrowRight", alt = true)))
        assertFalse(a.keydown(key("ArrowRight", ctrl = true)))
        assertFalse(a.keydown(key("ArrowRight", meta = true)))
        assertFalse(a.keydown(key("x")))
        assertTrue(sets.isEmpty())
    }

    @Test
    fun aKeyAtTheLimitChangesNothingAndDoesNotCommit() {
        val a = area(initial = AreaValue(100.0, 0.0))
        assertTrue(a.keydown(key("ArrowRight")))
        assertTrue(sets.isEmpty())
        assertTrue(commits.isEmpty())
    }

    @Test
    fun disabledIgnoresPointerAndKeyboardButNotSet() {
        disabled = true
        val a = area()
        assertNull(a.pointerDown(ptr(200.0, 150.0), surface))
        assertFalse(a.keydown(key("ArrowRight")))
        assertTrue(a.set(AreaValue(10.0, 10.0)))
        assertEquals(AreaValue(10.0, 10.0), a.value)
        assertTrue(a.thumbSemantics().disabled)
    }

    @Test
    fun disablingDuringADragEndsItAndCommitsWhereItStopped() {
        val a = area()
        val drag = assertNotNull(a.pointerDown(ptr(200.0, 150.0), surface))
        drag.move(ptr(250.0, 150.0))
        disabled = true
        drag.move(ptr(280.0, 150.0))
        assertEquals(75.0, a.value.x)
        assertEquals(75.0, commits.single().first.x)
        assertFalse(drag.isActive)
    }

    @Test
    fun setFromCodeSnapsClampsReportsImperativeAndDoesNotCommit() {
        val a = area(x = AreaAxis(0.0, 100.0, 5.0))
        assertTrue(a.set(AreaValue(62.0, 150.0)))
        assertEquals(AreaValue(60.0, 100.0), a.value)
        assertEquals(AreaReason.Imperative, sets.last().second.reason)
        assertEquals(ChangeSource.Programmatic, sets.last().second.source)
        assertTrue(commits.isEmpty())
        assertFalse(a.set(AreaValue(61.0, 100.0)))
    }

    @Test
    fun setRunsOnlyWhenTheSnappedValueDiffersAndRefusalKeepsTheValue() {
        val a = area()
        assertFalse(a.set(AreaValue(30.2, 70.1)))
        assertTrue(sets.isEmpty())
        accept = false
        assertFalse(a.set(AreaValue(1.0, 1.0)))
        assertEquals(AreaValue(30.0, 70.0), a.value)
        assertTrue(a.keydown(key("ArrowRight")))
        assertTrue(commits.isEmpty())
        a.updateValue(AreaValue(5.0, 5.0))
        assertEquals(AreaValue(5.0, 5.0), a.value)
    }

    @Test
    fun cancelingThroughDetailsRefuses() {
        val a = AreaState(AreaValue(0.0, 0.0), AreaOptions(set = { _, d -> d.cancel(); true }))
        assertFalse(a.set(AreaValue(0.5, 0.5)))
    }

    @Test
    fun fractionsAndSemantics() {
        val a = area()
        assertEquals(AreaValue(0.3, 0.7), a.fractions())
        assertEquals("Warmth 30%, Energy 70%", a.valueText())
        val sem = a.thumbSemantics()
        assertEquals(30.0, sem.valueNow)
        assertEquals(0.0, sem.valueMin)
        assertEquals(100.0, sem.valueMax)
        assertFalse(sem.disabled)
        assertEquals("X 50%, Y 50%", area(AreaValue(0.5, 0.5), AreaAxis(), AreaAxis()).valueText())
        assertEquals("30% saturation", area(valueText = { "${it.x.toInt()}% saturation" }).valueText())
        assertEquals(AreaValue(0.0, 0.0), area(AreaValue(5.0, 5.0), AreaAxis(5.0, 5.0), AreaAxis(5.0, 5.0)).fractions())
    }

    @Test
    fun touchPressUsesTouchSourceAndDisposeStops() {
        val a = area()
        val drag = assertNotNull(a.pointerDown(ptr(200.0, 150.0, kind = PointerKind.Touch), surface))
        assertEquals(ChangeSource.Touch, sets.single().second.source)
        a.dispose()
        drag.up(ptr(0.0, 0.0, kind = PointerKind.Touch))
        assertTrue(commits.isEmpty())
        assertNotNull(createArea(AreaValue(0.0, 0.0), AreaOptions(set = { _, _ -> true })))
        assertNull(area().pointerDown(ptr(0.0, 0.0, button = 2), surface))
    }
}
