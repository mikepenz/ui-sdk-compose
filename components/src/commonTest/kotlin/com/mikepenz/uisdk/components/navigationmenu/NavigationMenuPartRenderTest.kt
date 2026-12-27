package com.mikepenz.uisdk.components.navigationmenu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.overlay.assertPassThroughChangesNothing
import com.mikepenz.uisdk.components.overlay.inside
import com.mikepenz.uisdk.components.overlay.passThrough
import com.mikepenz.uisdk.components.overlay.rogue
import com.mikepenz.uisdk.components.overlay.tagged
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.semantics.AgentConfirmKey
import com.mikepenz.uisdk.compose.semantics.AgentOpensKey
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentSecret
import kotlin.test.Test
import kotlin.test.assertEquals

private fun <S> pass(rendered: Boolean): PartRender<S>? = if (rendered) passThrough() else null

/** The same menu, its panel inline or in a viewport. */
@Composable
private fun Demo(rendered: Boolean, viewport: Boolean) {
    OverlayPage {
        NavigationMenu(value = Controlled("products"), render = pass(rendered)) {
            Column {
                NavigationMenuList(render = pass(rendered)) {
                    Row {
                        NavigationMenuItem("products", render = pass(rendered)) {
                            NavigationMenuTrigger(render = pass(rendered)) { BasicText("Products") }
                            NavigationMenuContent(render = pass(rendered)) {
                                NavigationMenuLink({}, current = true, render = pass(rendered)) {
                                    Row {
                                        NavigationMenuLinkIcon(mirror = true, render = pass(rendered)) { BasicText(">") }
                                        BasicText("First")
                                    }
                                }
                            }
                        }
                        NavigationMenuItem("docs", render = pass(rendered)) {
                            NavigationMenuLink({}, render = pass(rendered)) { BasicText("Docs") }
                        }
                        NavigationMenuIndicator(render = pass(rendered)) { BasicText("_") }
                    }
                }
                if (viewport) NavigationMenuViewport(render = pass(rendered))
            }
        }
    }
}

@OptIn(ExperimentalTestApi::class)
class NavigationMenuPartRenderTest {
    private val parts = arrayOf(
        "navigation-menu", "navigation-menu-list", "navigation-menu-item", "navigation-menu-trigger",
        "navigation-menu-content", "navigation-menu-link", "navigation-menu-link-icon", "navigation-menu-indicator",
    )

    @Test
    fun inlinePanelWithPassThroughElements() = assertPassThroughChangesNothing(*parts) { Demo(it, viewport = false) }

    @Test
    fun viewportWithPassThroughElements() =
        assertPassThroughChangesNothing(*parts, "navigation-menu-viewport") { Demo(it, viewport = true) }

    @Test
    fun partsOfTheAppKeepKeysAndReasons() = runComposeUiTest {
        val log = mutableListOf<String>()
        setContent {
            OverlayPage {
                NavigationMenu(onValueChange = { value, details -> log += "$value:${details.reason}" }, openOnHover = false) {
                    NavigationMenuList(render = tagged("list")) {
                        Row {
                            NavigationMenuItem("products") {
                                NavigationMenuTrigger(render = tagged("trigger")) { BasicText("Products ${api.value}") }
                                NavigationMenuContent(render = tagged("panel")) {
                                    NavigationMenuLink({ log += "link" }, render = tagged("link")) { BasicText("First") }
                                }
                            }
                        }
                    }
                }
            }
        }
        assertEquals("navigation-menu-trigger", onNodeWithTag("trigger").prop(UiSlotKey))
        onNodeWithTag("trigger").focus()
        press(Key.DirectionDown)
        onNodeWithTag("link").assertIsFocused()
        press(Key.Escape)
        onNodeWithTag("trigger").assertIsFocused()
        press(Key.Enter)
        onNodeWithTag("link").performMouseInput { click() }
        waitForIdle()
        assertEquals(
            listOf("products:TriggerPress", "null:EscapeKey", "products:TriggerPress", "link", "null:LinkPress"),
            log,
        )
    }

    @Test
    fun aDroppedWiringCannotLeaveTheMarks() = runComposeUiTest {
        setContent {
            OverlayPage {
                NavigationMenu(Modifier.agentSecret(), value = Controlled("products"), render = rogueRoot()) {
                    NavigationMenuItem("products") {
                        NavigationMenuContent {
                            NavigationMenuLink({}, Modifier.agentConfirm("Leave?"), render = rogue("link")) { }
                        }
                    }
                    NavigationMenuViewport()
                }
            }
        }
        onNode(hasTestTag("root") and inside(AgentSecretKey)).assertExists()
        onNode(hasTestTag("link") and inside(AgentConfirmKey)).assertExists()
        // The node around the menu still says that it opens the viewport's popup, whose content takes its marks.
        onNode(SemanticsMatcher.keyIsDefined(AgentSecretKey) and SemanticsMatcher.keyIsDefined(AgentOpensKey), useUnmergedTree = true)
            .assertExists()
    }

    /** Drops the wiring of the root but keeps the menu inside, so its viewport is there. */
    private fun rogueRoot(): PartRender<NavigationMenuState> = { _, _, content ->
        Box(Modifier.size(200.dp).testTag("root")) { content() }
    }
}
