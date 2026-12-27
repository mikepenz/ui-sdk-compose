package com.mikepenz.uisdk.components.waterfall

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class WaterfallPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<String?, WaterfallValueReason>>()
    private var held: WaterfallApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) {
            assertReplaceable(
                "waterfall", "waterfall-header-row", "waterfall-column-header", "waterfall-axis", "waterfall-tick", "waterfall-mark",
                "waterfall-row", "waterfall-row-header", "waterfall-indicator", "waterfall-cell", "waterfall-bar",
            )
        }
    }

    @Test
    fun ownPartsAreTheSameWaterfall() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        onNodeWithText("+load").performMouseInput { click() }
        onNodeWithText("dns").performMouseInput { click() }
        press(Key.DirectionUp)
        press(Key.Enter)
        assertEquals(setOf("load"), held?.expanded)
        assertEquals(
            listOf<Pair<String?, WaterfallValueReason>>(
                "dns" to WaterfallValueReason.ItemPress,
                "load" to WaterfallValueReason.ItemPress,
            ),
            heard,
        )
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Waterfall(
            items = listOf(WaterfallItem("load", "load", 0.0, 100.0, children = listOf(WaterfallItem("dns", "dns", 0.0, 50.0)))),
            modifier = parts.modifier("waterfall").width(300.dp),
            onValueChange = { value, details -> heard += value to details.reason },
            cells = 2,
            render = parts.render("waterfall") { modifier, _, content -> Column(modifier) { content() } },
        ) {
            held = api
            WaterfallHeaderRow(
                parts.modifier("waterfall-header-row"),
                render = parts.render("waterfall-header-row") { modifier, _, content -> Row(modifier) { content() } },
            ) {
                WaterfallColumnHeader(parts.modifier("waterfall-column-header"), render = parts.render("waterfall-column-header")) {
                    BasicText("Name")
                }
                WaterfallAxis(parts.modifier("waterfall-axis"), maxTicks = 2, render = parts.render("waterfall-axis")) { ticks ->
                    Row {
                        for (tick in ticks) {
                            WaterfallTick(modifier = parts.modifier("waterfall-tick"), time = tick.time, render = parts.render("waterfall-tick")) {
                                BasicText(it.label)
                            }
                        }
                        WaterfallMark(modifier = parts.modifier("waterfall-mark"), time = 10.0, render = parts.render("waterfall-mark")) { BasicText("|") }
                    }
                }
            }
            for (row in rows) {
                val value = row.item.value
                WaterfallRow(
                    value,
                    parts.modifier("waterfall-row"),
                    render = parts.render("waterfall-row") { modifier, _, content -> Row(modifier) { content() } },
                ) { state ->
                    WaterfallRowHeader(parts.modifier("waterfall-row-header").width(60.dp), render = parts.render("waterfall-row-header")) {
                        BasicText(value)
                    }
                    if (state.branch) {
                        WaterfallIndicator(parts.modifier("waterfall-indicator"), render = parts.render("waterfall-indicator")) {
                            BasicText("+$value")
                        }
                    }
                    WaterfallCell(parts.modifier("waterfall-cell"), render = parts.render("waterfall-cell")) { BasicText("c") }
                    WaterfallBar(parts.modifier("waterfall-bar").size(100.dp, 20.dp), render = parts.render("waterfall-bar")) {
                        Box(Modifier.size(10.dp))
                    }
                }
            }
        }
    }
}
