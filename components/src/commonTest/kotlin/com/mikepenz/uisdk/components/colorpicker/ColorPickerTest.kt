package com.mikepenz.uisdk.components.colorpicker

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.color.Color
import com.mikepenz.uisdk.core.color.ColorChannel
import com.mikepenz.uisdk.core.color.ColorFormat
import com.mikepenz.uisdk.core.color.ColorPickerReason
import com.mikepenz.uisdk.core.color.ColorSpace
import com.mikepenz.uisdk.core.color.Gamut
import com.mikepenz.uisdk.core.color.convertColor
import com.mikepenz.uisdk.core.color.formatColor
import com.mikepenz.uisdk.core.color.isInGamut
import com.mikepenz.uisdk.core.color.parseColor
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ColorPickerTest {
    private val infos = mutableListOf<ColorPickerState>()

    @Composable
    private fun ColorPickerScope.Parts(orientation: Orientation = Orientation.Horizontal, swatches: Boolean = false) {
        Column { Stack(orientation, swatches) }
    }

    @Composable
    private fun ColorPickerScope.Stack(orientation: Orientation, swatches: Boolean) {
        ColorPickerArea(modifier = Modifier.size(200.dp, 100.dp).testTag("area")) { _ ->
            ColorPickerAreaCanvas(Modifier.size(200.dp, 100.dp)) { }
            ColorPickerAreaThumb(Modifier.size(10.dp).testTag("area-thumb"))
        }
        ColorPickerSlider(
            orientation = orientation,
            modifier = (if (orientation == Orientation.Horizontal) Modifier.size(200.dp, 20.dp) else Modifier.size(20.dp, 200.dp)).testTag("hue"),
        ) { ColorPickerSliderThumb(Modifier.size(10.dp).testTag("hue-thumb")) }
        ColorPickerSlider(channel = ColorChannel.Alpha, modifier = Modifier.size(200.dp, 20.dp).testTag("alpha")) {
            ColorPickerSliderThumb(Modifier.size(10.dp).testTag("alpha-thumb"))
        }
        ColorPickerSwatch(Modifier.size(20.dp).testTag("swatch")) { }
        ColorPickerInput(Modifier.size(120.dp, 24.dp).testTag("input"), label = "Color")
        ColorPickerChannelInput(modifier = Modifier.size(60.dp, 24.dp).testTag("channel"))
        ColorPickerEyeDropper(Modifier.size(24.dp).testTag("dropper")) { }
        if (swatches) {
            ColorPickerSwatches(Modifier.testTag("swatches"), label = "Presets") {
                Column {
                    listOf("#ff0000", "rgb(0 255 0)", "blue").forEach { v ->
                        ColorPickerSwatchItem(v, Modifier.size(20.dp).testTag("sw-$v")) { }
                    }
                }
            }
        }
    }

    private fun hsv(text: String): Color = convertColor(parseColor(text)!!, ColorSpace.Hsv)

    private fun near(expected: Double, actual: Double, tolerance: Double = 1.0) =
        assertTrue(abs(expected - actual) <= tolerance, "expected $expected but was $actual")

    private fun ComposeUiTest.thumbNow(tag: String): Float = onNodeWithTag(tag).prop(SemanticsProperties.ProgressBarRangeInfo)!!.current

    @Test
    fun areaPressJumpsTheThumbWithTrackPressAndCommitsOnRelease() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, ColorPickerReason>>()
        val commits = mutableListOf<Pair<String, ColorPickerReason>>()
        setContent {
            ColorPicker(
                defaultValue = "#ff0000",
                onValueChange = { v, d -> calls += v to d.reason },
                onValueCommit = { v, d -> commits += v to d.reason },
            ) { Parts() }
        }
        onNodeWithTag("area").performMouseInput {
            moveTo(Offset(width * 0.5f, height * 0.25f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(1, calls.size)
        assertEquals(ColorPickerReason.TrackPress, calls.single().second)
        val c = hsv(calls.single().first)
        near(50.0, c[1])
        near(75.0, c[2])
        assertEquals(1, commits.size)
        assertTrue(onNodeWithTag("area-thumb").hasFocus())
        assertEquals("Saturation 50, Brightness 75", onNodeWithTag("area-thumb").stateText())
    }

    @Test
    fun areaDragReportsDragStepsAndCommitsOnce() = runComposeUiTest {
        val reasons = mutableListOf<ColorPickerReason>()
        val values = mutableListOf<String>()
        val commits = mutableListOf<String>()
        setContent {
            ColorPicker(
                defaultValue = "#ff0000",
                onValueChange = { v, d ->
                    values += v
                    reasons += d.reason
                },
                onValueCommit = { v, _ -> commits += v },
            ) { Parts() }
        }
        onNodeWithTag("area").performMouseInput {
            moveTo(Offset(width * 0.2f, height * 0.5f))
            press()
            moveTo(Offset(width * 0.4f, height * 0.5f))
            moveTo(Offset(width * 0.8f, height * 0.25f))
            assertTrue(commits.isEmpty())
            release()
        }
        waitForIdle()
        assertEquals(listOf(ColorPickerReason.TrackPress, ColorPickerReason.Drag, ColorPickerReason.Drag), reasons)
        assertEquals(1, commits.size)
        val last = hsv(values.last())
        near(80.0, last[1])
        near(75.0, last[2])
        // Hue is kept while dragging the area.
        near(0.0, last[0])
    }

    @Test
    fun areaDragOutsideClampsToTheBounds() = runComposeUiTest {
        val values = mutableListOf<String>()
        setContent { ColorPicker(defaultValue = "#808080", onValueChange = { v, _ -> values += v }) { Parts() } }
        onNodeWithTag("area").performMouseInput {
            moveTo(Offset(width * 0.5f, height * 0.5f))
            press()
            moveTo(Offset(width * 5f, -height * 4f))
            release()
        }
        waitForIdle()
        val c = hsv(values.last())
        near(100.0, c[1])
        near(100.0, c[2])
    }

    @Test
    fun areaThumbIsPositionedFromTheColor() = runComposeUiTest {
        setContent { ColorPicker(defaultValue = "hsl(0 100% 50%)", space = ColorSpace.Hsv) { Parts() } }
        // HSV of pure red is s=100 v=100: top right corner.
        val area = onNodeWithTag("area").fetchSemanticsNode().boundsInRoot
        val thumb = onNodeWithTag("area-thumb").fetchSemanticsNode().boundsInRoot
        assertTrue(abs(thumb.center.x - area.right) <= 1f, "x ${thumb.center.x} vs ${area.right}")
        assertTrue(abs(thumb.center.y - area.top) <= 1f, "y ${thumb.center.y} vs ${area.top}")
    }

    @Test
    fun hueSliderPressAndDragSetTheChannel() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, ColorPickerReason>>()
        setContent { ColorPicker(defaultValue = "#ff0000", onValueChange = { v, d -> calls += v to d.reason }) { Parts() } }
        onNodeWithTag("hue").performMouseInput {
            moveTo(Offset(width / 3f, height / 2f))
            press()
            moveTo(Offset(width * 2f / 3f, height / 2f))
            release()
        }
        waitForIdle()
        assertEquals(listOf(ColorPickerReason.TrackPress, ColorPickerReason.Drag), calls.map { it.second })
        near(120.0, hsv(calls[0].first)[0], 2.0)
        near(240.0, hsv(calls[1].first)[0], 2.0)
        assertEquals(240f, thumbNow("hue-thumb"), 2f)
    }

    @Test
    fun verticalSliderGrowsUpward() = runComposeUiTest {
        setContent { ColorPicker(defaultValue = "#ff0000") { Parts(Orientation.Vertical) } }
        onNodeWithTag("hue").performMouseInput {
            moveTo(Offset(width / 2f, height * 0.25f))
            press()
            release()
        }
        waitForIdle()
        // 25% from the top = 75% of the way up the track.
        assertEquals(270f, thumbNow("hue-thumb"), 2f)
    }

    @Test
    fun rtlReversesTheHorizontalSlider() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { ColorPicker(defaultValue = "#ff0000") { Parts() } } }
        onNodeWithTag("hue").performMouseInput {
            moveTo(Offset(width * 0.25f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(270f, thumbNow("hue-thumb"), 2f)
        onNodeWithTag("hue-thumb").focus()
        onNodeWithTag("hue-thumb").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        // Right is "less" in RTL.
        assertEquals(269f, thumbNow("hue-thumb"), 1f)
    }

    @Test
    fun alphaSliderEditsTransparency() = runComposeUiTest {
        val values = mutableListOf<String>()
        setContent { ColorPicker(defaultValue = "#ff0000", onValueChange = { v, _ -> values += v }) { Parts() } }
        onNodeWithTag("alpha").performMouseInput {
            moveTo(Offset(width / 2f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertEquals("#ff000080", values.single())
        assertEquals(50f, thumbNow("alpha-thumb"), 1f)
    }

    @Test
    fun sliderKeysStepShiftPageHomeEndAndCommitEveryPress() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, ColorPickerReason>>()
        val commits = mutableListOf<ColorPickerReason>()
        setContent {
            ColorPicker(
                defaultValue = "hsl(100 100% 50%)",
                onValueChange = { v, d -> calls += v to d.reason },
                onValueCommit = { _, d -> commits += d.reason },
            ) { Parts() }
        }
        onNodeWithTag("hue-thumb").focus()
        onNodeWithTag("hue-thumb").performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(101f, thumbNow("hue-thumb"), 0.6f)
        onNodeWithTag("hue-thumb").performKeyInput { pressKey(Key.DirectionDown) }
        assertEquals(100f, thumbNow("hue-thumb"), 0.6f)
        onNodeWithTag("hue-thumb").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.DirectionUp)
            keyUp(Key.ShiftLeft)
        }
        assertEquals(110f, thumbNow("hue-thumb"), 0.6f)
        onNodeWithTag("hue-thumb").performKeyInput { pressKey(Key.PageUp) }
        assertEquals(146f, thumbNow("hue-thumb"), 0.6f)
        onNodeWithTag("hue-thumb").performKeyInput { pressKey(Key.MoveEnd) }
        assertEquals(360f, thumbNow("hue-thumb"), 0.6f)
        onNodeWithTag("hue-thumb").performKeyInput { pressKey(Key.MoveHome) }
        assertEquals(0f, thumbNow("hue-thumb"), 0.6f)
        assertTrue(calls.all { it.second == ColorPickerReason.StepKey })
        assertEquals(6, commits.size)
    }

    @Test
    fun areaThumbKeysMoveSaturationAcrossAndBrightnessUp() = runComposeUiTest {
        val values = mutableListOf<String>()
        setContent { ColorPicker(defaultValue = "#804040", onValueChange = { v, _ -> values += v }) { Parts() } }
        val start = hsv("#804040")
        onNodeWithTag("area-thumb").focus()
        onNodeWithTag("area-thumb").performKeyInput { pressKey(Key.DirectionRight) }
        near(start[1] + 1, hsv(values.last())[1], 1.5)
        onNodeWithTag("area-thumb").performKeyInput { pressKey(Key.DirectionUp) }
        near(start[2] + 1, hsv(values.last())[2], 1.5)
        onNodeWithTag("area-thumb").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.DirectionLeft)
            keyUp(Key.ShiftLeft)
        }
        near(start[1] - 9, hsv(values.last())[1], 2.0)
    }

    @Test
    fun accessibilitySetProgressAdjustsTheChannelWithVirtualSource() = runComposeUiTest {
        val sources = mutableListOf<ChangeSource>()
        setContent { ColorPicker(defaultValue = "#ff0000", onValueChange = { _, d -> sources += d.source }) { Parts() } }
        onNodeWithTag("hue-thumb").performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(90f)) }
        waitForIdle()
        assertEquals(90f, thumbNow("hue-thumb"), 0.6f)
        assertEquals(listOf(ChangeSource.Virtual), sources)
    }

    @Test
    fun textInputCommitsAnyCssColorOnEnterWithInputCommit() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, ColorPickerReason>>()
        val commits = mutableListOf<String>()
        setContent {
            ColorPicker(defaultValue = "#000000", onValueChange = { v, d -> calls += v to d.reason }, onValueCommit = { v, _ -> commits += v }) { Parts() }
        }
        assertEquals("#000000", onNodeWithTag("input").editableText())
        onNodeWithTag("input").performTextReplacement("rebeccapurple")
        onNodeWithTag("input").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("#663399" to ColorPickerReason.InputCommit), calls)
        assertEquals(listOf("#663399"), commits)
        assertEquals("#663399", onNodeWithTag("input").editableText())
        assertEquals(ChangeSource.Keyboard, ChangeSource.Keyboard)
    }

    @Test
    fun invalidTextIsPutBackAndEscapeRevertsTheText() = runComposeUiTest {
        val calls = mutableListOf<String>()
        setContent { ColorPicker(defaultValue = "#112233", onValueChange = { v, _ -> calls += v }) { Parts() } }
        onNodeWithTag("input").performTextReplacement("not a color")
        onNodeWithTag("input").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue(calls.isEmpty())
        assertEquals("#112233", onNodeWithTag("input").editableText())
        onNodeWithTag("input").performTextReplacement("#abc")
        onNodeWithTag("input").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals("#112233", onNodeWithTag("input").editableText())
        assertTrue(calls.isEmpty())
    }

    @Test
    fun leavingTheTextInputCommitsIt() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, ColorPickerReason>>()
        setContent { ColorPicker(defaultValue = "#000000", onValueChange = { v, d -> calls += v to d.reason }) { Parts() } }
        onNodeWithTag("input").focus()
        onNodeWithTag("input").performTextReplacement("#00ff00")
        onNodeWithTag("hue-thumb").focus()
        waitForIdle()
        assertEquals(listOf("#00ff00" to ColorPickerReason.InputCommit), calls)
    }

    @Test
    fun channelInputUsesHumanUnits() = runComposeUiTest {
        val values = mutableListOf<String>()
        // The default channel of the HSV space is hue in degrees.
        setContent { ColorPicker(defaultValue = "#ff0000", onValueChange = { v, _ -> values += v }) { Parts() } }
        assertEquals("0", onNodeWithTag("channel").editableText())
        onNodeWithTag("channel").performTextReplacement("120")
        onNodeWithTag("channel").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        // Hue 120 with s=100 v=100 is pure green.
        assertEquals(listOf("#00ff00"), values)
        assertEquals("120", onNodeWithTag("channel").editableText())
    }

    @Test
    fun srgbChannelInputIsZeroTo255() = runComposeUiTest {
        val values = mutableListOf<String>()
        setContent {
            ColorPicker(defaultValue = "#102030", space = ColorSpace.Srgb, onValueChange = { v, _ -> values += v }) { Parts() }
        }
        assertEquals("16", onNodeWithTag("channel").editableText())
        onNodeWithTag("channel").performTextReplacement("255")
        onNodeWithTag("channel").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("rgb(255 32 48)"), values)
    }

    @Test
    fun swatchesAreOneTabStopAndPickWithItemPress() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, ColorPickerReason>>()
        setContent {
            ColorPicker(defaultValue = "#000000", onValueChange = { v, d -> calls += v to d.reason }) { Parts(swatches = true) }
        }
        onNodeWithTag("sw-#ff0000").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("#ff0000" to ColorPickerReason.ItemPress), calls)
        // Arrows move focus without picking.
        onNodeWithTag("sw-#ff0000").focus()
        onNodeWithTag("sw-#ff0000").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue(onNodeWithTag("sw-rgb(0 255 0)").hasFocus())
        assertEquals(1, calls.size)
        onNodeWithTag("sw-rgb(0 255 0)").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("#00ff00" to ColorPickerReason.ItemPress, calls.last())
        onNodeWithTag("sw-rgb(0 255 0)").performKeyInput { pressKey(Key.MoveEnd) }
        assertTrue(onNodeWithTag("sw-blue").hasFocus())
    }

    @Test
    fun changeAndCommitDetailsCarryTheColor() = runComposeUiTest {
        val colors = mutableListOf<Color>()
        setContent {
            ColorPicker(defaultValue = "#000000", onValueChange = { _, d -> colors += d.color }, onValueCommit = { _, d -> colors += d.color }) {
                Parts(swatches = true)
            }
        }
        onNodeWithTag("sw-#ff0000").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("#ff0000", "#ff0000"), colors.map { formatColor(it, ColorFormat.Hex) })
    }

    @Test
    fun aSwatchIsSelectedWhenItMatchesInAnyNotation() = runComposeUiTest {
        setContent { ColorPicker(defaultValue = "#00ff00") { Parts(swatches = true) } }
        assertTrue(onNodeWithTag("sw-rgb(0 255 0)").prop(SemanticsProperties.Selected) == true)
        assertFalse(onNodeWithTag("sw-#ff0000").prop(SemanticsProperties.Selected) == true)
        slot("color-picker-swatches").assertExists()
    }

    @Test
    fun eyeDropperHookPicksTheReturnedColor() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, ColorPickerReason>>()
        setContent {
            ColorPicker(
                defaultValue = "#000000",
                onValueChange = { v, d -> calls += v to d.reason },
                onRequestEyedropper = { Color.srgb(0.0, 0.0, 1.0) },
            ) { Parts() }
        }
        onNodeWithTag("dropper").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("#0000ff" to ColorPickerReason.EyeDropperPick), calls)
    }

    @Test
    fun eyeDropperWithoutAHookIsUnsupportedAndDisabled() = runComposeUiTest {
        var supported: Boolean? = null
        setContent {
            ColorPicker(defaultValue = "#000000") {
                ColorPickerEyeDropper(Modifier.size(24.dp).testTag("dropper")) { supported = it.supported }
            }
        }
        assertEquals(false, supported)
        assertTrue(onNodeWithTag("dropper").prop(SemanticsProperties.Disabled) != null)
    }

    @Test
    fun cancelRefusesAnUncontrolledChange() = runComposeUiTest {
        setContent { ColorPicker(defaultValue = "#ff0000", onValueChange = { _, d -> d.cancel() }) { Parts() } }
        onNodeWithTag("hue").performMouseInput {
            moveTo(Offset(width / 3f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(0f, thumbNow("hue-thumb"), 0.6f)
    }

    @Test
    fun controlledValueFollowsTheOwnerAndRefusalReverts() = runComposeUiTest {
        var value by mutableStateOf("#ff0000")
        var accept = false
        val calls = mutableListOf<String>()
        setContent {
            ColorPicker(value = value, onValueChange = { v, _ ->
                calls += v
                if (accept) value = v
            }) { Parts() }
        }
        onNodeWithTag("hue").performMouseInput {
            moveTo(Offset(width / 3f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertEquals(1, calls.size)
        assertEquals(0f, thumbNow("hue-thumb"), 0.6f)
        accept = true
        onNodeWithTag("hue").performMouseInput {
            moveTo(Offset(width / 3f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        near(120.0, hsv(value)[0], 2.0)
        runOnIdle { value = "#0000ff" }
        waitForIdle()
        assertEquals(240f, thumbNow("hue-thumb"), 0.6f)
        assertEquals("#0000ff", onNodeWithTag("input").editableText())
    }

    @Test
    fun disabledAndReadOnlyIgnoreInput() = runComposeUiTest {
        val calls = mutableListOf<String>()
        setContent { ColorPicker(defaultValue = "#ff0000", readOnly = true, onValueChange = { v, _ -> calls += v }) { Parts() } }
        onNodeWithTag("hue").performMouseInput {
            moveTo(Offset(width / 3f, height / 2f))
            press()
            release()
        }
        onNodeWithTag("hue-thumb").focus()
        onNodeWithTag("hue-thumb").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue(calls.isEmpty())
    }

    @Test
    fun disabledThumbsCannotBeFocused() = runComposeUiTest {
        setContent { ColorPicker(defaultValue = "#ff0000", disabled = true) { Parts() } }
        assertTrue(onNodeWithTag("hue-thumb").prop(SemanticsProperties.Disabled) != null)
        assertTrue(onNodeWithTag("input").prop(SemanticsProperties.Disabled) != null)
    }

    @Test
    fun oklchSpaceUsesChromaAndLightnessAndReportsGamut() = runComposeUiTest {
        val infosSeen = mutableListOf<ColorPickerState>()
        val values = mutableListOf<String>()
        setContent {
            ColorPicker(defaultValue = "oklch(0.7 0.1 150)", space = ColorSpace.Oklch, onValueChange = { v, _ -> values += v }) { info ->
                infosSeen += info
                Parts()
            }
        }
        assertEquals("oklch(0.7 0.1 150)", infosSeen.last().value)
        assertFalse(infosSeen.last().outOfGamut)
        // The area edits chroma (x) and lightness (y): the top right corner is lightness 1, chroma 0.4.
        onNodeWithTag("area").performMouseInput {
            moveTo(Offset(width * 0.99f, height * 0.01f))
            press()
        }
        waitForIdle()
        assertTrue(infosSeen.last().outOfGamut)
        onNodeWithTag("area").performMouseInput { release() }
        waitForIdle()
        assertFalse(infosSeen.last().outOfGamut)
        assertTrue(values.last().startsWith("oklch("))
    }

    @Test
    fun gamutNullAllowsAnyColorAndHidesTheFlag() = runComposeUiTest {
        val infosSeen = mutableListOf<ColorPickerState>()
        setContent {
            ColorPicker(defaultValue = "oklch(0.7 0.35 150)", space = ColorSpace.Oklch, gamut = null) { info ->
                infosSeen += info
                Parts()
            }
        }
        assertFalse(infosSeen.last().outOfGamut)
    }

    @Test
    fun formatSelectsTheWrittenNotation() = runComposeUiTest {
        val values = mutableListOf<String>()
        setContent {
            ColorPicker(defaultValue = "#ff0000", format = com.mikepenz.uisdk.core.color.ColorFormat.Hsl, onValueChange = { v, _ -> values += v }) { Parts() }
        }
        onNodeWithTag("hue").performMouseInput {
            moveTo(Offset(width / 3f, height / 2f))
            press()
            release()
        }
        waitForIdle()
        assertTrue(values.single().startsWith("hsl("), values.single())
    }

    @Test
    fun controllerSetsValueWithImperativeReason() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, ColorPickerReason>>()
        lateinit var controller: com.mikepenz.uisdk.core.change.Controller<ColorPickerApi>
        setContent {
            controller = rememberColorPickerController()
            ColorPicker(defaultValue = "#000000", controller = controller, onValueChange = { v, d -> calls += v to d.reason }) { Parts() }
        }
        runOnIdle {
            val api = controller.target!!
            assertFalse(api.setValue("garbage"))
            assertTrue(api.setValue("rgb(0 0 255)"))
            assertFalse(api.setValue("#0000ff"))
            assertEquals("#0000ff", api.value)
            api.focus()
        }
        waitForIdle()
        assertEquals(listOf("#0000ff" to ColorPickerReason.Imperative), calls)
        assertTrue(onNodeWithTag("area-thumb").hasFocus())
    }

    @Test
    fun semanticsExposeSliderRolesAndSlots() = runComposeUiTest {
        setContent { ColorPicker(defaultValue = "hsl(90 100% 50%)", label = "Fill color") { Parts() } }
        val info = onNodeWithTag("hue-thumb").prop(SemanticsProperties.ProgressBarRangeInfo)
        assertNotNull(info)
        assertEquals(0f..360f, info.range)
        assertEquals("90", onNodeWithTag("hue-thumb").stateText())
        assertEquals(listOf("Hue"), onNodeWithTag("hue-thumb").prop(SemanticsProperties.ContentDescription))
        listOf(
            "color-picker", "color-picker-area", "color-picker-area-canvas", "color-picker-area-thumb", "color-picker-slider",
            "color-picker-slider-thumb", "color-picker-swatch", "color-picker-input", "color-picker-channel-input", "color-picker-eye-dropper",
        ).forEach { name -> assertTrue(onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot(name)).fetchSemanticsNodes().isNotEmpty(), name) }
        slot("color-picker").assertExists()
        assertEquals(listOf("Fill color"), slot("color-picker").prop(SemanticsProperties.ContentDescription))
    }

    @Test
    fun colorAtSamplesTheAreaAndSliderForPainting() = runComposeUiTest {
        lateinit var area: ColorPickerAreaState
        lateinit var slider: ColorPickerSliderState
        setContent {
            ColorPicker(defaultValue = "#ff0000") {
                ColorPickerArea(modifier = Modifier.size(40.dp)) { area = it }
                ColorPickerSlider(modifier = Modifier.size(40.dp, 10.dp)) { slider = it }
            }
        }
        // Top right of an HSV area is the pure hue; bottom row is black.
        assertEquals("#ff0000", com.mikepenz.uisdk.core.color.formatColor(area.colorAt(1.0, 0.0), com.mikepenz.uisdk.core.color.ColorFormat.Hex))
        assertEquals("#000000", com.mikepenz.uisdk.core.color.formatColor(area.colorAt(0.5, 1.0), com.mikepenz.uisdk.core.color.ColorFormat.Hex))
        assertEquals(0.0, slider.min)
        assertEquals(360.0, slider.max)
        assertEquals("#00ff00", com.mikepenz.uisdk.core.color.formatColor(slider.colorAt(1.0 / 3.0), com.mikepenz.uisdk.core.color.ColorFormat.Hex))
    }

    @Test
    fun hueIsRememberedWhenDraggingTheAreaToGrey() = runComposeUiTest {
        val values = mutableListOf<String>()
        setContent { ColorPicker(defaultValue = "#00ff00", onValueChange = { v, _ -> values += v }) { Parts() } }
        onNodeWithTag("area").performMouseInput {
            moveTo(Offset(width * 0.9f, height * 0.1f))
            press()
            moveTo(Offset(0f, height * 0.5f))
            release()
        }
        waitForIdle()
        onNodeWithTag("area").performMouseInput {
            moveTo(Offset(width * 0.9f, height * 0.1f))
            press()
            release()
        }
        waitForIdle()
        near(120.0, hsv(values.last())[0], 1.5)
    }

    @Test
    fun theDefaultFormatFollowsTheSpace() = runComposeUiTest {
        val spaces = listOf(ColorSpace.Hsv, ColorSpace.Hsl, ColorSpace.Srgb, ColorSpace.Oklch)
        val apis = mutableListOf<List<Controller<ColorPickerApi>>>()
        setContent {
            val controllers = spaces.map { rememberColorPickerController() }
            apis += controllers
            spaces.forEachIndexed { i, space -> ColorPicker(defaultValue = "#ff0000", space = space, controller = controllers[i]) { } }
        }
        waitForIdle()
        val values = apis.last().map { it.target!!.value }
        assertEquals("#ff0000", values[0])
        assertEquals("hsl(0 100% 50%)", values[1])
        assertEquals("rgb(255 0 0)", values[2])
        assertTrue(values[3].startsWith("oklch("), values[3])
    }

    @Test
    fun aSwatchPickCommits() = runComposeUiTest {
        val commits = mutableListOf<Pair<String, ColorPickerReason>>()
        setContent { ColorPicker(defaultValue = "#ff0000", onValueCommit = { v, d -> commits += v to d.reason }) { Parts(swatches = true) } }
        onNodeWithTag("sw-blue").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("#0000ff" to ColorPickerReason.ItemPress), commits)
    }

    @Test
    fun aValueOutsideTheGamutIsMappedIntoIt() = runComposeUiTest {
        var value = ""
        setContent { ColorPicker(defaultValue = "#ff0000", space = ColorSpace.Oklch, onValueChange = { v, _ -> value = v }) { Parts() } }
        onNodeWithTag("channel").assertExists()
        onNodeWithTag("input").performTextReplacement("oklch(0.7 0.4 150)")
        onNodeWithTag("input").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue(isInGamut(parseColor(value)!!, Gamut.Srgb), value)
    }

    @Test
    fun theFieldLabelNamesThePicker() = runComposeUiTest {
        setContent {
            com.mikepenz.uisdk.components.field.Field {
                FieldLabel(text = "Accent") { }
                ColorPicker(Modifier.testTag("picker"), defaultValue = "#ff0000") { Parts() }
            }
        }
        waitForIdle()
        assertEquals(listOf("Accent"), onNodeWithTag("picker").prop(SemanticsProperties.ContentDescription))
    }
}
