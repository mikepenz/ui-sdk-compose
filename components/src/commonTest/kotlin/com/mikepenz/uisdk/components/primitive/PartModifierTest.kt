package com.mikepenz.uisdk.components.primitive

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.mainRoot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.components.roving.rememberRovingRegistry
import com.mikepenz.uisdk.components.roving.rovingRegistry
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.compose.focus.rememberRovingFocus
import com.mikepenz.uisdk.compose.focus.rovingFocusGroup
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentActionsKey
import com.mikepenz.uisdk.compose.semantics.AgentSetKey
import com.mikepenz.uisdk.compose.semantics.AgentValueKey
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.RovingOrientation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private object Chips {
    private val builder = PrimitiveBuilder("chips")
    val root = builder.part(role = UiRole.TabList, keys = PartKeys.Handled(setOf(NavKey.ArrowLeft, NavKey.ArrowRight)))
    val chip = builder.part("chip", role = UiRole.Tab, focus = PartFocus.Roving, press = PartPress.Press, repeated = true)
    val definition = builder.build()
}

private object Board {
    val move = AgentActionSpec("moveCard")
    private val builder = PrimitiveBuilder("board")
    val root = builder.part(
        focus = PartFocus.TabStop,
        keys = PartKeys.Handled(setOf(NavKey.ArrowUp, NavKey.ArrowDown, NavKey.Delete, NavKey.Backspace, NavKey.Character)),
        actions = listOf(move),
    )
    val flip = builder.part("flip", role = UiRole.Switch, focus = PartFocus.TabStopEach, press = PartPress.Toggle)
    val hold = builder.part("hold", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Hold(500.milliseconds))
    val step = builder.part("step", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Repeat())
    val thumb = builder.part("thumb", focus = PartFocus.TabStopEach, repeated = true)
    val more = builder.part("more", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press)
    val label = builder.part("label")
    val definition = builder.build()
}

@OptIn(ExperimentalTestApi::class)
class PartModifierTest {
    private val pressed = mutableListOf<Pair<String, ChangeSource>>()

    private val actions = listOf(AgentAction(Board.move, "Move card") { null })

    private fun ComposeUiTest.info(tag: String): UiPartInfo = onNodeWithTag(tag).prop(UiPartKey)!!

    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun rovingItemsHaveOneTabStopAndPress() = runComposeUiTest {
        setContent {
            UiPrimitive(Chips.definition) {
                val keys = listOf("a", "b", "c")
                val roving = rememberRovingFocus(keys, orientation = RovingOrientation.Horizontal)
                Row(Modifier.rovingFocusGroup(roving).uiPart(Chips.root)) {
                    for (key in keys) {
                        Spot(
                            key,
                            Modifier.uiPart(
                                Chips.chip,
                                key = key,
                                selected = key == "b",
                                roving = partRoving(roving, key),
                                onPress = { pressed += key to it },
                            ),
                        )
                    }
                }
            }
            Spot("after", Modifier.focusable())
        }
        onNodeWithTag("a").focus()
        press(Key.DirectionRight)
        assertTrue(onNodeWithTag("b").hasFocus())
        press(Key.Enter)
        press(Key.Spacebar)
        click("c")
        assertEquals(listOf("b" to ChangeSource.Keyboard, "b" to ChangeSource.Keyboard, "c" to ChangeSource.Mouse), pressed)
        assertTrue(onNodeWithTag("c").hasFocus())
        press(Key.Tab)
        assertTrue(onNodeWithTag("after").hasFocus(), "the group is one Tab stop")
        assertEquals(true, onNodeWithTag("b").prop(SemanticsProperties.Selected))
        assertEquals("b", info("b").key)
        assertEquals(2, info("b").pressCount!!.invoke())
        assertTrue(info("b").instance === info("c").instance)
    }

    @Test
    fun rovingItemsOfARegistry() = runComposeUiTest {
        setContent {
            UiPrimitive(Chips.definition) {
                val registry = rememberRovingRegistry()
                Row(Modifier.rovingRegistry(registry).uiPart(Chips.root)) {
                    for (key in listOf("a", "b", "c")) {
                        Spot(
                            key,
                            Modifier.uiPart(
                                Chips.chip,
                                key = key,
                                disabled = !(key != "b"),
                                roving = partRoving(registry, key),
                                onPress = { pressed += key to it },
                            ),
                        )
                    }
                }
            }
        }
        onNodeWithTag("a").focus()
        press(Key.DirectionRight)
        assertTrue(onNodeWithTag("b").hasFocus(), "a disabled item stays reachable")
        press(Key.Enter)
        press(Key.DirectionRight)
        press(Key.Enter)
        assertEquals(listOf("c" to ChangeSource.Keyboard), pressed)
        assertTrue(SemanticsProperties.Disabled in onNodeWithTag("b").fetchSemanticsNode().config)
    }

    @Test
    fun aToggleOnASwitchTakesSpaceAndLeavesEnter() = runComposeUiTest {
        var on by mutableStateOf(false)
        setContent {
            UiPrimitive(Board.definition) {
                Spot("flip", Modifier.uiPart(Board.flip, label = "Sound", checked = on, onPress = { on = !on }))
            }
        }
        onNodeWithTag("flip").focus()
        press(Key.Enter)
        assertEquals(ToggleableState.Off, onNodeWithTag("flip").prop(SemanticsProperties.ToggleableState))
        press(Key.Spacebar)
        assertEquals(ToggleableState.On, onNodeWithTag("flip").prop(SemanticsProperties.ToggleableState))
        click("flip")
        assertEquals(ToggleableState.Off, onNodeWithTag("flip").prop(SemanticsProperties.ToggleableState))
        assertEquals(2, info("flip").pressCount!!.invoke())
    }

    @Test
    fun aHoldFiresOnceItHasLasted() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            UiPrimitive(Board.definition) {
                Spot("hold", Modifier.uiPart(Board.hold, label = "Delete", onPress = { pressed += "hold" to it }))
            }
        }
        mainClock.advanceTimeByFrame()
        onNodeWithTag("hold").performMouseInput { click() }
        mainClock.advanceTimeBy(1000)
        assertEquals(emptyList(), pressed)
        onNodeWithTag("hold").performMouseInput {
            moveTo(center)
            press()
        }
        mainClock.advanceTimeBy(100)
        assertTrue(info("hold").pressed())
        mainClock.advanceTimeBy(1000)
        onNodeWithTag("hold").performMouseInput { release() }
        assertEquals(listOf("hold" to ChangeSource.Mouse), pressed)

        onNodeWithTag("hold").focus()
        mainRoot().performKeyInput { keyDown(Key.Enter) }
        mainClock.advanceTimeBy(1000)
        mainRoot().performKeyInput { keyUp(Key.Enter) }
        mainClock.advanceTimeByFrame()
        assertEquals(ChangeSource.Keyboard, pressed.last().second)

        onNodeWithTag("hold").performSemanticsAction(SemanticsActions.OnLongClick)
        mainClock.advanceTimeByFrame()
        assertEquals(listOf(ChangeSource.Mouse, ChangeSource.Keyboard, ChangeSource.Virtual), pressed.map { it.second })
        assertEquals(3, info("hold").pressCount!!.invoke())
    }

    @Test
    fun aFocusedRepeatPartIsHeldByKeyToo() = runComposeUiTest {
        mainClock.autoAdvance = false
        var steps = 0
        var shown = false
        setContent {
            UiPrimitive(Board.definition) {
                val interaction = rememberInteractionState()
                shown = interaction.pressed
                Spot(
                    "step",
                    Modifier.uiPart(Board.step, label = "Next", interaction = interaction, onStep = { ++steps < 4 }),
                )
            }
        }
        mainClock.advanceTimeByFrame()
        onNodeWithTag("step").focus()
        mainRoot().performKeyInput { keyDown(Key.Spacebar) }
        mainClock.advanceTimeByFrame()
        assertEquals(1, steps)
        assertTrue(shown, "pressed while a key holds it")
        mainClock.advanceTimeBy(2000)
        assertEquals(4, steps, "false ends the repeating")
        mainRoot().performKeyInput { keyUp(Key.Spacebar) }
        mainClock.advanceTimeByFrame()
        assertEquals(false, shown)

        onNodeWithTag("step").performMouseInput {
            moveTo(center)
            press()
        }
        mainClock.advanceTimeByFrame()
        assertTrue(shown, "pressed while the pointer holds it")
        onNodeWithTag("step").performMouseInput { release() }
        mainClock.advanceTimeByFrame()
        assertEquals(false, shown)
    }

    @Test
    fun onlyDeclaredKeysArriveAndTheRestPass() = runComposeUiTest {
        val got = mutableListOf<NavKey>()
        val passed = mutableListOf<Key>()
        var narrowed by mutableStateOf(false)
        var enabled by mutableStateOf(true)
        setContent {
            Column(
                Modifier.onKeyEvent {
                    if (it.type == KeyEventType.KeyDown) passed += it.key
                    false
                },
            ) {
                UiPrimitive(Board.definition) {
                    Spot(
                        "root",
                        Modifier.uiPart(
                            Board.root,
                            disabled = !enabled,
                            keys = if (narrowed) setOf(NavKey.ArrowUp) else null,
                            actions = actions,
                            onKey = {
                                got += it.key
                                it.key != NavKey.Backspace
                            },
                        ),
                    )
                }
            }
        }
        onNodeWithTag("root").focus()
        for (key in listOf(Key.DirectionUp, Key.DirectionDown, Key.Delete, Key.Backspace, Key.K, Key.MoveHome)) press(key)
        assertEquals(listOf(NavKey.ArrowUp, NavKey.ArrowDown, NavKey.Delete, NavKey.Backspace, NavKey.Character), got)
        // Backspace was handed on by the handler, Home was never declared.
        assertTrue(Key.Backspace in passed && Key.MoveHome in passed)
        assertTrue(Key.Delete !in passed && Key.K !in passed)

        got.clear()
        narrowed = true
        waitForIdle()
        press(Key.DirectionUp)
        press(Key.DirectionDown)
        assertEquals(listOf(NavKey.ArrowUp), got)
        assertEquals(setOf(NavKey.ArrowUp), info("root").keys)

        enabled = false
        waitForIdle()
        got.clear()
        press(Key.DirectionUp)
        assertEquals(emptyList(), got)
    }

    @Test
    fun eachUseOfATabStopEachPartIsATabStop() = runComposeUiTest {
        setContent {
            UiPrimitive(Board.definition) {
                Row {
                    Spot("low", Modifier.uiPart(Board.thumb, key = 0, label = "From", value = PartValue.Text("2")))
                    Spot("high", Modifier.uiPart(Board.thumb, key = 1, label = "To", value = PartValue.Text("8") { "no $it" }))
                }
            }
        }
        onNodeWithTag("low").focus()
        press(Key.Tab)
        assertTrue(onNodeWithTag("high").hasFocus())
        assertEquals("8", onNodeWithTag("high").prop(SemanticsProperties.StateDescription))
        assertEquals("8", onNodeWithTag("high").prop(AgentValueKey))
        assertEquals("no 3", onNodeWithTag("high").prop(AgentSetKey)!!.invoke(listOf("3")))
        assertEquals("expected one value", onNodeWithTag("high").prop(AgentSetKey)!!.invoke(listOf("3", "4")))
        assertNull(onNodeWithTag("low").prop(AgentSetKey))
    }

    @Test
    fun expandedIsSaidAndCanBeActedOn() = runComposeUiTest {
        var open by mutableStateOf(false)
        setContent {
            UiPrimitive(Board.definition) {
                Spot("more", Modifier.uiPart(Board.more, label = "More", expanded = open, onPress = { open = !open }))
            }
        }
        val more = onNodeWithTag("more")
        assertEquals(false, more.prop(PopupSemantics.Expanded))
        assertNull(more.prop(SemanticsActions.Collapse))
        more.performSemanticsAction(SemanticsActions.Expand)
        waitForIdle()
        assertTrue(open)
        assertEquals(true, more.prop(PopupSemantics.Expanded))
        more.performSemanticsAction(SemanticsActions.Collapse)
        waitForIdle()
        assertEquals(false, open)
    }

    @Test
    fun actionsArePublishedWithTheirLabels() = runComposeUiTest {
        setContent {
            UiPrimitive(Board.definition) { Spot("root", Modifier.uiPart(Board.root, actions = actions)) }
        }
        assertEquals(actions, onNodeWithTag("root").prop(AgentActionsKey))
        assertEquals("board", onNodeWithTag("root").prop(UiSlotKey))
    }

    @Test
    fun aFieldWinsOverTheLabelWhichWinsOverATooltip() = runComposeUiTest {
        setContent {
            OverlayPage {
                Column {
                    UiPrimitive(Board.definition) {
                        Field {
                            FieldLabel(text = "From the field") { BasicText("From the field") }
                            Spot("field", Modifier.fieldControl().uiPart(Board.more, label = "Own", onPress = {}))
                        }
                        Tooltip(text = "From the tooltip") {
                            TooltipTrigger(focusable = false) {
                                Spot("labelled", Modifier.uiPart(Board.more, label = "Own", onPress = {}))
                            }
                        }
                        Tooltip(text = "Offered") {
                            TooltipTrigger(focusable = false) { Spot("offered", Modifier.uiPart(Board.more, onPress = {})) }
                        }
                    }
                }
            }
        }
        waitForIdle()
        fun name(tag: String) = onNodeWithTag(tag).prop(SemanticsProperties.ContentDescription)
        assertEquals(listOf("From the field"), name("field"))
        assertEquals(listOf("Own"), name("labelled"))
        assertEquals(listOf("Offered"), name("offered"))
    }

    @Test
    fun aDeclaredPartAddsIdentityAndNoBehavior() = runComposeUiTest {
        var count = 0
        setContent {
            UiPrimitive(Board.definition) {
                Spot("plain", Modifier.uiPartDeclared(Board.more, label = "More", pressCount = { count }))
                Spot("own", Modifier.focusable().uiPartDeclared(Board.thumb, key = "x"))
            }
        }
        val plain = onNodeWithTag("plain").fetchSemanticsNode().config
        assertEquals("board-more", plain[UiSlotKey])
        assertEquals(listOf("More"), plain[SemanticsProperties.ContentDescription])
        assertTrue(SemanticsActions.RequestFocus !in plain)
        assertTrue(SemanticsActions.OnClick !in plain)
        assertTrue(SemanticsProperties.Role !in plain)
        count = 4
        val info = info("plain")
        assertTrue(info.declaredOnly)
        assertEquals(4, info.pressCount!!.invoke())
        assertEquals(Board.definition.parts.single { it.name == "thumb" }, info("own").part)
        assertEquals("x", info("own").key)
    }

    @Test
    fun nestedInstancesKeepTheirPartsApart() = runComposeUiTest {
        setContent {
            UiPrimitive(Board.definition) {
                Spot("outer", Modifier.uiPart(Board.label))
                UiPrimitive(Board.definition) {
                    Spot("inner", Modifier.uiPart(Board.label))
                    UiPrimitive(Chips.definition) { Spot("through", Modifier.uiPart(Board.label)) }
                }
            }
        }
        assertTrue(info("inner").instance !== info("outer").instance)
        assertTrue(info("through").instance === info("inner").instance)
    }

    // One test per refusal, each returning its run: on web runComposeUiTest is over before its block has run, so it can
    // neither be called twice nor be wrapped in assertFailsWith.
    private fun assertRefused(words: String, content: @androidx.compose.runtime.Composable () -> Unit) = runComposeUiTest {
        val error = assertFailsWith<IllegalArgumentException> {
            setContent(content)
            waitForIdle()
        }
        assertTrue(words in error.message.orEmpty(), "\"$words\" is not in \"${error.message}\"")
    }

    private fun assertUseRefused(words: String, use: @androidx.compose.runtime.Composable () -> Modifier) =
        assertRefused(words) { UiPrimitive(Board.definition) { Spot("x", use()) } }

    @Test
    fun aPartWithoutAnInstanceIsRefused() =
        assertRefused("board/label is used outside UiPrimitive") { Spot("x", Modifier.uiPart(Board.label)) }

    @Test
    fun aPartInTheInstanceOfAnotherDefinitionIsRefused() = assertRefused("board/label is used outside UiPrimitive") {
        UiPrimitive(Chips.definition) { Spot("x", Modifier.uiPart(Board.label)) }
    }

    @Test
    fun aDeclaredPartWithoutAnInstanceIsRefused() =
        assertRefused("board/label is used outside UiPrimitive") { Spot("x", Modifier.uiPartDeclared(Board.label)) }

    @Test
    fun aRepeatedPartNeedsAKey() = assertUseRefused("a repeated part needs a key") { Modifier.uiPart(Board.thumb) }

    @Test
    fun aRepeatedDeclaredPartNeedsAKey() = assertUseRefused("a repeated part needs a key") { Modifier.uiPartDeclared(Board.thumb) }

    @Test
    fun aRepeatPartTakesNoOnPress() = assertUseRefused("takes onStep, not onPress") { Modifier.uiPart(Board.step, onPress = {}) }

    @Test
    fun aRepeatPartNeedsOnStep() = assertUseRefused("takes onStep, not onPress") { Modifier.uiPart(Board.step) }

    @Test
    fun onStepIsOnlyForARepeatPart() =
        assertUseRefused("onStep is for a Repeat part") { Modifier.uiPart(Board.more, onPress = {}, onStep = { true }) }

    @Test
    fun aPressPartNeedsOnPress() = assertUseRefused("onPress is for, and required by") { Modifier.uiPart(Board.more) }

    @Test
    fun onPressIsOnlyForAPressPart() =
        assertUseRefused("onPress is for, and required by") { Modifier.uiPart(Board.label, onPress = {}) }

    @Test
    fun onKeyIsOnlyForAPartWithKeys() =
        assertUseRefused("onKey is for a part that declares keys") { Modifier.uiPart(Board.label, onKey = { true }) }

    @Test
    fun keysCannotBeWidened() =
        assertUseRefused("keys can only narrow") { Modifier.uiPart(Board.root, actions = actions, keys = setOf(NavKey.End)) }

    @Test
    fun rovingIsOnlyForARovingPart() =
        assertUseRefused("roving is for") { Modifier.uiPart(Board.label, roving = partRoving(rememberRovingRegistry(), "a")) }

    @Test
    fun aRovingPartNeedsItsRoving() = assertRefused("roving is for") {
        UiPrimitive(Chips.definition) { Spot("x", Modifier.uiPart(Chips.chip, key = 1, onPress = {})) }
    }

    @Test
    fun declaredActionsHaveToBeBound() = assertUseRefused("actions must bind exactly [moveCard]") { Modifier.uiPart(Board.root) }

    @Test
    fun declaredActionsHaveToBeBoundByADeclaredPart() =
        assertUseRefused("actions must bind exactly [moveCard]") { Modifier.uiPartDeclared(Board.root) }

    @Test
    fun actionsThatWereNotDeclaredAreRefused() =
        assertUseRefused("actions must bind exactly []") { Modifier.uiPart(Board.label, actions = actions) }

    @Test
    fun anActionWithoutALabelIsRefused() = assertUseRefused("every action needs a label") {
        Modifier.uiPart(Board.root, actions = listOf(AgentAction(Board.move, null) { null }))
    }
}
