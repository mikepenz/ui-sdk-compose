package com.mikepenz.uisdk.sample

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Walks the semantics tree of the real app through every screen and overlay and checks the `uiSlot` names the SDK emits. */
@OptIn(ExperimentalTestApi::class)
class SlotWalkTest {
    private fun ComposeUiTest.slotsNow(): Set<String> = allNodes().mapNotNull { it.slotName() }.toSet()

    /** Every part of the ui-sdk components the sample uses, as documented by `<component>[-<part>]`. */
    private val expected = setOf(
        // tabs
        "tabs", "tabs-list", "tabs-tab", "tabs-panel",
        // progress, toolbar, tooltip
        "progress", "progress-label", "progress-value", "progress-track", "progress-indicator",
        "toolbar", "toolbar-button", "tooltip-trigger", "tooltip-content",
        // field + inputs
        "field", "field-label", "field-description", "input", "select-trigger", "select-value", "select-content",
        "select-list", "select-item", "select-item-text", "select-item-indicator",
        "combobox-input", "combobox-chips", "combobox-chip", "combobox-content", "combobox-list", "combobox-item", "combobox-item-text",
        "combobox-item-indicator", "combobox-empty",
        "switch", "switch-thumb", "checkbox", "checkbox-indicator", "slider", "slider-control", "slider-track", "slider-indicator", "slider-thumb",
        "number-input", "number-input-group", "number-input-control", "number-input-increment", "number-input-decrement",
        "date-input", "date-input-segment",
        // list + menus
        "menu-trigger", "menu-content", "menu-item", "menu-separator", "menu-shortcut",
        // overlays
        "dialog-trigger", "dialog-backdrop", "dialog-content", "dialog-title", "dialog-description", "dialog-close",
        "alert-dialog-backdrop", "alert-dialog-content", "alert-dialog-title", "alert-dialog-description", "alert-dialog-close",
        "command", "command-input", "command-list", "command-group-label", "command-item", "command-item-text",
        "toast-region", "toast", "toast-title", "toast-description", "toast-action", "toast-close",
        // screens
        "tree", "tree-item", "tree-item-label", "tree-item-indicator", "tree-item-checkbox",
        "accordion", "accordion-item", "accordion-header", "accordion-trigger", "accordion-panel",
    )

    @Test
    fun everyPartTheAppUsesCarriesItsDocumentedSlotName() = runComposeUiTest {
        val vm = launch()
        val seen = linkedSetOf<String>()
        fun collect() { seen += slotsNow() }
        slotAt("toolbar-button", 3).requestFocus() // keyboard focus opens the tooltip at once
        waitForIdle()
        collect()
        vm.selected = listOf("t5") // a finished task: the checkbox indicator is mounted
        waitForIdle()
        collect()
        vm.selected = listOf("t2")
        waitForIdle()
        collect()
        // menu
        clickText("Bulk actions ▾")
        collect()
        press(Key.Escape)
        // select + combobox (with a typed query and no match, for the empty part)
        clickTag("priority")
        collect()
        press(Key.Escape)
        clickTag("assignee")
        replaceText("zzz")
        collect()
        replaceText("")
        press(Key.Escape)
        clickTag("labels")
        collect()
        press(Key.Escape)
        // dialog, palette, alert dialog, toast, tooltip
        press(Key.N, ctrl = true)
        collect()
        press(Key.Escape)
        press(Key.K, ctrl = true)
        collect()
        press(Key.Escape)
        vm.requestDelete(listOf("t1"))
        waitForIdle()
        collect()
        press(Key.Escape)
        vm.notifier(Notice("Saved", "Changes saved", "Undo") {})
        waitForIdle()
        collect()
        vm.screen = Screen.Projects
        waitForIdle()
        collect()
        vm.screen = Screen.Settings
        waitForIdle()
        collect()

        val missing = expected - seen
        assertTrue(missing.isEmpty(), "slots that never appeared: ${missing.sorted()}")
        val format = Regex("[a-z]+(-[a-z]+)*")
        val malformed = seen.filterNot { format.matches(it) }
        assertEquals(emptyList(), malformed, "slot names are kebab-case `<component>[-<part>]`")
        // Overlay components have no root element of their own, so their names are listed here.
        val roots = expected.filterNot { "-" in it } + listOf("alert-dialog", "combobox", "date-input", "dialog", "menu", "number-input", "select", "tooltip")
        val orphans = seen.filter { slot -> roots.none { slot == it || slot.startsWith("$it-") } }
        assertEquals(emptyList(), orphans, "every slot starts with the name of a component of the app: $orphans")
        println("SLOTS-SEEN ${seen.sorted()}")
    }
}
