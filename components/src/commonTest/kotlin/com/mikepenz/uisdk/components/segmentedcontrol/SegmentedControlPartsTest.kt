package com.mikepenz.uisdk.components.segmentedcontrol

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SegmentedControlPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<String?, SegmentedControlReason>>()
    private var held: SegmentedControlApi<String>? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) { assertReplaceable("segmented-control", "segmented-control-item", "segmented-control-indicator") }
    }

    @Test
    fun ownSegmentsJoinTheSameControl() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        onAllNodes(hasSlot("segmented-control-item")).onLast().performMouseInput { click() }
        onAllNodes(hasSlot("segmented-control-item")).onLast().focus()
        press(Key.DirectionLeft)
        assertEquals(listOf<Pair<String?, SegmentedControlReason>>(
            "b" to SegmentedControlReason.ItemPress,
            "a" to SegmentedControlReason.ListNavigation,
        ), heard)
        runOnIdle { val _ = held?.setValue("b") }
        assertEquals("b" to SegmentedControlReason.Imperative, heard.last())
    }

    @Test
    fun theIndicatorCoversTheItemInAnElementThatPads() = indicatorCoversTheItem(LayoutDirection.Ltr)

    @Test
    fun theIndicatorCoversTheItemRightToLeft() = indicatorCoversTheItem(LayoutDirection.Rtl)

    private fun indicatorCoversTheItem(direction: LayoutDirection) = runComposeUiTest {
        val padded: PartRender<SegmentedControlState<String>> = { modifier, _, content ->
            Box(modifier) { Box(Modifier.padding(7.dp)) { content() } }
        }
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                SegmentedControl<String>(defaultValue = "b", render = padded) {
                    SegmentedControlIndicator { Box(Modifier.fillMaxSize()) }
                    Row {
                        SegmentedControlItem("a") { Box(Modifier.size(40.dp, 20.dp)) }
                        SegmentedControlItem("b") { Box(Modifier.size(60.dp, 20.dp)) }
                    }
                }
            }
        }
        waitForIdle()
        val item = onAllNodes(hasSlot("segmented-control-item")).onLast().fetchSemanticsNode()
        val indicator = onNode(hasSlot("segmented-control-indicator")).fetchSemanticsNode()
        assertEquals(item.boundsInRoot, indicator.boundsInRoot)
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        SegmentedControl<String>(
            modifier = parts.modifier("segmented-control"),
            defaultValue = "a",
            onValueChange = { value, details -> heard += value to details.reason },
            render = parts.render("segmented-control") { modifier, _, content -> Row(modifier) { content() } },
        ) {
            held = api
            SegmentedControlIndicator(parts.modifier("segmented-control-indicator"), render = parts.render("segmented-control-indicator")) {
                BasicText("_")
            }
            for (value in listOf("a", "b")) {
                SegmentedControlItem(value, parts.modifier("segmented-control-item").size(30.dp), render = parts.render("segmented-control-item")) {
                    BasicText(api.value.orEmpty())
                }
            }
        }
    }
}
