package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.menuPreset
import kotlin.test.Test
import kotlin.test.assertEquals

/** Android's Back button and gesture close popups and layers, innermost first. */
@OptIn(ExperimentalTestApi::class)
class BackNavigationTest {
    private val log = mutableListOf<String>()
    private var pageBacks = 0
    private val input = DirectNavigationEventInput()
    private val owner = object : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher()
    }

    /** The app's own navigation, registered before any popup exists. */
    private val pageHandler = object : NavigationEventHandler<NavigationEventInfo>(NavigationEventInfo.None, true) {
        override fun onBackCompleted() {
            pageBacks++
        }
    }

    private var suppressed by mutableStateOf(false)

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        owner.navigationEventDispatcher.addInput(input)
        owner.navigationEventDispatcher.addHandler(pageHandler)
        setContent {
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                PopupHost(Modifier.fillMaxSize(), suppressed = suppressed) { content() }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.back() {
        runOnIdle { input.backCompleted() }
        waitForIdle()
    }

    @Composable
    private fun logged(name: String, popup: PopupHandle) {
        PopupContent(popup) { Box(Modifier.testTag(name).size(40.dp)) }
    }

    @Test
    fun aBackHandlerInTheContentStaysAboveThePopupAfterSuppression() = runComposeUiTest {
        var dialog: PopupHandle? = null
        var handled = 0
        show {
            val popup = rememberPopup(dialogPreset)
            dialog = popup
            PopupContent(popup) {
                NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None)) { handled++ }
                Box(Modifier.size(100.dp))
            }
        }
        runOnIdle { dialog!!.setOpen(true) }
        waitForIdle()
        back()
        assertEquals(1, handled)
        suppressed = true
        waitForIdle()
        suppressed = false
        waitForIdle()
        back()
        assertEquals(2, handled)
        assertEquals(true, dialog!!.open)
    }

    @Test
    fun backClosesTheInnermostPopupFirstAndThenReachesTheApp() = runComposeUiTest {
        var dialog: PopupHandle? = null
        var menu: PopupHandle? = null
        show {
            val outer = rememberPopup(dialogPreset, onOpenChange = { o, d -> log += "dialog:$o:${d.reason.id}" })
            val inner = rememberPopup(menuPreset, onOpenChange = { o, d -> log += "menu:$o:${d.reason.id}" })
            dialog = outer
            menu = inner
            PopupContent(outer) {
                Box(Modifier.size(100.dp))
                logged("menu", inner)
            }
        }
        runOnIdle { dialog!!.setOpen(true) }
        waitForIdle()
        runOnIdle { menu!!.setOpen(true) }
        waitForIdle()
        log.clear()
        back()
        assertEquals(listOf("menu:false:${PopupReason.Back.id}"), log)
        back()
        assertEquals("dialog:false:${PopupReason.Back.id}", log.last())
        assertEquals(2, log.size)
        assertEquals(0, pageBacks)
        back()
        assertEquals(1, pageBacks, "without a popup Back belongs to the app again")
    }

    @Test
    fun aPopupThatRefusesDismissalKeepsBackFromTheApp() = runComposeUiTest {
        var attempts = 0
        show {
            val popup = rememberPopup(dialogPreset, defaultOpen = true, dismissible = false, onDismissAttempt = { attempts++ })
            logged("dialog", popup)
        }
        back()
        assertEquals(1, attempts)
        assertEquals(0, pageBacks)
        onAllNodes(hasTestTag("dialog")).assertCountEquals(1)
    }

    @Test
    fun cancelRefusesBack() = runComposeUiTest {
        show {
            val popup = rememberPopup(dialogPreset, defaultOpen = true, onOpenChange = { _, d ->
                log += d.reason.id
                d.cancel()
            })
            logged("dialog", popup)
        }
        back()
        assertEquals(listOf("back"), log)
        onAllNodes(hasTestTag("dialog")).assertCountEquals(1)
    }

    @Test
    fun backDismissesALayerOfYourOwn() = runComposeUiTest {
        var open by mutableStateOf(true)
        show {
            val layer = rememberLayer(active = open, modal = true) {
                log += it.id
                open = false
            }
            if (open) Box(Modifier.size(40.dp).layer(layer))
        }
        back()
        assertEquals(listOf("escape-key"), log)
        assertEquals(0, pageBacks)
        back()
        assertEquals(1, pageBacks)
    }
}
