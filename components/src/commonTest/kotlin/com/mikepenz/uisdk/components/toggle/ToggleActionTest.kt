package com.mikepenz.uisdk.components.toggle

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
import com.mikepenz.uisdk.components.toggle.MultiToggleGroup
import com.mikepenz.uisdk.components.toggle.ToggleGroupReason
import com.mikepenz.uisdk.components.toggle.ToggleGroupScope
import com.mikepenz.uisdk.components.toggle.ToggleGroupState
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class ToggleActionTest {
    private var pressed = false
    private var chosen = emptySet<String>()
    private val changes = mutableListOf<Pair<ToggleReason, ChangeSource>>()
    private val groupChanges = mutableListOf<Pair<ToggleGroupReason, ChangeSource>>()
    private val items = mutableListOf<Pair<String, Boolean>>()

    @Composable
    private fun One(disabled: Boolean = false, controlled: Boolean = false, cancel: Boolean = false) {
        var value by remember { mutableStateOf(false) }
        Toggle(
            Modifier.size(10.dp),
            pressed = if (controlled) value else null,
            onPressedChange = { next, details ->
                changes += details.reason to details.source
                if (cancel) {
                    details.cancel()
                } else {
                    pressed = next
                    value = next
                }
            },
            disabled = disabled,
        ) { BasicText("Mute") }
    }

    /** `italic` is disabled. */
    @Composable
    private fun Styles(
        multiple: Boolean = false,
        deselectable: Boolean = true,
        disabled: Boolean = false,
        cancel: Boolean = false,
        cancelItem: String? = null,
        start: Set<String> = emptySet(),
    ) {
        val changed: (Set<String>, ChangeDetails<ToggleGroupReason>) -> Unit = { next, details ->
            groupChanges += details.reason to details.source
            if (cancel) details.cancel() else chosen = next
        }
        val items: @Composable ToggleGroupScope<String>.(ToggleGroupState<String>) -> Unit = {
            listOf("bold", "italic", "under").forEach { v ->
                Toggle(
                    v,
                    Modifier.testTag(v).size(10.dp),
                    disabled = v == "italic",
                    onPressedChange = { next, details ->
                        items += v to next
                        if (v == cancelItem) details.cancel()
                    },
                ) { BasicText(v) }
            }
        }
        if (multiple) {
            MultiToggleGroup(defaultValue = start, onValueChange = changed, disabled = disabled, content = items)
        } else {
            ToggleGroup(defaultValue = start.firstOrNull(), onValueChange = { v, d -> changed(setOfNotNull(v), d) }, deselectable = deselectable, disabled = disabled, content = items)
        }
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { One() }
        assertEquals(listOf("setPressed(pressed)"), actionRow("toggle"))
    }

    @Test
    fun theGroupDeclaresItsRow() = runComposeUiTest {
        setContent { Styles() }
        assertEquals(listOf("setValue(item*...)", "toggle(item*)"), actionRow("toggle-group"))
    }

    @Test
    fun aToggleIsPressedAsTheAgent() = runComposeUiTest {
        setContent { One() }
        assertNull(runAction("toggle", "setPressed", "true"))
        assertEquals(true, pressed)
        assertEquals(listOf(ToggleReason.Imperative to ChangeSource.Agent), changes)
    }

    private fun refused(why: String, content: @Composable ToggleActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("toggle", "setPressed", "true"))
        assertEquals(false, pressed)
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { One(disabled = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { One(cancel = true) }

    @Test
    fun aControlledCancelRefuses() = refused("the change was refused") { One(cancel = true, controlled = true) }

    @Test
    fun onePressedItemAtATime() = runComposeUiTest {
        setContent { Styles() }
        assertNull(runAction("toggle-group", "toggle", "bold"))
        assertNull(runAction("toggle-group", "setValue", "under"))
        assertEquals(setOf("under"), chosen)
        assertNull(runAction(hasTestTag("bold"), "setPressed", "true"))
        assertEquals(setOf("bold"), chosen)
        assertEquals(List(3) { ToggleGroupReason.Imperative to ChangeSource.Agent }, groupChanges)
        assertEquals(listOf("bold" to true, "under" to true, "bold" to true), items)
        assertEquals("it takes one option", runAction("toggle-group", "setValue", "bold", "under"))
        assertEquals("an option it names is disabled", runAction("toggle-group", "toggle", "italic"))
        assertEquals("it has no such option", runAction("toggle-group", "toggle", "strike"))
        assertEquals("it is disabled", runAction(hasTestTag("italic"), "setPressed", "true"))
    }

    @Test
    fun theOnlyPressedItemStaysWhereItCannotBeReleased() = runComposeUiTest {
        setContent { Styles(deselectable = false, start = setOf("bold")) }
        assertEquals("that is not possible now", runAction("toggle-group", "toggle", "bold"))
        assertEquals("that is not possible now", runAction("toggle-group", "setValue"))
        assertEquals("that is not possible now", runAction(hasTestTag("bold"), "setPressed", "false"))
        assertEquals(emptyList(), groupChanges)
    }

    @Test
    fun aDisabledItemStaysPressed() = runComposeUiTest {
        setContent { Styles(multiple = true, start = setOf("italic")) }
        assertNull(runAction("toggle-group", "setValue", "bold", "under"))
        assertEquals(setOf("bold", "italic", "under"), chosen)
        assertNull(runAction("toggle-group", "setValue"))
        assertEquals(setOf("italic"), chosen)
    }

    private fun groupRefused(why: String, content: @Composable ToggleActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("toggle-group", "toggle", "bold"))
        assertEquals(why, runAction("toggle-group", "setValue", "bold"))
        assertEquals(emptySet(), chosen)
    }

    @Test
    fun aDisabledGroupRefuses() = groupRefused("it is disabled") { Styles(disabled = true) }

    @Test
    fun aCanceledGroupChangeRefuses() = groupRefused("the change was refused") { Styles(cancel = true) }

    @Test
    fun anItemThatCancelsRefusesTheChange() = groupRefused("the change was refused") { Styles(cancelItem = "bold") }

    @Test
    fun aGroupInAToolbarNamesOnlyItsOwnItems() = runComposeUiTest {
        setContent {
            Toolbar {
                Toggle(Modifier.size(10.dp)) { BasicText("Alone") }
                Styles()
                ToggleGroup<String> { Toggle("left", Modifier.size(10.dp)) { BasicText("left") } }
            }
        }
        val styles = androidx.compose.ui.test.hasAnyDescendant(hasTestTag("bold"))
            .and(com.mikepenz.uisdk.components.controlsupport.hasSlot("toggle-group"))
        assertEquals("it has no such option", runAction(styles, "toggle", "left"))
        assertNull(runAction(styles, "toggle", "bold"))
        assertEquals(setOf("bold"), chosen)
    }
}
