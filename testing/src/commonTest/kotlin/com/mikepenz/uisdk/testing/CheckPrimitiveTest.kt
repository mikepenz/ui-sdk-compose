package com.mikepenz.uisdk.testing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.primitive.PartFocus
import com.mikepenz.uisdk.components.primitive.PartKeys
import com.mikepenz.uisdk.components.primitive.PartPress
import com.mikepenz.uisdk.components.primitive.PartReading
import com.mikepenz.uisdk.components.primitive.PartValue
import com.mikepenz.uisdk.components.primitive.PrimitiveBuilder
import com.mikepenz.uisdk.components.primitive.PrimitiveDefinition
import com.mikepenz.uisdk.components.primitive.UiPrimitive
import com.mikepenz.uisdk.components.primitive.uiPart
import com.mikepenz.uisdk.components.primitive.uiPartDeclared
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.move.rememberRepeat
import com.mikepenz.uisdk.compose.move.repeatable
import com.mikepenz.uisdk.compose.number.rememberSlider
import com.mikepenz.uisdk.compose.number.sliderControl
import com.mikepenz.uisdk.compose.number.sliderThumb
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentActionsKey
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** A counter: one Tab stop whose arrows, Home and End move a value, and two step buttons without focus. */
private object Counter {
    private val builder = PrimitiveBuilder("counter")
    val root = builder.part(
        role = UiRole.Spinner,
        focus = PartFocus.TabStop,
        keys = PartKeys.Handled(setOf(NavKey.ArrowUp, NavKey.ArrowDown, NavKey.Home, NavKey.End)),
        reads = PartReading.Range,
        labelRequired = true,
    )
    val less = builder.part("less", role = UiRole.Button, focus = PartFocus.Owner(root), press = PartPress.Repeat(), labelRequired = true)
    val more = builder.part("more", role = UiRole.Button, focus = PartFocus.Owner(root), press = PartPress.Repeat(), labelRequired = true)
    val definition = builder.build()
}

/** A card with one part of each kind of press and focus, to get wrong one way at a time. */
private object Card {
    private val builder = PrimitiveBuilder("card")
    val root = builder.part()
    val open = builder.part("open", role = UiRole.Button, focus = PartFocus.TabStop, press = PartPress.Press, labelRequired = true)
    val definition = builder.build()
}

private object Eraser {
    private val builder = PrimitiveBuilder("eraser")
    val root = builder.part()
    val erase = builder.part("erase", role = UiRole.Button, focus = PartFocus.TabStop, press = PartPress.Hold(), labelRequired = true)
    val definition = builder.build()
}

private object Muter {
    private val builder = PrimitiveBuilder("muter")
    val root = builder.part("mute", role = UiRole.Switch, focus = PartFocus.TabStop, press = PartPress.Toggle, labelRequired = true)
    val whole = builder.part()
    val definition = builder.build()
}

private object TwoStops {
    private val builder = PrimitiveBuilder("two-stops")
    val root = builder.part()
    val one = builder.part("one", focus = PartFocus.TabStop, repeated = true)
    val definition = builder.build()
}

private object Confirm {
    private val builder = PrimitiveBuilder("own-confirm")
    val root = builder.part()
    val trigger = builder.part("trigger", role = UiRole.Button, focus = PartFocus.TabStop, press = PartPress.Press)
    val cancel = builder.part(
        "cancel", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press, labelRequired = true,
    )
    val confirm = builder.part("confirm", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press)
    val help = builder.part("help", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press)
    val definition = builder.build()
}

private val move = AgentActionSpec("moveCard")

private object Board {
    private val builder = PrimitiveBuilder("board")
    val root = builder.part(actions = listOf(move))
    val column = builder.part("column", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press, repeated = true)
    val definition = builder.build()
}

private object Secret {
    private val builder = PrimitiveBuilder("secret-counter", secret = true)
    val root = builder.part(
        role = UiRole.Spinner,
        focus = PartFocus.TabStop,
        keys = PartKeys.Handled(setOf(NavKey.ArrowUp, NavKey.ArrowDown)),
        reads = PartReading.Range,
    )
    val definition = builder.build()
}

private object Thumbs {
    private val builder = PrimitiveBuilder("thumbs")
    val root = builder.part()
    val thumb = builder.part(
        "thumb",
        role = UiRole.Slider,
        focus = PartFocus.TabStopEach,
        keys = PartKeys.Handled(
            setOf(NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowLeft, NavKey.ArrowRight, NavKey.Home, NavKey.End),
        ),
        reads = PartReading.Range,
        repeated = true,
        labelRequired = true,
    )
    val definition = builder.build()
}

private object Picker {
    private val builder = PrimitiveBuilder("own-picker")
    val root = builder.part()
    val trigger = builder.part("trigger", role = UiRole.Button, focus = PartFocus.TabStop, press = PartPress.Press, labelRequired = true)
    val choice = builder.part(
        "choice", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press, repeated = true, labelRequired = true,
    )
    val definition = builder.build()
}

private object Steps {
    private val builder = PrimitiveBuilder("steps")
    val root = builder.part()
    val next = builder.part("next", role = UiRole.Button, focus = PartFocus.TabStop, press = PartPress.Repeat(), labelRequired = true)
    val definition = builder.build()
}

@OptIn(ExperimentalTestApi::class)
class CheckPrimitiveTest {
    private fun checkContent(definition: PrimitiveDefinition, content: @Composable () -> Unit, verify: (() -> String) -> Unit) =
        runComposeUiTest {
            setContent { Page { Box(Modifier.testTag("root")) { UiPrimitive(definition) { content() } } } }
            verify { failureOf { checkPattern(tagged("root"), definition) } }
        }

    private fun failing(definition: PrimitiveDefinition, content: @Composable () -> Unit, assert: (String) -> Unit) =
        checkContent(definition, content) { assert(it()) }

    private fun passing(definition: PrimitiveDefinition, content: @Composable () -> Unit) = runComposeUiTest {
        setContent { Page { Box(Modifier.testTag("root")) { UiPrimitive(definition) { content() } } } }
        checkPattern(tagged("root"), definition)
    }

    // --- a correct component, and one thing wrong at a time ---

    @Composable
    private fun CounterSubject(
        max: Int = 100,
        disabled: Boolean = false,
        label: String? = "Amount",
        swallow: Key? = null,
        endShortOfTheBound: Boolean = false,
        deafAfterEnd: Boolean = false,
        lessFocusable: Boolean = false,
        fireWhileDisabled: Boolean = false,
    ) {
        var value by remember { mutableIntStateOf(5) }
        var deaf by remember { mutableStateOf(false) }
        Row(
            Modifier
                .onPreviewKeyEvent { swallow != null && it.key == swallow }
                .uiPart(
                    Counter.root,
                    disabled = disabled,
                    label = label,
                    value = PartValue.Range(value.toFloat(), 0f..max.toFloat()),
                    onKey = { event ->
                        if (!deaf) {
                            value = when (event.key) {
                                NavKey.ArrowUp -> (value + 1).coerceAtMost(max)
                                NavKey.ArrowDown -> (value - 1).coerceAtLeast(0)
                                NavKey.Home -> 0
                                // A grid of steps that does not reach the bound, and an End that goes to the bound.
                                NavKey.End -> if (endShortOfTheBound) max - 1 else max
                                else -> value
                            }
                        }
                        if (deafAfterEnd && event.key == NavKey.End) deaf = true
                        true
                    },
                ),
        ) {
            Box(
                Modifier
                    .then(if (lessFocusable) Modifier.focusable() else Modifier)
                    .uiPart(Counter.less, disabled = !(!disabled && value > 0), label = "Less", onStep = { value -= 1; value > 0 })
                    .size(20.dp),
            )
            Box(
                Modifier
                    .uiPart(
                        Counter.more,
                        disabled = !(!disabled && value < max),
                        label = "More",
                        onStep = { value += 1; value < max },
                    )
                    .then(if (fireWhileDisabled) Modifier.clickable { } else Modifier)
                    .size(20.dp),
            )
        }
    }

    @Test
    fun aCounterPassesAndIsPutBack() = runComposeUiTest {
        setContent { Page { Box(Modifier.testTag("root")) { UiPrimitive(Counter.definition) { CounterSubject() } } } }
        checkPattern(tagged("root"), Counter.definition)
        assertEquals(5f, onSlot("counter").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current)
    }

    @Test
    fun aDisabledCounterPasses() = passing(Counter.definition) { CounterSubject(disabled = true) }

    @Test
    fun aButtonAtItsLimitIsMovedOffItAndTested() = passing(Counter.definition) { CounterSubject(max = 5) }

    @Test
    fun aDeclaredKeyThatIsSwallowed() = failing(Counter.definition, { CounterSubject(swallow = Key.DirectionDown) }) {
        assertReports(it, "counter/root", "ArrowDown does nothing after ArrowUp")
    }

    @Test
    fun aValueWhoseEndIsNotTheLastOneItReaches() = failing(Counter.definition, { CounterSubject(endShortOfTheBound = true) }) {
        assertReports(it, "counter/root", "End should reach the last value", "ArrowUp")
    }

    @Test
    fun aComponentThatStopsAnsweringKeys() = failing(Counter.definition, { CounterSubject(deafAfterEnd = true) }) {
        assertReports(it, "counter/root", "do nothing")
    }

    @Test
    fun aMissingNameAndAButtonThatTakesFocus() = failing(
        Counter.definition,
        { CounterSubject(label = null, lessFocusable = true) },
    ) {
        assertReports(it, "counter/root", "has no name")
        assertReports(it, "counter/less", "takes focus, but is declared to take none")
        assertReports(it, "counter/less", "is a second Tab stop next to counter/root")
    }

    @Test
    fun aPartThatIsNeverComposed() = failing(Counter.definition, {
        Box(
            Modifier.uiPart(
                Counter.root,
                label = "Amount",
                value = PartValue.Range(1f, 0f..2f),
                onKey = { true },
            ).size(20.dp),
        )
    }) {
        assertReports(it, "counter/less", "is never composed")
        assertReports(it, "counter/more", "is never composed")
    }

    @Test
    fun aRootWithoutTheComponent() = runComposeUiTest {
        setContent { Page { Box(Modifier.testTag("root").size(20.dp)) } }
        assertReports(failureOf { checkPattern(tagged("root"), Counter.definition) }, "counter/root", "no part of it")
    }

    // --- parts whose behavior comes from a behavior modifier ---

    @Test
    fun aDeclaredPartWhoseBehaviorTakesNoFocus() = failing(Card.definition, {
        var count by remember { mutableIntStateOf(0) }
        Column(Modifier.uiPartDeclared(Card.root)) {
            Box(
                Modifier.press(focusable = false) { count++ }
                    .uiPartDeclared(Card.open, label = "Open", pressCount = { count })
                    .size(20.dp),
            )
        }
    }) {
        assertReports(it, "card/open", "cannot take focus")
    }

    @Test
    fun aDeclaredPartWhosePressNeverReachesTheCount() = failing(Card.definition, {
        var count by remember { mutableIntStateOf(0) }
        Column(Modifier.uiPartDeclared(Card.root)) {
            Box(
                Modifier.press { }
                    .uiPartDeclared(Card.open, label = "Open", pressCount = { count })
                    .size(20.dp),
            )
        }
    }) {
        assertReports(it, "card/open", "a click should press it once, but it did not fire")
        assertReports(it, "card/open", "Enter should press it once")
        assertReports(it, "card/open", "Space should press it once")
    }

    /** Every click changes what is shown, and still nothing says how often the press fired. */
    @Test
    fun aDeclaredPartWithoutPressCount() = failing(Card.definition, {
        var on by remember { mutableStateOf(false) }
        Column(Modifier.uiPartDeclared(Card.root)) {
            Box(
                Modifier.press { on = !on }
                    .uiRole(UiRole.Button, checked = on)
                    .uiPartDeclared(Card.open, label = "Open")
                    .size(20.dp),
            )
        }
    }) {
        assertReports(it, "card/open", "press NOT VERIFIED", "pressCount")
    }

    @Test
    fun aDeclaredPartWithoutItsRole() = failing(Card.definition, {
        var count by remember { mutableIntStateOf(0) }
        Column(Modifier.uiPartDeclared(Card.root)) {
            Box(
                Modifier.press(role = null) { count++ }
                    .uiPartDeclared(Card.open, label = "Open", pressCount = { count })
                    .size(20.dp),
            )
        }
    }) {
        assertReports(it, "card/open", "declares UiRole.Button", "has no role")
    }

    @Test
    fun aDeclaredPartWithBothKindsOfDeliveryPasses() = passing(Card.definition) {
        var count by remember { mutableIntStateOf(0) }
        Column(Modifier.uiPartDeclared(Card.root)) {
            Box(
                Modifier.press { count++ }
                    .uiPartDeclared(Card.open, label = "Open", pressCount = { count })
                    .size(20.dp),
            )
        }
    }

    // --- hold, toggle, repeat ---

    @Composable
    private fun EraserSubject(fireOnClick: Boolean = false, disabled: Boolean = false) {
        var count by remember { mutableIntStateOf(0) }
        Column(Modifier.uiPart(Eraser.root)) {
            if (fireOnClick) {
                Box(Modifier.press { count++ }.uiPartDeclared(Eraser.erase, label = "Erase", pressCount = { count }).size(20.dp))
            } else {
                Box(Modifier.uiPart(Eraser.erase, disabled = disabled, label = "Erase", onPress = { }).size(20.dp))
            }
        }
    }

    @Composable
    private fun MuterSubject(stuck: Boolean = false, disabled: Boolean = false) {
        var on by remember { mutableStateOf(false) }
        Column(Modifier.uiPart(Muter.whole)) {
            Box(
                Modifier.uiPart(Muter.root, disabled = disabled, label = "Mute", checked = on, onPress = { if (!stuck) on = !on })
                    .size(20.dp),
            )
        }
    }

    @Test
    fun aHoldThatWorksPasses() = passing(Eraser.definition) { EraserSubject() }

    @Test
    fun aDisabledHoldDoesNotFire() = passing(Eraser.definition) { EraserSubject(disabled = true) }

    @Test
    fun aHoldThatFiresOnAClick() = failing(Eraser.definition, { EraserSubject(fireOnClick = true) }) {
        assertReports(it, "eraser/erase", "a click should do nothing")
    }

    @Test
    fun aToggleThatWorksPasses() = passing(Muter.definition) { MuterSubject() }

    @Test
    fun aDisabledToggleDoesNotFire() = passing(Muter.definition) { MuterSubject(disabled = true) }

    @Test
    fun aToggleThatStaysPut() = failing(Muter.definition, { MuterSubject(stuck = true) }) {
        assertReports(it, "muter/mute", "should flip its checked state")
    }

    @Test
    fun twoUsesOfTheOneTabStop() = failing(TwoStops.definition, {
        Column(Modifier.uiPart(TwoStops.root)) {
            for (key in listOf("a", "b")) {
                Box(Modifier.uiPart(TwoStops.one, key = key).size(20.dp))
            }
        }
    }) {
        assertEquals("checkPattern(two-stops) found 1 problem:", it.lineSequence().first())
        assertReports(it, "two-stops/one[b]", "is a second Tab stop next to two-stops/one[a]")
    }

    // --- a dialog of the consumer's own ---

    private var dialogOpen = false
    private val answered = mutableListOf<String>()

    @Composable
    private fun DialogSubject(defaultOpen: Boolean, cancelNamed: Boolean, help: Boolean, confirmKeys: Boolean) {
        var changes by remember { mutableIntStateOf(0) }
        val popup = rememberPopup(dialogPreset, defaultOpen = defaultOpen, onOpenChange = { _, _ -> changes++ })
        dialogOpen = popup.open
        fun answer(answer: String) {
            answered += answer
            val _ = popup.close()
        }
        Column(Modifier.uiPart(Confirm.root)) {
            Box(
                Modifier.testTag("trigger").popupTrigger(popup).uiRole(UiRole.Button)
                    .uiPartDeclared(Confirm.trigger, label = "Delete", pressCount = { changes })
                    .size(40.dp),
            )
            PopupContent(popup, title = "Delete the file?") {
                Column {
                    Box(
                        Modifier.uiPart(Confirm.cancel, label = "Cancel".takeIf { cancelNamed }, onPress = { answer("cancel") })
                            .size(40.dp),
                    )
                    var confirmed by remember { mutableIntStateOf(0) }
                    if (confirmKeys) {
                        Box(
                            Modifier.uiPart(
                                Confirm.confirm,
                                label = "Delete",
                                onPress = { answer("confirm") },
                            ).size(40.dp),
                        )
                    } else {
                        // A tap and nothing else: no focus, no keys.
                        Box(
                            Modifier.pointerInput(Unit) { detectTapGestures { confirmed++ } }
                                .semantics {
                                    contentDescription = "Delete"
                                    onClick {
                                        confirmed++
                                        true
                                    }
                                }
                                .uiRole(UiRole.Button)
                                .uiPartDeclared(Confirm.confirm, label = "Delete", pressCount = { confirmed })
                                .size(40.dp),
                        )
                    }
                    if (help) Box(Modifier.uiPart(Confirm.help, label = "Help", onPress = {}).size(40.dp))
                }
            }
        }
    }

    private fun ComposeUiTest.dialog(
        defaultOpen: Boolean = false,
        cancelNamed: Boolean = true,
        help: Boolean = true,
        confirmKeys: Boolean = true,
    ) {
        answered.clear()
        setContent {
            Page {
                Box(Modifier.testTag("root")) {
                    UiPrimitive(Confirm.definition) { DialogSubject(defaultOpen, cancelNamed, help, confirmKeys) }
                }
            }
        }
    }

    @Test
    fun aDialogOfYourOwnPassesFromClosed() = runComposeUiTest {
        dialog()
        checkPattern(tagged("root"), Confirm.definition)
        assertEquals(false, dialogOpen)
        // A click, Enter and Space on each button of the closed dialog.
        assertEquals(listOf("cancel", "cancel", "cancel", "confirm", "confirm", "confirm"), answered.sorted())
    }

    @Test
    fun aDialogOfYourOwnPassesFromOpen() = runComposeUiTest {
        dialog(defaultOpen = true)
        checkPattern(tagged("root"), Confirm.definition)
        assertEquals(true, dialogOpen)
        assertEquals(listOf("cancel", "cancel", "cancel", "confirm", "confirm", "confirm"), answered.sorted())
    }

    @Test
    fun aFaultyButtonOfADialogIsReportedFromClosed() = runComposeUiTest {
        dialog(cancelNamed = false)
        assertReports(failureOf { checkPattern(tagged("root"), Confirm.definition) }, "own-confirm/cancel", "has no name")
        assertEquals(false, dialogOpen)
    }

    @Test
    fun aButtonOfADialogThatKeysCannotPressIsReported() = runComposeUiTest {
        dialog(defaultOpen = true, confirmKeys = false)
        assertReports(failureOf { checkPattern(tagged("root"), Confirm.definition) }, "own-confirm/confirm", "cannot take focus")
        assertEquals(true, dialogOpen)
    }

    @Test
    fun aDialogPartThatNoStateShowsIsReported() = runComposeUiTest {
        dialog(help = false)
        val message = failureOf { checkPattern(tagged("root"), Confirm.definition) }
        assertEquals("checkPattern(own-confirm) found 1 problem:", message.lineSequence().first())
        assertReports(message, "own-confirm/help", "is never composed")
    }

    @Test
    fun aDeclaredRepeatThatDoesNotRepeat() = failing(Steps.definition, {
        var count by remember { mutableIntStateOf(0) }
        Column(Modifier.uiPartDeclared(Steps.root)) {
            Box(Modifier.press { count++ }.uiPartDeclared(Steps.next, label = "Next", pressCount = { count }).size(20.dp))
        }
    }) {
        assertReports(it, "steps/next", "should step once as the press starts")
        assertReports(it, "steps/next", "should repeat while it is held")
    }

    @Test
    fun aDeclaredRepeatThatRepeatsPasses() = passing(Steps.definition) {
        var count by remember { mutableIntStateOf(0) }
        val repeat = rememberRepeat(onStep = { count++; true })
        Column(Modifier.uiPartDeclared(Steps.root)) {
            Box(
                Modifier.repeatable(repeat)
                    .uiRole(UiRole.Button)
                    .uiPartDeclared(Steps.next, label = "Next", pressCount = { count })
                    .size(20.dp),
            )
        }
    }

    @Test
    fun aDisabledPartThatStillFires() = failing(Card.definition, {
        var count by remember { mutableIntStateOf(0) }
        Column(Modifier.uiPartDeclared(Card.root)) {
            Box(
                Modifier.press { count++ }
                    .uiRole(UiRole.Button, disabled = true)
                    .uiPartDeclared(Card.open, label = "Open", pressCount = { count })
                    .size(20.dp),
            )
        }
    }) {
        assertReports(it, "card/open", "is disabled but a press fired once")
        assertReports(it, "card/open", "is disabled but Enter fired once")
    }

    // --- repeated parts, actions, secrets ---

    @Composable
    private fun BoardSubject(keys: List<String>, unreachable: String? = null, publish: Boolean = true) {
        Row(
            // Semantics set outside the part's win over its own.
            (if (publish) Modifier else Modifier.otherActions())
                .uiPart(Board.root, actions = listOf(AgentAction(move, "Move card") { null })),
        ) {
            for (key in keys) {
                Box(
                    Modifier.focusProperties {
                        if (key == unreachable) {
                            onEnter = {
                                if (requestedFocusDirection == FocusDirection.Next ||
                                    requestedFocusDirection == FocusDirection.Previous
                                ) {
                                    cancelFocusChange()
                                }
                            }
                        }
                    }.focusGroup(),
                ) {
                    Box(Modifier.uiPart(Board.column, key = key, label = key, onPress = { }).size(20.dp))
                }
            }
        }
    }

    private fun Modifier.otherActions(): Modifier = semantics { this[AgentActionsKey] = emptyList() }

    @Test
    fun aBoardPasses() = passing(Board.definition) { BoardSubject(listOf("a", "b")) }

    @Test
    fun twoUsesWithOneKeyAndAStopTabNeverReaches() = failing(
        Board.definition,
        { BoardSubject(listOf("a", "a", "b"), unreachable = "b") },
    ) {
        assertReports(it, "board/column[a]", "is on 2 elements")
        assertReports(it, "board/column[b]", "Tab never reaches it")
    }

    @Test
    fun aDeclaredActionThatIsNotPublished() = failing(Board.definition, { BoardSubject(listOf("a"), publish = false) }) {
        assertReports(it, "board/root", "moveCard", "does not publish it")
    }

    @Test
    fun aSecretComponentPasses() = passing(Secret.definition) {
        var value by remember { mutableIntStateOf(1) }
        Box(
            Modifier.uiPart(
                Secret.root,
                value = PartValue.Range(value.toFloat(), 0f..9f),
                onKey = { event ->
                    value = if (event.key == NavKey.ArrowUp) (value + 1).coerceAtMost(9) else (value - 1).coerceAtLeast(0)
                    true
                },
            ).size(20.dp),
        )
    }

    // --- what a press changes ---

    /** The first button goes away with the second's press, which has its turn first. */
    @Test
    fun aPartThatLeftBeforeItsTurnIsNotVerified() = failing(Board.definition, {
        var shown by remember { mutableStateOf(true) }
        Row(Modifier.uiPart(Board.root, actions = listOf(AgentAction(move, "Move card") { null }))) {
            Box(Modifier.uiPart(Board.column, key = "hide", label = "Hide", onPress = { shown = false }).size(20.dp))
            if (shown) Box(Modifier.uiPart(Board.column, key = "gone", label = "Gone", onPress = { }).size(20.dp))
        }
    }) {
        assertReports(it, "board/column[gone]", "press NOT VERIFIED", "left the tree")
    }

    @Test
    fun aButtonThatItsOwnPressDisablesIsNotVerifiedByKeys() = failing(Card.definition, {
        var used by remember { mutableStateOf(false) }
        Column(Modifier.uiPart(Card.root)) {
            Box(Modifier.uiPart(Card.open, disabled = used, label = "Once", onPress = { used = true }).size(20.dp))
        }
    }) {
        assertReports(it, "card/open", "Enter NOT VERIFIED", "disabled it")
    }

    @Test
    fun theSelectionAPressChangedIsPutBack() = runComposeUiTest {
        var chosen by mutableStateOf("b")
        setContent {
            Page {
                Box(Modifier.testTag("root")) {
                    UiPrimitive(Board.definition) {
                        Row(Modifier.uiPart(Board.root, actions = listOf(AgentAction(move, "Move card") { null }))) {
                            for (key in listOf("a", "b", "c")) {
                                Box(
                                    Modifier.uiPart(
                                        Board.column,
                                        key = key,
                                        label = key,
                                        selected = chosen == key,
                                        onPress = { chosen = key },
                                    ).size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        checkPattern(tagged("root"), Board.definition)
        assertEquals("b", chosen)
    }

    // --- popups ---

    @Composable
    private fun PickerSubject(named: Boolean, chosen: MutableList<String>) {
        var changes by remember { mutableIntStateOf(0) }
        val popup = rememberPopup(popoverPreset, onOpenChange = { _, _ -> changes++ })
        Column(Modifier.uiPart(Picker.root)) {
            Box(
                Modifier.testTag("trigger").popupTrigger(popup).uiRole(UiRole.Button)
                    .uiPartDeclared(Picker.trigger, label = "Open", pressCount = { changes })
                    .size(40.dp),
            )
            PopupContent(popup) {
                Column {
                    for (key in listOf("a", "b")) {
                        Box(
                            Modifier.uiPart(Picker.choice, key = key, label = key.takeIf { named || it == "a" }, onPress = { chosen += key })
                                .size(40.dp),
                        )
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.openPicker(named: Boolean, chosen: MutableList<String> = mutableListOf()) {
        setContent { Page { Box(Modifier.testTag("root")) { UiPrimitive(Picker.definition) { PickerSubject(named, chosen) } } } }
        pressOn("trigger", Key.Enter)
    }

    @Test
    fun thePartsInAnOpenPopupAreCheckedAndItStaysOpen() = runComposeUiTest {
        val chosen = mutableListOf<String>()
        openPicker(named = true, chosen)
        checkPattern(tagged("root"), Picker.definition)
        // A click, Enter and Space each.
        assertEquals(listOf("a", "a", "a", "b", "b", "b"), chosen.sorted())
        onAllNodes(hasSlot("own-picker-choice"), useUnmergedTree = true).assertCountEquals(2)
    }

    @Test
    fun thePartsOfAClosedPopupAreCheckedAndItStaysClosed() = runComposeUiTest {
        val chosen = mutableListOf<String>()
        setContent { Page { Box(Modifier.testTag("root")) { UiPrimitive(Picker.definition) { PickerSubject(true, chosen) } } } }
        checkPattern(tagged("root"), Picker.definition)
        assertEquals(listOf("a", "a", "a", "b", "b", "b"), chosen.sorted())
        onAllNodes(hasSlot("own-picker-choice"), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun aFaultyPartInAPopupIsReported() = runComposeUiTest {
        openPicker(named = false)
        assertReports(failureOf { checkPattern(tagged("root"), Picker.definition) }, "own-picker/choice[b]", "has no name")
    }

    // --- thumbs of the slider behavior ---

    @Composable
    private fun ThumbsSubject(labelled: Boolean = true) {
        val slider = rememberSlider(defaultValues = listOf(20.0, 80.0))
        Box(Modifier.uiPart(Thumbs.root).width(200.dp).height(20.dp).sliderControl(slider)) {
            for (index in 0..1) {
                Box(
                    Modifier.sliderThumb(slider, index)
                        .uiPartDeclared(Thumbs.thumb, key = index, label = if (labelled) "Value $index" else null)
                        .size(20.dp),
                )
            }
        }
    }

    @Test
    fun thumbsOfTheSliderBehaviorPass() = passing(Thumbs.definition) { ThumbsSubject() }

    @Test
    fun thumbsWithoutAName() = failing(Thumbs.definition, { ThumbsSubject(labelled = false) }) {
        assertReports(it, "thumbs/thumb[0]", "has no name")
        assertReports(it, "thumbs/thumb[1]", "has no name")
        assertFalse("press" in it, it)
    }
}
