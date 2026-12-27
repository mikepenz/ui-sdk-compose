package com.mikepenz.uisdk.core.tree

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.ch
import com.mikepenz.uisdk.core.focus.key
import com.mikepenz.uisdk.core.selection.SelectionReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TreeStateTest {
    private val items = listOf(
        TreeItemData(
            "src", "src",
            listOf(
                TreeItemData("lib", "lib", listOf(TreeItemData("x", "x.kt"), TreeItemData("y", "y.kt"))),
                TreeItemData("main", "main.kt"),
            ),
        ),
        TreeItemData("docs", "docs", listOf(TreeItemData("a", "a.md"), TreeItemData("b", "b.md"))),
        TreeItemData("empty", "empty", emptyList()),
        TreeItemData("readme", "README.md"),
        TreeItemData("locked", "locked", disabled = true),
    )

    private fun tree(
        mode: TreeSelectionMode = TreeSelectionMode.Single,
        activation: TreeActivation = TreeActivation.Automatic,
        expanded: List<String> = emptyList(),
        checkable: Boolean = false,
        strategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
        rtl: Boolean = false,
        focusableWhenDisabled: Boolean = true,
        expandOnPress: Boolean = true,
        disabled: Boolean = false,
        current: String? = null,
        onAction: ((String) -> Unit)? = null,
        onExpanded: ((List<String>, ChangeDetails<TreeExpandedReason>) -> Unit)? = null,
        typeahead: ((com.mikepenz.uisdk.core.focus.NavEvent, List<String>, String?) -> String?)? = null,
        onHighlight: ((String, Int) -> Unit)? = null,
    ) = TreeState(
        items = { items }, mode = mode, activation = activation, defaultExpanded = expanded, checkable = checkable, checkStrategy = strategy,
        rtl = { rtl }, focusableWhenDisabled = focusableWhenDisabled, expandOnPress = expandOnPress, disabled = disabled, current = current,
        onAction = onAction, onExpandedChange = onExpanded, typeahead = typeahead, onHighlight = onHighlight,
    )

    private fun TreeState.press(k: NavKey, shift: Boolean = false, alt: Boolean = false, ctrl: Boolean = false) = keydown(key(k, shift = shift, alt = alt, ctrl = ctrl))

    @Test fun rowsOnlyShowOpenBranches() {
        val t = tree()
        assertEquals(listOf("src", "docs", "empty", "readme", "locked"), t.visibleKeys())
        t.expand("src")
        assertEquals(listOf("src", "lib", "main", "docs", "empty", "readme", "locked"), t.visibleKeys())
        assertEquals(listOf(1, 2, 2, 1, 1, 1, 1), t.rows().map { it.level })
    }

    @Test fun singleTabStopIsFocusedThenCurrentThenSelectedThenFirst() {
        assertEquals("src", tree().tabStop())
        assertEquals(0, tree().tabIndex("src"))
        assertEquals(-1, tree().tabIndex("docs"))
        val withCurrent = tree(current = "x")
        assertEquals(listOf("src", "lib"), withCurrent.expandedKeys()) // ancestors of current are expanded
        assertEquals("x", withCurrent.tabStop())
        val selected = tree(expanded = emptyList())
        selected.selection.choose("docs")
        assertEquals("docs", selected.tabStop())
        selected.press(NavKey.ArrowDown)
        assertEquals("empty", selected.tabStop())
    }

    @Test fun downUpHomeEndMoveThroughVisibleItems() {
        val t = tree()
        assertTrue(t.press(NavKey.ArrowDown))
        assertEquals("docs", t.focused)
        t.press(NavKey.End)
        assertEquals("locked", t.focused)
        t.press(NavKey.ArrowDown)
        assertEquals("locked", t.focused) // stays at the end
        t.press(NavKey.Home)
        assertEquals("src", t.focused)
        t.press(NavKey.ArrowUp)
        assertEquals("src", t.focused)
    }

    @Test fun rightExpandsThenEntersFirstChildAndLeafDoesNothing() {
        val t = tree()
        t.press(NavKey.ArrowRight)
        assertTrue(t.isExpanded("src"))
        assertEquals("src", t.focused ?: t.tabStop())
        t.press(NavKey.ArrowRight)
        assertEquals("lib", t.focused)
        t.press(NavKey.ArrowRight)
        t.press(NavKey.ArrowRight)
        assertEquals("x", t.focused)
        val before = t.expandedKeys()
        t.press(NavKey.ArrowRight)
        assertEquals("x", t.focused)
        assertEquals(before, t.expandedKeys())
    }

    @Test fun leftCollapsesOpenBranchElseGoesToParent() {
        val t = tree(expanded = listOf("src", "lib"))
        t.focus("y")
        t.press(NavKey.ArrowLeft)
        assertEquals("lib", t.focused)
        t.press(NavKey.ArrowLeft) // open branch collapses first
        assertFalse(t.isExpanded("lib"))
        assertEquals("lib", t.focused)
        t.press(NavKey.ArrowLeft) // closed branch -> parent
        assertEquals("src", t.focused)
        t.press(NavKey.ArrowLeft)
        assertFalse(t.isExpanded("src"))
        t.press(NavKey.ArrowLeft) // top level closed: nothing
        assertEquals("src", t.focused)
    }

    @Test fun rtlSwapsLeftAndRight() {
        val t = tree(rtl = true)
        t.press(NavKey.ArrowLeft)
        assertTrue(t.isExpanded("src"))
        t.press(NavKey.ArrowRight)
        assertFalse(t.isExpanded("src"))
    }

    @Test fun starExpandsSiblingBranches() {
        val t = tree()
        assertTrue(t.keydown(ch('*')))
        assertEquals(setOf("src", "docs", "empty"), t.expandedKeys().toSet())
        assertFalse(t.isExpanded("lib"))
        t.focus("lib")
        t.expand("src")
        t.keydown(ch('*'))
        assertTrue(t.isExpanded("lib"))
    }

    @Test fun altArrowsExpandAndCollapseWholeSubtrees() {
        val t = tree()
        assertTrue(t.press(NavKey.ArrowRight, alt = true))
        assertEquals(setOf("src", "lib"), t.expandedKeys().toSet())
        assertTrue(t.press(NavKey.ArrowLeft, alt = true))
        assertEquals(emptyList(), t.expandedKeys())
        assertFalse(t.press(NavKey.ArrowDown, alt = true))
    }

    @Test fun enterSelectsAndRunsActionAndDisabledIsIgnored() {
        val actions = mutableListOf<String>()
        val t = tree(onAction = { actions.add(it) })
        t.focus("readme")
        assertTrue(t.press(NavKey.Enter))
        assertEquals(listOf("readme"), t.selection.selected)
        assertEquals(listOf("readme"), actions)
        t.focus("locked")
        t.press(NavKey.Enter)
        assertEquals(listOf("readme"), actions)
        assertEquals(listOf("readme"), t.selection.selected)
    }

    @Test fun spaceChecksWhenCheckableElseSelects() {
        val c = tree(checkable = true)
        c.focus("docs")
        c.press(NavKey.Space)
        assertEquals(listOf("a", "b"), c.checkedKeys())
        assertTrue(c.selection.selected.isEmpty())
        val s = tree()
        s.focus("readme")
        s.keydown(key(NavKey.Space))
        assertEquals(listOf("readme"), s.selection.selected)
        val m = tree(mode = TreeSelectionMode.Multiple)
        m.focus("readme")
        m.keydown(key(NavKey.Space))
        m.keydown(key(NavKey.Space))
        assertEquals(emptyList(), m.selection.selected)
    }

    @Test fun automaticActivationSelectsFocusInSingleMode() {
        val t = tree(activation = TreeActivation.Automatic)
        t.press(NavKey.ArrowDown)
        assertEquals(listOf("docs"), t.selection.selected)
        val manual = tree(activation = TreeActivation.Manual)
        manual.press(NavKey.ArrowDown)
        assertEquals(emptyList(), manual.selection.selected)
    }

    @Test fun shiftArrowsExtendAndCtrlAAllInMultipleMode() {
        val t = tree(mode = TreeSelectionMode.Multiple, expanded = listOf("src"))
        // visible: src, lib, main, docs, empty, readme, locked
        t.focus("lib")
        t.selection.choose("lib")
        t.press(NavKey.ArrowDown, shift = true)
        t.press(NavKey.ArrowDown, shift = true)
        assertEquals(listOf("lib", "main", "docs"), t.selection.selected)
        t.press(NavKey.ArrowUp, shift = true)
        assertEquals(listOf("lib", "main"), t.selection.selected)
        assertTrue(t.keydown(ch('a', ctrl = true)))
        assertEquals(setOf("src", "lib", "main", "docs", "empty", "readme"), t.selection.selected.toSet())
        assertFalse("locked" in t.selection.selected)
    }

    @Test fun noneModeNeverSelects() {
        val t = tree(mode = TreeSelectionMode.None)
        t.press(NavKey.ArrowDown)
        t.keydown(key(NavKey.Enter))
        t.press(NavKey.Space)
        t.press(NavKey.ArrowDown)
        assertEquals(emptyList(), t.selection.selected)
        assertFalse(t.keydown(ch('a', ctrl = true)))
    }

    @Test fun disabledItemsStayFocusableUnlessConfigured() {
        val focusable = tree()
        focusable.press(NavKey.End)
        assertEquals("locked", focusable.focused)
        val skipping = tree(focusableWhenDisabled = false)
        skipping.press(NavKey.End)
        assertEquals("readme", skipping.focused)
    }

    @Test fun disabledItemsCannotExpandOrBeChecked() {
        val d = TreeState(
            items = { listOf(TreeItemData("f", "f", listOf(TreeItemData("c", "c")), disabled = true)) },
            checkable = true,
        )
        assertFalse(d.expand("f"))
        assertFalse(d.toggleChecked("f"))
        d.press("f")
        assertTrue(d.selection.selected.isEmpty())
        val whole = tree(disabled = true)
        assertFalse(whole.expand("src"))
        whole.press("readme")
        assertEquals(emptyList(), whole.selection.selected)
    }

    @Test fun expandCallbackRunsFirstAndCancelRefuses() {
        val calls = mutableListOf<Pair<List<String>, TreeExpandedReason>>()
        val t = tree(onExpanded = { v, d ->
            calls.add(v to d.reason)
            if ("docs" in v) d.cancel()
        })
        assertTrue(t.expand("src"))
        assertFalse(t.expand("docs"))
        assertEquals(listOf("src"), t.expandedKeys())
        assertEquals(listOf(listOf("src") to TreeExpandedReason.Imperative, listOf("src", "docs") to TreeExpandedReason.Imperative), calls)
        t.focus("src")
        t.press(NavKey.ArrowLeft)
        assertEquals(TreeExpandedReason.ListNavigation, calls.last().second)
    }

    @Test fun controlledExpandedIsOnlyWrittenByTheParent() {
        var open: List<String> = emptyList()
        var asked: List<String>? = null
        val t = TreeState(items = { items }, expanded = { open }, onExpandedChange = { v, _ -> asked = v })
        assertTrue(t.expand("src"))
        assertEquals(listOf("src"), asked)
        assertFalse(t.isExpanded("src"))
        open = asked!!
        assertTrue(t.isExpanded("src"))
    }

    @Test fun pressSelectsAndTogglesBranchesWithExpandOnPress() {
        val t = tree()
        t.press("src")
        assertEquals(listOf("src"), t.selection.selected)
        assertTrue(t.isExpanded("src"))
        t.press("src")
        assertFalse(t.isExpanded("src"))
        val noExpand = tree(expandOnPress = false)
        noExpand.press("src")
        assertFalse(noExpand.isExpanded("src"))
        assertEquals(listOf("src"), noExpand.selection.selected)
        assertTrue(noExpand.indicatorPress("src"))
        assertTrue(noExpand.isExpanded("src"))
    }

    @Test fun pressOnLeafRunsActionAndMultipleModifiersWork() {
        val actions = mutableListOf<String>()
        val t = tree(mode = TreeSelectionMode.Multiple, expanded = listOf("src"), onAction = { actions.add(it) })
        t.press("lib") // branch toggles, no action
        assertTrue(actions.isEmpty())
        t.press("main")
        assertEquals(listOf("main"), actions)
        t.press("readme", primary = true)
        assertEquals(setOf("main", "readme"), t.selection.selected.toSet())
        t.press("docs", shift = true)
        assertTrue("docs" in t.selection.selected)
    }

    @Test fun checkboxesCascadeAndReportIndeterminate() {
        val changes = mutableListOf<Pair<List<String>, TreeCheckedReason>>()
        val t = TreeState(items = { items }, checkable = true, onCheckedChange = { v, d -> changes.add(v to d.reason) })
        assertTrue(t.toggleChecked("src"))
        assertEquals(listOf("x", "y", "main"), t.checkedKeys())
        assertEquals(TreeCheckedState.Checked, t.checkedState("lib"))
        t.toggleChecked("x")
        assertEquals(TreeCheckedState.Indeterminate, t.checkedState("src"))
        assertEquals(TreeCheckedState.Unchecked, t.checkedState("x"))
        assertEquals(TreeCheckedReason.ItemPress, changes.last().second)
        assertFalse(TreeState(items = { items }).toggleChecked("main")) // not checkable
    }

    @Test fun checkStrategyShapesTheValueAndCancelRefuses() {
        val t = tree(checkable = true, strategy = TreeCheckStrategy.Trunk)
        t.toggleChecked("src")
        assertEquals(listOf("src"), t.checkedKeys())
        val cancel = TreeState(items = { items }, checkable = true, onCheckedChange = { _, d -> d.cancel() })
        assertFalse(cancel.toggleChecked("main"))
        assertEquals(emptyList(), cancel.checkedKeys())
        var value = listOf("main")
        val controlled = TreeState(items = { items }, checkable = true, checked = { value })
        assertEquals(TreeCheckedState.Checked, controlled.checkedState("main"))
    }

    @Test fun typeaheadHookMovesFocus() {
        val t = tree(typeahead = { e, visible, _ -> visible.firstOrNull { k -> k.startsWith(e.character) } })
        assertTrue(t.keydown(ch('r')))
        assertEquals("readme", t.focused)
        assertFalse(t.keydown(ch('z')))
        assertFalse(tree().keydown(ch('r')))
    }

    @Test fun revealExpandsAncestorsAndFocuses() {
        val highlights = mutableListOf<Pair<String, Int>>()
        val t = tree(onHighlight = { k, i -> highlights.add(k to i) })
        t.reveal("y")
        assertEquals(listOf("src", "lib"), t.expandedKeys())
        assertEquals("y", t.focused)
        assertEquals("y" to 3, highlights.last()) // src, lib, x, y
        t.reveal("unknown")
        assertEquals("y", t.focused)
        t.setCurrent("b")
        assertTrue(t.isExpanded("docs"))
        assertEquals("b", t.current)
    }

    @Test fun expandAllAndCollapseAllSkipDisabled() {
        val t = tree()
        assertTrue(t.expandAll())
        assertEquals(setOf("src", "lib", "docs", "empty"), t.expandedKeys().toSet())
        assertTrue(t.collapseAll())
        assertEquals(emptyList(), t.expandedKeys())
        assertFalse(t.collapse("src"))
        assertTrue(t.toggle("src"))
        assertTrue(t.toggle("src"))
    }

    @Test fun controlledSelectionReportsReasons() {
        val seen = mutableListOf<SelectionReason>()
        val t = TreeState(items = { items }, mode = TreeSelectionMode.Multiple, onValueChange = { _, d -> seen.add(d.reason) })
        t.focus("readme")
        t.keydown(ch('a', ctrl = true))
        assertEquals(listOf(SelectionReason.SelectAll), seen)
    }

    @Test fun unhandledKeysAndEmptyTree() {
        val t = tree()
        assertFalse(t.keydown(key(NavKey.Escape)))
        assertFalse(t.keydown(key(NavKey.ArrowDown, prevented = true)))
        assertFalse(t.keydown(key(NavKey.ArrowDown, ctrl = true)))
        val empty = TreeState(items = { emptyList() })
        assertFalse(empty.keydown(key(NavKey.ArrowDown)))
        assertNull(empty.tabStop())
    }
}
