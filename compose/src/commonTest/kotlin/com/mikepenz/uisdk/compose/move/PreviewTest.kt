package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class PreviewTest {
    private val chosen = mutableListOf<String>()
    private lateinit var binding: PreviewHandle

    private fun androidx.compose.ui.test.ComposeUiTest.scene() = setContent {
        binding = rememberPreview(defaultValue = "a", onValueChange = { key, _ -> chosen += key })
        Column {
            Row(Modifier.previewGroup(binding)) {
                for (key in listOf("a", "b", "c")) Box(Modifier.testTag(key).size(50.dp).previewOption(binding, key).focusable())
            }
            Box(Modifier.testTag("away").size(50.dp).focusable())
        }
    }

    @Test
    fun hoverPreviewsAndLeavingPutsItBack() = runComposeUiTest {
        scene()
        onNodeWithTag("b").performMouseInput { moveTo(center) }
        runOnIdle {
            assertEquals("b", binding.preview)
            assertEquals("b", binding.shown)
            assertEquals("a", binding.value)
        }
        onNodeWithTag("away").performMouseInput { moveTo(center) }
        runOnIdle {
            assertNull(binding.preview)
            assertEquals("a", binding.shown)
        }
    }

    @Test
    fun aPressSlidesAcrossOptionsAndReleaseChooses() = runComposeUiTest {
        scene()
        onNodeWithTag("b").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(30f, 0f))
            moveBy(Offset(20f, 0f))
        }
        runOnIdle { assertEquals("c", binding.preview) }
        onNodeWithTag("b").performMouseInput { release() }
        runOnIdle {
            assertEquals("c", binding.value)
            assertEquals(listOf("c"), chosen)
            assertNull(binding.preview)
        }
    }

    @Test
    fun keyboardFocusPreviewsEscapePutsBackAndEnterKeeps() = runComposeUiTest {
        scene()
        onNodeWithTag("b").requestFocus()
        runOnIdle { assertEquals("b", binding.preview) }
        onNodeWithTag("b").performKeyInput { pressKey(Key.Escape) }
        runOnIdle { assertNull(binding.preview) }
        onNodeWithTag("c").requestFocus()
        onNodeWithTag("c").performKeyInput { pressKey(Key.Enter) }
        runOnIdle {
            assertEquals("c", binding.value)
            assertEquals(listOf("c"), chosen)
        }
    }
}
