package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.compose.layer.PersistentLayer
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Data that changes in the frame that first composes handed over content reaches it, although the call site sits in a
 * composition of its own (BoxWithConstraints here; navigation and lazy items alike) and the host composes the content.
 */
@OptIn(ExperimentalTestApi::class)
class PopupHandoverTest {
    private enum class Slot { Content, KeptMounted, Backdrop, Viewport, Persistent }

    private var rows by mutableStateOf(0)
    private var open by mutableStateOf(false)

    /** [slot] shows [rows], captured as a value by a lambda of the BoxWithConstraints composition. */
    @Composable
    private fun Scene(slot: Slot, modal: Boolean) {
        PopupHost(Modifier.fillMaxSize()) {
            BoxWithConstraints {
                val n = rows
                if (!open) return@BoxWithConstraints
                if (slot == Slot.Persistent) {
                    PersistentLayer { BasicText("$n rows") }
                    return@BoxWithConstraints
                }
                val popup = rememberPopup(if (modal) dialogPreset else popoverPreset, defaultOpen = true)
                when (slot) {
                    Slot.Content -> PopupContent(popup) { BasicText("$n rows") }
                    Slot.KeptMounted -> PopupContent(popup, keepMounted = true) { BasicText("$n rows") }
                    Slot.Backdrop -> PopupContent(popup, backdrop = { BasicText("$n rows") }) { BasicText("content") }
                    else -> PopupContent(
                        popup,
                        viewport = { _, content ->
                            BasicText("$n rows")
                            content()
                        },
                    ) { BasicText("content") }
                }
            }
        }
    }

    private fun ComposeUiTest.shown(rows: Int): Int = onAllNodesWithText("$rows rows").fetchSemanticsNodes().size

    /** The data arrives 0 to 4 frames after opening; one of those is the frame that composes the content. */
    private fun dataArrivingWhileOpeningIsShown(slot: Slot, modal: Boolean = false) = runComposeUiTest {
        // One run with a fresh composition for each frame count: on web a test can only return one runComposeUiTest.
        var generation by mutableStateOf<Int?>(null)
        mainClock.autoAdvance = false
        setContent { generation?.let { key(it) { Scene(slot, modal) } } }
        val stale = (0..4).filter { frames ->
            runOnUiThread { generation = null }
            mainClock.advanceTimeByFrame()
            rows = 0
            open = false
            runOnUiThread { generation = frames }
            // The first frame composes the scene, the second runs what that started.
            mainClock.advanceTimeByFrame()
            mainClock.advanceTimeByFrame()
            runOnUiThread { open = true }
            repeat(frames) { mainClock.advanceTimeByFrame() }
            runOnUiThread { rows = 3 }
            mainClock.advanceTimeBy(1_000)
            var lost = shown(3) != 1
            // And it keeps following later changes.
            runOnUiThread { rows = 4 }
            mainClock.advanceTimeBy(1_000)
            lost || shown(4) != 1
        }
        assertEquals(emptyList(), stale, "frame counts after which the $slot kept old data")
    }

    @Test
    fun modalContent() = dataArrivingWhileOpeningIsShown(Slot.Content, modal = true)

    @Test
    fun nonModalContent() = dataArrivingWhileOpeningIsShown(Slot.Content)

    @Test
    fun keptMountedContent() = dataArrivingWhileOpeningIsShown(Slot.KeptMounted)

    @Test
    fun backdrop() = dataArrivingWhileOpeningIsShown(Slot.Backdrop, modal = true)

    @Test
    fun viewport() = dataArrivingWhileOpeningIsShown(Slot.Viewport, modal = true)

    @Test
    fun persistentLayerContent() = dataArrivingWhileOpeningIsShown(Slot.Persistent)

    /** The price of it: one more composition after the first, and no more. */
    @Test
    fun contentIsComposedOnceMoreAfterOpening() = runComposeUiTest {
        var compositions = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(popoverPreset, open = open)
                PopupContent(popup) { SideEffect { compositions++ } }
            }
        }
        open = true
        waitForIdle()
        assertEquals(2, compositions)
    }
}
