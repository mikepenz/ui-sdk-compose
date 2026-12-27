package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlinx.coroutines.Deferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalTestApi::class)
class PopupPartsTest {
    @Test
    fun closeTitleAndDescriptionBindings() = runComposeUiTest {
        val log = ChangeLog()
        var handle: PopupHandle? = null
        setContent {
            PopupScene(
                dialogPreset,
                onHandle = { handle = it },
                rememberHandle = { rememberPopup(dialogPreset, onOpenChange = log::record) },
                popupContent = { popup ->
                    PopupContent(popup) {
                        Column(Modifier.testTag("content")) {
                            Box(Modifier.popupTitle(popup, "Rename").size(20.dp))
                            Box(Modifier.popupDescription(popup, "Pick a new name").size(20.dp))
                            Box(Modifier.testTag("close").popupClose(popup, "done").size(20.dp))
                        }
                    }
                },
            )
        }
        var result: Deferred<com.mikepenz.uisdk.core.popup.PopupResult>? = null
        runOnIdle { result = handle?.open() }
        waitForIdle()
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Rename")).assertExists()
        onNode(SemanticsMatcher.expectValue(PopupSemantics.Description, "Pick a new name")).assertExists()
        onNodeWithTag("close").performMouseInput { click() }
        waitForIdle()
        assertEquals("false:close-press", log.entries.last())
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        assertEquals("done", assertNotNull(result).getCompleted().returnValue)

        runOnIdle { handle?.open() }
        waitForIdle()
        onNodeWithTag("close").requestFocus()
        onNodeWithTag("close").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("false:close-press", log.entries.last())
    }

    @Test
    fun aViewportLaysOutTheContentItself() = runComposeUiTest {
        var handle: PopupHandle? = null
        setContent {
            PopupScene(
                popoverPreset,
                onHandle = { handle = it },
                popupContent = { popup ->
                    PopupContent(popup, viewport = { _, content -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) { content() } }) {
                        Box(Modifier.testTag("content").size(50.dp))
                    }
                },
            )
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        val position = onNodeWithTag("content").fetchSemanticsNode().positionInRoot
        assertEquals(androidx.compose.ui.geometry.Offset.Zero, position)
        assertEquals(null, handle?.placement)
    }
}
