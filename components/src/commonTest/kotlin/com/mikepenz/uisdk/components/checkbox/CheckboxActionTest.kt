package com.mikepenz.uisdk.components.checkbox

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.number.CheckedState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class CheckboxActionTest {
    private var checked = CheckedState.Unchecked
    private var chosen = emptySet<String>()
    private val changes = mutableListOf<Pair<CheckboxReason, ChangeSource>>()
    private val groupChanges = mutableListOf<Pair<CheckboxGroupReason, ChangeSource>>()
    private val items = mutableListOf<Pair<String, CheckedState>>()

    @Composable
    private fun One(disabled: Boolean = false, readOnly: Boolean = false, controlled: Boolean = false, cancel: Boolean = false) {
        var value by remember { mutableStateOf(CheckedState.Unchecked) }
        Checkbox(
            Modifier.size(10.dp),
            checked = if (controlled) value else null,
            onCheckedChange = { next, details ->
                changes += details.reason to details.source
                if (cancel) {
                    details.cancel()
                } else {
                    checked = next
                    value = next
                }
            },
            disabled = disabled,
            readOnly = readOnly,
        ) { BasicText("One") }
    }

    /** `pear` is disabled and checked, `plum` read-only. */
    @Composable
    private fun Fruit(disabled: Boolean = false, readOnly: Boolean = false, cancel: Boolean = false, cancelItem: String? = null) {
        CheckboxGroup(
            defaultValue = setOf("pear"),
            onValueChange = { next, details ->
                groupChanges += details.reason to details.source
                if (cancel) details.cancel() else chosen = next
            },
            disabled = disabled,
            readOnly = readOnly,
        ) {
            Column {
                Checkbox(Modifier.testTag("all").size(10.dp), parent = true) { BasicText("All") }
                listOf("apple", "pear", "plum", "fig").forEach { fruit ->
                    Checkbox(
                        Modifier.testTag(fruit).size(10.dp),
                        value = fruit,
                        disabled = fruit == "pear",
                        readOnly = fruit == "plum",
                        onCheckedChange = { next, details ->
                            items += fruit to next
                            if (fruit == cancelItem) details.cancel()
                        },
                    ) { BasicText(fruit) }
                }
            }
        }
    }

    @Test
    fun declaresItsRowsOfTheTable() = runComposeUiTest {
        setContent { One() }
        assertEquals(listOf("setChecked(checked)"), actionRow("checkbox"))
    }

    @Test
    fun theGroupDeclaresItsRow() = runComposeUiTest {
        setContent { Fruit() }
        assertEquals(listOf("setValue(item*...)", "setAll(checked)"), actionRow("checkbox-group"))
    }

    @Test
    fun aCheckboxIsSetAsTheAgent() = runComposeUiTest {
        setContent { One() }
        assertNull(runAction("checkbox", "setChecked", "true"))
        assertEquals(CheckedState.Checked, checked)
        assertEquals(listOf(CheckboxReason.Imperative to ChangeSource.Agent), changes)
    }

    private fun refused(why: String, content: @Composable CheckboxActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("checkbox", "setChecked", "true"))
        assertEquals(CheckedState.Unchecked, checked)
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { One(disabled = true) }

    @Test
    fun aReadOnlyOneRefuses() = refused("it is read-only") { One(readOnly = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { One(cancel = true) }

    @Test
    fun aControlledCancelRefuses() = refused("the change was refused") { One(cancel = true, controlled = true) }

    @Test
    fun setValueLeavesWhatNoPersonCanChange() = runComposeUiTest {
        setContent { Fruit() }
        assertNull(runAction("checkbox-group", "setValue", "apple", "fig"))
        assertEquals(setOf("apple", "pear", "fig"), chosen)
        assertNull(runAction("checkbox-group", "setValue"))
        assertEquals(setOf("pear"), chosen)
        assertEquals(List(2) { CheckboxGroupReason.Imperative to ChangeSource.Agent }, groupChanges)
        assertEquals("an option it names is disabled", runAction("checkbox-group", "setValue", "pear"))
        assertEquals("an option it names is disabled", runAction("checkbox-group", "setValue", "plum"))
        assertEquals("it has no such option", runAction("checkbox-group", "setValue", "kiwi"))
        assertEquals(2, groupChanges.size)
    }

    @Test
    fun setAllAndTheCheckboxesOfAGroup() = runComposeUiTest {
        setContent { Fruit() }
        assertNull(runAction("checkbox-group", "setAll", "true"))
        assertEquals(setOf("apple", "pear", "fig"), chosen)
        assertNull(runAction("checkbox-group", "setAll", "false"))
        assertEquals(setOf("pear"), chosen, "the disabled one stays")
        assertNull(runAction(hasTestTag("apple"), "setChecked", "true"))
        assertEquals(setOf("apple", "pear"), chosen)
        assertEquals("apple" to CheckedState.Checked, items.last())
        assertNull(runAction(hasTestTag("all"), "setChecked", "true"))
        assertEquals(setOf("apple", "pear", "fig"), chosen)
        assertEquals("it is disabled", runAction(hasTestTag("pear"), "setChecked", "false"))
        assertEquals("it is read-only", runAction(hasTestTag("plum"), "setChecked", "true"))
    }

    private fun groupRefused(why: String, content: @Composable CheckboxActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("checkbox-group", "setValue", "apple"))
        assertEquals(why, runAction("checkbox-group", "setAll", "true"))
        assertEquals(emptySet(), chosen)
    }

    @Test
    fun aDisabledGroupRefuses() = groupRefused("it is disabled") { Fruit(disabled = true) }

    @Test
    fun aReadOnlyGroupRefuses() = groupRefused("it is read-only") { Fruit(readOnly = true) }

    @Test
    fun aCanceledGroupChangeRefuses() = groupRefused("the change was refused") { Fruit(cancel = true) }

    @Test
    fun aCheckboxThatCancelsRefusesTheWholeChange() = runComposeUiTest {
        setContent { Fruit(cancelItem = "fig") }
        assertEquals("the change was refused", runAction("checkbox-group", "setAll", "true"))
        assertEquals(emptyList(), groupChanges)
    }
}
