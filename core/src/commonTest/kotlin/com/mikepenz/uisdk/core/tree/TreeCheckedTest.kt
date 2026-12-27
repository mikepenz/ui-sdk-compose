package com.mikepenz.uisdk.core.tree

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame

class TreeCheckedTest {
    private val fruit = createTreeCollection<Unit>(
        listOf(TreeNode("fruit", null), TreeNode("apple", "fruit"), TreeNode("pear", "fruit")),
    )

    private val files = createTreeCollection(
        treeDataNodes(
            treeFromPaths(listOf("src/index.ts", "src/util.ts", "README.md", "docs/a.md", "docs/b.md")),
        ),
    )

    @Test fun documentedExamples() {
        val checked = treeCheckedStates(fruit, listOf("apple"))
        assertEquals(TreeCheckedState.Checked, checked("apple"))
        assertEquals(TreeCheckedState.Indeterminate, checked("fruit"))
        assertEquals(TreeCheckedState.Unchecked, checked("pear"))
        assertEquals(listOf("apple", "pear"), toggleTreeChecked(fruit, listOf("apple"), "fruit"))
        assertEquals(emptyList(), toggleTreeChecked(fruit, listOf("apple", "pear"), "fruit"))
    }

    @Test fun emptyValueReadsUnchecked() {
        val read = treeCheckedStates(fruit, emptyList())
        for (k in fruit.keys()) assertEquals(TreeCheckedState.Unchecked, read(k))
        assertEquals(TreeCheckedState.Unchecked, read("unknown"))
    }

    @Test fun branchKeyInValueStandsForItsLeaves() {
        val read = treeCheckedStates(fruit, listOf("fruit"))
        assertEquals(TreeCheckedState.Checked, read("pear"))
        assertEquals(TreeCheckedState.Checked, read("fruit"))
    }

    @Test fun fullyCheckedLeavesMakeABranchChecked() {
        val read = treeCheckedStates(fruit, listOf("pear", "apple"))
        assertEquals(TreeCheckedState.Checked, read("fruit"))
    }

    @Test fun togglingIndeterminateChecksEverything() {
        assertEquals(listOf("apple", "pear"), toggleTreeChecked(fruit, listOf("pear"), "fruit"))
    }

    @Test fun togglingALeafUpdatesParents() {
        assertEquals(listOf("pear"), toggleTreeChecked(fruit, listOf("apple", "pear"), "apple"))
        assertEquals(listOf("apple", "pear"), toggleTreeChecked(fruit, listOf("apple"), "pear"))
        assertEquals(listOf("apple"), toggleTreeChecked(fruit, emptyList(), "apple"))
    }

    @Test fun resultIsAlwaysANewListInTreeOrder() {
        val input = listOf("pear")
        val out = toggleTreeChecked(fruit, input, "apple")
        assertEquals(listOf("apple", "pear"), out)
        assertEquals(listOf("pear"), input)
        val refused = toggleTreeChecked(fruit, input, "apple", checkable = { false })
        assertEquals(input, refused)
        assertNotSame(input, refused)
    }

    @Test fun unknownKeysAreSkippedByCascadingStrategies() {
        assertEquals(listOf("apple"), toggleTreeChecked(fruit, listOf("ghost"), "apple"))
        assertEquals(TreeCheckedState.Unchecked, treeCheckedStates(fruit, listOf("ghost"))("apple"))
        // independent keeps every key as it is
        assertEquals(listOf("ghost", "apple"), toggleTreeChecked(fruit, listOf("ghost"), "apple", TreeCheckStrategy.Independent))
    }

    @Test fun leafStrategyHoldsLeaves() {
        val out = toggleTreeChecked(files, emptyList(), "src")
        assertEquals(listOf("src/index.ts", "src/util.ts"), out)
        val read = treeCheckedStates(files, out)
        assertEquals(TreeCheckedState.Checked, read("src"))
        assertEquals(TreeCheckedState.Unchecked, read("docs"))
    }

    @Test fun trunkStrategyHoldsOutermostCheckedNodes() {
        val s = TreeCheckStrategy.Trunk
        val out = toggleTreeChecked(files, emptyList(), "src", s)
        assertEquals(listOf("src"), out)
        val all = toggleTreeChecked(files, out, "README.md", s)
        assertEquals(listOf("src", "README.md"), all)
        // unchecking one file turns the folder mixed and lists the remaining file
        val one = toggleTreeChecked(files, out, "src/index.ts", s)
        assertEquals(listOf("src/util.ts"), one)
        assertEquals(TreeCheckedState.Indeterminate, treeCheckedStates(files, one, s)("src"))
        // checking both docs files collapses to the folder
        val docs = toggleTreeChecked(files, toggleTreeChecked(files, emptyList(), "docs/a.md", s), "docs/b.md", s)
        assertEquals(listOf("docs"), docs)
    }

    @Test fun branchStrategyHoldsEveryFullyCheckedNode() {
        val s = TreeCheckStrategy.Branch
        val out = toggleTreeChecked(files, emptyList(), "src", s)
        assertEquals(listOf("src", "src/index.ts", "src/util.ts"), out)
        assertEquals(listOf("src/util.ts"), toggleTreeChecked(files, out, "src/index.ts", s))
    }

    @Test fun independentStrategyDoesNotCascade() {
        val s = TreeCheckStrategy.Independent
        val a = toggleTreeChecked(files, emptyList(), "src", s)
        assertEquals(listOf("src"), a)
        assertEquals(listOf("src", "README.md"), toggleTreeChecked(files, a, "README.md", s))
        assertEquals(emptyList(), toggleTreeChecked(files, a, "src", s))
        val read = treeCheckedStates(files, a, s)
        assertEquals(TreeCheckedState.Checked, read("src"))
        assertEquals(TreeCheckedState.Unchecked, read("src/index.ts"))
        assertEquals(listOf("a"), toggleTreeChecked(files, listOf("a"), "b", s, checkable = { false }))
    }

    @Test fun nodesWithoutKnownChildrenCountAsLeaves() {
        val t = createTreeCollection<Unit>(listOf(TreeNode("folder", null, branch = true), TreeNode("file", null)))
        assertEquals(listOf("folder"), toggleTreeChecked(t, emptyList(), "folder"))
        assertEquals(TreeCheckedState.Checked, treeCheckedStates(t, listOf("folder"))("folder"))
        // once children load, a folder in the value checks all of them
        val loaded = createTreeCollection<Unit>(listOf(TreeNode("folder", null, branch = true), TreeNode("c1", "folder"), TreeNode("c2", "folder")))
        val read = treeCheckedStates(loaded, listOf("folder"))
        assertEquals(TreeCheckedState.Checked, read("c1"))
        assertEquals(TreeCheckedState.Checked, read("c2"))
    }

    @Test fun lockedLeafKeepsItsStateAndBranchStaysMixed() {
        val locked: (String) -> Boolean = { it != "src/index.ts" }
        // index.ts is locked on
        val start = listOf("src/index.ts")
        val checked = toggleTreeChecked(files, start, "src", checkable = locked)
        assertEquals(listOf("src/index.ts", "src/util.ts"), checked)
        // pressing again clears only editable items: the branch stays mixed, never fully unchecked
        val cleared = toggleTreeChecked(files, checked, "src", checkable = locked)
        assertEquals(listOf("src/index.ts"), cleared)
        assertEquals(TreeCheckedState.Indeterminate, treeCheckedStates(files, cleared)("src"))
        // cycles between fully checked and mixed
        assertEquals(checked, toggleTreeChecked(files, cleared, "src", checkable = locked))
        // pressing the locked node itself changes nothing
        assertEquals(cleared, toggleTreeChecked(files, cleared, "src/index.ts", checkable = locked))
    }

    @Test fun refusedBranchProtectsDescendants() {
        val refused: (String) -> Boolean = { it != "docs" }
        assertEquals(listOf("src/index.ts"), toggleTreeChecked(files, listOf("src/index.ts"), "docs", checkable = refused))
        // toggling an ancestor skips the refused subtree
        val all = toggleTreeChecked(files, emptyList(), "README.md", checkable = refused)
        assertEquals(listOf("README.md"), all)
    }

    @Test fun cachedReaderIsALookupPerNode() {
        val read = treeCheckedStates(files, listOf("src/index.ts"))
        assertEquals(TreeCheckedState.Indeterminate, read("src"))
        assertEquals(TreeCheckedState.Checked, read("src/index.ts"))
        assertEquals(TreeCheckedState.Unchecked, read("docs"))
    }
}
