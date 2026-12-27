package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.key
import com.mikepenz.uisdk.core.drag.ptr
import com.mikepenz.uisdk.core.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PreviewTest {
    private var chosen: String? = "sans"
    private var acceptChoice = true
    private val setCalls = mutableListOf<Pair<String?, PreviewReason>>()
    private val chooseCalls = mutableListOf<Pair<String, ChangeDetails<PreviewReason>>>()
    private val said = mutableListOf<String>()
    private var acceptSet = true

    private fun preview(withSet: Boolean = false, disabled: Set<String> = emptySet()) = PreviewState(
        PreviewOptions(
            choose = { k, d ->
                chooseCalls += k to d
                if (acceptChoice) chosen = k
                acceptChoice
            },
            value = { chosen },
            set = if (withSet) { v, d -> setCalls += v to d.reason; acceptSet } else null,
            disabled = { it in disabled },
            label = { "the $it font" },
            announce = { said += it },
        ),
    )

    private val rects = mapOf(
        "sans" to Rect(0.0, 0.0, 50.0, 50.0),
        "serif" to Rect(50.0, 0.0, 100.0, 50.0),
        "mono" to Rect(100.0, 0.0, 150.0, 50.0),
    )

    @Test
    fun showPreviewsAndClearPutsThePageBack() {
        val p = preview()
        assertTrue(p.show("serif"))
        assertEquals("serif", p.preview)
        assertFalse(p.show("serif"))
        assertTrue(p.clear())
        assertNull(p.preview)
        assertFalse(p.clear())
    }

    @Test
    fun theChosenAndDisabledOptionsPreviewAsNothing() {
        val p = preview(disabled = setOf("mono"))
        assertFalse(p.show("sans"))
        assertFalse(p.show("mono"))
        p.show("serif")
        assertTrue(p.show("sans")) // previewing the chosen option ends the preview
        assertNull(p.preview)
        p.show("serif")
        assertTrue(p.show(null))
        assertNull(p.preview)
    }

    @Test
    fun chooseKeepsTheOptionAndEndsThePreview() {
        val p = preview()
        p.show("serif")
        assertTrue(p.choose())
        assertEquals("serif", chosen)
        assertNull(p.preview)
        assertEquals(PreviewReason.ItemPress, chooseCalls.single().second.reason)
        assertTrue(p.choose("mono"))
        assertEquals("mono", chosen)
        assertFalse(p.choose()) // nothing previewed and no key
        acceptChoice = false
        assertFalse(p.choose("serif"))
        assertEquals("mono", chosen)
    }

    @Test
    fun chooseIgnoresDisabledOptions() {
        val p = preview(disabled = setOf("mono"))
        assertFalse(p.choose("mono"))
        assertTrue(chooseCalls.isEmpty())
    }

    @Test
    fun setReceivesEveryPreviewWithItsReasonAndCanRefuse() {
        val p = preview(withSet = true)
        p.show("serif", PreviewReason.ItemHover, ChangeSource.Mouse)
        p.clear(PreviewReason.FocusOut)
        acceptSet = false
        assertFalse(p.show("mono", PreviewReason.ItemHover))
        assertNull(p.preview)
        assertEquals(listOf("serif" to PreviewReason.ItemHover, null to PreviewReason.FocusOut, "mono" to PreviewReason.ItemHover), setCalls)
    }

    @Test
    fun keyboardPreviewsAreReadOutButPointerPreviewsStayQuiet() {
        val p = preview()
        p.show("serif", PreviewReason.ItemHover)
        assertTrue(said.isEmpty())
        p.show("mono", PreviewReason.ListNavigation, ChangeSource.Keyboard)
        assertEquals(listOf("Previewing the mono font. Enter to keep it."), said)
        val custom = PreviewState(PreviewOptions(choose = { _, _ -> true }, message = { "Trying $it" }, announce = { said += it }))
        custom.show("a", PreviewReason.ListNavigation)
        assertEquals("Trying a", said.last())
    }

    @Test
    fun enterAndSpaceChooseThePreviewedOrTheFocusedOption() {
        val p = preview()
        assertTrue(p.keydown(key("Enter"), "serif"))
        assertEquals("serif", chosen)
        p.show("mono")
        assertTrue(p.keydown(key(" "), "serif"))
        assertEquals("mono", chosen)
        assertFalse(p.keydown(key("Enter", ctrl = true), "serif"))
    }

    @Test
    fun enterOnADisabledOptionChoosesNothing() {
        val p = preview(disabled = setOf("mono"))
        assertTrue(p.keydown(key("Enter"), "mono"))
        assertTrue(chooseCalls.isEmpty())
    }

    @Test
    fun escapePutsThePageBackOrIsLeftForWhatIsAround() {
        val p = preview()
        assertFalse(p.keydown(key("Escape"), "serif"))
        p.show("serif")
        assertTrue(p.keydown(key("Escape"), "serif"))
        assertNull(p.preview)
        assertFalse(p.keydown(key("ArrowDown"), "serif"))
    }

    // ---- press and slide ---------------------------------------------------------------------------------------

    @Test
    fun pressingAndSlidingPreviewsEachOptionAndLettingGoChoosesIt() {
        val p = preview()
        val d = assertNotNull(p.pointerDown(ptr(75.0, 25.0), "serif", rects))
        assertEquals("serif", p.preview)
        assertTrue(p.dragging())
        d.move(ptr(125.0, 25.0))
        assertEquals("mono", p.preview)
        d.up(ptr(125.0, 25.0))
        assertEquals("mono", chosen)
        assertNull(p.preview)
        assertFalse(p.dragging())
    }

    @Test
    fun lettingGoOverTheChosenOrAwayFromAllOnlyEndsThePreview() {
        val p = preview()
        val d = assertNotNull(p.pointerDown(ptr(75.0, 25.0), "serif", rects))
        d.move(ptr(25.0, 25.0))
        assertNull(p.preview)
        d.up(ptr(25.0, 25.0))
        assertEquals("sans", chosen)
        val e = assertNotNull(p.pointerDown(ptr(75.0, 25.0), "serif", rects))
        e.move(ptr(500.0, 500.0))
        assertNull(p.preview)
        e.up(ptr(500.0, 500.0))
        assertEquals("sans", chosen)
        assertTrue(chooseCalls.isEmpty())
    }

    @Test
    fun escapeDuringASlideEndsItWithoutChoosing() {
        val p = preview(withSet = true)
        val d = assertNotNull(p.pointerDown(ptr(75.0, 25.0), "serif", rects))
        d.move(ptr(125.0, 25.0))
        assertTrue(p.keydown(key("Escape"), "mono"))
        assertNull(p.preview)
        assertEquals("sans", chosen)
        assertEquals(PreviewReason.FocusOut, setCalls.last().second)
        val e = assertNotNull(p.pointerDown(ptr(75.0, 25.0), "serif", rects)) // escape before any move
        assertTrue(p.keydown(key("Escape"), "serif"))
        assertFalse(e.isActive)
    }

    @Test
    fun slidingOverADisabledOptionPreviewsNothing() {
        val p = preview(disabled = setOf("mono"))
        val d = assertNotNull(p.pointerDown(ptr(75.0, 25.0), "serif", rects))
        d.move(ptr(125.0, 25.0))
        assertNull(p.preview)
        d.up(ptr(125.0, 25.0))
        assertEquals("sans", chosen)
        assertNull(p.pointerDown(ptr(0.0, 0.0, button = 2), "serif", rects))
        p.dispose()
        assertNotNull(createPreview(PreviewOptions(choose = { _, _ -> true })))
    }
}
