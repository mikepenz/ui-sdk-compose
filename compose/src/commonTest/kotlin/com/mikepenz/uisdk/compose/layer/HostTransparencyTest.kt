package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.popup.tooltipPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A full size [PopupHost] placed as a sibling overlay above the page must not take the page's pointer input. */
@OptIn(ExperimentalTestApi::class)
class HostTransparencyTest {
    @Test
    fun aClosedFullSizeHostOverlayLetsClicksReachTheContentUnderneath() = runComposeUiTest {
        var clicks = 0
        setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("under").fillMaxSize().clickable { clicks++ })
                PopupHost(Modifier.fillMaxSize()) {}
            }
        }
        onNodeWithTag("under").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, clicks)
    }

    @Test
    fun aClosedHostOverlaySiblingAboveAnotherHostLetsClicksReachTheLowerHostsContent() = runComposeUiTest {
        var clicks = 0
        setContent {
            Box(Modifier.fillMaxSize()) {
                PopupHost(Modifier.fillMaxSize()) {
                    Box(Modifier.testTag("under").fillMaxSize().clickable { clicks++ })
                }
                PopupHost(Modifier.fillMaxSize()) {}
            }
        }
        onNodeWithTag("under").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, clicks)
    }

    @Test
    fun aClosedHostOverlaySiblingWithPassiveContentAboveAnotherHostLetsClicksReachTheLowerHostsContent() = runComposeUiTest {
        var clicks = 0
        setContent {
            Box(Modifier.fillMaxSize()) {
                PopupHost(Modifier.fillMaxSize()) {
                    Box(Modifier.testTag("under").fillMaxSize().clickable { clicks++ })
                }
                PopupHost(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize())
                    val popup = rememberPopup(popoverPreset)
                    Box(Modifier.size(10.dp).popupTrigger(popup))
                }
            }
        }
        onNodeWithTag("under").performMouseInput { click(androidx.compose.ui.geometry.Offset(300f, 300f)) }
        waitForIdle()
        assertEquals(1, clicks)
    }

    @Test
    fun aClickOnPointerHandlingContentOfASiblingOverlayHostDoesNotReachTheHostBelow() = runComposeUiTest {
        var under = 0
        var gate = 0
        setContent {
            Box(Modifier.fillMaxSize()) {
                PopupHost(Modifier.fillMaxSize()) {
                    Box(Modifier.testTag("under").fillMaxSize().clickable { under++ })
                }
                PopupHost(Modifier.fillMaxSize()) {
                    Box(Modifier.testTag("gate").fillMaxSize().clickable { gate++ })
                }
            }
        }
        onNodeWithTag("under").performMouseInput { click() }
        waitForIdle()
        assertEquals("under=0 gate=1", "under=$under gate=$gate")
    }

    @Test
    fun onlyTheAreaOfPointerHandlingHostContentIsOpaqueTheRestOfTheHostStaysTransparent() = runComposeUiTest {
        var under = 0
        var gate = 0
        setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("under").fillMaxSize().clickable { under++ })
                PopupHost(Modifier.fillMaxSize()) {
                    Box(Modifier.testTag("gate").size(100.dp).clickable { gate++ })
                }
            }
        }
        onNodeWithTag("gate").performMouseInput { click() }
        waitForIdle()
        assertEquals("under=0 gate=1", "under=$under gate=$gate")
        onNodeWithTag("under").performMouseInput { click(androidx.compose.ui.geometry.Offset(600f, 500f)) }
        waitForIdle()
        assertEquals("under=1 gate=1", "under=$under gate=$gate")
    }

    @Test
    fun aHostCanOptInToLetPressesOnItsContentAlsoReachTheSiblingsBelow() = runComposeUiTest {
        var under = 0
        setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("under").fillMaxSize().clickable { under++ })
                PopupHost(Modifier.fillMaxSize(), contentPassesThrough = true) {
                    Box(Modifier.testTag("gate").size(100.dp).clickable { })
                }
            }
        }
        onNodeWithTag("gate").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, under)
    }

    @Test
    fun aPressOnPointerHandlingHostContentStillDismissesAnOpenPopoverAndTheTargetBelowIsNotClicked() = runComposeUiTest {
        var under = 0
        lateinit var handle: PopupHandle
        setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("under").fillMaxSize().clickable { under++ })
                PopupHost(Modifier.fillMaxSize()) {
                    val popup = rememberPopup(popoverPreset, defaultOpen = true)
                    handle = popup
                    Box(Modifier.offset(400.dp, 100.dp).size(80.dp, 30.dp).popupTrigger(popup))
                    Box(Modifier.testTag("gate").offset(0.dp, 300.dp).size(100.dp).clickable { })
                    PopupContent(popup) { Box(Modifier.size(120.dp, 60.dp)) }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("gate").performMouseInput { click() }
        waitForIdle()
        assertFalse(handle.open, "the host still observes the press")
        assertEquals(0, under)
    }

    @Test
    fun aHostOverlayWithAnOpenNonModalPopoverDismissesOnAnOutsidePressAndTheClickStillReachesTheTarget() = runComposeUiTest {
        var clicks = 0
        lateinit var handle: PopupHandle
        val log = mutableListOf<String>()
        setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("under").size(300.dp).clickable { clicks++ })
                PopupHost(Modifier.fillMaxSize()) {
                    val popup = rememberPopup(popoverPreset, onOpenChange = { open, details -> log += "$open:${details.reason.id}" })
                    handle = popup
                    Box(Modifier.offset(400.dp, 100.dp).size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup))
                    PopupContent(popup) { Box(Modifier.testTag("content").size(120.dp, 60.dp)) }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(handle.open)
        assertEquals(0, clicks, "the trigger press is not a press on the target")
        onNodeWithTag("under").performMouseInput { click() }
        waitForIdle()
        assertFalse(handle.open, "outside press dismissed it")
        assertEquals(1, clicks, "and was not consumed")
        assertEquals(listOf("true:trigger-press", "false:outside-press"), log)
    }

    @Test
    fun aClickInsideAnOpenNonModalPopoverDoesNotReachTheTargetBelow() = runComposeUiTest {
        var clicks = 0
        setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("under").fillMaxSize().clickable { clicks++ })
                PopupHost(Modifier.fillMaxSize()) {
                    val popup = rememberPopup(popoverPreset, defaultOpen = true)
                    Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).popupTrigger(popup))
                    PopupContent(popup) { Box(Modifier.testTag("content").size(120.dp, 60.dp).clickable { }) }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("content").performMouseInput { click() }
        waitForIdle()
        assertEquals(0, clicks)
    }

    @Test
    fun aModalDialogOverlayBlocksTheContentUnderneathAndSwallowsTheOutsidePress() = runComposeUiTest {
        var clicks = 0
        lateinit var handle: PopupHandle
        setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("under").fillMaxSize().clickable { clicks++ })
                PopupHost(Modifier.fillMaxSize()) {
                    val popup = rememberPopup(dialogPreset, defaultOpen = true)
                    handle = popup
                    PopupContent(popup) { Box(Modifier.testTag("content").size(120.dp, 60.dp)) }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("under").performMouseInput { click(androidx.compose.ui.geometry.Offset(600f, 500f)) }
        waitForIdle()
        assertEquals(0, clicks, "modal swallows the outside press")
        assertFalse(handle.open, "and dismisses")
    }

    @Test
    fun aHostOverlayStillTracksThePointerKindAndHoverTooltipsDoNotBlockClicks() = runComposeUiTest {
        var clicks = 0
        setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("under").fillMaxSize().clickable { clicks++ })
                PopupHost(Modifier.fillMaxSize()) {
                    val popup = rememberPopup(tooltipPreset, defaultOpen = true)
                    Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).popupTrigger(popup))
                    PopupContent(popup) { Box(Modifier.size(20.dp)) }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("under").performMouseInput { click(androidx.compose.ui.geometry.Offset(600f, 500f)) }
        waitForIdle()
        assertEquals(1, clicks)
    }

    @Test
    fun aTouchOutsidePressOnAHostOverlayDismissesOnReleaseAndStillClicksTheTarget() = runComposeUiTest {
        var clicks = 0
        lateinit var handle: PopupHandle
        setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("under").size(300.dp).clickable { clicks++ })
                PopupHost(Modifier.fillMaxSize()) {
                    val popup = rememberPopup(popoverPreset, defaultOpen = true)
                    handle = popup
                    Box(Modifier.offset(400.dp, 100.dp).size(80.dp, 30.dp).popupTrigger(popup))
                    PopupContent(popup) { Box(Modifier.testTag("content").size(120.dp, 60.dp)) }
                }
            }
        }
        waitForIdle()
        assertTrue(handle.open)
        onNodeWithTag("under").performTouchInput { click() }
        waitForIdle()
        assertFalse(handle.open)
        assertEquals(1, clicks)
    }
}
