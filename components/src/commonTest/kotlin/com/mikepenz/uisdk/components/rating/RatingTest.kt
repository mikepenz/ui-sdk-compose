package com.mikepenz.uisdk.components.rating

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.rating.RatingReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RatingTest {
    private fun ComposeUiTest.star(i: Int): SemanticsNodeInteraction = onAllNodes(hasSlot("rating-item"))[i]

    @androidx.compose.runtime.Composable
    private fun RatingScope.Stars(max: Int = 5, fills: MutableList<List<Double>>? = null) {
        Row {
            repeat(max) { i ->
                RatingItem(i, Modifier.size(20.dp)) { info ->
                    if (fills != null && i == 0) fills += listOf(info.fill)
                    Box(Modifier.size(20.dp))
                }
            }
        }
    }

    @Test
    fun clickingAStarScoresIt() = runComposeUiTest {
        val calls = mutableListOf<Pair<Double?, RatingReason>>()
        setContent { Rating(onValueChange = { v, d -> calls += v to d.reason }) { Stars() } }
        star(2).performMouseInput { click() }
        assertEquals(listOf<Pair<Double?, RatingReason>>(3.0 to RatingReason.ItemPress), calls)
        assertTrue(star(2).prop(SemanticsProperties.Selected) == true)
        assertEquals("3 stars", slot("rating").stateText())
    }

    @Test
    fun arrowKeysCheckAdjacentScoresAndStopAtTheEnds() = runComposeUiTest {
        val values = mutableListOf<Double?>()
        setContent { Rating(defaultValue = 4.0, onValueChange = { v, _ -> values += v }) { Stars() } }
        slot("rating").focus()
        slot("rating").performKeyInput { pressKey(Key.DirectionRight) }
        slot("rating").performKeyInput { pressKey(Key.DirectionRight) }
        slot("rating").performKeyInput { pressKey(Key.DirectionLeft) }
        assertEquals(listOf<Double?>(5.0, 4.0), values)
    }

    @Test
    fun loopWrapsAndEnterIsIgnored() = runComposeUiTest {
        val values = mutableListOf<Double?>()
        setContent { Rating(defaultValue = 5.0, loop = true, onValueChange = { v, d -> values += v; assertEquals(RatingReason.ListNavigation, d.reason) }) { Stars() } }
        slot("rating").focus()
        slot("rating").performKeyInput { pressKey(Key.DirectionRight) }
        slot("rating").performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf<Double?>(1.0), values)
    }

    @Test
    fun spaceChecksTheFocusedScoreAndClearsWhenDeselectable() = runComposeUiTest {
        val values = mutableListOf<Double?>()
        setContent { Rating(deselectable = true, onValueChange = { v, _ -> values += v }) { Stars() } }
        slot("rating").focus()
        slot("rating").performKeyInput { pressKey(Key.Spacebar) }
        slot("rating").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(listOf(1.0, null), values)
    }

    @Test
    fun clickOnTheCheckedStarClearsWhenDeselectable() = runComposeUiTest {
        val values = mutableListOf<Double?>()
        setContent { Rating(defaultValue = 2.0, deselectable = true, onValueChange = { v, _ -> values += v }) { Stars() } }
        star(1).performMouseInput { click() }
        assertEquals(listOf<Double?>(null), values)
    }

    @Test
    fun halfStarsPickTheHalfByPointerPosition() = runComposeUiTest {
        val values = mutableListOf<Double?>()
        setContent { Rating(step = 0.5, onValueChange = { v, _ -> values += v }) { Stars() } }
        star(1).performMouseInput { moveTo(Offset(3f, 10f)); press(); release() }
        star(1).performMouseInput { moveTo(Offset(17f, 10f)); press(); release() }
        assertEquals(listOf<Double?>(1.5, 2.0), values)
    }

    @Test
    fun hoverPreviewHighlightsAndLeaveRestores() = runComposeUiTest {
        val seen = mutableListOf<Pair<Double?, Double?>>()
        setContent {
            Rating(defaultValue = 1.0) { info ->
                seen += info.value to info.highlighted
                Stars()
            }
        }
        star(3).performMouseInput { moveTo(Offset(10f, 10f)) }
        waitForIdle()
        assertEquals(1.0 to 4.0, seen.last())
        star(3).performMouseInput { exit(Offset(100f, 100f)) }
        waitForIdle()
        assertEquals(1.0 to null, seen.last())
    }

    @Test
    fun previewOnHoverFalseKeepsTheScore() = runComposeUiTest {
        val seen = mutableListOf<Double?>()
        setContent {
            Rating(defaultValue = 1.0, previewOnHover = false) { info ->
                seen += info.highlighted
                Stars()
            }
        }
        star(3).performMouseInput { moveTo(Offset(10f, 10f)) }
        waitForIdle()
        assertTrue(seen.all { it == null })
    }

    @Test
    fun itemFillReflectsTheScore() = runComposeUiTest {
        val fills = mutableListOf<List<Double>>()
        setContent { Rating(defaultValue = 0.5, step = 0.5) { Stars(fills = fills) } }
        assertEquals(0.5, fills.last().single())
    }

    @Test
    fun controlledFollowsTheParent() = runComposeUiTest {
        var value by mutableStateOf<Double?>(2.0)
        var accept = false
        setContent { Rating(value = Controlled(value), onValueChange = { v, _ -> if (accept) value = v }) { Stars() } }
        star(4).performMouseInput { click() }
        waitForIdle()
        assertEquals("2 stars", slot("rating").stateText())
        accept = true
        star(4).performMouseInput { click() }
        waitForIdle()
        assertEquals("5 stars", slot("rating").stateText())
        value = null
        waitForIdle()
        assertNull(slot("rating").stateText())
    }

    @Test
    fun disabledAndReadOnlyBlockChanges() = runComposeUiTest {
        var count = 0
        setContent {
            Column2 {
                Rating(disabled = true, onValueChange = { _, _ -> count++ }) { Stars() }
                Rating(readOnly = true, defaultValue = 3.5, step = 0.5, onValueChange = { _, _ -> count++ }) { Stars() }
            }
        }
        onAllNodes(hasSlot("rating-item"))[0].performMouseInput { click() }
        onAllNodes(hasSlot("rating"))[1].performMouseInput { click() }
        assertEquals(0, count)
        val readOnly = onAllNodes(hasSlot("rating"))[1]
        assertEquals(Role.Image, readOnly.prop(SemanticsProperties.Role))
        assertEquals(listOf("3.5 stars"), readOnly.prop(SemanticsProperties.ContentDescription))
        assertFalse(onAllNodes(hasSlot("rating"))[0].hasFocus())
    }

    @Test
    fun customValueLabelNamesTheScore() = runComposeUiTest {
        var unit by mutableStateOf("out of")
        setContent {
            val of = unit
            Rating(defaultValue = 4.0, getValueLabel = { v, m -> "${v.toInt()} $of $m" }) { Stars() }
        }
        assertEquals("4 out of 5", slot("rating").stateText())
        val stars = onAllNodes(hasSlot("rating-item"))
        assertEquals(listOf("1 out of 5"), stars[0].prop(SemanticsProperties.ContentDescription))
        unit = "of"
        waitForIdle()
        assertEquals("4 of 5", slot("rating").stateText())
        assertEquals(listOf("5 of 5"), stars[4].prop(SemanticsProperties.ContentDescription))
    }

    @Test
    fun controllerSetsScoresWithImperativeReason() = runComposeUiTest {
        val reasons = mutableListOf<RatingReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<RatingApi>>()
        setContent {
            val c = rememberRatingController()
            apis += c
            Rating(controller = c, onValueChange = { _, d -> reasons += d.reason }) { Stars() }
        }
        waitForIdle()
        assertTrue(apis.last().call { it.setValue(3.0) } == true)
        assertFalse(apis.last().call { it.setValue(3.3) } == true)
        waitForIdle()
        assertEquals(listOf(RatingReason.Imperative), reasons)
        assertEquals(3.0, apis.last().call { it.value })
        assertEquals("3 stars", slot("rating").stateText())
    }

    @androidx.compose.runtime.Composable
    private fun Column2(content: @androidx.compose.runtime.Composable () -> Unit) {
        androidx.compose.foundation.layout.Column { content() }
    }
}
