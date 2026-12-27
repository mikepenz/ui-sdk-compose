package com.mikepenz.uisdk.components.toggle

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TogglePartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<Boolean, ToggleReason>>()
    private val groupHeard = mutableListOf<Pair<Set<String>, ToggleGroupReason>>()
    private var held: ToggleApi? = null
    private var groupApi: ToggleGroupApi<String>? = null

    @Test
    fun aToggleTakesElementsOfTheApp() = runComposeUiTest {
        setContent { Alone() }
        with(parts) { assertReplaceable("toggle", "toggle-icon") }
    }

    @Test
    fun aGroupTakesElementsOfTheApp() = runComposeUiTest {
        setContent { Grouped() }
        with(parts) { assertReplaceable("toggle-group", "toggle") }
    }

    @Test
    fun anOwnToggleIsTheSameToggle() = runComposeUiTest {
        parts.own = true
        setContent { Alone() }
        slot("toggle").performMouseInput { click() }
        slot("toggle").focus()
        press(Key.Enter)
        assertEquals(listOf(true to ToggleReason.Press, false to ToggleReason.Press), heard)
        runOnIdle { val _ = held?.setPressed(true) }
        assertEquals(true to ToggleReason.Imperative, heard.last())
    }

    @Test
    fun ownTogglesJoinTheGroupAndTheirApiPressesInIt() = runComposeUiTest {
        parts.own = true
        setContent { Grouped() }
        onAllNodes(hasSlot("toggle")).onFirst().performMouseInput { click() }
        assertEquals(listOf(setOf("a") to ToggleGroupReason.ItemPress), groupHeard)
        val first = checkNotNull(held)
        runOnIdle {
            assertEquals(true, first.isPressed)
            assertEquals(true, first.toggle())
        }
        assertEquals(emptySet<String>() to ToggleGroupReason.Imperative, groupHeard.last())
        assertEquals(listOf(true to ToggleReason.Press, false to ToggleReason.Imperative), heard)
        runOnIdle { val _ = groupApi?.toggle("b") }
        assertEquals(setOf("b") to ToggleGroupReason.Imperative, groupHeard.last())
    }

    @androidx.compose.runtime.Composable
    private fun Alone() {
        Toggle(
            modifier = parts.modifier("toggle"),
            onPressedChange = { pressed, details -> heard += pressed to details.reason },
            render = parts.render("toggle"),
        ) {
            held = api
            ToggleIcon(parts.modifier("toggle-icon"), render = parts.render("toggle-icon")) { BasicText("i") }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Grouped() {
        ToggleGroup<String>(
            modifier = parts.modifier("toggle-group"),
            onValueChange = { value, details -> groupHeard += setOfNotNull(value) to details.reason },
            render = parts.render("toggle-group") { modifier, _, content -> Row(modifier) { content() } },
        ) {
            groupApi = api
            for (value in listOf("a", "b")) {
                Toggle(
                    value,
                    parts.modifier("toggle").size(30.dp),
                    onPressedChange = { pressed, details -> if (value == "a") heard += pressed to details.reason },
                    render = parts.render("toggle"),
                ) {
                    if (value == "a") held = api
                    BasicText(value)
                }
            }
        }
    }
}
