package com.mikepenz.uisdk.compose.drag

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class DragPreviewTest {
    @Test
    fun aPreviewedDragCarriesACopyWhileTheItemKeepsItsPlaceAndSteps() = runComposeUiTest {
        lateinit var handle: ReorderHandle
        lateinit var preview: DragPreviewHandle
        var steps = 0
        setContent {
            DragPreviewHost {
                preview = LocalDragPreview.current!!
                handle = rememberReorder(
                    defaultValue = listOf("a", "b", "c"),
                    preview = true,
                    step = { commit ->
                        steps++
                        commit()
                    },
                )
                Column { for (k in handle.order) key(k) { Box(Modifier.testTag(k).size(100.dp, 50.dp).reorderItem(handle, k)) } }
            }
        }
        onNodeWithTag("a").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(0f, 30f))
            moveBy(Offset(0f, 30f))
        }
        runOnIdle {
            val info = assertNotNull(preview.info)
            assertEquals("a", info.key)
            assertEquals(Offset(0f, 60f), info.position)
            assertEquals(1, info.count)
        }
        // The item sits where it would drop instead of following the pointer.
        assertEquals(50f, onNodeWithTag("a").fetchSemanticsNode().boundsInRoot.top)
        onNodeWithTag("a").performMouseInput { release() }
        runOnIdle {
            assertNull(preview.info)
            assertEquals(listOf("b", "a", "c"), handle.order)
            assertEquals(true, steps > 0)
        }
    }

    @Test
    fun theStandalonePreviewStartsMovesAndRemoves() = runComposeUiTest {
        lateinit var preview: DragPreviewHandle
        setContent {
            DragPreviewHost {
                preview = LocalDragPreview.current!!
                Box(Modifier.testTag("chip").size(40.dp).dragPreviewSource(preview, "chip"))
            }
        }
        runOnIdle {
            assertEquals(false, preview.start("missing", Offset.Zero))
            assertEquals(true, preview.start("chip", Offset(10f, 10f), count = 3))
            preview.move(Offset(30f, 15f))
            assertEquals(Offset(20f, 5f), preview.info?.position)
            assertEquals(3, preview.info?.count)
        }
        waitForIdle()
        runOnIdle {
            preview.remove()
            assertNull(preview.info)
        }
    }
}
