@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.combobox.MultiCombobox
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.command.CommandGroup
import com.mikepenz.uisdk.components.select.MultiSelect
import com.mikepenz.uisdk.components.tree.MultiTree
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The marks of the data hold for rows a lazy list or tree does not show: here all the marked ones are off screen or in a
 * closed popup or branch.
 */
abstract class LazyRowMarksTest(private val via: Via) {
    private fun options(marked: ListOption<String>.() -> ListOption<String>) =
        List(40) { ListOption("o$it", "Option $it").let { o -> if (it == 30) o.marked() else o } }

    private fun select(
        items: List<com.mikepenz.uisdk.core.list.ListEntry<String>>,
        asked: MutableList<AgentStep>,
        chosen: () -> Set<String>,
        choose: (Set<String>) -> Unit,
        block: suspend AgentHarness.() -> Unit,
    ): TestResult {
        val policy = AgentPolicy(actions = setOf("select.setValue", "select.clear", "select.setOpen"), allow = { asked += it; true })
        return agentTest(via, policy, content = {
            MultiSelect(items = items, value = chosen(), onValueChange = { next, _ -> choose(next) }) {
                SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel("Many")) { BasicText("many") }
                SelectContent {
                    SelectList(Modifier.height(100.dp).width(150.dp)) { o ->
                        SelectItem(o.value, Modifier.size(100.dp, 20.dp)) { BasicText(o.label, Modifier.named(via, o.label)) }
                    }
                }
            }
        }, block = block)
    }

    @Test
    fun anOffScreenHiddenOptionStaysAndTheRestIsCleared(): TestResult {
        var value by mutableStateOf(setOf("o1", "o30", "o35"))
        return select(options { copy(agentHidden = true) }, mutableListOf(), { value }, { value = it }) {
            ok(runStep("Many", "setOpen", "true"))
            assertFalse("Option 30" in query("""{"text":"Option 3"}"""))
            ok(runStep("Many", "clear"))
            assertEquals(setOf("o30"), value)
        }
    }

    @Test
    fun anOffScreenConfirmOptionIsAskedAbout(): TestResult {
        var value by mutableStateOf(setOf("o1", "o30", "o35"))
        val asked = mutableListOf<AgentStep>()
        return select(options { copy(agentConfirm = "Careful") }, asked, { value }, { value = it }) {
            for (open in listOf(false, true)) {
                if (open) ok(runStep("Many", "setOpen", "true"))
                test.runOnUiThread { value = setOf("o1", "o30", "o35") }
                test.waitForIdle()
                asked.clear()
                ok(runStep("Many", "clear"))
                assertEquals(emptySet(), value)
                assertEquals(listOf("Careful"), asked.map { it.confirm })
            }
        }
    }

    @Test
    fun anOffScreenSecretOptionIsRedacted(): TestResult {
        var value by mutableStateOf(setOf("o1"))
        return select(options { copy(agentSecret = true) }, mutableListOf(), { value }, { value = it }) {
            for (open in listOf(false, true)) {
                // A component with a secret option offers no named actions, `setOpen` included.
                if (open) ok(click("Many"))
                test.runOnUiThread { value = setOf("o1") }
                test.waitForIdle()
                assertFalse("Option 30" in snapshot() + query("""{"kind":"option"}""") + query("""{"text":"Option 3"}"""))
                refusedStep(runStep("Many", "clear"), "")
                assertEquals(setOf("o1"), value)
                test.runOnUiThread { value = setOf("o30") }
                test.waitForIdle()
                val told = snapshot() + query("""{"kind":"option"}""")
                assertFalse("Option 30" in told, told)
                assertTrue("[redacted]" in told, told)
            }
        }
    }

    @Test
    fun aChangeReportAndASetKeepASecretOptionRedacted(): TestResult {
        var value by mutableStateOf(setOf("o1"))
        return agentTest(via, content = {
            Column {
                Button(onClick = { value = setOf("o30") }, modifier = Modifier.agentLabel("Restore")) { BasicText("Restore") }
                MultiSelect(items = options { copy(agentSecret = true) }, value = value, onValueChange = { next, _ -> value = next }) {
                    SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel("Many")) { SelectValue() }
                    SelectContent {
                        SelectList(Modifier.height(100.dp).width(150.dp)) { o -> SelectItem(o.value) { SelectItemText() } }
                    }
                }
            }
        }) {
            // Neither its words nor a part of them name it.
            refusedStep(runStep("Many", "setValue", "Option 30"), "")
            val byName = act(set("Many", "[\"Option 30\"]"))
            assertTrue(byName.isError, byName.text)
            assertFalse("o30" in value, "$value")
            val reply = ok(click("Restore"))
            assertEquals(setOf("o30"), value)
            val told = reply + snapshot()
            assertFalse("Option 30" in told, told)
        }
    }

    @Test
    fun aGroupsMarksCoverItsOptions(): TestResult {
        var value by mutableStateOf(setOf("g1"))
        val items = List(30) { ListOption("o$it", "Option $it") } +
            ListGroup("Vault", listOf(ListOption("g1", "Key")), agentSecret = true, agentConfirm = "Careful")
        val asked = mutableListOf<AgentStep>()
        return select(items, asked, { value }, { value = it }) {
            val told = snapshot() + query("""{"kind":"option"}""")
            assertFalse("Key" in told, told)
            refusedStep(runStep("Many", "clear"), "")
            assertEquals(setOf("g1"), value)
        }
    }

    private val tree = List(40) { TreeItemData("t$it", "Row $it", agentHidden = it == 30, agentConfirm = "Careful".takeIf { _ -> it == 35 }) } +
        TreeItemData("src", "Sources", listOf(TreeItemData("key", "Key")), agentConfirm = "Branch")

    @Test
    fun aLazyTreeDecidesFromItsData(): TestResult {
        var checked by mutableStateOf(setOf("t0", "t30", "t35", "key"))
        var selected by mutableStateOf(setOf("t0", "t30", "t39"))
        var expanded by mutableStateOf(setOf("src"))
        val asked = mutableListOf<AgentStep>()
        val policy = AgentPolicy(
            actions = setOf("tree.setChecked", "tree.setValue", "tree.collapseAll", "tree.expandAll"),
            allow = { asked += it; true },
        )
        return agentTest(via, policy, content = {
            MultiTree(
                tree,
                Modifier.agentLabel("Files"),
                checkable = true,
                value = selected,
                onValueChange = { next, _ -> selected = next },
                checked = checked,
                onCheckedChange = { next, _ -> checked = next },
                expanded = expanded,
                onExpandedChange = { next, _ -> expanded = next },
            ) {
                TreeItems(Modifier.height(100.dp)) { row ->
                    TreeItemCheckbox(Modifier.size(16.dp).named(via, "check ${row.value}")) {}
                    TreeItemLabel(Modifier.named(via, row.label)) { BasicText(row.label) }
                }
            }
        }) {
            // Every row but the hidden one, and the confirm rows it changes are asked about.
            ok(runStep("Files", "setChecked"))
            assertEquals(setOf("t30"), checked)
            assertTrue(asked.single().confirm.orEmpty().let { "Careful" in it && "Branch" in it }, "$asked")
            ok(runStep("Files", "setValue", "Row 1"))
            assertEquals(setOf("t1", "t30"), selected)
            asked.clear()
            ok(runStep("Files", "collapseAll"))
            assertEquals(emptySet(), expanded)
            assertEquals("Branch", asked.single().confirm)
        }
    }

    @Test
    fun aTreeWithASecretRowOffersNoActionsAndRedactsIt(): TestResult {
        var selected by mutableStateOf(setOf("t0"))
        val items = listOf(TreeItemData("v", "Vault", listOf(TreeItemData("key", "Token")), agentSecret = true)) +
            List(20) { TreeItemData("t$it", "Row $it") }
        return agentTest(via, allow("tree.setValue"), content = {
            MultiTree(items, Modifier.agentLabel("Files"), value = selected, onValueChange = { next, _ -> selected = next }) {
                TreeItems(Modifier.height(100.dp)) { row -> TreeItemLabel(Modifier.named(via, row.label)) { BasicText(row.label) } }
            }
        }) {
            val told = snapshot() + query("""{"kind":"option"}""") + query("""{"text":"Vault"}""")
            assertFalse("Vault" in told, told)
            refusedStep(runStep("Files", "setValue"), "")
            assertEquals(setOf("t0"), selected)
        }
    }

    @Test
    fun aCommandsDataMarksAreAskedAbout(): TestResult {
        val asked = mutableListOf<AgentStep>()
        val policy = AgentPolicy(actions = setOf("command.run"), allow = { asked += it; false })
        return agentTest(via, policy, content = {
            Command(
                items = listOf(CommandGroup("Danger", listOf(CommandAction("wipe", "Wipe data")), agentConfirm = "Careful")),
                modifier = Modifier.agentLabel("Palette"),
            ) {
                CommandList { o -> CommandItem(o.value) { BasicText(o.label) } }
            }
        }) {
            refusedStep(runStep("Palette", "run", "wipe"), "not approved")
            assertEquals("Careful", asked.single().confirm)
        }
    }

    @Test
    fun pressingSelectAllAsksWhenAnOptionItChangesIsMarked(): TestResult {
        var value by mutableStateOf(setOf<String>())
        var approve = false
        val asked = mutableListOf<AgentStep>()
        // o1 is on screen, o30 is not.
        var items by mutableStateOf(options { copy(agentConfirm = "Careful") })
        val policy = AgentPolicy(allow = { asked += it; it.confirm == null || approve })
        return agentTest(via, policy, content = {
            MultiSelect(items = items, value = value, onValueChange = { next, _ -> value = next }, defaultOpen = true) {
                SelectContent {
                    SelectSelectAll(Modifier.size(100.dp, 20.dp).agentLabel("All")) { BasicText("All") }
                    SelectList(Modifier.height(100.dp).width(150.dp)) { o ->
                        SelectItem(o.value, Modifier.size(100.dp, 20.dp)) { BasicText(o.label) }
                    }
                }
            }
        }) {
            for (marked in listOf(30, 1)) {
                test.runOnUiThread {
                    items = List(40) { ListOption("o$it", "Option $it", agentConfirm = "Careful".takeIf { _ -> it == marked }) }
                    value = emptySet()
                }
                test.waitForIdle()
                approve = false
                refusedStep(click("All"), "Careful")
                assertEquals(emptySet(), value)
                approve = true
                ok(click("All"))
                assertEquals(40, value.size)
                // Unchoosing all of them changes it too.
                approve = false
                refusedStep(click("All"), "Careful")
                assertEquals(40, value.size)
            }
            // Chosen already, so choosing the others does not change it.
            test.runOnUiThread { value = setOf("o1") }
            test.waitForIdle()
            asked.clear()
            ok(click("All"))
            assertEquals(emptyList(), asked.mapNotNull { it.confirm })
        }
    }

    @Test
    fun togglingAParentRowAsksWhenARowUnderItIsMarked(): TestResult {
        var checked by mutableStateOf(setOf<String>())
        var expanded by mutableStateOf(setOf<String>())
        var approve = false
        val asked = mutableListOf<AgentStep>()
        val items = listOf(TreeItemData("src", "Sources", listOf(TreeItemData("key", "Key", agentConfirm = "Careful"))))
        val policy = AgentPolicy(actions = setOf("tree.setChecked"), allow = { asked += it; it.confirm == null || approve })
        val toggle = """{"on":"Sources","do":"toggle"}"""
        return agentTest(via, policy, content = {
            MultiTree(
                items,
                Modifier.agentLabel("Files"),
                checkable = true,
                checked = checked,
                onCheckedChange = { next, _ -> checked = next },
                expanded = expanded,
                onExpandedChange = { next, _ -> expanded = next },
            ) {
                TreeItems(Modifier.height(100.dp)) { row ->
                    TreeItemLabel(Modifier.size(100.dp, 20.dp)) {
                        TreeItemCheckbox(Modifier.size(16.dp)) {}
                        BasicText(row.label)
                    }
                }
            }
        }) {
            // The marked row in a closed branch, then on screen.
            for (open in listOf(emptySet(), setOf("src"))) {
                test.runOnUiThread {
                    expanded = open
                    checked = emptySet()
                }
                test.waitForIdle()
                approve = false
                asked.clear()
                refusedStep(toggle, "Careful")
                refusedStep(runStep("Files", "setChecked", "Sources"), "Careful")
                assertEquals(emptySet(), checked)
                assertEquals(listOf<String?>("Careful", "Careful"), asked.map { it.confirm })
                approve = true
                ok(toggle)
                assertTrue("key" in checked, "$checked")
                // Selecting the row changes no box.
                asked.clear()
                ok(click("Sources"))
                assertEquals(emptyList(), asked.mapNotNull { it.confirm })
            }
        }
    }

    @Test
    fun pressingAComboboxSelectAllAsksForAMarkedOptionOffScreen(): TestResult {
        var value by mutableStateOf(setOf<String>())
        return agentTest(via, AgentPolicy(allow = { it.confirm == null }), content = {
            MultiCombobox(items = options { copy(agentConfirm = "Careful") }, value = value, onValueChange = { next, _ -> value = next }, defaultOpen = true) {
                ComboboxInput(Modifier.size(150.dp, 20.dp))
                ComboboxContent {
                    ComboboxSelectAll(Modifier.size(100.dp, 20.dp).agentLabel("All")) { BasicText("All") }
                    ComboboxList(Modifier.height(100.dp).width(150.dp)) { o ->
                        ComboboxItem(o.value, Modifier.size(100.dp, 20.dp)) { BasicText(o.label) }
                    }
                }
            }
        }) {
            refusedStep(click("All"), "Careful")
            assertEquals(emptySet(), value)
        }
    }

    private fun allow(vararg actions: String) = AgentPolicy(actions = actions.toSet())
}

class SemanticsLazyRowMarksTest : LazyRowMarksTest(Via.Semantics)

class RegistryLazyRowMarksTest : LazyRowMarksTest(Via.Registry)
