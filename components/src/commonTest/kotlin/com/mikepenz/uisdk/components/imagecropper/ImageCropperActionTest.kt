package com.mikepenz.uisdk.components.imagecropper

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class ImageCropperActionTest {
    private var crop: ImageCrop? = null
    private val changes = mutableListOf<Pair<ImageCropperReason, ChangeSource>>()
    private val commits = mutableListOf<Pair<ImageCropperReason, ChangeSource>>()

    @Composable
    private fun Demo(
        size: ImageSize? = ImageSize(400, 200),
        mode: ImageCropperMode = ImageCropperMode.Box,
        disabled: Boolean = false,
        cancel: Boolean = false,
    ) {
        ImageCropper(
            imageSize = size,
            mode = mode,
            disabled = disabled,
            onCropChange = { next, details ->
                if (details.reason != ImageCropperReason.ImageLoad) {
                    changes += details.reason to details.source
                    if (cancel) details.cancel()
                }
                if (!details.canceled) crop = next
            },
            onCropCommit = { _, details -> commits += details.reason to details.source },
        ) {}
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(
            listOf("setCrop(x,y,width,height)", "rotate(direction)", "flip(axis)", "setZoom(zoom)"),
            actionRow("image-cropper"),
        )
    }

    @Test
    fun itEditsAndCommitsAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        waitForIdle()
        assertNull(runAction("image-cropper", "setCrop", "10", "20", "100", "50"))
        assertEquals(ImageCrop(10.0, 20.0, 100.0, 50.0), crop)
        assertNull(runAction("image-cropper", "setCrop", "10", "20", "100", "50"), "already there")
        assertNull(runAction("image-cropper", "flip", "Horizontal"))
        assertEquals(ImageCrop(290.0, 20.0, 100.0, 50.0, flipX = true), crop)
        assertNull(runAction("image-cropper", "rotate", "clockwise"))
        assertEquals(90, crop?.rotation)
        assertNull(runAction("image-cropper", "rotate", "counterclockwise"))
        assertNull(runAction("image-cropper", "setZoom", "2"))
        val expected = List(5) { ImageCropperReason.Imperative to ChangeSource.Agent }
        assertEquals(expected, changes)
        assertEquals(expected, commits)
    }

    @Test
    fun itTakesOnlyWhatAPersonCouldSelect() = runComposeUiTest {
        setContent { Demo() }
        waitForIdle()
        assertEquals("the value is out of range", runAction("image-cropper", "setCrop", "0", "0", "500", "200"))
        assertEquals("the value is out of range", runAction("image-cropper", "setCrop", "350", "0", "100", "100"))
        assertEquals("the value is out of range", runAction("image-cropper", "setZoom", "9"))
        assertEquals("the value is out of range", runAction("image-cropper", "setZoom", "0.5"))
        assertEquals("it does not take these arguments", runAction("image-cropper", "rotate", "left"))
        assertEquals("it does not take these arguments", runAction("image-cropper", "flip", "diagonal"))
        assertEquals(emptyList(), changes)
    }

    @Test
    fun aFrameKeepsItsRatio() = runComposeUiTest {
        setContent { Demo(mode = ImageCropperMode.Frame) }
        waitForIdle()
        assertEquals("that is not possible now", runAction("image-cropper", "setCrop", "0", "0", "100", "100"))
        assertEquals("the value is out of range", runAction("image-cropper", "setCrop", "0", "0", "40", "20"), "past the largest zoom")
        assertNull(runAction("image-cropper", "setCrop", "0", "0", "200", "100"))
    }

    private fun refused(why: String, content: @Composable ImageCropperActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        waitForIdle()
        assertEquals(why, runAction("image-cropper", "flip", "horizontal"))
        assertEquals(why, runAction("image-cropper", "setCrop", "0", "0", "100", "50"))
        assertEquals(emptyList(), commits)
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { Demo(disabled = true) }

    @Test
    fun oneWithoutAnImageRefuses() = refused("that is not possible now") { Demo(size = null) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(cancel = true) }
}
