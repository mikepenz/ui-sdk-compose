package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.listpopup.OptionsStatus
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenu
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Data that arrives while a component composes content somewhere else than its call site (in the host, a viewport, a sheet
 * header) is shown. Every call site sits in a BoxWithConstraints, a composition of its own, and reads the data as a value.
 */
@OptIn(ExperimentalTestApi::class)
class HandoverTest {
    /** 0 until the data arrived. */
    private var data by mutableStateOf(0)

    /** For scenes without a trigger: whatever makes them compose the content. */
    private var shown by mutableStateOf(false)

    private var overlays = Overlays()

    /**
     * Calls [show] and lets the data arrive 0 to 4 frames later; one of those is the frame that composes the content, and
     * after each [text] has to be on screen.
     */
    private fun dataArrivingWhileItShowsIsShown(
        text: String,
        scene: @Composable (data: Int) -> Unit,
        outside: @Composable () -> Unit = {},
        show: ComposeUiTest.() -> Unit = { runOnUiThread { shown = true } },
    ) = runComposeUiTest {
        // One run with a fresh composition for each frame count: on web a test can only return one runComposeUiTest.
        var generation by mutableStateOf<Int?>(null)
        mainClock.autoAdvance = false
        setContent {
            generation?.let {
                key(it) {
                    PopupHost(Modifier.fillMaxSize()) {
                        BoxWithConstraints { scene(data) }
                        outside()
                    }
                }
            }
        }
        val stale = (0..4).filter { frames ->
            runOnUiThread { generation = null }
            mainClock.advanceTimeByFrame()
            data = 0
            shown = false
            overlays = Overlays()
            runOnUiThread { generation = frames }
            // The first frame composes the scene, the second runs what that started.
            mainClock.advanceTimeByFrame()
            mainClock.advanceTimeByFrame()
            show()
            repeat(frames) { mainClock.advanceTimeByFrame() }
            runOnUiThread { data = 3 }
            mainClock.advanceTimeBy(1_000)
            onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
        assertEquals(emptyList(), stale, "frame counts after which the old data stayed")
    }

    private fun options(count: Int): List<ListEntry<String>> = List(count) { ListOption("$it", "Option $it") }

    @Test
    fun selectOptionsLoadedOnOpening() = dataArrivingWhileItShowsIsShown(
        "3 loaded",
        { data ->
            val loaded = options(data)
            Select(items = loaded, status = if (data == 0) OptionsStatus.Loading else OptionsStatus.Idle) {
                SelectTrigger(Modifier.testTag("trigger").size(100.dp, 30.dp)) {}
                SelectContent {
                    BasicText("${loaded.size} loaded")
                    loaded.forEach { BasicText((it as ListOption<String>).label) }
                }
            }
        },
        show = { onNodeWithTag("trigger").performMouseInput { click() } },
    )

    @Test
    fun comboboxOptionsLoadedOnOpening() = dataArrivingWhileItShowsIsShown(
        "3 loaded",
        { data ->
            val loaded = options(data)
            Combobox(items = loaded) {
                ComboboxTrigger(Modifier.testTag("trigger").size(100.dp, 30.dp)) {}
                ComboboxContent { BasicText("${loaded.size} loaded") }
            }
        },
        show = { onNodeWithTag("trigger").performMouseInput { click() } },
    )

    @Test
    fun comboboxInputJoiningTheOpenSheet() = dataArrivingWhileItShowsIsShown(
        "3 results",
        { data ->
            Combobox(items = options(3), presentation = Presentation.Sheet) {
                if (shown) {
                    ComboboxInput(
                        Modifier.size(200.dp, 30.dp),
                        decorationBox = { inner, _ ->
                            BasicText("$data results")
                            inner()
                        },
                    )
                }
                ComboboxTrigger(Modifier.testTag("trigger").size(30.dp)) {}
                ComboboxContent { BasicText("options") }
            }
        },
        show = {
            onNodeWithTag("trigger").performMouseInput { click() }
            mainClock.advanceTimeBy(1_000)
            runOnUiThread { shown = true }
        },
    )

    @Test
    fun navigationMenuPanelInTheViewport() = dataArrivingWhileItShowsIsShown(
        "3 entries",
        { data ->
            NavigationMenu(openOnHover = false) {
                NavigationMenuList {
                    Row {
                        for (name in listOf("products", "docs")) {
                            NavigationMenuItem(name) {
                                NavigationMenuTrigger(Modifier.testTag(name).size(100.dp, 20.dp)) {}
                                NavigationMenuContent { BasicText(if (name == "docs") "$data entries" else "products panel") }
                            }
                        }
                    }
                }
                NavigationMenuViewport()
            }
        },
        // The viewport is open already, so only the panel is new.
        show = {
            onNodeWithTag("products").performMouseInput { click() }
            mainClock.advanceTimeBy(1_000)
            onNodeWithTag("docs").performMouseInput { click() }
        },
    )

    @Test
    fun overlayMountedWithAContentOfTheCallSite() = dataArrivingWhileItShowsIsShown(
        "3 rows",
        { data ->
            val content: @Composable (() -> Unit) -> Unit = { BasicText("$data rows") }
            if (shown) LaunchedEffect(Unit) { val _ = overlays.mount(content) }
        },
        outside = { OverlayHost(overlays) {} },
    )
}
