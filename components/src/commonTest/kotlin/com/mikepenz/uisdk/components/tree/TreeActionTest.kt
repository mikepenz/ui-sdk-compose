package com.mikepenz.uisdk.components.tree

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.tree.TreeCheckStrategy
import com.mikepenz.uisdk.core.tree.TreeCheckedReason
import com.mikepenz.uisdk.core.tree.TreeExpandedReason
import com.mikepenz.uisdk.core.tree.TreeItemData
import com.mikepenz.uisdk.core.tree.TreeSelectionMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val ITEMS = listOf(
    TreeItemData(
        "src",
        "src",
        children = listOf(
            TreeItemData("main", "main", children = listOf(TreeItemData("app", "app"))),
            TreeItemData("lock", "lock", disabled = true),
        ),
    ),
    TreeItemData("readme", "readme"),
)

@OptIn(ExperimentalTestApi::class)
class TreeActionTest {
    private var expanded = emptyList<String>()
    private var selected = emptyList<String>()
    private var checked = emptyList<String>()
    private val sources = mutableListOf<Pair<Any, ChangeSource>>()

    @Composable
    private fun Demo(
        mode: TreeSelectionMode = TreeSelectionMode.Single,
        checkable: Boolean = false,
        disabled: Boolean = false,
        cancel: Boolean = false,
        strategy: TreeCheckStrategy = TreeCheckStrategy.Leaf,
        initiallyChecked: List<String> = emptyList(),
    ) {
        TestTree(
            ITEMS,
            mode = mode,
            checkable = checkable,
            checkStrategy = strategy,
            defaultChecked = initiallyChecked,
            disabled = disabled,
            onExpandedChange = { next, details ->
                sources += details.reason to details.source
                if (cancel) details.cancel() else expanded = next
            },
            onValueChange = { next, details ->
                sources += details.reason to details.source
                if (cancel) details.cancel() else selected = next
            },
            onCheckedChange = { next, details ->
                sources += details.reason to details.source
                if (cancel) details.cancel() else checked = next
            },
        ) { TreeItems { item -> TreeItemLabel { BasicText(item.label) } } }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(
            listOf(
                "setExpanded(item*...)", "expand(item*)", "collapse(item*)", "expandAll()", "collapseAll()",
                "setValue(item*...)", "setChecked(item*...)",
            ),
            actionRow("tree"),
        )
    }

    @Test
    fun itExpandsAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertEquals("it has no such option", runAction("tree", "expand", "main"), "not a visible row")
        assertEquals("that is not possible now", runAction("tree", "expand", "readme"), "not a branch")
        assertNull(runAction("tree", "expand", "src"))
        assertNull(runAction("tree", "expand", "main"))
        assertEquals(listOf("src", "main"), expanded)
        assertNull(runAction("tree", "collapse", "src"))
        assertNull(runAction("tree", "setExpanded", "src"))
        assertEquals(listOf("main", "src"), expanded.sortedBy { it }, "a closed branch keeps what it holds open")
        assertNull(runAction("tree", "collapseAll"))
        assertEquals(emptyList(), expanded)
        assertNull(runAction("tree", "expandAll"))
        assertEquals(listOf("src", "main"), expanded)
        assertEquals(List(6) { TreeExpandedReason.Imperative to ChangeSource.Agent }, sources.map { it.first to it.second })
    }

    @Test
    fun itSelectsAsTheModeAllows() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("tree", "setValue", "readme"))
        assertEquals(listOf("readme"), selected)
        assertEquals("it takes one option", runAction("tree", "setValue", "readme", "src"))
        assertEquals("that is not possible now", runAction("tree", "setValue"))
        assertEquals(listOf<Pair<Any, ChangeSource>>(SelectionReason.Imperative to ChangeSource.Agent), sources)
    }

    @Test
    fun severalAreSelectedWhereTheModeAllows() = runComposeUiTest {
        setContent { Demo(mode = TreeSelectionMode.Multiple) }
        assertNull(runAction("tree", "setValue", "readme", "src"))
        assertEquals(listOf("readme", "src"), selected)
        assertNull(runAction("tree", "setValue"))
        assertEquals(emptyList(), selected)
    }

    @Test
    fun nothingIsCheckedWithoutCheckboxes() = runComposeUiTest {
        setContent { Demo() }
        assertEquals("that is not possible now", runAction("tree", "setChecked", "readme"))
    }

    @Test
    fun setCheckedChecksTheNamedAndWhatIsUnderThem() = runComposeUiTest {
        setContent { Demo(checkable = true) }
        assertNull(runAction("tree", "setChecked", "readme"))
        assertEquals(listOf("readme"), checked)
        assertNull(runAction("tree", "setChecked", "src"))
        assertEquals(listOf("app"), checked, "the leaves a person can check")
        assertNull(runAction("tree", "setChecked", "src"), "as it is")
        assertNull(runAction("tree", "setChecked"))
        assertEquals(emptyList(), checked)
        assertEquals(List(3) { TreeCheckedReason.Imperative to ChangeSource.Agent }, sources.map { it.first to it.second })
        assertNull(runAction("tree", "expand", "src"))
        assertEquals("an option it names is disabled", runAction("tree", "setChecked", "lock"))
    }

    /** A value that names branches, not leaves, is replaced the same way; a disabled item stays checked. */
    private fun replacesBranches(strategy: TreeCheckStrategy, expected: List<String>) = runComposeUiTest {
        setContent { Demo(checkable = true, strategy = strategy, initiallyChecked = listOf("src")) }
        assertNull(runAction("tree", "setChecked", "readme"))
        assertEquals(expected, checked)
    }

    @Test
    fun aTrunkValueIsReplaced() = replacesBranches(TreeCheckStrategy.Trunk, listOf("lock", "readme"))

    @Test
    fun aBranchValueIsReplaced() = replacesBranches(TreeCheckStrategy.Branch, listOf("lock", "readme"))

    @Test
    fun aBranchKeyUnderTheLeafStrategyIsReplaced() = replacesBranches(TreeCheckStrategy.Leaf, listOf("lock", "readme"))

    private fun refused(why: String, content: @Composable TreeActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("tree", "expand", "src"))
        assertEquals(why, runAction("tree", "setValue", "readme"))
        assertEquals(why, runAction("tree", "setChecked", "readme"))
        assertEquals(emptyList(), expanded + selected + checked)
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { Demo(checkable = true, disabled = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(checkable = true, cancel = true) }
}
