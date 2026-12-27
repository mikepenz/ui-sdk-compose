package com.mikepenz.uisdk.components.primitive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.semantics.AgentPartKey
import com.mikepenz.uisdk.compose.semantics.AgentSetKey
import com.mikepenz.uisdk.compose.semantics.AgentValueKey
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.UiRoleKey
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private typealias Change = Triple<Int, ValueStepperReason, ChangeSource>

@OptIn(ExperimentalTestApi::class)
class ValueStepperTest {
    private val changes = mutableListOf<Change>()
    private val record: (Int, ChangeDetails<ValueStepperReason>) -> Unit = { value, details ->
        changes += Change(value, details.reason, details.source)
    }

    @androidx.compose.runtime.Composable
    private fun Subject(
        tag: String = "stepper",
        label: String? = "Amount",
        value: Int? = null,
        defaultValue: Int = 5,
        range: IntRange = 0..100,
        disabled: Boolean = false,
        onValueChange: ((Int, ChangeDetails<ValueStepperReason>) -> Unit)? = record,
        valueText: ((Int) -> String)? = null,
    ) {
        ValueStepper(
            label = label,
            decreaseLabel = "Less",
            increaseLabel = "More",
            modifier = Modifier.testTag(tag),
            value = value,
            defaultValue = defaultValue,
            onValueChange = onValueChange,
            range = range,
            disabled = disabled,
            valueText = valueText,
            decreaseContent = { BasicText("-", Modifier.size(20.dp)) },
            increaseContent = { BasicText("+", Modifier.size(20.dp)) },
        ) { BasicText(it, Modifier.size(40.dp, 20.dp)) }
    }

    private fun ComposeUiTest.now(tag: String = "stepper"): Int =
        onNodeWithTag(tag).prop(SemanticsProperties.ProgressBarRangeInfo)!!.current.toInt()

    private fun ComposeUiTest.info(slot: String): UiPartInfo = slot(slot).prop(UiPartKey)!!

    @Test
    fun oneTabStopWithKeysOverButtonsThatTakeNoFocus() = runComposeUiTest {
        setContent {
            Column {
                Subject("first")
                Subject("second")
            }
        }
        onNodeWithTag("first").focus()
        press(Key.Tab)
        assertTrue(onNodeWithTag("second").hasFocus(), "Tab goes from one instance to the next")

        val expected = listOf(
            Key.DirectionUp to 6, Key.DirectionRight to 7, Key.DirectionDown to 6, Key.DirectionLeft to 5,
            Key.PageUp to 15, Key.PageDown to 5, Key.MoveEnd to 100, Key.MoveHome to 0,
        )
        for ((key, value) in expected) {
            press(key)
            assertEquals(value, now("second"), "after $key")
        }
        assertEquals(expected.map { Change(it.second, ValueStepperReason.Key, ChangeSource.Keyboard) }, changes)
        assertEquals(5, now("first"))
        assertTrue(onNodeWithTag("second").hasFocus())
        for (slot in listOf("value-stepper-decrement", "value-stepper-increment")) {
            val nodes = onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot(slot)).fetchSemanticsNodes()
            assertTrue(nodes.none { SemanticsActions.RequestFocus in it.config }, "$slot takes no focus")
        }
    }

    @Test
    fun rightAndLeftSwapInRightToLeft() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Subject() } }
        onNodeWithTag("stepper").focus()
        press(Key.DirectionLeft)
        assertEquals(6, now())
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        assertEquals(4, now())
    }

    @Test
    fun itSaysWhatItIs() = runComposeUiTest {
        setContent {
            Column {
                Subject("first", valueText = { "$it pieces" })
                Subject("second")
            }
        }
        val root = onNodeWithTag("first")
        assertEquals(listOf("Amount"), root.prop(SemanticsProperties.ContentDescription))
        assertEquals("5 pieces", root.stateText())
        assertEquals(ProgressBarRangeInfo(5f, 0f..100f, 0), root.prop(SemanticsProperties.ProgressBarRangeInfo))
        assertEquals(Role.ValuePicker, root.prop(SemanticsProperties.Role))
        assertEquals(UiRole.Spinner, root.prop(UiRoleKey))
        assertEquals("5 pieces", root.prop(AgentValueKey))
        assertEquals(Stepper.root.agent, root.prop(AgentPartKey))

        val buttons = onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot("value-stepper-increment"))
        val more = buttons.fetchSemanticsNodes().first().config
        assertEquals(listOf("More"), more[SemanticsProperties.ContentDescription])
        assertEquals(Role.Button, more[SemanticsProperties.Role])
        assertEquals(UiRole.Button, more[UiRoleKey])

        val parts = onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(UiPartKey), useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.config[UiPartKey] }
        assertEquals(8, parts.size)
        val composed = listOf(Stepper.root, Stepper.decrement, Stepper.value, Stepper.increment)
        assertEquals(composed + composed, parts.map { it.part })
        assertTrue(parts.take(4).all { it.instance === parts.first().instance })
        assertNotSame(parts.first().instance, parts.last().instance)
        assertEquals(8, parts.first().keys.size)
        assertNull(parts.first().pressCount)
        assertEquals(0, parts[1].pressCount!!.invoke())
    }

    @Test
    fun aClickStepsOnce() = runComposeUiTest {
        setContent { Subject() }
        slot("value-stepper-increment").performMouseInput { click() }
        assertEquals(6, now())
        slot("value-stepper-decrement").performMouseInput { click() }
        assertEquals(5, now())
        assertEquals(
            listOf(
                Change(6, ValueStepperReason.IncrementPress, ChangeSource.Mouse),
                Change(5, ValueStepperReason.DecrementPress, ChangeSource.Mouse),
            ),
            changes,
        )
        assertEquals(1, info("value-stepper-increment").pressCount!!.invoke())
        // A screen reader's click steps too.
        slot("value-stepper-increment").performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(6, now())
    }

    @Test
    fun holdingRepeatsUntilReleased() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Subject() }
        mainClock.advanceTimeByFrame()
        val more = slot("value-stepper-increment")
        more.performMouseInput {
            moveTo(center)
            press()
        }
        mainClock.advanceTimeByFrame()
        assertEquals(6, now(), "one step as the press starts")
        assertTrue(info("value-stepper-increment").pressed())
        mainClock.advanceTimeBy(1000)
        val held = now()
        assertTrue(held > 10, "it repeats while held: $held")
        assertEquals(held - 5, info("value-stepper-increment").pressCount!!.invoke())
        more.performMouseInput { release() }
        mainClock.advanceTimeByFrame()
        val released = now()
        mainClock.advanceTimeBy(1000)
        assertEquals(released, now(), "nothing after the release")
        assertEquals(false, info("value-stepper-increment").pressed())
    }

    @Test
    fun theLimitDisablesTheButtonAndEndsItsHold() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Subject(defaultValue = 98) }
        mainClock.advanceTimeByFrame()
        val more = slot("value-stepper-increment")
        more.performMouseInput {
            moveTo(center)
            press()
        }
        mainClock.advanceTimeBy(2000)
        assertEquals(100, now())
        assertEquals(listOf(99, 100), changes.map { it.first })
        assertTrue(SemanticsProperties.Disabled in more.fetchSemanticsNode().config)
        assertEquals(false, info("value-stepper-increment").pressed())
        more.performMouseInput { release() }
        mainClock.autoAdvance = true
        waitForIdle()
        more.performMouseInput { click() }
        assertEquals(2, changes.size)
        // The other button and the keys still work.
        onNodeWithTag("stepper").focus()
        press(Key.DirectionDown)
        assertEquals(99, now())
    }

    @Test
    fun disabledDoesNothing() = runComposeUiTest {
        setContent { Subject(disabled = true) }
        val root = onNodeWithTag("stepper")
        assertTrue(SemanticsProperties.Disabled in root.fetchSemanticsNode().config)
        assertTrue(SemanticsActions.RequestFocus !in root.fetchSemanticsNode().config)
        assertNull(root.prop(SemanticsActions.SetProgress))
        assertNull(root.prop(AgentSetKey))
        slot("value-stepper-increment").performMouseInput { click() }
        assertEquals(5, now())
        assertEquals(emptyList(), changes)
    }

    @Test
    fun aRefusedChangeIsReportedAsRefused() = runComposeUiTest {
        // Controlled, and the owner never passes the new value on: it cancels.
        setContent {
            Subject(value = 5, onValueChange = { value, details ->
                record(value, details)
                details.cancel()
            })
        }
        val root = onNodeWithTag("stepper")
        assertEquals(false, root.prop(SemanticsActions.SetProgress)!!.action!!.invoke(9f))
        assertEquals("the value was refused", root.prop(AgentSetKey)!!.invoke(listOf("9")))
        root.focus()
        press(Key.DirectionUp)
        slot("value-stepper-increment").performMouseInput { click() }
        assertEquals(5, now())
        assertEquals(listOf(9, 9, 6, 6), changes.map { it.first })
    }

    @Test
    fun theOwnerOfTheValueDecides() = runComposeUiTest {
        var value by mutableStateOf(5)
        setContent { Subject(value = value, onValueChange = { next, _ -> value = next * 2 }) }
        onNodeWithTag("stepper").focus()
        press(Key.DirectionUp)
        assertEquals(12, now())
        value = 40
        waitForIdle()
        assertEquals(40, now())
    }

    @Test
    fun screenReadersAndAgentsSetTheValue() = runComposeUiTest {
        setContent { Subject(range = 0..10) }
        val root = onNodeWithTag("stepper")
        root.performSemanticsAction(SemanticsActions.SetProgress) { val _ = it(7f) }
        assertEquals(7, now())
        runOnIdle {
            val set = root.prop(AgentSetKey)!!
            for (bad in listOf("eleven", "11", "NaN", "Infinity")) {
                assertEquals("expected a number from 0 to 10", set(listOf(bad)), bad)
            }
            assertEquals("expected a number from 0 to 10", set(listOf("1", "2")))
            assertNull(set(listOf("3")))
        }
        assertEquals(3, now())
    }

    @Test
    fun aFieldNamesIt() = runComposeUiTest {
        setContent {
            Field {
                FieldLabel(text = "Quantity") { BasicText("Quantity") }
                Subject(label = null)
            }
        }
        val root = onNodeWithTag("stepper")
        assertEquals(listOf("Quantity"), root.prop(SemanticsProperties.ContentDescription))
        // The buttons keep their own names inside the field.
        assertEquals(listOf("Less"), slot("value-stepper-decrement").prop(SemanticsProperties.ContentDescription))
    }

    @Test
    fun aSecondDefinitionIsItsOwnComponent() = runComposeUiTest {
        val pin = ValueStepperParts("pin-stepper", secret = true)
        setContent {
            ValueStepper(
                label = "PIN",
                decreaseLabel = "Less",
                increaseLabel = "More",
                parts = pin,
                decreaseContent = { Box(Modifier.size(20.dp)) },
                increaseContent = { Box(Modifier.size(20.dp)) },
            ) { BasicText(it) }
        }
        assertSame(pin.root, info("pin-stepper").part)
        assertEquals("pin-stepper-increment", info("pin-stepper-increment").part.slot)
    }
}
