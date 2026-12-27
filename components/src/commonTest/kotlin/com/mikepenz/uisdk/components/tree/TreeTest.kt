package com.mikepenz.uisdk.components.tree

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.hasExpandedState
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.components.roving.typeText
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.tree.TreeActivation
import com.mikepenz.uisdk.core.tree.TreeCheckedState
import com.mikepenz.uisdk.core.tree.TreeExpandedReason
import com.mikepenz.uisdk.core.tree.TreeItemData
import com.mikepenz.uisdk.core.tree.TreeSelectionMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TreeTest {
    private val data = listOf(
        TreeItemData(
            "src", "src",
            children = listOf(
                TreeItemData("app", "app", children = listOf(TreeItemData("main", "main.kt"), TreeItemData("util", "util.kt"))),
                TreeItemData("readme", "readme.md"),
            ),
        ),
        TreeItemData("docs", "docs", children = listOf(TreeItemData("guide", "guide.md"))),
        TreeItemData("license", "LICENSE"),
        TreeItemData("locked", "locked", disabled = true),
    )

    @Composable
    private fun Demo(
        mode: TreeSelectionMode = TreeSelectionMode.Single,
        activation: TreeActivation = TreeActivation.Automatic,
        expanded: List<String>? = null,
        defaultExpanded: List<String> = emptyList(),
        onExpanded: ((List<String>, ChangeDetails<TreeExpandedReason>) -> Unit)? = null,
        value: List<String>? = null,
        onValue: ((List<String>, ChangeDetails<SelectionReason>) -> Unit)? = null,
        checkable: Boolean = false,
        current: String? = null,
        onAction: ((String) -> Unit)? = null,
        controller: com.mikepenz.uisdk.core.change.Controller<TreeApi>? = null,
    ) {
        TestTree(
            items = data,
            mode = mode,
            activation = activation,
            expanded = expanded,
            defaultExpanded = defaultExpanded,
            onExpandedChange = onExpanded,
            value = value,
            onValueChange = onValue,
            checkable = checkable,
            current = current,
            onAction = onAction,
            controller = controller,
        ) {
            TreeItems { state ->
                TreeItemLabel(Modifier.testTag(state.value)) {
                    Row {
                        TreeItemIndicator(Modifier.testTag("ind-${state.value}").size(10.dp)) {}
                        if (checkable) TreeItemCheckbox(Modifier.testTag("chk-${state.value}").size(10.dp)) {}
                        Box(Modifier.size((10 * state.level).dp, 10.dp))
                    }
                }
            }
        }
    }

    @Test
    fun tabEntersOnTheFirstItemWithoutSelectingAndLeavesOnTheNextTab() = runComposeUiTest {
        setContent {
            androidx.compose.foundation.layout.Column {
                Demo()
                Box(Modifier.testTag("after").size(10.dp).focusable())
            }
        }
        press(Key.Tab)
        onNodeWithTag("src").assertIsFocused().assertIsNotSelected() // automatic activation selects on moves only
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun arrowsMoveThroughVisibleRowsOnly() = runComposeUiTest {
        setContent { Demo() }
        onNodeWithTag("src").performMouseInput { click() } // expands + focuses
        press(Key.DirectionDown)
        onNodeWithTag("app").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("readme").assertIsFocused() // app is collapsed
        press(Key.DirectionUp)
        onNodeWithTag("app").assertIsFocused()
        press(Key.MoveEnd)
        onNodeWithTag("locked").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("src").assertIsFocused()
    }

    @Test
    fun rightExpandsThenEntersTheFirstChildLeftCollapsesThenGoesToTheParent() = runComposeUiTest {
        val log = mutableListOf<Pair<List<String>, TreeExpandedReason>>()
        setContent { Demo(onExpanded = { v, d -> log += v to d.reason }) }
        press(Key.Tab)
        press(Key.DirectionRight)
        onNodeWithTag("app").assertExists()
        onNodeWithTag("src").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("app").assertIsFocused()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        onNodeWithTag("main").assertIsFocused()
        press(Key.DirectionRight) // leaf: nothing
        onNodeWithTag("main").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("app").assertIsFocused()
        press(Key.DirectionLeft) // collapses
        onNodeWithTag("main").assertDoesNotExist()
        press(Key.DirectionLeft) // to the parent
        onNodeWithTag("src").assertIsFocused()
        assertEquals(listOf("src"), log.first().first)
        assertTrue(log.all { it.second == TreeExpandedReason.ListNavigation })
    }

    @Test
    fun rtlSwapsLeftAndRight() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Demo() } }
        press(Key.Tab)
        press(Key.DirectionLeft) // expands in RTL
        onNodeWithTag("app").assertExists()
        press(Key.DirectionRight) // collapses
        onNodeWithTag("app").assertDoesNotExist()
    }

    @Test
    fun starExpandsSiblingsAndAltArrowsExpandAndCollapseSubtrees() = runComposeUiTest {
        setContent { Demo() }
        press(Key.Tab)
        press(Key.Multiply)
        onNodeWithTag("app").assertExists()
        onNodeWithTag("guide").assertExists()
        press(Key.DirectionRight, alt = true) // keeps all descendants open
        onNodeWithTag("main").assertExists()
        press(Key.DirectionLeft, alt = true)
        onNodeWithTag("app").assertDoesNotExist()
    }

    @Test
    fun automaticSelectionFollowsFocusAndEnterRunsTheAction() = runComposeUiTest {
        val values = mutableListOf<Pair<List<String>, SelectionReason>>()
        val actions = mutableListOf<String>()
        setContent { Demo(onValue = { v, d -> values += v to d.reason }, onAction = { actions += it }) }
        press(Key.Tab)
        press(Key.DirectionDown)
        onNodeWithTag("docs").assertIsFocused().assertIsSelected()
        press(Key.Enter)
        assertEquals(listOf("docs"), actions)
        assertEquals(SelectionReason.ListNavigation, values.first().second)
    }

    @Test
    fun manualActivationOnlySelectsWithEnterOrSpace() = runComposeUiTest {
        setContent { Demo(activation = TreeActivation.Manual) }
        press(Key.Tab)
        press(Key.DirectionDown)
        onNodeWithTag("docs").assertIsFocused().assertIsNotSelected()
        press(Key.Spacebar)
        onNodeWithTag("docs").assertIsSelected()
        press(Key.DirectionDown)
        press(Key.Enter)
        onNodeWithTag("license").assertIsSelected()
        onNodeWithTag("docs").assertIsNotSelected()
    }

    @Test
    fun multipleModeShiftArrowsAndSelectAll() = runComposeUiTest {
        var selected = listOf<String>()
        setContent { Demo(mode = TreeSelectionMode.Multiple, activation = TreeActivation.Manual, onValue = { v, _ -> selected = v }) }
        press(Key.Tab)
        press(Key.Spacebar)
        press(Key.DirectionDown, shift = true)
        press(Key.DirectionDown, shift = true)
        assertEquals(listOf("src", "docs", "license"), selected)
        press(Key.A, ctrl = true)
        assertTrue("locked" !in selected) // disabled items are never selected
        assertEquals(setOf("src", "docs", "license"), selected.toSet())
    }

    @Test
    fun typeaheadFocusesTheMatchingLabel() = runComposeUiTest {
        setContent { Demo() }
        press(Key.Tab)
        typeText("l")
        onNodeWithTag("license").assertIsFocused()
    }

    @Test
    fun clickSelectsAndExpandsABranchAndTheIndicatorOnlyToggles() = runComposeUiTest {
        val values = mutableListOf<List<String>>()
        setContent { Demo(onValue = { v, _ -> values += v }) }
        onNodeWithTag("ind-docs").performMouseInput { click() }
        onNodeWithTag("guide").assertExists()
        onNodeWithTag("docs").assertIsNotSelected()
        assertTrue(values.isEmpty())
        onNodeWithTag("ind-docs").performMouseInput { click() }
        onNodeWithTag("guide").assertDoesNotExist()
        onNodeWithTag("license").performMouseInput { click() }
        onNodeWithTag("license").assertIsSelected().assertIsFocused()
        assertEquals(listOf(listOf("license")), values)
    }

    @Test
    fun checkableTreeCascadesAndShowsIndeterminate() = runComposeUiTest {
        lateinit var api: TreeApi
        setContent {
            val c = rememberTreeController()
            Demo(checkable = true, defaultExpanded = listOf("src", "app"), controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        onNodeWithTag("chk-main").performMouseInput { click() }
        waitForIdle()
        assertEquals(TreeCheckedState.Checked, api.checkedState("main"))
        assertEquals(TreeCheckedState.Indeterminate, api.checkedState("app"))
        assertEquals(TreeCheckedState.Indeterminate, api.checkedState("src"))
        onNodeWithTag("chk-main").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
        onNodeWithTag("chk-app").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate))
        onNodeWithTag("chk-util").performMouseInput { click() }
        waitForIdle()
        assertEquals(TreeCheckedState.Checked, api.checkedState("app"))
        onNodeWithTag("chk-app").performMouseInput { click() } // unchecks all descendants
        waitForIdle()
        assertEquals(TreeCheckedState.Unchecked, api.checkedState("main"))
    }

    @Test
    fun spaceChecksWhenCheckable() = runComposeUiTest {
        lateinit var api: TreeApi
        setContent {
            val c = rememberTreeController()
            Demo(checkable = true, controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        press(Key.Tab)
        press(Key.DirectionDown)
        press(Key.Spacebar)
        waitForIdle()
        assertEquals(setOf("guide"), api.checked)
        assertEquals(TreeCheckedState.Checked, api.checkedState("docs"))
    }

    @Test
    fun disabledItemsCannotBeSelectedOrExpanded() = runComposeUiTest {
        val values = mutableListOf<List<String>>()
        setContent { Demo(onValue = { v, _ -> values += v }) }
        onNodeWithTag("locked").performMouseInput { click() }
        assertTrue(values.isEmpty())
        onNodeWithTag("locked").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
    }

    @Test
    fun controlledExpandedAndCancel() = runComposeUiTest {
        var expanded by mutableStateOf(listOf<String>())
        val requested = mutableListOf<List<String>>()
        setContent { Demo(expanded = expanded, onExpanded = { v, _ -> requested += v }) }
        onNodeWithTag("ind-src").performMouseInput { click() }
        assertEquals(listOf(listOf("src")), requested)
        onNodeWithTag("app").assertDoesNotExist()
        expanded = listOf("src")
        waitForIdle()
        onNodeWithTag("app").assertExists()
    }

    @Test
    fun cancelKeepsTheUncontrolledState() = runComposeUiTest {
        setContent { Demo(onExpanded = { _, d -> d.cancel() }) }
        onNodeWithTag("ind-src").performMouseInput { click() }
        onNodeWithTag("app").assertDoesNotExist()
    }

    @Test
    fun currentItemTakesTheFirstTabStopAndOpensItsAncestors() = runComposeUiTest {
        setContent { Demo(current = "main") }
        waitForIdle()
        onNodeWithTag("main").assertExists()
        press(Key.Tab)
        onNodeWithTag("main").assertIsFocused()
    }

    @Test
    fun exposesExpandedStateAndSlots() = runComposeUiTest {
        setContent { Demo(defaultExpanded = listOf("src")) }
        waitForIdle()
        onNodeWithTag("src").assert(hasExpandedState("expanded", true))
        onNodeWithTag("docs").assert(hasExpandedState("collapsed", false))
        listOf("tree", "tree-item", "tree-item-label", "tree-item-indicator").forEach {
            assertTrue(onAllNodes(hasSlot(it)).fetchSemanticsNodes().isNotEmpty(), it)
        }
    }

    @Test
    fun controllerApi() = runComposeUiTest {
        lateinit var api: TreeApi
        setContent {
            val c = rememberTreeController()
            Demo(controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        assertTrue(api.expandAll())
        waitForIdle()
        onNodeWithTag("main").assertExists()
        assertTrue(api.collapse("src"))
        assertTrue(api.toggle("src"))
        assertTrue(api.isExpanded("src"))
        assertTrue(api.collapseAll())
        waitForIdle()
        api.reveal("util")
        waitForIdle()
        onNodeWithTag("util").assertExists().assertIsFocused()
        runOnIdle { api.focus("license") } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("license").assertIsFocused()
    }
}
