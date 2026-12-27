package com.mikepenz.uisdk.compose.tree

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.hasExpandedState
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.tree.TreeCheckedState
import com.mikepenz.uisdk.core.tree.TreeItemData
import com.mikepenz.uisdk.core.tree.TreeSelectionMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TreeTest {
    private val data = listOf(
        TreeItemData(
            "fruits",
            "Fruits",
            children = listOf(
                TreeItemData("apple", "Apple"),
                TreeItemData("banana", "Banana", disabled = true),
                TreeItemData("cherry", "Cherry"),
            ),
        ),
        TreeItemData(
            "veg",
            "Veg",
            children = listOf(
                TreeItemData("carrot", "Carrot"),
                TreeItemData("greens", "Greens", children = listOf(TreeItemData("kale", "Kale"))),
            ),
        ),
        TreeItemData("notes", "Notes"),
    )

    private val expandedMatcher = hasExpandedState("expanded", true)
    private val collapsedMatcher = hasExpandedState("collapsed", false)

    @Composable
    private fun Rows(c: TreeHandle, checkbox: Boolean = false) {
        Column(Modifier.testTag("tree").tree(c)) {
            c.rows().forEach { row ->
                val k = row.item.value
                Row(Modifier.testTag(k).fillMaxWidth().height(20.dp).treeItem(c, k)) {
                    if (c.isBranch(k)) Box(Modifier.testTag("ind-$k").size(10.dp).treeItemIndicator(c, k))
                    if (checkbox) Box(Modifier.testTag("chk-$k").size(10.dp).treeItemCheckbox(c, k))
                }
            }
        }
    }

    @Test
    fun arrowDownAndUpMoveFocusAndSelectInAutomaticSingleMode() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Rows(rememberTree(data, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("fruits").requestFocus().assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("veg").assertIsFocused().assertIsSelected()
        assertEquals(listOf("veg"), sel)
        press(Key.DirectionDown)
        onNodeWithTag("notes").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("notes").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("veg").assertIsFocused()
    }

    @Test
    fun homeAndEndGoToTheFirstAndLastVisibleRow() = runComposeUiTest {
        setContent { Rows(rememberTree(data)) }
        onNodeWithTag("fruits").requestFocus()
        press(Key.MoveEnd)
        onNodeWithTag("notes").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("fruits").assertIsFocused()
    }

    @Test
    fun rightExpandsThenMovesIntoTheBranchAndLeftCollapsesThenMovesToTheParent() = runComposeUiTest {
        setContent { Rows(rememberTree(data)) }
        onNodeWithTag("fruits").requestFocus().assert(collapsedMatcher)
        onNodeWithTag("apple").assertDoesNotExist()
        press(Key.DirectionRight)
        onNodeWithTag("fruits").assert(expandedMatcher)
        onNodeWithTag("apple").assertExists()
        onNodeWithTag("fruits").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("apple").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("apple").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("fruits").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("apple").assertDoesNotExist()
        onNodeWithTag("fruits").assert(collapsedMatcher)
    }

    @Test
    fun rtlSwapsLeftAndRight() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Rows(rememberTree(data)) } }
        onNodeWithTag("fruits").requestFocus()
        press(Key.DirectionLeft)
        onNodeWithTag("apple").assertExists()
        press(Key.DirectionRight)
        onNodeWithTag("apple").assertDoesNotExist()
    }

    @Test
    fun starExpandsTheSiblingBranches() = runComposeUiTest {
        setContent { Rows(rememberTree(data)) }
        onNodeWithTag("fruits").requestFocus()
        press(Key.NumPadMultiply)
        onNodeWithTag("apple").assertExists()
        onNodeWithTag("carrot").assertExists()
    }

    @Test
    fun altRightExpandsTheWholeSubtreeAndAltLeftCollapsesIt() = runComposeUiTest {
        setContent { Rows(rememberTree(data)) }
        onNodeWithTag("veg").requestFocus()
        onNodeWithTag("fruits").requestFocus()
        press(Key.DirectionDown)
        press(Key.DirectionRight, alt = true)
        onNodeWithTag("kale").assertExists()
        press(Key.DirectionLeft, alt = true)
        onNodeWithTag("carrot").assertDoesNotExist()
    }

    @Test
    fun enterSelectsAndRunsTheActionSpaceSelectsWithoutCheckboxes() = runComposeUiTest {
        val actions = mutableListOf<String>()
        setContent { Rows(rememberTree(data, activation = com.mikepenz.uisdk.core.tree.TreeActivation.Manual, onAction = { actions += it })) }
        onNodeWithTag("fruits").requestFocus()
        onNodeWithTag("fruits").assertIsNotSelected()
        press(Key.MoveEnd)
        onNodeWithTag("notes").assertIsNotSelected()
        press(Key.Enter)
        onNodeWithTag("notes").assertIsSelected()
        assertEquals(listOf("notes"), actions)
        press(Key.MoveHome)
        press(Key.Spacebar)
        onNodeWithTag("fruits").assertIsSelected()
        onNodeWithTag("notes").assertIsNotSelected()
    }

    @Test
    fun spaceChecksWhenCheckableAndTheCheckboxExposesTriState() = runComposeUiTest {
        var checked: List<String> = emptyList()
        setContent { Rows(rememberTree(data, checkable = true, defaultExpanded = listOf("fruits"), onCheckedChange = { v, _ -> checked = v }), checkbox = true) }
        onNodeWithTag("fruits").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("apple").assertIsFocused()
        press(Key.Spacebar)
        assertEquals(listOf("apple"), checked)
        onNodeWithTag("chk-apple").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
        onNodeWithTag("chk-fruits").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate))
        onNodeWithTag("chk-cherry").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
    }

    @Test
    fun checkboxClickTogglesAndDoesNotSelectTheRow() = runComposeUiTest {
        var checked: List<String> = emptyList()
        var sel: List<String> = emptyList()
        setContent {
            Rows(
                rememberTree(
                    data,
                    checkable = true,
                    defaultExpanded = listOf("fruits"),
                    onCheckedChange = { v, _ -> checked = v },
                    onValueChange = { v, _ -> sel = v },
                ),
                checkbox = true,
            )
        }
        onNodeWithTag("chk-cherry").performMouseInput { click() }
        assertEquals(listOf("cherry"), checked)
        assertEquals(emptyList(), sel)
        onNodeWithTag("chk-fruits").performMouseInput { click() }
        assertTrue("apple" in checked && "cherry" in checked)
        assertTrue("banana" !in checked, "disabled leaves are not checked by the parent")
    }

    @Test
    fun shiftArrowAndCtrlAWorkInMultipleMode() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Rows(rememberTree(data, mode = TreeSelectionMode.Multiple, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("fruits").requestFocus()
        press(Key.DirectionDown, shift = true)
        assertEquals(listOf("fruits", "veg"), sel)
        press(Key.DirectionDown, shift = true)
        assertEquals(listOf("fruits", "veg", "notes"), sel)
        press(Key.DirectionUp)
        press(Key.A, ctrl = true)
        assertEquals(setOf("fruits", "veg", "notes"), sel.toSet())
    }

    @Test
    fun clickSelectsAndTogglesABranch() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Rows(rememberTree(data, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("fruits").performMouseInput { click() }
        onNodeWithTag("fruits").assertIsFocused().assertIsSelected().assert(expandedMatcher)
        assertEquals(listOf("fruits"), sel)
        onNodeWithTag("apple").performMouseInput { click() }
        onNodeWithTag("apple").assertIsSelected().assertIsFocused()
        onNodeWithTag("fruits").assertIsNotSelected()
        onNodeWithTag("fruits").performMouseInput { click() }
        onNodeWithTag("apple").assertDoesNotExist()
    }

    @Test
    fun ctrlClickAndShiftClickInMultipleMode() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Rows(rememberTree(data, mode = TreeSelectionMode.Multiple, expandOnPress = false, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("fruits").performMouseInput { click() }
        onNodeWithTag("notes").performKeyInput { keyDown(Key.CtrlLeft) }
        onNodeWithTag("notes").performMouseInput { click() }
        onNodeWithTag("notes").performKeyInput { keyUp(Key.CtrlLeft) }
        assertEquals(listOf("fruits", "notes"), sel)
        onNodeWithTag("veg").performKeyInput { keyDown(Key.ShiftLeft) }
        onNodeWithTag("veg").performMouseInput { click() }
        onNodeWithTag("veg").performKeyInput { keyUp(Key.ShiftLeft) }
        assertTrue("veg" in sel && "fruits" in sel)
    }

    @Test
    fun touchTapTogglesSelectionInMultipleMode() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Rows(rememberTree(data, mode = TreeSelectionMode.Multiple, expandOnPress = false, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("notes").performTouchInput { click() }
        onNodeWithTag("fruits").performTouchInput { click() }
        assertEquals(listOf("notes", "fruits"), sel)
        onNodeWithTag("notes").performTouchInput { click() }
        assertEquals(listOf("fruits"), sel)
    }

    @Test
    fun indicatorClickTogglesWithoutSelecting() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Rows(rememberTree(data, onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("ind-fruits").performMouseInput { click() }
        onNodeWithTag("apple").assertExists()
        assertEquals(emptyList(), sel)
        onNodeWithTag("ind-fruits").performMouseInput { click() }
        onNodeWithTag("apple").assertDoesNotExist()
    }

    @Test
    fun accessibilityExpandAndCollapseActions() = runComposeUiTest {
        setContent { Rows(rememberTree(data)) }
        onNodeWithTag("fruits").performSemanticsAction(SemanticsActions.Expand)
        onNodeWithTag("apple").assertExists()
        onNodeWithTag("fruits").performSemanticsAction(SemanticsActions.Collapse)
        onNodeWithTag("apple").assertDoesNotExist()
        onNodeWithTag("fruits").performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithTag("fruits").assertIsSelected()
    }

    @Test
    fun itemsExposeLevelAndPositionSemantics() = runComposeUiTest {
        setContent { Rows(rememberTree(data, defaultExpanded = listOf("veg", "greens"))) }
        onNodeWithTag("kale").assert(
            SemanticsMatcher("level 3 row 4") {
                val info = it.config[SemanticsProperties.CollectionItemInfo]
                info.columnIndex == 2 && info.rowIndex == 4
            },
        )
        onNodeWithTag("tree").assert(SemanticsMatcher("6 rows") { it.config[SemanticsProperties.CollectionInfo].rowCount == 6 })
    }

    @Test
    fun disabledItemsStayFocusableButCannotBeSelected() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent { Rows(rememberTree(data, defaultExpanded = listOf("fruits"), onValueChange = { v, _ -> sel = v })) }
        onNodeWithTag("banana").assertIsNotEnabled()
        onNodeWithTag("fruits").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("apple").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("banana").assertIsFocused()
        assertEquals(listOf("apple"), sel, "arrows do not select the disabled item")
        onNodeWithTag("banana").performMouseInput { click() }
        assertEquals(listOf("apple"), sel)
    }

    @Test
    fun disabledItemsAreSkippedWhenNotFocusable() = runComposeUiTest {
        setContent { Rows(rememberTree(data, defaultExpanded = listOf("fruits"), focusableWhenDisabled = false)) }
        onNodeWithTag("fruits").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("apple").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("cherry").assertIsFocused()
    }

    @Test
    fun treeIsOneTabStopAndCurrentItemIsTheStopWithItsAncestorsOpen() = runComposeUiTest {
        lateinit var c: TreeHandle
        setContent {
            c = rememberTree(data, current = "kale")
            Column {
                Rows(c)
                Box(Modifier.testTag("after").size(20.dp).focusable())
            }
        }
        runOnIdle { assertEquals("kale", c.tabStop) }
        onNodeWithTag("kale").assertExists()
        onNodeWithTag("kale").requestFocus()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("kale").assertIsFocused()
    }

    @Test
    fun controlledExpandedOnlyChangesWhenTheOwnerApplies() = runComposeUiTest {
        var expanded by mutableStateOf(listOf<String>())
        val requests = mutableListOf<List<String>>()
        setContent { Rows(rememberTree(data, expanded = expanded, onExpandedChange = { v, _ -> requests += v })) }
        onNodeWithTag("fruits").requestFocus()
        press(Key.DirectionRight)
        assertEquals(listOf(listOf("fruits")), requests)
        onNodeWithTag("apple").assertDoesNotExist()
        expanded = listOf("fruits")
        waitForIdle()
        onNodeWithTag("apple").assertExists()
    }

    @Test
    fun canceledUncontrolledExpandKeepsTheBranchClosed() = runComposeUiTest {
        setContent { Rows(rememberTree(data, onExpandedChange = { _, d -> d.cancel() })) }
        onNodeWithTag("fruits").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("apple").assertDoesNotExist()
    }

    @Test
    fun typeaheadHookMovesFocus() = runComposeUiTest {
        setContent {
            Rows(
                rememberTree(
                    data,
                    typeahead = { e: NavEvent, keys: List<String>, _: String? -> keys.firstOrNull { it.startsWith(e.character) } },
                ),
            )
        }
        onNodeWithTag("fruits").requestFocus()
        press(Key.N)
        onNodeWithTag("notes").assertIsFocused()
    }

    @Test
    fun revealExpandsAncestorsAndFocusesTheKey() = runComposeUiTest {
        lateinit var c: TreeHandle
        setContent {
            c = rememberTree(data)
            Rows(c)
        }
        runOnIdle { c.reveal("kale") }
        waitForIdle()
        onNodeWithTag("kale").assertIsFocused()
    }

    @Test
    fun aLongLazyTreeScrollsToTheFocusedRow() = runComposeUiTest {
        val big = listOf(TreeItemData("root", "Root", children = (0 until 150).map { TreeItemData("n$it", "N$it") }))
        setContent {
            val list = rememberLazyListState()
            val c = rememberTree(big, defaultExpanded = listOf("root"), reveal = { list.scrollToItem(it) })
            LazyColumn(Modifier.height(100.dp).tree(c), state = list) {
                items(c.rows(), key = { it.item.value }) { row ->
                    Box(Modifier.testTag(row.item.value).fillMaxWidth().height(20.dp).treeItem(c, row.item.value))
                }
            }
        }
        onNodeWithTag("root").requestFocus()
        press(Key.MoveEnd)
        onNodeWithTag("n149").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("root").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("n0").assertIsFocused()
    }

    @Test
    fun checkedStateReadsFollowTheCheckedValue() = runComposeUiTest {
        lateinit var c: TreeHandle
        setContent {
            c = rememberTree(data, checkable = true, defaultExpanded = listOf("fruits"))
            Rows(c)
        }
        runOnIdle {
            assertEquals(TreeCheckedState.Unchecked, c.checkedState("apple"))
            c.toggleChecked("apple")
            assertEquals(TreeCheckedState.Checked, c.checkedState("apple"))
            assertEquals(TreeCheckedState.Indeterminate, c.checkedState("fruits"))
        }
    }
}
