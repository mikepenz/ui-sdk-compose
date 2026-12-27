package com.mikepenz.uisdk.sample

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class NavigationFlowsTest {
    private fun androidx.compose.ui.test.ComposeUiTest.selectedTab(): String =
        slots("tabs-tab").first { it.config.getOrNull(SemanticsProperties.Selected) == true }.allTexts().last()

    @Test
    fun sidebarTabsFollowArrowsHomeAndEnd() = runComposeUiTest {
        val vm = launch()
        slotAt("tabs-tab", 0).requestFocus()
        waitForIdle()
        assertEquals("Tasks", selectedTab())
        press(Key.DirectionDown)
        assertEquals(Screen.Projects, vm.screen)
        assertTrue(textExists("Check projects to filter the Tasks list. Arrow keys expand, collapse and move; Space checks."), "the panel switched")
        assertFalse(exists("task-list"))
        press(Key.DirectionDown)
        assertEquals(Screen.Settings, vm.screen)
        press(Key.DirectionDown) // loops
        assertEquals(Screen.Tasks, vm.screen)
        press(Key.MoveEnd)
        assertEquals(Screen.Settings, vm.screen)
        press(Key.MoveHome)
        assertEquals(Screen.Tasks, vm.screen)
        assertEquals("Tasks", selectedTab())
        assertTrue(slots("tabs-tab").first().insideSlot("tabs-list"))
    }

    @Test
    fun accordionTogglesWithEnterAndSpaceAndTabVisitsEveryTrigger() = runComposeUiTest {
        val vm = launch()
        vm.screen = Screen.Settings
        waitForIdle()
        fun state(i: Int) = slots("accordion-trigger")[i].config.getOrNull(SemanticsProperties.StateDescription)
        assertEquals(listOf("expanded", "collapsed", "collapsed"), (0..2).map(::state))
        slotAt("accordion-trigger", 1).requestFocus()
        waitForIdle()
        press(Key.Enter)
        assertEquals("expanded", state(1))
        assertTrue(textExists("Email digest"), "its panel is shown")
        press(Key.Spacebar)
        assertEquals("collapsed", state(1))
        assertFalse(textExists("Email digest"))
        press(Key.DirectionDown) // arrows do nothing on accordion triggers (APG)
        assertEquals("accordion-trigger", focusedNode()?.slotName())
        assertEquals(1, slots("accordion-trigger").indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true })
        press(Key.Tab)
        assertEquals(2, slots("accordion-trigger").indexOfFirst { it.config.getOrNull(SemanticsProperties.Focused) == true })
        press(Key.Spacebar)
        assertEquals("expanded", state(2))
        assertTrue(textExists("Mod+K  Command palette"))
    }

    @Test
    fun treeExpandsCollapsesAndChecksWithKeyboardAndFiltersTheList() = runComposeUiTest {
        val vm = launch()
        vm.screen = Screen.Projects
        waitForIdle()
        assertTrue(textExists("Website"), "Work starts expanded")
        assertFalse(textExists("Home"), "Personal starts collapsed")
        slotAt("tree-item-label", 0).requestFocus() // Work
        waitForIdle()
        press(Key.DirectionLeft)
        assertFalse(textExists("Website"), "Left collapses the focused branch")
        press(Key.DirectionRight)
        assertTrue(textExists("Website"), "Right expands it again")
        press(Key.DirectionRight) // into the first child
        press(Key.DirectionDown)
        press(Key.DirectionDown) // Infrastructure
        press(Key.DirectionDown) // Personal
        press(Key.DirectionRight)
        assertTrue(textExists("Home") && textExists("Learning"), "Personal expanded")
        // Mouse-check Website through its checkbox glyph; the parent becomes indeterminate.
        slotAt("tree-item-checkbox", 1).performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("web"), vm.checkedProjects)
        assertTrue(textExists("▣"), "Work shows the indeterminate state")
        assertTrue(textExists("Showing 3 of 8 tasks in 1 checked project(s)"))
        // Checking the parent checks every leaf below it.
        slotAt("tree-item-checkbox", 0).performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("web", "mobile", "infra"), vm.checkedProjects.toSet())
        // The Tasks list is filtered by the checked projects.
        vm.screen = Screen.Tasks
        waitForIdle()
        assertEquals(listOf("t1", "t2", "t3", "t4", "t5", "t7"), listedIds())
    }
}
