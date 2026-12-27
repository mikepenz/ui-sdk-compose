package com.mikepenz.uisdk.core.change

import com.mikepenz.uisdk.core.selection.SelectionReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ChangeContextTest {
    private enum class Custom { EyeDropperPick, Press }

    @Test
    fun changesInsideWithSourceReportIt() {
        val seen = mutableListOf<ChangeSource>()
        val value = Controllable<Int, String>(0, { _, details -> seen += details.source })

        value.change(1, "a", ChangeSource.Mouse)
        withSource(ChangeSource.Agent) {
            value.change(2, "a", ChangeSource.Mouse)
            seen += CommitDetails("a").source
            withSource(ChangeSource.Keyboard) { value.change(3, "a") }
            value.change(4, "a")
        }
        value.change(5, "a")

        assertEquals(
            listOf(
                ChangeSource.Mouse,
                ChangeSource.Agent,
                ChangeSource.Agent,
                ChangeSource.Keyboard,
                ChangeSource.Agent,
                ChangeSource.Programmatic,
            ),
            seen,
        )
    }

    @Test
    fun theSourceIsRestoredWhenTheBlockThrows() {
        assertFailsWith<IllegalStateException> { withSource(ChangeSource.Agent) { error("boom") } }
        assertEquals(ChangeSource.Mouse, ChangeDetails("a", ChangeSource.Mouse).source)
    }

    @Test
    fun theEventIsOnlySetInsideItsBlock() {
        assertEquals("key", withChangeEvent("key") { ChangeDetails("a").event })
        assertNull(ChangeDetails("a").event)
    }

    @Test
    fun reasonsHaveKebabIds() {
        assertEquals("item-press", ChangeDetails(SelectionReason.ItemPress).reasonId)
        assertEquals("select-all", SelectionReason.SelectAll.id)
        assertEquals("eye-dropper-pick", reasonId(Custom.EyeDropperPick))
        assertEquals("press", reasonId(Custom.Press))
    }
}
