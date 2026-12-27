@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.stepper.Stepper
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentNode
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val ACTIONS = AgentPolicy(actions = setOf("switch.setChecked", "token-input.removeToken", "token-input.clear"))
private val FRUIT = listOf(ListOption("d", "Durian"), ListOption("a", "Apple"), ListOption("p", "Pear"))

/** Measured and never placed, as a layout does that only wants to know how large something would be. */
@Composable
private fun NeverPlaced(content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        measurables.forEach { it.measure(constraints) }
        layout(0, 0) {}
    }
}

@Composable
private fun PlacedWhile(placed: () -> Boolean, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints) }
        layout(constraints.maxWidth, 40) { if (placed()) placeables.forEach { it.place(0, 0) } }
    }
}

/**
 * What a screen reader is not given, because it is cleared from semantics or not placed, an agent is not given either.
 * The registry (iOS, web) learns of a clearing only on an element that reports to it, so there an app's own element says
 * so with `agentNode()` before it clears.
 */
abstract class NotOnScreenTest(private val via: Via) {
    private val pressed = mutableListOf<String>()
    private var checked = false

    private fun Modifier.cleared(properties: SemanticsPropertyReceiver.() -> Unit = {}): Modifier =
        (if (via == Via.Registry) agentNode() else this).clearAndSetSemantics(properties)

    @Composable
    private fun Press(name: String, modifier: Modifier = Modifier) {
        Button({ pressed += name }, modifier.named(via, name)) { BasicText(name) }
    }

    /** One of each thing an agent reads or operates. */
    @Composable
    private fun Inside(name: String) {
        Column {
            Press("$name button")
            Switch(Modifier.named(via, "$name switch"), onCheckedChange = { next, _ -> checked = next }) {}
            Input(Modifier.width(100.dp).named(via, "$name input"), defaultValue = "$name value")
            Box(Modifier.named(via, "$name card").clickable { pressed += "$name card" }.size(20.dp))
            BasicText("$name text")
        }
    }

    private suspend fun AgentHarness.givenNothingOf(name: String) {
        val screen = snapshot()
        assertFalse(name in screen, screen)
        for (arguments in listOf("{\"text\":\"$name\"}", "{\"text\":\"$name\",\"kind\":\"text\"}")) assertEquals("no match", query(arguments))
        for (control in listOf("$name button", "$name card")) assertTrue(act(click(control)).isError)
        assertTrue(act(set("$name input", str("x"))).isError)
        assertTrue(act(step("$name switch", "toggle")).isError)
        assertTrue(act(runStep("$name switch", "setChecked", "true")).isError)
        assertEquals(emptyList(), pressed)
        assertFalse(checked)
    }

    @Test
    fun unplacedContentIsNeitherListedNorFoundNorOperated() = agentTest(via, ACTIONS, content = {
        Column {
            NeverPlaced { Inside("Measured") }
            Press("Keep")
        }
    }) {
        givenNothingOf("Measured")
        ok(click("Keep"))
    }

    @Test
    fun clearedContentIsNeitherListedNorFoundNorOperated() = agentTest(via, ACTIONS, content = {
        Column {
            Box(Modifier.cleared()) { Inside("Cleared") }
            Press("Keep")
        }
    }) {
        givenNothingOf("Cleared")
        ok(click("Keep"))
    }

    /** A collapsing header that composes both its states only to measure them. */
    @Test
    fun copiesThatAreOnlyMeasuredAreNotListedBesideTheRealOne() = agentTest(via, content = {
        SubcomposeLayout { constraints ->
            val header = @Composable { Press("Share") }
            for (copy in listOf("collapsed", "expanded")) {
                subcompose(copy) { Box(Modifier.clearAndSetSemantics {}) { header() } }.forEach { it.measure(constraints) }
            }
            val shown = subcompose("shown", header).map { it.measure(constraints) }
            layout(constraints.maxWidth, shown.maxOf { it.height }) { shown.forEach { it.place(0, 0) } }
        }
    }) {
        val screen = snapshot()
        assertEquals(1, screen.lines().count { "Share" in it }, screen)
        ok(click("Share"))
        assertEquals(listOf("Share"), pressed)
    }

    @Test
    fun contentIsListedWhileItIsPlaced(): TestResult {
        var placed by mutableStateOf(false)
        return agentTest(via, content = {
            Column {
                Press("Show", Modifier)
                PlacedWhile({ placed }) { Press("Panel") }
            }
        }) {
            assertFalse("Panel" in snapshot(), snapshot())
            placed = true
            test.waitForIdle()
            ok(click("Panel"))
            placed = false
            test.waitForIdle()
            assertFalse("Panel" in snapshot(), snapshot())
            assertTrue(act(click("Panel")).isError)
            assertEquals(listOf("Panel"), pressed)
        }
    }

    /** A node that starts to report on an element that is placed already is placed too. */
    @Test
    fun aMarkAddedLaterDoesNotLoseTheElement(): TestResult {
        var marked by mutableStateOf(false)
        return agentTest(via, content = {
            Box((if (marked) Modifier.agentLabel("Later") else Modifier).clickable {}.size(20.dp))
        }) {
            marked = true
            test.waitForIdle()
            assertTrue("\"Later\"" in snapshot(), snapshot())
        }
    }

    @Test
    fun contentScrolledOutOfViewStaysListed() = agentTest(via, content = {
        Column(Modifier.height(30.dp).verticalScroll(rememberScrollState())) {
            repeat(6) { Press("Row $it", Modifier.height(30.dp)) }
        }
    }) {
        assertTrue("offscreen" in snapshot().lines().single { "Row 5" in it }, snapshot())
        ok(click("Row 5"))
        assertEquals(listOf("Row 5"), pressed)
    }

    /** A cleared element is still given to a screen reader with what it says itself. */
    @Test
    fun aClearedElementIsWhatItSaysItself() = agentTest(via, content = {
        Box(Modifier.agentNode().clickable { pressed += "card" }.clearAndSetSemantics { contentDescription = "Summary" }) {
            Column {
                Press("Below")
                BasicText("Detail")
            }
        }
    }) {
        val screen = snapshot()
        assertTrue("\"Summary\"" in screen, screen)
        assertFalse("Below" in screen || "Detail" in screen, screen)
        ok(click("Summary"))
        assertEquals(listOf("card"), pressed)
    }

    @Test
    fun aPartTheAppClearsByItsOwnModifierIsGone() = agentTest(via, content = {
        Column {
            Button({ pressed += "gone" }, Modifier.clearAndSetSemantics {}) { BasicText("Gone") }
            Button(
                { pressed += "rendered" },
                Modifier.clearAndSetSemantics {},
                render = { modifier, _, content -> Box(modifier) { content() } },
            ) { BasicText("Rendered") }
            Switch(Modifier.clearAndSetSemantics {}) {}
            Input(Modifier.width(100.dp).clearAndSetSemantics {}, defaultValue = "draft")
            Press("Keep")
        }
    }) {
        assertEquals("e1 button \"Keep\"", snapshot())
        assertTrue(act(click("Gone")).isError)
        assertTrue(act(click("Rendered")).isError)
    }

    /** A popup's content chains the app's modifier with its own slot, where a part's element keeps them apart. */
    @Test
    fun aPopupContentTheAppClearsHasNothingBelowIt() = agentTest(via, content = {
        PopupHost {
            Menu(defaultOpen = true) {
                MenuTrigger(Modifier.named(via, "Actions")) { BasicText("Actions") }
                MenuContent(Modifier.clearAndSetSemantics {}) { MenuItem("erase", onSelect = { pressed += "erase" }) { BasicText("erase") } }
            }
        }
    }) {
        assertFalse("erase" in snapshot(), snapshot())
        assertEquals("no match", query("{\"text\":\"erase\"}"))
        assertTrue(act(click("Actions > erase")).isError)
        assertEquals(emptyList(), pressed)
    }

    /** What the SDK's own modifier hides is hidden also on an element of the app's that nothing else is said about. */
    @Test
    fun aSubtreeTheSdkHidesFromScreenReadersIsGone() = agentTest(via, content = {
        Column {
            Box(Modifier.hideSubtreeFromAccessibility()) { Press("Behind") }
            Press("Keep")
        }
    }) {
        val screen = snapshot()
        assertFalse("Behind" in screen, screen)
        assertTrue(act(click("Behind")).isError)
        assertEquals(emptyList(), pressed)
    }

    @Test
    fun popupContentIsReadByTheSameRule() = agentTest(via, content = {
        PopupHost {
            Popover(defaultOpen = true) {
                Box(Modifier.cleared()) { PopoverTrigger(Modifier.named(via, "Cleared trigger")) { BasicText("Cleared trigger") } }
                PopoverContent {
                    Column {
                        Press("In popup")
                        Box(Modifier.cleared()) { Press("Cleared in popup") }
                        NeverPlaced { Press("Measured in popup") }
                    }
                }
            }
        }
    }) {
        val screen = snapshot()
        // The popup is shown, whatever is cleared around the trigger that opened it.
        assertTrue("\"In popup\"" in screen, screen)
        assertFalse("Cleared" in screen || "Measured" in screen, screen)
    }

    @Test
    fun aModalThatIsNotOnScreenCoversNothing() = agentTest(via, content = {
        Column {
            Press("Keep")
            NeverPlaced { Box(Modifier.semantics { this[PopupSemantics.Modal] = true }.agentNode().size(10.dp)) }
            Box(Modifier.cleared()) { Box(Modifier.semantics { this[PopupSemantics.Modal] = true }.agentNode().size(10.dp)) }
        }
    }) {
        ok(click("Keep"))
        assertEquals(listOf("Keep"), pressed)
    }

    /** Data about a component does not tell the option that is composed and cleared, nor does a value made of options. */
    @Test
    fun anOptionClearedWhereItIsShownIsNotTold() = agentScenes {
        scene(via, content = {
            PopupHost {
                Select(items = FRUIT, defaultOpen = true) {
                    SelectTrigger(Modifier.size(120.dp, 30.dp).named(via, "Fruit")) { SelectValue { BasicText("pick") } }
                    SelectContent {
                        SelectList { o -> Box(if (o.value == "d") Modifier.cleared() else Modifier) { SelectItem(o.value) { BasicText(o.label) } } }
                    }
                }
            }
        }) {
            val screen = snapshot()
            assertTrue("Apple" in screen, screen)
            assertFalse("Durian" in screen, screen)
            assertEquals("no match", query("{\"text\":\"Durian\"}"))
            assertTrue(act(set("Fruit", str("d"))).isError)
            assertTrue(act(click("Fruit > Durian")).isError)
        }
        scene(via, ACTIONS, content = {
            val tokens = listOf(TokenInputItem.Chip(Token("mention", "u1", "Ada")), TokenInputItem.Chip(Token("mention", "s1", "System")))
            TokenInput(Modifier.agentLabel("Message"), defaultValue = tokens) {
                TokenInputEditor(
                    Modifier.width(200.dp),
                    renderText = { BasicText(it.text) },
                    renderToken = { info ->
                        Box(if (info.token.label == "System") Modifier.cleared() else Modifier) {
                            TokenInputToken { BasicText("@${info.token.label}") }
                        }
                    },
                )
            }
        }) {
            val screen = snapshot()
            assertFalse("System" in screen, screen)
            assertTrue("=Ada " in screen, screen)
            assertTrue(act(runStep("Message", "removeToken", "s1")).isError)
        }
    }

    /** A hidden option stays noted where what holds it is not on screen. */
    @Test
    fun aHiddenOptionThatIsNotPlacedIsStillLeftOutOfTheData() = agentTest(via, content = {
        PopupHost {
            Select(items = FRUIT, defaultOpen = true) {
                SelectTrigger(Modifier.size(120.dp, 30.dp).named(via, "Fruit")) { SelectValue { BasicText("pick") } }
                SelectContent {
                    NeverPlaced { SelectItem("d", Modifier.agentHidden()) { BasicText("Durian") } }
                    SelectList { o -> if (o.value != "d") SelectItem(o.value) { BasicText(o.label) } }
                }
            }
        }
    }) {
        val screen = snapshot()
        assertFalse("Durian" in screen, screen)
        assertEquals("no match", query("{\"text\":\"Durian\"}"))
    }

    /** A step that stays mounted while another is current is cleared and not placed. */
    @Test
    fun aStepThatIsKeptMountedIsNotListed() = agentTest(via, content = {
        Stepper(defaultValue = "a") {
            StepperList {
                StepperItem("a") { StepperTrigger(Modifier.named(via, "Account")) { BasicText("Account") } }
                StepperItem("b") { StepperTrigger(Modifier.named(via, "Payment")) { BasicText("Payment") } }
            }
            StepperPanel("a") { Press("In first") }
            StepperPanel("b", keepMounted = true) { Press("In second") }
        }
    }) {
        val screen = snapshot()
        assertTrue("\"In first\"" in screen, screen)
        assertFalse("In second" in screen, screen)
        assertEquals("no match", query("{\"text\":\"In second\"}"))
        assertTrue(act(click("In second")).isError)
        assertEquals(emptyList(), pressed)
    }

    /** A read-only rating clears its stars and says the score itself. */
    @Test
    fun aReadOnlyRatingStillTellsItsScore() = agentTest(via, content = {
        Rating(Modifier.agentLabel("Score"), defaultValue = 3.0, readOnly = true) {
            repeat(5) { RatingItem(it + 1, Modifier.size(20.dp)) { BasicText("*") } }
        }
    }) {
        val screen = snapshot()
        assertEquals(1, screen.lines().size, screen)
        assertTrue("\"Score\" =\"3 of 5\"" in screen, screen)
    }
}

class SemanticsNotOnScreenTest : NotOnScreenTest(Via.Semantics)

class RegistryNotOnScreenTest : NotOnScreenTest(Via.Registry)
