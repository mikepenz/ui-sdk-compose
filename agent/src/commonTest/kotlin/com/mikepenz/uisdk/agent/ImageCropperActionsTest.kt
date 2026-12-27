@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.imagecropper.ImageCropper
import com.mikepenz.uisdk.components.imagecropper.ImageSize
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("image-cropper.flip")

abstract class ImageCropperActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<Boolean, ChangeSource>>()

    @Composable
    private fun Demo() {
        ImageCropper(
            imageSize = ImageSize(400, 200),
            modifier = Modifier.agentLabel("Avatar"),
            onCropCommit = { next, details -> changes += next.flipX to details.source },
        ) {}
    }

    @Test
    fun theListedActionMirrorsTheImage() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Demo() }) {
        assertTrue("run=[flip(axis)]" in snapshot(), snapshot())
        ok(runStep("Avatar", "flip", "horizontal"))
        assertEquals(listOf(true to ChangeSource.Agent), changes)
    }
}

class SemanticsImageCropperActionsTest : ImageCropperActionsTest(Via.Semantics)

class RegistryImageCropperActionsTest : ImageCropperActionsTest(Via.Registry)
