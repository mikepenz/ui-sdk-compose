package com.mikepenz.uisdk.compose.number

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.number.SliderReason
import com.mikepenz.uisdk.core.number.ThumbAlignment
import kotlin.test.Test
import kotlin.test.assertEquals

/** A slider laid out by the app: a 200px wide track, 20px thumbs placed inside it. */
@OptIn(ExperimentalTestApi::class)
class SliderBindingTest {
    private val changes = mutableListOf<Pair<List<Double>, SliderReason>>()
    private val commits = mutableListOf<List<Double>>()

    @Composable
    private fun Track(slider: SliderHandle, content: @Composable BoxScope.() -> Unit) {
        val vertical = slider.values.isNotEmpty() && slider.orientation == Orientation.Vertical
        Box(
            Modifier.testTag("track").then(if (vertical) Modifier.width(20.dp).height(200.dp) else Modifier.width(200.dp).height(20.dp))
                .sliderControl(slider),
            content = content,
        )
    }

    @Composable
    private fun BoxScope.Thumb(slider: SliderHandle, index: Int = 0) {
        val bias = (2 * slider.fraction(index) - 1).toFloat()
        val alignment = if (slider.orientation == Orientation.Vertical) BiasAlignment(0f, bias) else BiasAlignment(bias, 0f)
        Box(Modifier.align(alignment).testTag("thumb$index").size(20.dp).sliderThumb(slider, index, label = "Volume"))
    }

    private fun ComposeUiTest.show(rtl: Boolean = false, content: @Composable () -> Unit) {
        setContent {
            val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalLayoutDirection provides direction) { content() }
        }
    }

    @Composable
    private fun slider(
        values: List<Double>? = null,
        defaults: List<Double> = listOf(50.0),
        orientation: Orientation = Orientation.Horizontal,
        disabled: Boolean = false,
    ): SliderHandle = rememberSlider(
        values = values,
        defaultValues = defaults,
        orientation = orientation,
        thumbAlignment = ThumbAlignment.Edge,
        disabled = disabled,
        onValueChange = { v, d -> changes += v to d.reason },
        onValueCommit = { v, _ -> commits += v },
    )

    private fun ComposeUiTest.value(index: Int = 0): Float =
        onNodeWithTag("thumb$index").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current

    private fun ComposeUiTest.press(tag: String, key: Key) {
        onNodeWithTag(tag).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.click(x: Float, y: Float = 10f) {
        onNodeWithTag("track").performMouseInput { click(Offset(x, y)) }
        waitForIdle()
    }

    @Test
    fun keysStepAndSemanticsAdjust() = runComposeUiTest {
        show {
            val s = slider()
            Track(s) { Thumb(s) }
        }
        onNodeWithTag("thumb0").performSemanticsAction(SemanticsActions.RequestFocus)
        press("thumb0", Key.DirectionRight)
        assertEquals(51f, value())
        press("thumb0", Key.PageUp)
        assertEquals(61f, value())
        press("thumb0", Key.MoveHome)
        assertEquals(0f, value())
        press("thumb0", Key.MoveEnd)
        assertEquals(100f, value())
        onNodeWithTag("thumb0").performSemanticsAction(SemanticsActions.SetProgress) { val _ = it(30f) }
        waitForIdle()
        assertEquals(30f, value())
        assertEquals(SliderReason.AccessibilityAdjust, changes.last().second)
        assertEquals(listOf(30.0), changes.last().first)
    }

    @Test
    fun pressingTheTrackMovesTheNearestThumbAndFocusesIt() = runComposeUiTest {
        show {
            val s = slider(defaults = listOf(20.0, 80.0))
            Track(s) {
                Thumb(s, 0)
                Thumb(s, 1)
            }
        }
        click(127f) // 65% of the 180px the thumb centre travels, beside both thumbs
        assertEquals(65f, value(1))
        assertEquals(20f, value(0))
        onNodeWithTag("thumb1").assertIsFocused()
        assertEquals(listOf(SliderReason.TrackPress), changes.map { it.second })
        assertEquals(listOf(listOf(20.0, 65.0)), commits)
    }

    @Test
    fun draggingAThumbFollowsThePointerAndEscapeRestores() = runComposeUiTest {
        show {
            val s = slider()
            Track(s) { Thumb(s) }
        }
        onNodeWithTag("track").performMouseInput {
            moveTo(Offset(100f, 10f))
            press()
            moveTo(Offset(400f, 10f))
        }
        waitForIdle()
        assertEquals(100f, value())
        onRoot().performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(50f, value())
        onNodeWithTag("track").performMouseInput { release() }
        waitForIdle()
        assertEquals(emptyList<List<Double>>(), commits)
    }

    @Test
    fun rightToLeftHasTheMinimumOnTheRight() = runComposeUiTest {
        show(rtl = true) {
            val s = slider(defaults = listOf(0.0))
            Track(s) { Thumb(s) }
        }
        val track = onNodeWithTag("track").fetchSemanticsNode().boundsInRoot
        assertEquals(track.right, onNodeWithTag("thumb0").fetchSemanticsNode().boundsInRoot.right)
        click(55f) // a quarter from the right
        assertEquals(75f, value())
        press("thumb0", Key.DirectionRight)
        assertEquals(74f, value())
    }

    @Test
    fun verticalRunsBottomUp() = runComposeUiTest {
        show {
            val s = slider(defaults = listOf(0.0), orientation = Orientation.Vertical)
            Track(s) { Thumb(s) }
        }
        click(10f, 55f) // a quarter from the top
        assertEquals(75f, value())
        press("thumb0", Key.DirectionUp)
        assertEquals(76f, value())
    }

    @Test
    fun aControlledValueWinsAndDisabledIgnoresInput() = runComposeUiTest {
        var value by mutableStateOf(listOf(10.0))
        var disabled by mutableStateOf(false)
        show {
            val s = slider(values = value, disabled = disabled)
            Track(s) { Thumb(s) }
        }
        click(100f)
        assertEquals(10f, value(), "the caller did not take the change over")
        assertEquals(listOf(50.0), changes.single().first)
        value = listOf(40.0)
        waitForIdle()
        assertEquals(40f, value())
        disabled = true
        waitForIdle()
        assertEquals(true, SemanticsProperties.Disabled in onNodeWithTag("thumb0").fetchSemanticsNode().config)
        changes.clear()
        click(150f)
        assertEquals(emptyList(), changes.map { it.first })
    }

    @Test
    fun aFingerThatScrollsChangesNothingAndATapSetsOnLift() = runComposeUiTest {
        val list = ScrollState(0)
        show {
            val s = slider()
            Column(Modifier.size(300.dp, 200.dp).verticalScroll(list)) {
                Track(s) { Thumb(s) }
                Box(Modifier.size(10.dp, 600.dp))
            }
        }
        onNodeWithTag("track").performTouchInput {
            down(Offset(150f, 10f))
            moveBy(Offset(0f, -60f))
            moveBy(Offset(0f, -20f))
            up()
        }
        waitForIdle()
        assertEquals(true, list.value > 0, "the column scrolled")
        assertEquals(emptyList(), changes.map { it.first })
        assertEquals(emptyList(), commits)
        list.dispatchRawDelta(-list.value.toFloat())
        waitForIdle()
        onNodeWithTag("track").performTouchInput { down(Offset(55f, 10f)) }
        waitForIdle()
        assertEquals(emptyList(), changes.map { it.first }, "nothing while the finger is down")
        onNodeWithTag("track").performTouchInput { up() }
        waitForIdle()
        assertEquals(25f, value())
        assertEquals(listOf(listOf(25.0)), commits)
        onNodeWithTag("track").performTouchInput {
            down(Offset(55f, 10f))
            moveBy(Offset(90f, 0f))
            moveBy(Offset(0f, -80f))
            up()
        }
        waitForIdle()
        assertEquals(0, list.value, "the slider has the finger")
        assertEquals(75f, value())
    }
}
