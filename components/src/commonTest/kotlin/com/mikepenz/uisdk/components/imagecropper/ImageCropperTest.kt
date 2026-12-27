package com.mikepenz.uisdk.components.imagecropper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ImageCropperTest {
    private val image = ImageSize(400, 200)

    @Composable
    private fun ImageCropperScope.Parts(handles: Boolean = true) {
        Column {
            ImageCropperViewport(Modifier.size(400.dp, 200.dp).testTag("viewport")) {
                ImageCropperImage(Modifier.testTag("image")) { Box(Modifier.fillMaxSize()) }
                ImageCropperSelection(Modifier.testTag("selection")) {
                    ImageCropperGrid(Modifier.testTag("grid"))
                    if (handles) HandlePosition.entries.forEach { ImageCropperHandle(it, Modifier.size(10.dp).testTag("handle-${it.name}")) }
                }
            }
            ImageCropperZoom(Modifier.size(200.dp, 20.dp).testTag("zoom"))
            ImageCropperRotate(Modifier.size(24.dp).testTag("rotate")) { }
            ImageCropperFlip(direction = FlipDirection.Horizontal, modifier = Modifier.size(24.dp).testTag("flip-h")) { }
            ImageCropperFlip(direction = FlipDirection.Vertical, modifier = Modifier.size(24.dp).testTag("flip-v")) { }
        }
    }

    private fun near(expected: Double, actual: Double, eps: Double = 0.6) = assertTrue(abs(expected - actual) <= eps, "expected $expected but was $actual")

    private fun assertCrop(x: Double, y: Double, w: Double, h: Double, c: ImageCrop?, eps: Double = 0.6) {
        assertNotNull(c)
        near(x, c.x, eps)
        near(y, c.y, eps)
        near(w, c.width, eps)
        near(h, c.height, eps)
    }

    private class Recorder {
        val changes = mutableListOf<Pair<ImageCrop, ImageCropperReason>>()
        val commits = mutableListOf<Pair<ImageCrop, ImageCropperReason>>()
        val last: ImageCrop get() = changes.last().first
    }

    @Test
    fun theFirstCropIsReportedWithImageLoadAndSitsAtFourFifths() = runComposeUiTest {
        val r = Recorder()
        val states = mutableListOf<ImageCropperState>()
        setContent {
            ImageCropper(imageSize = image, onCropChange = { c, d -> r.changes += c to d.reason }) { state ->
                states += state
                Parts()
            }
        }
        waitForIdle()
        assertEquals(listOf(ImageCropperReason.ImageLoad), r.changes.map { it.second })
        assertCrop(40.0, 20.0, 320.0, 160.0, r.last)
        // Four fifths of the largest crop: zoom 1.25.
        assertEquals(1.25, states.last().zoom, 1e-6)
        assertFalse(states.last().loading)
        assertEquals(2.0, states.last().imageAspect)
        // The selection sits over the crop in the viewport (scale 1).
        val sel = onNodeWithTag("selection").fetchSemanticsNode().boundsInRoot
        assertEquals(320f, sel.width, 1f)
        assertEquals(160f, sel.height, 1f)
        assertEquals(40f, sel.left, 1f)
    }

    @Test
    fun loadingThenLoadedShowsNothingUntilTheImageIsKnown() = runComposeUiTest {
        var size by mutableStateOf<ImageSize?>(null)
        val r = Recorder()
        val states = mutableListOf<ImageCropperState>()
        setContent {
            ImageCropper(imageSize = size, label = "Avatar", onCropChange = { c, d -> r.changes += c to d.reason }) { s ->
                states += s
                Parts()
            }
        }
        waitForIdle()
        assertTrue(states.last().loading)
        assertNull(states.last().crop)
        assertEquals("Loading", slot("image-cropper").stateText())
        assertEquals(listOf("Avatar"), slot("image-cropper").prop(SemanticsProperties.ContentDescription))
        onNodeWithTag("selection").assertDoesNotExist()
        assertTrue(r.changes.isEmpty())
        runOnIdle { size = image }
        waitForIdle()
        assertFalse(states.last().loading)
        assertEquals(listOf(ImageCropperReason.ImageLoad), r.changes.map { it.second })
        onNodeWithTag("selection").assertExists()
    }

    @Test
    fun errorStateIsExposed() = runComposeUiTest {
        val states = mutableListOf<ImageCropperState>()
        setContent { ImageCropper(imageSize = null, error = true) { s -> states += s; Parts() } }
        waitForIdle()
        assertTrue(states.last().error)
        assertFalse(states.last().loading)
    }

    @Test
    fun defaultCropAndControlledCropAreUsedWithoutAnImageLoadReportWhenControlled() = runComposeUiTest {
        val r = Recorder()
        val r2 = Recorder()
        var uncontrolled by mutableStateOf(false) // one scene: Android allows setContent only once
        setContent {
            if (uncontrolled) {
                ImageCropper(imageSize = image, defaultCrop = ImageCrop(20.0, 30.0, 100.0, 50.0), onCropChange = { c, d -> r2.changes += c to d.reason }) { Parts() }
            } else {
                ImageCropper(imageSize = image, crop = ImageCrop(10.0, 10.0, 100.0, 50.0), onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() }
            }
        }
        waitForIdle()
        assertTrue(r.changes.isEmpty())
        uncontrolled = true
        waitForIdle()
        assertCrop(20.0, 30.0, 100.0, 50.0, r2.last)
    }

    @Test
    fun aspectRatioFitsTheDefaultCropAndChangingItRefitsAboutTheMiddle() = runComposeUiTest {
        var ratio by mutableStateOf<Double?>(1.0)
        val r = Recorder()
        setContent { ImageCropper(imageSize = image, aspectRatio = ratio, onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() } }
        waitForIdle()
        assertCrop(120.0, 20.0, 160.0, 160.0, r.last)
        runOnIdle { ratio = 2.0 }
        waitForIdle()
        assertEquals(ImageCropperReason.AspectRatioChange, r.changes.last().second)
        near(2.0, r.last.width / r.last.height, 1e-6)
        near(200.0, r.last.x + r.last.width / 2, 1.0)
        near(100.0, r.last.y + r.last.height / 2, 1.0)
    }

    @Test
    fun changingTheAspectRatioOfAControlledCropRefitsAndReportsIt() = runComposeUiTest {
        var ratio by mutableStateOf<Double?>(null)
        var crop by mutableStateOf(ImageCrop(100.0, 50.0, 200.0, 100.0))
        val r = Recorder()
        setContent {
            ImageCropper(imageSize = image, crop = crop, aspectRatio = ratio, onCropChange = { c, d ->
                r.changes += c to d.reason
                crop = c
            }) { Parts() }
        }
        waitForIdle()
        assertTrue(r.changes.isEmpty())
        runOnIdle { ratio = 1.0 }
        waitForIdle()
        assertEquals(listOf(ImageCropperReason.AspectRatioChange), r.changes.map { it.second })
        assertCrop(100.0, 0.0, 200.0, 200.0, r.last)
        assertEquals(200f, onNodeWithTag("selection").fetchSemanticsNode().boundsInRoot.height, 1f)
    }

    @Test
    fun anIgnoredAspectRatioReportStillShowsTheRefittedSelection() = runComposeUiTest {
        var ratio by mutableStateOf<Double?>(null)
        val r = Recorder()
        setContent {
            val crop = ImageCrop(100.0, 50.0, 200.0, 100.0)
            ImageCropper(imageSize = image, crop = crop, aspectRatio = ratio, onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() }
        }
        waitForIdle()
        runOnIdle { ratio = 1.0 }
        waitForIdle()
        assertEquals(1, r.changes.size)
        val selection = onNodeWithTag("selection").fetchSemanticsNode().boundsInRoot
        assertEquals(200f, selection.width, 1f)
        assertEquals(200f, selection.height, 1f)
        assertEquals(0f, selection.top, 1f)
    }

    @Test
    fun changingTheRatioTogetherWithAMatchingControlledCropReportsNothing() = runComposeUiTest {
        var ratio by mutableStateOf<Double?>(null)
        var crop by mutableStateOf(ImageCrop(100.0, 50.0, 200.0, 100.0))
        val r = Recorder()
        setContent { ImageCropper(imageSize = image, crop = crop, aspectRatio = ratio, onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() } }
        waitForIdle()
        runOnIdle {
            ratio = 1.0
            crop = ImageCrop(10.0, 20.0, 80.0, 80.0)
        }
        waitForIdle()
        assertTrue(r.changes.isEmpty())
        assertEquals(10f, onNodeWithTag("selection").fetchSemanticsNode().boundsInRoot.left, 1f)
        assertEquals(80f, onNodeWithTag("selection").fetchSemanticsNode().boundsInRoot.width, 1f)
    }

    @Test
    fun draggingTheSelectionMovesTheCropAndCommitsOnceOnRelease() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(
                imageSize = image,
                defaultCrop = ImageCrop(40.0, 20.0, 160.0, 100.0),
                onCropChange = { c, d -> r.changes += c to d.reason },
                onCropCommit = { c, d -> r.commits += c to d.reason },
            ) { Parts() }
        }
        waitForIdle()
        val before = r.changes.size
        onNodeWithTag("selection").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(30f, 20f))
            moveBy(Offset(30f, 20f))
            assertTrue(r.commits.isEmpty())
            release()
        }
        waitForIdle()
        assertTrue(r.changes.size > before)
        assertTrue(r.changes.drop(before).all { it.second == ImageCropperReason.Drag })
        assertCrop(100.0, 60.0, 160.0, 100.0, r.last)
        assertEquals(1, r.commits.size)
        assertEquals(ImageCropperReason.Drag, r.commits.single().second)
        assertCrop(100.0, 60.0, 160.0, 100.0, r.commits.single().first)
    }

    @Test
    fun draggingPastTheImageEdgeClamps() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(imageSize = image, defaultCrop = ImageCrop(40.0, 20.0, 160.0, 100.0), onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() }
        }
        waitForIdle()
        onNodeWithTag("selection").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(2000f, 2000f))
            release()
        }
        waitForIdle()
        assertCrop(240.0, 100.0, 160.0, 100.0, r.last)
    }

    @Test
    fun escapeDuringADragRestoresTheCropWithoutCommit() = runComposeUiTest {
        val r = Recorder()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                ImageCropper(
                    imageSize = image,
                    defaultCrop = ImageCrop(40.0, 20.0, 160.0, 100.0),
                    onCropChange = { c, d -> r.changes += c to d.reason },
                    onCropCommit = { c, d -> r.commits += c to d.reason },
                ) { Parts() }
            }
        }
        waitForIdle()
        onNodeWithTag("selection").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(40f, 0f))
        }
        waitForIdle()
        assertCrop(80.0, 20.0, 160.0, 100.0, r.last)
        onNodeWithTag("selection").focus()
        onNodeWithTag("selection").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertCrop(40.0, 20.0, 160.0, 100.0, r.last)
        onNodeWithTag("selection").performMouseInput { release() }
        waitForIdle()
        assertTrue(r.commits.isEmpty())
    }

    @Test
    fun draggingAHandleResizesFromThatEdgeOrCorner() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(imageSize = image, defaultCrop = ImageCrop(100.0, 50.0, 100.0, 100.0), onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() }
        }
        waitForIdle()
        onNodeWithTag("handle-E").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(50f, 0f))
            release()
        }
        waitForIdle()
        assertCrop(100.0, 50.0, 150.0, 100.0, r.last)
        onNodeWithTag("handle-NW").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(-30f, -20f))
            release()
        }
        waitForIdle()
        assertCrop(70.0, 30.0, 180.0, 120.0, r.last)
    }

    @Test
    fun handlesStopAtTheMinimumSizeAndTheImage() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(
                imageSize = image,
                defaultCrop = ImageCrop(100.0, 50.0, 100.0, 100.0),
                minWidth = 40.0,
                minHeight = 30.0,
                onCropChange = { c, d -> r.changes += c to d.reason },
            ) { Parts() }
        }
        waitForIdle()
        onNodeWithTag("handle-E").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(-500f, 0f))
            release()
        }
        waitForIdle()
        assertEquals(40.0, r.last.width, 0.6)
        onNodeWithTag("handle-S").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(0f, 900f))
            release()
        }
        waitForIdle()
        assertEquals(150.0, r.last.height, 0.6)
    }

    @Test
    fun aFixedAspectRatioIsKeptWhileResizing() = runComposeUiTest {
        val r = Recorder()
        setContent { ImageCropper(imageSize = image, aspectRatio = 2.0, onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() } }
        waitForIdle()
        onNodeWithTag("handle-SE").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(-40f, 5f))
            release()
        }
        waitForIdle()
        near(2.0, r.last.width / r.last.height, 1e-6)
        assertTrue(r.last.width < 320.0)
    }

    @Test
    fun shiftOnACornerOfAFreeCropKeepsItsRatio() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(imageSize = image, defaultCrop = ImageCrop(50.0, 20.0, 100.0, 50.0), onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() }
        }
        waitForIdle()
        onNodeWithTag("handle-SE").performKeyInput { keyDown(Key.ShiftLeft) }
        onNodeWithTag("handle-SE").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(40f, 0f))
            release()
        }
        onNodeWithTag("handle-SE").performKeyInput { keyUp(Key.ShiftLeft) }
        waitForIdle()
        near(2.0, r.last.width / r.last.height, 1e-3)
    }

    @Test
    fun arrowKeysMoveTheSelectionByOnePixelAndShiftByTen() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(
                imageSize = image,
                defaultCrop = ImageCrop(100.0, 50.0, 100.0, 100.0),
                onCropChange = { c, d -> r.changes += c to d.reason },
                onCropCommit = { c, d -> r.commits += c to d.reason },
            ) { Parts() }
        }
        waitForIdle()
        onNodeWithTag("selection").focus()
        onNodeWithTag("selection").performKeyInput { pressKey(Key.DirectionRight) }
        assertCrop(101.0, 50.0, 100.0, 100.0, r.last)
        onNodeWithTag("selection").performKeyInput { pressKey(Key.DirectionDown) }
        assertCrop(101.0, 51.0, 100.0, 100.0, r.last)
        onNodeWithTag("selection").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.DirectionLeft)
            keyUp(Key.ShiftLeft)
        }
        assertCrop(91.0, 51.0, 100.0, 100.0, r.last)
        assertEquals(List(3) { ImageCropperReason.StepKey }, r.commits.map { it.second })
        // Keys are clamped at the edge: nothing to commit.
        onNodeWithTag("selection").performKeyInput {
            keyDown(Key.ShiftLeft)
            repeat(20) { pressKey(Key.DirectionUp) }
            keyUp(Key.ShiftLeft)
        }
        assertEquals(0.0, r.last.y, 0.1)
    }

    @Test
    fun handleArrowKeysMoveItsEdgesOnly() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(imageSize = image, defaultCrop = ImageCrop(100.0, 50.0, 100.0, 100.0), onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() }
        }
        waitForIdle()
        onNodeWithTag("handle-E").focus()
        onNodeWithTag("handle-E").performKeyInput { pressKey(Key.DirectionRight) }
        assertCrop(100.0, 50.0, 101.0, 100.0, r.last)
        // Vertical arrows do nothing on an east handle.
        val count = r.changes.size
        onNodeWithTag("handle-E").performKeyInput { pressKey(Key.DirectionDown) }
        assertEquals(count, r.changes.size)
        onNodeWithTag("handle-N").focus()
        onNodeWithTag("handle-N").performKeyInput { pressKey(Key.DirectionUp) }
        assertCrop(100.0, 49.0, 101.0, 101.0, r.last)
        assertEquals(ImageCropperReason.StepKey, r.changes.last().second)
    }

    @Test
    fun plusAndMinusZoomAboutTheMiddleWithZoomKey() = runComposeUiTest {
        val r = Recorder()
        val states = mutableListOf<ImageCropperState>()
        setContent {
            ImageCropper(imageSize = image, defaultCrop = ImageCrop(0.0, 0.0, 400.0, 200.0), onCropChange = { c, d -> r.changes += c to d.reason }) { s ->
                states += s
                Parts()
            }
        }
        waitForIdle()
        onNodeWithTag("selection").focus()
        onNodeWithTag("selection").performKeyInput { pressKey(Key.Equals) }
        assertEquals(ImageCropperReason.ZoomKey, r.changes.last().second)
        near(1.1, states.last().zoom, 1e-6)
        near(200.0, r.last.x + r.last.width / 2, 0.5)
        near(100.0, r.last.y + r.last.height / 2, 0.5)
        onNodeWithTag("selection").performKeyInput { pressKey(Key.Minus) }
        near(1.0, states.last().zoom, 1e-6)
        // Below 1 there is nothing to do.
        val count = r.changes.size
        onNodeWithTag("selection").performKeyInput { pressKey(Key.Minus) }
        assertEquals(count, r.changes.size)
        repeat(30) { onNodeWithTag("selection").performKeyInput { pressKey(Key.Plus) } }
        near(4.0, states.last().zoom, 1e-6)
    }

    @Test
    fun rKeyRotatesClockwiseAndShiftRCounterclockwise() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(imageSize = image, defaultCrop = ImageCrop(0.0, 0.0, 100.0, 50.0), onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() }
        }
        waitForIdle()
        onNodeWithTag("selection").focus()
        onNodeWithTag("selection").performKeyInput { pressKey(Key.R) }
        assertEquals(ImageCropperReason.RotateKey, r.changes.last().second)
        assertEquals(90, r.last.rotation)
        // The 100x50 top left of a 400x200 image is the 50x100 top right of the turned 200x400 image.
        assertCrop(150.0, 0.0, 50.0, 100.0, r.last)
        onNodeWithTag("selection").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.R)
            keyUp(Key.ShiftLeft)
        }
        assertEquals(0, r.last.rotation)
        assertCrop(0.0, 0.0, 100.0, 50.0, r.last)
    }

    @Test
    fun rotatingTurnsTheImageBoxAndSwapsTheViewportAspect() = runComposeUiTest {
        val states = mutableListOf<ImageCropperState>()
        setContent { ImageCropper(imageSize = image) { s -> states += s; Parts() } }
        waitForIdle()
        onNodeWithTag("rotate").performMouseInput { click() }
        waitForIdle()
        assertEquals(90, states.last().crop!!.rotation)
        assertEquals(0.5, states.last().imageAspect)
        // In a 400x200 viewport the 200x400 displayed image is scaled by 0.5: its (unturned) box stays 200x100.
        val box = onNodeWithTag("image").fetchSemanticsNode().boundsInRoot
        assertEquals(200f, box.width, 1f)
        assertEquals(100f, box.height, 1f)
    }

    @Test
    fun rotateAndFlipButtonsReportTheirReasonsAndKeepAnAspectRatio() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(
                imageSize = image,
                aspectRatio = 1.0,
                onCropChange = { c, d -> r.changes += c to d.reason },
                onCropCommit = { c, d -> r.commits += c to d.reason },
            ) { Parts() }
        }
        waitForIdle()
        onNodeWithTag("rotate").performMouseInput { click() }
        waitForIdle()
        assertEquals(ImageCropperReason.RotatePress, r.changes.last().second)
        assertEquals(ImageCropperReason.RotatePress, r.commits.last().second)
        near(1.0, r.last.width / r.last.height, 1e-6)
        onNodeWithTag("flip-h").performMouseInput { click() }
        waitForIdle()
        assertEquals(ImageCropperReason.FlipPress, r.changes.last().second)
        // After a quarter turn a horizontal mirror is a vertical one of the stored image, so the flags exchange.
        assertTrue(r.last.flipX)
        onNodeWithTag("flip-v").performMouseInput { click() }
        waitForIdle()
        assertTrue(r.last.flipX && r.last.flipY)
    }

    @Test
    fun flippingMirrorsTheCropPosition() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(imageSize = image, defaultCrop = ImageCrop(10.0, 20.0, 100.0, 60.0), onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() }
        }
        waitForIdle()
        onNodeWithTag("flip-h").performMouseInput { click() }
        waitForIdle()
        assertCrop(290.0, 20.0, 100.0, 60.0, r.last)
        onNodeWithTag("flip-v").performMouseInput { click() }
        waitForIdle()
        assertCrop(290.0, 120.0, 100.0, 60.0, r.last)
    }

    @Test
    fun zoomInputSetsTheZoomByPressDragAndKeys() = runComposeUiTest {
        val r = Recorder()
        val states = mutableListOf<ImageCropperState>()
        setContent {
            ImageCropper(
                imageSize = image,
                defaultCrop = ImageCrop(0.0, 0.0, 400.0, 200.0),
                maxZoom = 3.0,
                onCropChange = { c, d -> r.changes += c to d.reason },
                onCropCommit = { c, d -> r.commits += c to d.reason },
            ) { s -> states += s; Parts() }
        }
        waitForIdle()
        onNodeWithTag("zoom").performMouseInput {
            moveTo(Offset(width * 0.5f, height / 2f))
            press()
            moveTo(Offset(width * 0.75f, height / 2f))
            release()
        }
        waitForIdle()
        near(2.5, states.last().zoom, 0.02)
        assertTrue(r.changes.drop(1).all { it.second == ImageCropperReason.ZoomInput })
        assertEquals(1, r.commits.size)
        onNodeWithTag("zoom").focus()
        onNodeWithTag("zoom").performKeyInput { pressKey(Key.MoveEnd) }
        near(3.0, states.last().zoom, 1e-6)
        onNodeWithTag("zoom").performKeyInput { pressKey(Key.MoveHome) }
        near(1.0, states.last().zoom, 1e-6)
        onNodeWithTag("zoom").performKeyInput { pressKey(Key.DirectionRight) }
        near(1.1, states.last().zoom, 1e-6)
        assertEquals("110%", onNodeWithTag("zoom").stateText())
        assertEquals(1f..3f, onNodeWithTag("zoom").prop(SemanticsProperties.ProgressBarRangeInfo)!!.range)
    }

    @Test
    fun accessibilityAdjustsTheZoom() = runComposeUiTest {
        val states = mutableListOf<ImageCropperState>()
        val sources = mutableListOf<ChangeSource>()
        setContent {
            ImageCropper(imageSize = image, defaultCrop = ImageCrop(0.0, 0.0, 400.0, 200.0), onCropChange = { _, d -> sources += d.source }) { s -> states += s; Parts() }
        }
        waitForIdle()
        onNodeWithTag("zoom").performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(2f)) }
        waitForIdle()
        near(2.0, states.last().zoom, 1e-6)
        assertEquals(ChangeSource.Virtual, sources.last())
    }

    @Test
    fun frameModeKeepsTheSelectionFixedAndDraggingPansTheImage() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(
                imageSize = image,
                mode = ImageCropperMode.Frame,
                defaultCrop = ImageCrop(100.0, 50.0, 200.0, 100.0),
                onCropChange = { c, d -> r.changes += c to d.reason },
                onCropCommit = { c, d -> r.commits += c to d.reason },
            ) { Parts() }
        }
        waitForIdle()
        // The frame is the whole viewport (the crop's ratio 2:1 fits 400x200); the image is magnified 2x.
        val sel = onNodeWithTag("selection").fetchSemanticsNode().boundsInRoot
        assertEquals(400f, sel.width, 1f)
        assertEquals(200f, sel.height, 1f)
        onNodeWithTag("handle-E").assertDoesNotExist()
        onNodeWithTag("selection").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(-40f, -20f))
            release()
        }
        waitForIdle()
        // The image follows the pointer: the crop moves the other way, in image pixels (scale 2).
        assertCrop(120.0, 60.0, 200.0, 100.0, r.last)
        assertEquals(ImageCropperReason.Drag, r.commits.last().second)
    }

    @Test
    fun frameModeWheelZoomsTowardThePointerAndCommitsAfterAPause() = runComposeUiTest {
        val r = Recorder()
        val states = mutableListOf<ImageCropperState>()
        setContent {
            ImageCropper(
                imageSize = image,
                mode = ImageCropperMode.Frame,
                defaultCrop = ImageCrop(0.0, 0.0, 400.0, 200.0),
                onCropChange = { c, d -> r.changes += c to d.reason },
                onCropCommit = { c, d -> r.commits += c to d.reason },
            ) { s -> states += s; Parts() }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        onNodeWithTag("viewport").performMouseInput {
            moveTo(Offset(100f, 50f))
            scroll(-3f)
        }
        // Not committed until the wheel pauses.
        assertTrue(r.commits.isEmpty())
        assertEquals(ImageCropperReason.Wheel, r.changes.last().second)
        mainClock.advanceTimeByFrame()
        assertTrue(states.last().zoom > 1.2, "zoom ${states.last().zoom}")
        // The image point under the pointer (100, 50) stays under it: it was a quarter across the crop.
        near(100.0, r.last.x + r.last.width * 0.25, 1.0)
        near(50.0, r.last.y + r.last.height * 0.25, 1.0)
        mainClock.advanceTimeBy(400)
        assertEquals(listOf(ImageCropperReason.Wheel), r.commits.map { it.second })
    }

    @Test
    fun frameModePinchZoomsAndCommitsWhenTheFingersLift() = runComposeUiTest {
        val r = Recorder()
        val states = mutableListOf<ImageCropperState>()
        setContent {
            ImageCropper(
                imageSize = image,
                mode = ImageCropperMode.Frame,
                defaultCrop = ImageCrop(0.0, 0.0, 400.0, 200.0),
                onCropChange = { c, d -> r.changes += c to d.reason },
                onCropCommit = { c, d -> r.commits += c to d.reason },
            ) { s -> states += s; Parts() }
        }
        waitForIdle()
        onNodeWithTag("viewport").performTouchInput {
            pinch(Offset(150f, 100f), Offset(150f, 100f), Offset(250f, 100f), Offset(350f, 100f))
        }
        waitForIdle()
        assertTrue(r.changes.any { it.second == ImageCropperReason.Pinch })
        assertTrue(states.last().zoom > 1.5, "zoom ${states.last().zoom}")
        assertEquals(ImageCropperReason.Pinch, r.commits.last().second)
    }

    @Test
    fun uncontrolledCancelRefusesTheChange() = runComposeUiTest {
        val states = mutableListOf<ImageCropperState>()
        setContent {
            ImageCropper(
                imageSize = image,
                defaultCrop = ImageCrop(100.0, 50.0, 100.0, 100.0),
                onCropChange = { _, d -> if (d.reason != ImageCropperReason.ImageLoad) d.cancel() },
            ) { s -> states += s; Parts() }
        }
        waitForIdle()
        onNodeWithTag("selection").focus()
        onNodeWithTag("selection").performKeyInput { pressKey(Key.DirectionRight) }
        assertCrop(100.0, 50.0, 100.0, 100.0, states.last().crop)
    }

    @Test
    fun controlledCropFollowsTheOwnerAndARefusalReverts() = runComposeUiTest {
        var crop by mutableStateOf(ImageCrop(100.0, 50.0, 100.0, 100.0))
        var accept = false
        val calls = mutableListOf<ImageCrop>()
        val states = mutableListOf<ImageCropperState>()
        setContent {
            ImageCropper(imageSize = image, crop = crop, onCropChange = { c, _ ->
                calls += c
                if (accept) crop = c
            }) { s -> states += s; Parts() }
        }
        waitForIdle()
        onNodeWithTag("selection").focus()
        onNodeWithTag("selection").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(1, calls.size)
        assertCrop(100.0, 50.0, 100.0, 100.0, states.last().crop)
        accept = true
        onNodeWithTag("selection").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertCrop(101.0, 50.0, 100.0, 100.0, crop)
        runOnIdle { crop = ImageCrop(5.0, 5.0, 50.0, 40.0) }
        waitForIdle()
        assertCrop(5.0, 5.0, 50.0, 40.0, states.last().crop)
    }

    @Test
    fun disabledIgnoresPointerAndKeysAndDisablesTheButtons() = runComposeUiTest {
        val r = Recorder()
        setContent {
            ImageCropper(imageSize = image, disabled = true, defaultCrop = ImageCrop(100.0, 50.0, 100.0, 100.0), onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() }
        }
        waitForIdle()
        val initial = r.changes.size
        onNodeWithTag("selection").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(30f, 0f))
            release()
        }
        onNodeWithTag("rotate").performMouseInput { click() }
        waitForIdle()
        assertEquals(initial, r.changes.size)
        assertTrue(onNodeWithTag("rotate").prop(SemanticsProperties.Disabled) != null)
        assertTrue(onNodeWithTag("zoom").prop(SemanticsProperties.Disabled) != null)
        assertTrue(onNodeWithTag("selection").prop(SemanticsProperties.Disabled) != null)
    }

    @Test
    fun controllerReadsAndWritesTheCropWithImperativeReason() = runComposeUiTest {
        val r = Recorder()
        lateinit var controller: com.mikepenz.uisdk.core.change.Controller<ImageCropperApi>
        setContent {
            controller = rememberImageCropperController()
            ImageCropper(imageSize = image, controller = controller, defaultCrop = ImageCrop(100.0, 50.0, 100.0, 100.0), maxZoom = 3.0, onCropChange = { c, d -> r.changes += c to d.reason }) { Parts() }
        }
        waitForIdle()
        runOnIdle {
            val api = controller.target!!
            assertEquals(100.0, api.crop!!.x)
            assertTrue(api.setCrop(ImageCrop(10.0, 10.0, 50.0, 50.0)))
            assertFalse(api.setCrop(ImageCrop(10.0, 10.0, 50.0, 50.0)))
            assertTrue(api.rotate())
            assertEquals(90, api.crop!!.rotation)
            assertTrue(api.rotate(-1))
            assertTrue(api.flip())
            assertTrue(api.flip(FlipDirection.Vertical))
            assertTrue(api.setZoom(2.0))
            assertEquals(2.0, api.zoom, 1e-6)
            api.focus()
        }
        waitForIdle()
        assertTrue(r.changes.drop(1).all { it.second == ImageCropperReason.Imperative })
        assertTrue(onNodeWithTag("selection").hasFocus())
    }

    @Test
    fun semanticsAnnounceTheCropAndLabelTheHandles() = runComposeUiTest {
        setContent { ImageCropper(imageSize = image, defaultCrop = ImageCrop(40.0, 20.0, 320.0, 160.0)) { Parts() } }
        waitForIdle()
        assertEquals("Crop 320 by 160 at 40, 20", onNodeWithTag("selection").stateText())
        assertEquals(listOf("Crop selection"), onNodeWithTag("selection").prop(SemanticsProperties.ContentDescription))
        assertEquals(listOf("Resize ne"), onNodeWithTag("handle-NE").prop(SemanticsProperties.ContentDescription))
        assertNotNull(onNodeWithTag("selection").prop(SemanticsProperties.ProgressBarRangeInfo))
        listOf(
            "image-cropper", "image-cropper-viewport", "image-cropper-image", "image-cropper-selection", "image-cropper-grid",
            "image-cropper-handle", "image-cropper-zoom", "image-cropper-rotate", "image-cropper-flip",
        ).forEach { assertTrue(onAllNodes(hasSlot(it)).fetchSemanticsNodes().isNotEmpty(), it) }
    }

    @Test
    fun theViewportAspectComesFromTheDisplayedImage() = runComposeUiTest {
        val states = mutableListOf<ImageCropperState>()
        setContent { ImageCropper(imageSize = ImageSize(300, 100)) { s -> states += s; Parts() } }
        waitForIdle()
        assertEquals(3.0, states.last().imageAspect)
        assertEquals(ImageCropperMode.Box, states.last().mode)
        assertEquals(ImageCropperShape.Rectangle, states.last().shape)
    }

    @Test
    fun draggingStateIsExposedWhileThePointerIsDown() = runComposeUiTest {
        val states = mutableListOf<ImageCropperState>()
        setContent { ImageCropper(imageSize = image, defaultCrop = ImageCrop(100.0, 50.0, 100.0, 100.0), shape = ImageCropperShape.Circle) { s -> states += s; Parts() } }
        waitForIdle()
        onNodeWithTag("selection").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(10f, 0f))
        }
        waitForIdle()
        assertTrue(states.last().dragging)
        assertEquals(ImageCropperShape.Circle, states.last().shape)
        onNodeWithTag("selection").performMouseInput { release() }
        waitForIdle()
        assertFalse(states.last().dragging)
    }
}
