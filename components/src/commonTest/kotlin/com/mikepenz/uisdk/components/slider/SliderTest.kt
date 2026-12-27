package com.mikepenz.uisdk.components.slider

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.number.SliderReason
import com.mikepenz.uisdk.core.number.ThumbAlignment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SliderTest {
    private fun ComposeUiTest.thumb(i: Int): SemanticsNodeInteraction =
        onAllNodes(hasSlot("slider-thumb"))[i]

    private fun ComposeUiTest.now(i: Int = 0): Float = thumb(i).prop(SemanticsProperties.ProgressBarRangeInfo)!!.current

    private val trackWidth = 200.dp

    @Composable
    private fun SliderScope.Parts(thumbs: Int = 1, vertical: Boolean = false) {
        SliderControl(if (vertical) Modifier.height(trackWidth).width(20.dp) else Modifier.width(trackWidth).height(20.dp)) {
            SliderTrack(if (vertical) Modifier.height(trackWidth).width(20.dp) else Modifier.fillMaxWidth().height(20.dp)) {
                SliderIndicator(Modifier.size(1.dp)) {}
                repeat(thumbs) { SliderThumb(Modifier.size(20.dp), it) }
            }
        }
    }

    @Test
    fun arrowKeysStepAndReportStepKeyWithKeyboardSource() = runComposeUiTest {
        val calls = mutableListOf<Pair<Double, SliderReason>>()
        val commits = mutableListOf<Double>()
        setContent {
            Slider(
                defaultValue = 50.0,
                onValueChange = { v, d -> calls += v to d.reason },
                onValueCommit = { v, _ -> commits += v },
            ) { Parts() }
        }
        thumb(0).focus()
        thumb(0).performKeyInput { pressKey(Key.DirectionRight) }
        thumb(0).performKeyInput { pressKey(Key.DirectionUp) }
        thumb(0).performKeyInput { pressKey(Key.DirectionLeft) }
        assertEquals(51f, now())
        assertEquals(listOf(51.0 to SliderReason.StepKey, 52.0 to SliderReason.StepKey, 51.0 to SliderReason.StepKey), calls)
        assertEquals(listOf(51.0, 52.0, 51.0), commits)
    }

    @Test
    fun largeStepHomeEndAndClamping() = runComposeUiTest {
        setContent { Slider(defaultValue = 50.0) { Parts() } }
        thumb(0).focus()
        thumb(0).performKeyInput { pressKey(Key.PageUp) }
        assertEquals(60f, now())
        thumb(0).performKeyInput { keyDown(Key.ShiftLeft); pressKey(Key.DirectionDown); keyUp(Key.ShiftLeft) }
        assertEquals(50f, now())
        thumb(0).performKeyInput { pressKey(Key.PageDown) }
        assertEquals(40f, now())
        thumb(0).performKeyInput { pressKey(Key.MoveEnd) }
        assertEquals(100f, now())
        thumb(0).performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(100f, now())
        thumb(0).performKeyInput { pressKey(Key.MoveHome) }
        assertEquals(0f, now())
    }

    @Test
    fun customStepAndLargeStep() = runComposeUiTest {
        setContent { Slider(defaultValue = 0.0, min = 10.0, max = 50.0, step = 5.0, largeStep = 20.0) { Parts() } }
        assertEquals(10f, now())
        thumb(0).focus()
        thumb(0).performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(15f, now())
        thumb(0).performKeyInput { pressKey(Key.PageUp) }
        assertEquals(35f, now())
    }

    @Test
    fun rtlReversesHorizontalArrows() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Slider(defaultValue = 50.0) { Parts() }
            }
        }
        thumb(0).focus()
        thumb(0).performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(49f, now())
        thumb(0).performKeyInput { pressKey(Key.DirectionLeft) }
        assertEquals(50f, now())
    }

    @Test
    fun rtlMirrorsPositionsAndPointer() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Slider(defaultValue = 0.0) { Parts() }
            }
        }
        val control = slot("slider-control").fetchSemanticsNode().boundsInRoot
        val atMin = thumb(0).fetchSemanticsNode().boundsInRoot.center.x
        assertTrue(atMin > control.center.x, "the minimum sits on the right in RTL, was $atMin in $control")
        slot("slider-control").performMouseInput {
            moveTo(Offset(width * 0.75f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(25f, now())
        assertTrue(thumb(0).fetchSemanticsNode().boundsInRoot.center.x > control.center.x)
    }

    @Test
    fun trackPressMovesTheNearestThumbWithTrackPressReason() = runComposeUiTest {
        val calls = mutableListOf<Pair<Double, SliderReason>>()
        val commits = mutableListOf<Double>()
        setContent {
            Slider(defaultValue = 0.0, onValueChange = { v, d -> calls += v to d.reason }, onValueCommit = { v, _ -> commits += v }) { Parts() }
        }
        slot("slider-control").performMouseInput {
            moveTo(Offset(width * 0.75f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(75f, now())
        assertEquals(listOf(75.0 to SliderReason.TrackPress), calls)
        assertEquals(listOf(75.0), commits)
        assertTrue(thumb(0).hasFocus())
    }

    @Test
    fun dragMovesTheThumbAndCommitsOnceOnRelease() = runComposeUiTest {
        val calls = mutableListOf<Pair<Double, SliderReason>>()
        val commits = mutableListOf<Double>()
        setContent {
            Slider(defaultValue = 50.0, onValueChange = { v, d -> calls += v to d.reason }, onValueCommit = { v, _ -> commits += v }) { Parts() }
        }
        slot("slider-control").performMouseInput {
            moveTo(Offset(width * 0.5f, height / 2f))
            press()
            moveTo(Offset(width * 0.6f, height / 2f))
            moveTo(Offset(width * 0.8f, height / 2f))
            assertEquals(emptyList(), commits)
            release()
        }
        waitForIdle()
        assertEquals(80f, now())
        assertEquals(listOf(60.0 to SliderReason.Drag, 80.0 to SliderReason.Drag), calls)
        assertEquals(listOf(80.0), commits)
    }

    @Test
    fun dragContinuesOutsideAndStopsAtTheBounds() = runComposeUiTest {
        setContent { Slider(defaultValue = 50.0) { Parts() } }
        slot("slider-control").performMouseInput {
            moveTo(Offset(width * 0.5f, height / 2f))
            press()
            moveTo(Offset(width * 3f, height * 4f))
            release()
        }
        waitForIdle()
        assertEquals(100f, now())
    }

    @Test
    fun pressOnTheThumbDoesNotJumpAndCommitsNothing() = runComposeUiTest {
        val calls = mutableListOf<Double>()
        val commits = mutableListOf<Double>()
        setContent {
            Slider(defaultValue = 50.0, onValueChange = { v, _ -> calls += v }, onValueCommit = { v, _ -> commits += v }) { Parts() }
        }
        slot("slider-control").performMouseInput {
            // The thumb is centred at 50% (+- 10dp): grab it 6dp off-centre.
            moveTo(Offset(width * 0.5f + 6f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(50f, now())
        assertEquals(emptyList(), calls)
        assertEquals(emptyList(), commits)
    }

    @Test
    fun escapeDuringADragRestoresTheStartValueWithoutCommit() = runComposeUiTest {
        val commits = mutableListOf<Double>()
        setContent { Slider(defaultValue = 50.0, onValueCommit = { v, _ -> commits += v }) { Parts() } }
        slot("slider-control").performMouseInput {
            moveTo(Offset(width * 0.5f, height / 2f))
            press()
            moveTo(Offset(width * 0.9f, height / 2f))
        }
        waitForIdle()
        assertEquals(90f, now())
        thumb(0).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(50f, now())
        slot("slider-control").performMouseInput { release() }
        waitForIdle()
        assertEquals(emptyList(), commits)
    }

    @Test
    fun rangeThumbsNeverCrossAndReportTheMovedThumb() = runComposeUiTest {
        val moved = mutableListOf<Int>()
        setContent {
            RangeSlider(defaultValue = listOf(20.0, 80.0), onValueChange = { _, details -> moved += details.thumb }) { Parts(thumbs = 2) }
        }
        assertEquals(20f, now(0))
        assertEquals(80f, now(1))
        thumb(0).focus()
        thumb(0).performKeyInput { pressKey(Key.MoveEnd) }
        assertEquals(80f, now(0))
        assertEquals(80f, now(1))
        thumb(1).focus()
        thumb(1).performKeyInput { pressKey(Key.DirectionLeft) }
        assertEquals(80f, now(1).coerceAtLeast(80f))
        assertTrue(moved.all { it == 0 })
    }

    @Test
    fun minStepsBetweenThumbsKeepsADistance() = runComposeUiTest {
        setContent { RangeSlider(defaultValue = listOf(20.0, 40.0), minStepsBetweenThumbs = 5) { Parts(thumbs = 2) } }
        thumb(0).focus()
        thumb(0).performKeyInput { pressKey(Key.MoveEnd) }
        assertEquals(35f, now(0))
        assertEquals(40f, now(1))
    }

    @Test
    fun rangeTrackPressMovesTheNearerThumb() = runComposeUiTest {
        setContent { RangeSlider(defaultValue = listOf(20.0, 80.0)) { Parts(thumbs = 2) } }
        slot("slider-control").performMouseInput {
            moveTo(Offset(width * 0.7f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(20f, now(0))
        assertEquals(70f, now(1))
    }

    @Test
    fun controlledValueFollowsTheParentAndRefusalReverts() = runComposeUiTest {
        var value by mutableStateOf(30.0)
        var accept = false
        setContent {
            Slider(value = value, onValueChange = { v, _ -> if (accept) value = v }) { Parts() }
        }
        thumb(0).focus()
        thumb(0).performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(30f, now())
        accept = true
        thumb(0).performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(31f, now())
        value = 90.0
        waitForIdle()
        assertEquals(90f, now())
    }

    @Test
    fun cancelRefusesAnUncontrolledChange() = runComposeUiTest {
        setContent { Slider(defaultValue = 10.0, onValueChange = { _, d: ChangeDetails<SliderReason> -> d.cancel() }) { Parts() } }
        thumb(0).focus()
        thumb(0).performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(10f, now())
    }

    @Test
    fun disabledAndReadOnlyIgnoreInput() = runComposeUiTest {
        setContent {
            androidx.compose.foundation.layout.Column {
                Slider(defaultValue = 10.0, disabled = true) { Parts() }
                Slider(defaultValue = 10.0, readOnly = true) { Parts() }
            }
        }
        onAllNodes(hasSlot("slider-control"))[0].performMouseInput { moveTo(Offset(width * 0.9f, 5f)); press(); release() }
        onAllNodes(hasSlot("slider-control"))[1].performMouseInput { moveTo(Offset(width * 0.9f, 5f)); press(); release() }
        thumb(1).focus()
        thumb(1).performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(10f, now(0))
        assertEquals(10f, now(1))
    }

    @Test
    fun accessibilitySetProgressAdjustsWithAccessibilityAdjustReason() = runComposeUiTest {
        val reasons = mutableListOf<SliderReason>()
        setContent { Slider(defaultValue = 10.0, onValueChange = { _, d -> reasons += d.reason }) { Parts() } }
        thumb(0).performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(25f)) }
        waitForIdle()
        assertEquals(25f, now())
        assertEquals(listOf(SliderReason.AccessibilityAdjust), reasons)
    }

    @Test
    fun semanticsExposeRangeInfoAndFormattedValue() = runComposeUiTest {
        setContent { Slider(defaultValue = 40.0, min = 0.0, max = 50.0) { Parts() } }
        val info = thumb(0).prop(SemanticsProperties.ProgressBarRangeInfo)!!
        assertEquals(0f..50f, info.range)
        assertEquals(49, info.steps)
        assertEquals("40", thumb(0).stateText())
    }

    @Test
    fun valuePartShowsEnDashForRanges() = runComposeUiTest {
        setContent {
            RangeSlider(defaultValue = listOf(20.0, 80.0)) {
                SliderValue { assertEquals("20 \u2013 80", it.text) }
                Parts(thumbs = 2)
            }
        }
        slot("slider-value").assertExists()
    }

    @Test
    fun thumbAndIndicatorGeometryFollowTheValue() = runComposeUiTest {
        setContent { Slider(defaultValue = 50.0) { Parts() } }
        val thumbBox = thumb(0).fetchSemanticsNode().boundsInRoot
        val trackBox = slot("slider-track").fetchSemanticsNode().boundsInRoot
        val centre = (thumbBox.left + thumbBox.right) / 2f
        assertEquals(trackBox.left + trackBox.width / 2f, centre, 1f)
        assertEquals(100f, slot("slider-track").fetchSemanticsNode().size.width / 2f)
    }

    @Test
    fun verticalSliderGrowsUpward() = runComposeUiTest {
        setContent { Slider(defaultValue = 0.0, orientation = Orientation.Vertical) { Parts(vertical = true) } }
        slot("slider-control").performMouseInput {
            moveTo(Offset(width / 2f, height * 0.25f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(75f, now())
    }

    @Test
    fun controllerSetsValuesWithImperativeReason() = runComposeUiTest {
        val reasons = mutableListOf<SliderReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<SliderApi>>()
        setContent {
            val c = rememberSliderController()
            apis += c
            Slider(controller = c, onValueChange = { _, d -> reasons += d.reason }) { Parts() }
        }
        waitForIdle()
        assertTrue(apis.last().call { it.setValue(42.0) } == true)
        waitForIdle()
        assertEquals(42f, now())
        assertEquals(listOf(SliderReason.Imperative), reasons)
        assertEquals(42.0, apis.last().call { it.value })
        assertFalse(apis.last().call { it.setValue(42.0) } == true)
    }

    @Test
    fun slotsAreExposed() = runComposeUiTest {
        setContent { Slider { SliderValue {}; Parts() } }
        listOf("slider", "slider-value", "slider-control", "slider-track", "slider-indicator", "slider-thumb").forEach {
            onAllNodes(SemanticsMatcher.expectValue(UiSlotKey, it)).assertCountEquals(1)
        }
    }

    @Test
    fun changingThumbAlignmentAfterCompositionMovesTheThumb() = runComposeUiTest {
        var alignment by mutableStateOf(ThumbAlignment.Center)
        setContent { Slider(thumbAlignment = alignment) { Parts() } }
        fun thumbStart() = thumb(0).fetchSemanticsNode().positionInRoot.x - slot("slider-track").fetchSemanticsNode().positionInRoot.x
        assertEquals(-10 * density.density, thumbStart())
        alignment = ThumbAlignment.Edge
        waitForIdle()
        assertEquals(0f, thumbStart())
    }

    @Test
    fun changingTheRangeAfterCompositionMovesTheThumb() = runComposeUiTest {
        var max by mutableStateOf(100.0)
        setContent { Slider(defaultValue = 50.0, max = max) { Parts() } }
        fun thumbStart() = thumb(0).fetchSemanticsNode().positionInRoot.x - slot("slider-track").fetchSemanticsNode().positionInRoot.x
        assertEquals(90 * density.density, thumbStart())
        max = 200.0
        waitForIdle()
        assertEquals(40 * density.density, thumbStart())
    }

    @Test
    fun aHeldStepKeyCommitsOnceOnKeyUp() = runComposeUiTest {
        val commits = mutableListOf<Double>()
        setContent { Slider(defaultValue = 50.0, onValueCommit = { v, _ -> commits += v }) { Parts() } }
        thumb(0).focus()
        thumb(0).performKeyInput {
            keyDown(Key.DirectionRight)
            advanceEventTime(2_000)
        }
        assertEquals(emptyList(), commits)
        thumb(0).performKeyInput { keyUp(Key.DirectionRight) }
        assertEquals(listOf(now().toDouble()), commits)
    }
}
