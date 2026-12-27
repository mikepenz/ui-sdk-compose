package com.mikepenz.uisdk.components.resizable

import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ResizableModelTest {
    private fun spec(
        id: String,
        default: UiSize? = null,
        min: UiSize? = null,
        max: UiSize? = null,
        collapsible: Boolean = false,
        collapsed: UiSize = UiSize.Fraction(0.0),
    ) = PanelSpec(id, default, min, max, collapsible, collapsed)

    private fun pct(v: Double) = UiSize.Fraction((v) / 100)

    private fun model(vararg specs: PanelSpec, px: Double = 1000.0) = ResizableModel(specs.toList(), px)

    private fun assertLayout(expected: List<Double>, actual: List<Double>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEachIndexed { i, (e, a) -> assertTrue(kotlin.math.abs(e - a) < 1e-6, "panel $i: expected $e but was $a in $actual") }
    }

    @Test
    fun parsesSizesWithUnits() {
        assertEquals(UiSize.Fraction(0.4), parseSize("40"))
        assertEquals(UiSize.Fraction(0.4), parseSize("40%"))
        assertEquals(UiSize.Dp(240.dp), parseSize("240px"))
        assertEquals(UiSize.Dp(240.dp), parseSize(" 15rem "))
        assertNull(parseSize("wide"))
    }

    @Test
    fun layoutsRoundTripThroughText() {
        assertEquals("[30,70]", encodeLayout(listOf(30.0, 70.0)))
        assertEquals("[33.333333,66.666667]", encodeLayout(listOf(100.0 / 3, 200.0 / 3)))
        assertEquals(listOf(pct(30.0), pct(70.0)), decodeLayout("[30, 70]"))
        assertEquals("[\"240px\",75]", encodeLayout(listOf(25.0, 75.0), mapOf(0 to 240.0)))
        assertEquals(listOf(UiSize.Dp(240.dp), pct(75.0)), decodeLayout("[\"240px\",75]"))
        assertNull(decodeLayout("30,70"))
        assertNull(decodeLayout("[a,b]"))
        assertNull(decodeLayout(null))
        assertNull(decodeLayout("[]"))
        assertEquals("ui-sdk:resizable:main", resizableStorageKey("main"))
    }

    @Test
    fun inMemoryStorageStoresAndOverwrites() {
        val s = InMemoryResizableStorage()
        assertNull(s.getItem("a"))
        s.setItem("a", "1")
        s.setItem("a", "2")
        assertEquals("2", s.getItem("a"))
    }

    @Test
    fun panelsWithoutADefaultShareTheRestEvenly() {
        assertLayout(listOf(25.0, 25.0, 50.0), model(spec("a"), spec("b"), spec("c", pct(50.0))).initialLayout())
        assertLayout(listOf(50.0, 50.0), model(spec("a"), spec("b")).initialLayout())
    }

    @Test
    fun defaultsThatDoNotAddUpAreFitted() {
        val layout = model(spec("a", pct(30.0)), spec("b", pct(30.0))).initialLayout()
        assertLayout(listOf(50.0, 50.0), layout)
    }

    @Test
    fun pixelBoundsResolveAgainstTheGroupSize() {
        val m = model(spec("a", min = UiSize.Dp(250.dp)), spec("b"), px = 1000.0)
        assertEquals(25.0, m.bounds[0].min)
        val rem = model(spec("a", min = UiSize.Dp(160.dp)), spec("b"), px = 800.0)
        assertEquals(20.0, rem.bounds[0].min)
        // An unknown group size cannot resolve pixel bounds: they do not constrain.
        assertEquals(0.0, model(spec("a", min = UiSize.Dp(250.dp)), spec("b"), px = 0.0).bounds[0].min)
    }

    @Test
    fun movingTheHandleGrowsTheEarlierPanelAndShrinksTheNext() {
        val m = model(spec("a"), spec("b"))
        assertLayout(listOf(60.0, 40.0), m.move(listOf(50.0, 50.0), 0, 10.0))
        assertLayout(listOf(40.0, 60.0), m.move(listOf(50.0, 50.0), 0, -10.0))
    }

    @Test
    fun minAndMaxStopTheHandle() {
        val m = model(spec("a", min = pct(20.0), max = pct(70.0)), spec("b", min = pct(20.0)))
        assertLayout(listOf(70.0, 30.0), m.move(listOf(50.0, 50.0), 0, 40.0))
        assertLayout(listOf(20.0, 80.0), m.move(listOf(50.0, 50.0), 0, -40.0))
        // Nothing moves when already at the limit.
        val atMax = listOf(70.0, 30.0)
        assertEquals(atMax, m.move(atMax, 0, 5.0))
    }

    @Test
    fun aPanelAtItsMinimumPassesTheRestOfTheMovementToTheNext() {
        val m = model(spec("a"), spec("b", min = pct(20.0)), spec("c"))
        // b can give 5 (25 -> 20), the remaining 10 comes from c.
        assertLayout(listOf(65.0, 20.0, 15.0), m.move(listOf(50.0, 25.0, 25.0), 0, 15.0))
        // Backwards: moving handle 1 left shrinks b then a.
        assertLayout(listOf(10.0, 20.0, 70.0), m.move(listOf(40.0, 30.0, 30.0), 1, -40.0))
    }

    @Test
    fun movingLeftCascadesOverEarlierPanels() {
        val m = model(spec("a", min = pct(10.0)), spec("b", min = pct(10.0)), spec("c"))
        // handle 1 left by 45: b gives 20 (30 -> 10), a gives the remaining 25 (40 -> 15), c grows by 45.
        assertLayout(listOf(15.0, 10.0, 75.0), m.move(listOf(40.0, 30.0, 30.0), 1, -45.0))
    }

    @Test
    fun hugeMovesStopAtTheLimitsOfEveryPanel() {
        val m = model(spec("a", min = pct(10.0)), spec("b", min = pct(10.0)), spec("c", min = pct(10.0)))
        assertLayout(listOf(80.0, 10.0, 10.0), m.move(listOf(40.0, 30.0, 30.0), 0, 1e9))
        assertLayout(listOf(10.0, 10.0, 80.0), m.move(listOf(40.0, 30.0, 30.0), 1, -1e9))
    }

    @Test
    fun aCollapsiblePanelCollapsesPastHalfwayAndStaysAtItsMinimumBefore() {
        val m = model(spec("a", min = pct(20.0), collapsible = true), spec("b"))
        val start = listOf(30.0, 70.0)
        // Not yet half way between the minimum (20) and collapsed (0): sticks at 20.
        assertLayout(listOf(20.0, 80.0), m.move(start, 0, -12.0))
        // Past half way (10 below the minimum is 15 here): collapses.
        assertLayout(listOf(0.0, 100.0), m.move(start, 0, -21.0))
        assertTrue(m.isCollapsed(listOf(0.0, 100.0), 0))
    }

    @Test
    fun aCollapsedPanelReopensAtItsMinimumPastHalfway() {
        val m = model(spec("a", min = pct(20.0), collapsible = true), spec("b"))
        val collapsed = listOf(0.0, 100.0)
        assertEquals(collapsed, m.move(collapsed, 0, 9.0))
        assertLayout(listOf(20.0, 80.0), m.move(collapsed, 0, 11.0))
        assertLayout(listOf(35.0, 65.0), m.move(collapsed, 0, 35.0))
    }

    @Test
    fun collapsedSizeIsKeptWhenNotZero() {
        val m = model(spec("a", min = pct(20.0), collapsible = true, collapsed = pct(4.0)), spec("b"))
        assertLayout(listOf(4.0, 96.0), m.move(listOf(30.0, 70.0), 0, -50.0))
        assertTrue(m.isCollapsed(listOf(4.0, 96.0), 0))
    }

    @Test
    fun aCollapsedNeighbourIsSkippedAndTheMovementPassesOn() {
        val m = model(spec("a"), spec("b", min = pct(10.0), collapsible = true), spec("c", min = pct(10.0)))
        // b is collapsed; handle 0 moving right takes from c.
        assertLayout(listOf(40.0, 0.0, 60.0), m.move(listOf(30.0, 0.0, 70.0), 0, 10.0))
    }

    @Test
    fun collapseAndExpandUseTheNeighbourToAbsorb() {
        val m = model(spec("a", min = pct(20.0), collapsible = true), spec("b"), spec("c", min = pct(20.0), collapsible = true))
        val start = listOf(30.0, 40.0, 30.0)
        val collapsedFirst = assertNotNull(m.collapse(start, 0))
        assertLayout(listOf(0.0, 70.0, 30.0), collapsedFirst)
        assertLayout(listOf(30.0, 40.0, 30.0), assertNotNull(m.expand(collapsedFirst, 0, 30.0)))
        assertLayout(listOf(20.0, 50.0, 30.0), assertNotNull(m.expand(collapsedFirst, 0, null)))
        // The last panel collapses into the handle before it.
        val collapsedLast = assertNotNull(m.collapse(start, 2))
        assertLayout(listOf(30.0, 70.0, 0.0), collapsedLast)
        assertLayout(listOf(30.0, 50.0, 20.0), assertNotNull(m.expand(collapsedLast, 2, null)))
    }

    @Test
    fun collapseAndExpandRefuseWhatDoesNotApply() {
        val m = model(spec("a", min = pct(20.0), collapsible = true), spec("b"))
        assertNull(m.collapse(listOf(0.0, 100.0), 0))
        assertNull(m.collapse(listOf(50.0, 50.0), 1))
        assertNull(m.expand(listOf(50.0, 50.0), 0, null))
    }

    @Test
    fun resizePanelLetsTheNeighbourAbsorb() {
        val m = model(spec("a"), spec("b"), spec("c"))
        assertLayout(listOf(50.0, 20.0, 30.0), m.resizePanel(listOf(30.0, 40.0, 30.0), 0, 50.0))
        // Resizing the last panel pulls from the one before it.
        assertLayout(listOf(30.0, 20.0, 50.0), m.resizePanel(listOf(30.0, 40.0, 30.0), 2, 50.0))
    }

    @Test
    fun fitClampsAndRedistributes() {
        val m = model(spec("a", min = pct(30.0), max = pct(60.0)), spec("b"), spec("c"))
        assertLayout(listOf(60.0, 20.0, 20.0), m.fit(listOf(90.0, 5.0, 5.0)))
        assertLayout(listOf(30.0, 35.0, 35.0), m.fit(listOf(10.0, 35.0, 35.0)))
        val sum = m.fit(listOf(10.0, 10.0, 10.0)).sum()
        assertTrue(kotlin.math.abs(sum - 100.0) < 1e-6)
    }

    @Test
    fun fitKeepsACollapsedPanelCollapsed() {
        val m = model(spec("a", min = pct(20.0), collapsible = true), spec("b"))
        assertLayout(listOf(0.0, 100.0), m.fit(listOf(0.0, 100.0)))
        assertLayout(listOf(20.0, 80.0), m.fit(listOf(12.0, 88.0)))
    }

    @Test
    fun hugeNegativeMoveCollapsesACollapsiblePanel() {
        val m = model(spec("a", min = pct(20.0), collapsible = true), spec("b"))
        assertLayout(listOf(0.0, 100.0), m.move(listOf(50.0, 50.0), 0, -1e9))
    }

    @Test
    fun singlePanelAndInvalidHandlesDoNothing() {
        val one = model(spec("a"))
        assertEquals(listOf(100.0), one.initialLayout())
        assertEquals(listOf(100.0), one.move(listOf(100.0), 0, 10.0))
        val two = model(spec("a"), spec("b"))
        assertEquals(listOf(50.0, 50.0), two.move(listOf(50.0, 50.0), 5, 10.0))
        assertEquals(listOf(50.0, 50.0), two.move(listOf(50.0, 50.0), 0, 0.0))
    }
}
