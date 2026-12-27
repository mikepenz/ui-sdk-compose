package com.mikepenz.uisdk.components.primitive

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.listpopup.PickerSemantics
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.list.OptionListSemantics
import com.mikepenz.uisdk.compose.platform.Announcer
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.platform.rememberAnnouncer
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.focus.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class Choices(name: String, secret: Boolean = false, field: Boolean = false) {
    private val builder = PrimitiveBuilder(name, secret)
    private val arrows = PartKeys.Handled(setOf(NavKey.ArrowUp, NavKey.ArrowDown))

    val root = if (field) builder.part() else builder.part(role = UiRole.Listbox, focus = PartFocus.TabStop, keys = arrows)
    val input = if (field) builder.part("input", focus = PartFocus.Native, keys = arrows) else null
    val option = builder.part(
        "option", role = UiRole.Option, focus = PartFocus.ActiveDescendant, press = PartPress.Press, repeated = true,
    )
    val definition = builder.build()
}

private val FRUIT = listOf("Apple", "Banana", "Cherry")

@OptIn(ExperimentalTestApi::class)
class HighlightTest {
    private lateinit var announcer: Announcer
    private var at by mutableIntStateOf(0)

    @Composable
    private fun Subject(choices: Choices) {
        announcer = rememberAnnouncer()
        CompositionLocalProvider(LocalAnnouncer provides announcer) {
            Column {
                UiPrimitive(choices.definition) {
                    val move: (com.mikepenz.uisdk.core.focus.NavEvent) -> Boolean = {
                        at = (at + if (it.key == NavKey.ArrowDown) 1 else -1).mod(FRUIT.size)
                        true
                    }
                    Column(Modifier.testTag("root").uiPart(choices.root, onKey = if (choices.input == null) move else null)) {
                        choices.input?.let {
                            BasicTextField(
                                rememberTextFieldState(),
                                Modifier.testTag("input").uiPart(it, label = "Fruit", onKey = move).size(100.dp, 20.dp),
                            )
                        }
                        FRUIT.forEachIndexed { index, fruit ->
                            Spot(
                                fruit,
                                Modifier.uiPart(
                                    choices.option,
                                    key = fruit,
                                    label = fruit,
                                    highlighted = index == at,
                                    selected = false,
                                    onPress = { at = index },
                                ),
                            )
                        }
                    }
                }
                Spot("elsewhere", Modifier.focusable())
            }
        }
    }

    private fun ComposeUiTest.activeDescendant(tag: String) = onNodeWithTag(tag).prop(PickerSemantics.ActiveDescendant)

    @Test
    fun theOwnerSaysTheHighlightWhileItHasFocus() = runComposeUiTest {
        val choices = Choices("fruit-list")
        setContent { Subject(choices) }
        waitForIdle()
        assertEquals("Apple", activeDescendant("root"))
        assertEquals("", announcer.polite, "nothing is said for a list nobody is in")

        onNodeWithTag("root").focus()
        waitForIdle()
        assertEquals("Apple", announcer.polite)
        press(Key.DirectionDown)
        assertEquals("Banana", announcer.polite)
        assertEquals("Banana", activeDescendant("root"))
        val banana = onNodeWithTag("Banana").fetchSemanticsNode().config
        assertEquals(true, banana[OptionListSemantics.Highlighted])
        assertTrue(SemanticsProperties.StateDescription !in banana, "a state text would replace \"selected\"")
        assertNull(onNodeWithTag("Banana").prop(PickerSemantics.ActiveDescendant))
        assertNull(onNodeWithTag("Apple").prop(OptionListSemantics.Highlighted))

        onNodeWithTag("elsewhere").focus()
        announcer.clear()
        at = 2
        waitForIdle()
        assertEquals("", announcer.polite)
        assertEquals("Cherry", activeDescendant("root"))
    }

    @Test
    fun aTextFieldOwnsTheHighlight() = runComposeUiTest {
        val choices = Choices("fruit-box", field = true)
        setContent { Subject(choices) }
        onNodeWithTag("input").focus()
        press(Key.DirectionDown)
        assertEquals("Banana", announcer.polite)
        assertEquals("Banana", activeDescendant("input"))
        assertNull(activeDescendant("root"))
        press(Key.DirectionUp)
        assertEquals("Apple", announcer.polite)
    }

    @Test
    fun aSecretComponentAnnouncesNothing() = runComposeUiTest {
        val choices = Choices("pin-pad", secret = true)
        setContent { Subject(choices) }
        onNodeWithTag("root").focus()
        press(Key.DirectionDown)
        assertEquals("", announcer.polite)
        assertEquals("", announcer.assertive)
        // It stays on the element, which is redacted.
        assertEquals("Banana", activeDescendant("root"))
    }

    @Test
    fun aHighlightedPartNeedsAName() = runComposeUiTest {
        val choices = Choices("fruit-list")
        // Inside the test: on web it returns before its block has run.
        val error = assertFailsWith<IllegalArgumentException> {
            setContent {
                UiPrimitive(choices.definition) {
                    Spot("x", Modifier.uiPart(choices.option, key = 1, highlighted = true, onPress = {}))
                }
            }
            waitForIdle()
        }
        assertTrue("needs a label" in error.message.orEmpty(), error.message)
    }
}
