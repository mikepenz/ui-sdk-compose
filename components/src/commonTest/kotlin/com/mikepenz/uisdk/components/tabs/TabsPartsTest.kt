package com.mikepenz.uisdk.components.tabs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TabsPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<String?, TabsReason>>()
    private var held: TabsApi<String>? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) { assertReplaceable("tabs", "tabs-list", "tabs-tab", "tabs-tab-icon", "tabs-indicator", "tabs-panel") }
    }

    @Test
    fun ownTabsJoinTheSameTabs() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        onAllNodes(hasSlot("tabs-tab")).onLast().performMouseInput { click() }
        onAllNodes(hasSlot("tabs-tab")).onLast().focus()
        press(Key.DirectionLeft)
        assertEquals(listOf<Pair<String?, TabsReason>>(
            "b" to TabsReason.ItemPress,
            "a" to TabsReason.ListNavigation,
        ), heard)
        runOnIdle { val _ = held?.setValue("b") }
        assertEquals("b" to TabsReason.Imperative, heard.last())
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Tabs<String>(
            modifier = parts.modifier("tabs"),
            onValueChange = { value, details -> heard += value to details.reason },
            render = parts.render("tabs") { modifier, _, content -> Column(modifier) { content() } },
        ) {
            held = api
            TabsList(
                parts.modifier("tabs-list"),
                render = parts.render("tabs-list") { modifier, _, content -> Row(modifier) { content() } },
            ) {
                for (value in listOf("a", "b")) {
                    TabsTab(value, parts.modifier("tabs-tab").size(30.dp), render = parts.render("tabs-tab")) {
                        TabsTabIcon(parts.modifier("tabs-tab-icon"), render = parts.render("tabs-tab-icon")) {
                            BasicText(api.value.orEmpty())
                        }
                    }
                }
                TabsIndicator(parts.modifier("tabs-indicator"), render = parts.render("tabs-indicator")) { BasicText("_") }
            }
            TabsPanel("a", parts.modifier("tabs-panel"), render = parts.render("tabs-panel")) { BasicText("A") }
        }
    }
}
