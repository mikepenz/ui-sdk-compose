package com.mikepenz.uisdk.components.imagecropper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ImageCropperPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<ImageCropperReason>()
    private var held: ImageCropperApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) {
            assertReplaceable(
                "image-cropper", "image-cropper-viewport", "image-cropper-image", "image-cropper-selection", "image-cropper-grid",
                "image-cropper-handle", "image-cropper-zoom", "image-cropper-rotate", "image-cropper-flip",
            )
        }
    }

    @Test
    fun ownPartsCropTheSameImage() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        waitForIdle()
        heard.clear()
        val before = held?.crop
        slot("image-cropper-selection").focus()
        press(Key.DirectionRight)
        assertEquals(before?.x?.plus(1.0), held?.crop?.x)
        slot("image-cropper-rotate").performMouseInput { click() }
        slot("image-cropper-flip").performMouseInput { click() }
        assertEquals(listOf(ImageCropperReason.StepKey, ImageCropperReason.RotatePress, ImageCropperReason.FlipPress), heard)
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        ImageCropper(
            imageSize = ImageSize(400, 200),
            modifier = parts.modifier("image-cropper"),
            onCropChange = { _, details -> heard += details.reason },
            render = parts.render("image-cropper"),
        ) {
            held = api
            Column {
                ImageCropperViewport(parts.modifier("image-cropper-viewport").size(400.dp, 200.dp), render = parts.render("image-cropper-viewport")) {
                    ImageCropperImage(parts.modifier("image-cropper-image"), render = parts.render("image-cropper-image")) {
                        Box(Modifier.fillMaxSize())
                    }
                    ImageCropperSelection(parts.modifier("image-cropper-selection"), render = parts.render("image-cropper-selection")) {
                        ImageCropperGrid(parts.modifier("image-cropper-grid"), render = parts.render("image-cropper-grid")) {
                            Box(Modifier.size(2.dp))
                        }
                        ImageCropperHandle(
                            HandlePosition.SE,
                            parts.modifier("image-cropper-handle").size(10.dp),
                            render = parts.render("image-cropper-handle"),
                        ) { Box(Modifier.size(2.dp)) }
                    }
                }
                ImageCropperZoom(parts.modifier("image-cropper-zoom").size(200.dp, 20.dp), render = parts.render("image-cropper-zoom")) {
                    Box(Modifier.size(2.dp))
                }
                Row {
                    ImageCropperRotate(parts.modifier("image-cropper-rotate").size(24.dp), render = parts.render("image-cropper-rotate")) {
                        BasicText("r")
                    }
                    ImageCropperFlip(
                        modifier = parts.modifier("image-cropper-flip").size(24.dp),
                        render = parts.render("image-cropper-flip"),
                    ) { BasicText("f") }
                }
            }
        }
    }
}
