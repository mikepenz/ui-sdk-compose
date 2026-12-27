package com.mikepenz.uisdk.core.tree

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TreeCollectionTest {
    private fun docs() = createTreeCollection(
        listOf(
            TreeNode("basics", null, item = "B"),
            TreeNode("setup", "basics"),
            TreeNode("hello", "basics"),
            TreeNode("deep", "setup"),
            TreeNode("extras", null, branch = true),
        ),
    )

    @Test fun structureLookups() {
        val t = docs()
        assertEquals(5, t.size)
        assertTrue(t.has("deep"))
        assertFalse(t.has("nope"))
        assertEquals("setup", t.parent("deep"))
        assertNull(t.parent("basics"))
        assertNull(t.parent("nope"))
        assertEquals(listOf("basics", "extras"), t.children(null))
        assertEquals(listOf("setup", "hello"), t.children("basics"))
        assertEquals(emptyList(), t.children("nope"))
        assertEquals(listOf("basics", "setup", "deep", "hello", "extras"), t.keys())
        assertEquals("B", t.item("basics"))
        assertNull(t.item("setup"))
        assertNull(t.node("zz"))
    }

    @Test fun branchesAreImplicitOrMarked() {
        val t = docs()
        assertTrue(t.isBranch("basics"))
        assertTrue(t.isBranch("extras")) // marked, no children yet
        assertFalse(t.isBranch("hello"))
        assertFalse(t.isBranch("nope"))
    }

    @Test fun levelAndPositionMatchAria() {
        val t = docs()
        assertEquals(1, t.level("basics"))
        assertEquals(3, t.level("deep"))
        assertEquals(1, t.level("unknown"))
        assertEquals(TreePosition(1, 2), t.position("setup"))
        assertEquals(TreePosition(2, 2), t.position("hello"))
        assertEquals(TreePosition(2, 2), t.position("extras"))
        assertEquals(TreePosition(0, 0), t.position("zz"))
    }

    @Test fun ancestorsAndDescendants() {
        val t = docs()
        assertEquals(listOf("basics", "setup"), t.ancestors("deep"))
        assertEquals(emptyList(), t.ancestors("basics"))
        assertEquals(listOf("setup", "deep", "hello"), t.descendants("basics"))
        assertEquals(emptyList(), t.descendants("nope"))
    }

    @Test fun visibleRespectsClosedAncestors() {
        val t = docs()
        assertEquals(listOf("basics", "extras"), t.visible(emptyList()))
        assertEquals(listOf("basics", "setup", "hello", "extras"), t.visible(listOf("basics")))
        assertEquals(listOf("basics", "extras"), t.visible(listOf("setup"))) // inside a closed branch
        assertEquals(listOf("basics", "setup", "deep", "hello", "extras"), t.visible(setOf("basics", "setup")))
    }

    @Test fun visibleReturnsTheSameInstanceForSameInput() {
        val t = docs()
        val a = t.visible(setOf("basics"))
        assertSame(a, t.visible(listOf("basics")))
        assertTrue(a !== t.visible(emptyList()))
    }

    @Test fun parentMayComeAfterChildrenAndOrphansGoToTheTop() {
        val t = createTreeCollection<Unit>(listOf(TreeNode("child", "later"), TreeNode("later", null), TreeNode("orphan", "missing")))
        assertEquals(listOf("later", "child", "orphan"), t.keys())
        assertEquals(listOf("later", "orphan"), t.children(null))
        assertNull(t.parent("orphan"))
    }

    @Test fun duplicateKeysKeepTheFirstAndCyclesAreDropped() {
        val t = createTreeCollection<String>(
            listOf(TreeNode("a", null, item = "first"), TreeNode("a", null, item = "second"), TreeNode("x", "y"), TreeNode("y", "x")),
        )
        assertEquals(listOf("a"), t.keys())
        assertEquals("first", t.item("a"))
        assertFalse(t.has("x"))
        assertEquals(1, t.size)
    }

    @Test fun treeDataNodesKeepItemsAndMarkBranches() {
        val items = listOf(
            TreeItemData("src", "src", listOf(TreeItemData("src/a.kt", "a.kt"), TreeItemData("src/empty", "empty", emptyList()))),
            TreeItemData("README", "README"),
        )
        val nodes = treeDataNodes(items)
        assertEquals(listOf("src", "src/a.kt", "src/empty", "README"), nodes.map { it.key })
        assertEquals(listOf(null, "src", "src", null), nodes.map { it.parent })
        assertEquals(listOf(true, false, true, false), nodes.map { it.branch })
        assertSame(items[1], nodes.last().item)
        val t = createTreeCollection(nodes)
        assertTrue(t.isBranch("src/empty"))
        assertEquals("a.kt", t.item("src/a.kt")!!.label)
    }

    @Test fun treeFromPathsBuildsFoldersFirst() {
        val items = treeFromPaths(listOf("README.md", "src/lib/x.kt", "src/main.kt", "src/lib/y.kt", "docs/", "src/main.kt"))
        assertEquals(listOf("src", "docs", "README.md"), items.map { it.value })
        assertEquals(emptyList(), items[1].children)
        val src = items[0]
        assertEquals(listOf("src/lib", "src/main.kt"), src.children!!.map { it.value })
        val lib = src.children[0]
        assertEquals("lib", lib.label)
        assertEquals(listOf("src/lib/x.kt", "src/lib/y.kt"), lib.children!!.map { it.value })
        assertNull(items[2].children)
        assertEquals("README.md", items[2].label)
    }

    @Test fun treeFromPathsFolderWinsOverFileOfTheSameName() {
        val items = treeFromPaths(listOf("a", "a/b"))
        assertEquals(1, items.size)
        assertEquals(listOf("a/b"), items[0].children!!.map { it.value })
        assertEquals(emptyList(), treeFromPaths(listOf("", "/")))
    }

    @Test fun visibleTreeRowsFlattensOpenBranches() {
        val items = treeFromPaths(listOf("src/lib/x.kt", "src/main.kt", "README.md"))
        val closed = visibleTreeRows(items, emptyList())
        assertEquals(listOf("src", "README.md"), closed.map { it.item.value })
        val rows = visibleTreeRows(items, listOf("src"))
        assertEquals(listOf("src", "src/lib", "src/main.kt", "README.md"), rows.map { it.item.value })
        assertEquals(listOf(1, 2, 2, 1), rows.map { it.level })
        assertEquals(listOf(0, 1, 2, 3), rows.map { it.index })
        assertEquals(listOf(null, "src", "src", null), rows.map { it.parent })
        // a nested branch in expanded is hidden while its ancestor is closed
        assertEquals(2, visibleTreeRows(items, listOf("src/lib")).size)
        assertEquals(5, visibleTreeRows(items, setOf("src", "src/lib")).size)
    }
}
