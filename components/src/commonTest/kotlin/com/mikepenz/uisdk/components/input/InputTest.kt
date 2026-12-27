package com.mikepenz.uisdk.components.input

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.LocalOwnerAnswerTimeout
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.change.withSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration

@OptIn(ExperimentalTestApi::class)
class InputTest {
    @Test
    fun typingUpdatesUncontrolledTextAndReportsInputChange() = runComposeUiTest {
        val calls = mutableListOf<Pair<String, InputReason>>()
        setContent { Input(Modifier.size(100.dp, 30.dp), onValueChange = { v, d -> calls += v to d.reason }) }
        slot("input").performTextInput("abc")
        assertEquals("abc", slot("input").editableText())
        assertEquals(InputReason.InputChange, calls.last().second)
        assertEquals("abc", calls.last().first)
    }

    @Test
    fun defaultValueSeedsTheField() = runComposeUiTest {
        setContent { Input(Modifier.size(100.dp, 30.dp), defaultValue = "hello") }
        assertEquals("hello", slot("input").editableText())
    }

    @Test
    fun controlledFollowsTheParentAndRefusalReverts() = runComposeUiTest {
        var value by mutableStateOf("a")
        var accept = false
        setContent { Input(Modifier.size(100.dp, 30.dp), value = value, onValueChange = { v, _ -> if (accept) value = v }) }
        slot("input").performTextInput("b")
        waitForIdle()
        assertEquals("a", slot("input").editableText())
        accept = true
        slot("input").performTextInput("c")
        waitForIdle()
        assertEquals("ac", value)
        assertEquals("ac", slot("input").editableText())
        value = "zzz"
        waitForIdle()
        assertEquals("zzz", slot("input").editableText())
    }

    /** A key can arrive after a recomposition and before the effects it started have run (Android does this while typing). */
    @Test
    fun controlledKeepsAKeyThatArrivesBeforeTheOwnersValueIsWritten() = runComposeUiTest {
        var value by mutableStateOf("")
        var typedMore = false
        setContent {
            val controller = rememberInputController()
            val composed = value
            SideEffect {
                if (composed == "a" && !typedMore) {
                    typedMore = true
                    val _ = controller.call { it.setValue("ab") }
                }
            }
            Input(Modifier.size(100.dp, 30.dp), value = value, onValueChange = { v, _ -> value = v }, controller = controller)
        }
        mainClock.autoAdvance = false
        slot("input").performTextInput("a")
        mainClock.advanceTimeByFrame()
        assertEquals("ab", slot("input").editableText())
        slot("input").performTextInput("c")
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("abc", slot("input").editableText())
        assertEquals("abc", value)
    }

    @Test
    fun controlledIgnoresALateEchoOfAnEarlierKey() = runComposeUiTest {
        var value by mutableStateOf("")
        val reports = mutableListOf<String>()
        setContent { Input(Modifier.size(100.dp, 30.dp), value = value, onValueChange = { v, _ -> reports += v }) }
        mainClock.autoAdvance = false
        slot("input").performTextInput("a")
        slot("input").performTextInput("b")
        slot("input").performTextInput("c")
        // The owner is a few keys behind.
        value = reports[0]
        mainClock.advanceTimeByFrame()
        assertEquals("abc", slot("input").editableText())
        value = reports[1]
        mainClock.advanceTimeByFrame()
        assertEquals("abc", slot("input").editableText())
        value = reports[2]
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("abc", slot("input").editableText())
        assertEquals(listOf("a", "ab", "abc"), reports)
    }

    @Test
    fun controlledRefusalOfALaterKeyInTheSameFrameWins() = runComposeUiTest {
        var value by mutableStateOf("")
        setContent { Input(Modifier.size(100.dp, 30.dp), value = value, onValueChange = { v, _ -> if (v.none { it.isDigit() }) value = v }) }
        mainClock.autoAdvance = false
        slot("input").performTextInput("a")
        slot("input").performTextInput("1")
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("a", slot("input").editableText())
        assertEquals("a", value)
    }

    @Test
    fun controlledOwnerChangeWinsWhileReportsAreUnanswered() = runComposeUiTest {
        var value by mutableStateOf("")
        setContent { Input(Modifier.size(100.dp, 30.dp), value = value, onValueChange = { _, _ -> }) }
        mainClock.autoAdvance = false
        slot("input").performTextInput("a")
        slot("input").performTextInput("b")
        value = "zzz"
        mainClock.advanceTimeByFrame()
        assertEquals("zzz", slot("input").editableText())
    }

    /** A value that goes through a flow comes back many frames later. */
    @Test
    fun controlledKeepsTheTextOfAnOwnerThatAnswersAfterManyFrames() = runComposeUiTest {
        var value by mutableStateOf("")
        val reports = mutableListOf<String>()
        setContent { Input(Modifier.size(100.dp, 30.dp), value = value, onValueChange = { v, _ -> reports += v }) }
        mainClock.autoAdvance = false
        slot("input").performTextInput("a")
        repeat(8) { mainClock.advanceTimeByFrame() }
        assertEquals("a", slot("input").editableText())
        slot("input").performTextInput("b")
        repeat(8) { mainClock.advanceTimeByFrame() }
        assertEquals("ab", slot("input").editableText())
        value = reports.last()
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("ab", slot("input").editableText())
        assertEquals(listOf("a", "ab"), reports)
    }

    @Test
    fun silenceRefusesOnlyOnceTheOwnersTimeIsUp() = runComposeUiTest {
        setContent { Input(Modifier.size(100.dp, 30.dp), value = "", onValueChange = { _, _ -> }) }
        mainClock.autoAdvance = false
        slot("input").performTextInput("a")
        mainClock.advanceTimeBy(400)
        assertEquals("a", slot("input").editableText())
        mainClock.advanceTimeBy(200)
        assertEquals("", slot("input").editableText())
    }

    /** A pipeline that lags but keeps answering is not silent. */
    @Test
    fun eachAnswerGivesTheOwnerItsTimeAgain() = runComposeUiTest {
        var value by mutableStateOf("")
        setContent { Input(Modifier.size(100.dp, 30.dp), value = value, onValueChange = { _, _ -> }) }
        mainClock.autoAdvance = false
        listOf("a", "b", "c").forEach { slot("input").performTextInput(it) }
        for (answer in listOf("a", "ab", "abc")) {
            mainClock.advanceTimeBy(400)
            value = answer
            mainClock.advanceTimeByFrame()
            assertEquals("abc", slot("input").editableText())
        }
    }

    @Test
    fun withoutATimeoutOnlyCancelOrAnotherValueRefuses() = runComposeUiTest {
        var value by mutableStateOf("")
        var cancel = false
        setContent {
            CompositionLocalProvider(LocalOwnerAnswerTimeout provides Duration.INFINITE) {
                Input(Modifier.size(100.dp, 30.dp), value = value, onValueChange = { _, d -> if (cancel) d.cancel() })
            }
        }
        slot("input").performTextInput("a")
        mainClock.advanceTimeBy(60_000)
        slot("input").performTextInput("b")
        waitForIdle()
        assertEquals("ab", slot("input").editableText())
        cancel = true
        slot("input").performTextInput("c")
        assertEquals("ab", slot("input").editableText())
        value = "owner"
        waitForIdle()
        assertEquals("owner", slot("input").editableText())
    }

    /** An agent asks and then looks: it must not be shown a value its owner is going to drop. */
    @Test
    fun anAgentsWriteThatIsIgnoredGoesBackWithinTwoFrames() = runComposeUiTest {
        lateinit var controller: Controller<InputApi>
        setContent {
            controller = rememberInputController()
            Input(Modifier.size(100.dp, 30.dp), value = "", onValueChange = { _, _ -> }, controller = controller)
        }
        waitForIdle()
        mainClock.autoAdvance = false
        runOnIdle { val _ = withSource(ChangeSource.Agent) { controller.call { it.setValue("x") } } }
        repeat(4) { mainClock.advanceTimeByFrame() }
        assertEquals("", slot("input").editableText())
    }

    @Test
    fun anUncontrolledOwnerHearsOnlyWhatTheInputTransformationLetsThrough() = runComposeUiTest {
        val reports = mutableListOf<String>()
        setContent {
            Input(Modifier.size(100.dp, 30.dp), inputTransformation = InputTransformation.maxLengthReject(3), onValueChange = { v, _ -> reports += v })
        }
        slot("input").performTextInput("abc")
        slot("input").performTextInput("d")
        waitForIdle()
        assertEquals(listOf("abc"), reports)
        assertEquals("abc", slot("input").editableText())
    }

    @Test
    fun aControlledOwnerCannotWritePastTheInputTransformation() = runComposeUiTest {
        var value by mutableStateOf("")
        val reports = mutableListOf<String>()
        setContent {
            Input(
                Modifier.size(100.dp, 30.dp),
                value = value,
                inputTransformation = InputTransformation.maxLengthReject(3),
                onValueChange = { v, _ ->
                    reports += v
                    value = v
                },
            )
        }
        slot("input").performTextInput("abc")
        slot("input").performTextInput("d")
        waitForIdle()
        assertEquals(listOf("abc"), reports)
        assertEquals("abc", value)
        assertEquals("abc", slot("input").editableText())
    }

    @Test
    fun cancelRefusesAnUncontrolledChange() = runComposeUiTest {
        setContent { Input(Modifier.size(100.dp, 30.dp), onValueChange = { _, d -> d.cancel() }) }
        slot("input").performTextInput("x")
        assertEquals("", slot("input").editableText())
    }

    @Test
    fun escapeClearsAFilledFieldWithClearPress() = runComposeUiTest {
        val reasons = mutableListOf<InputReason>()
        setContent { Input(Modifier.size(100.dp, 30.dp), defaultValue = "abc", onValueChange = { _, d -> reasons += d.reason }) }
        slot("input").focus()
        slot("input").performKeyInput { pressKey(Key.Escape) }
        assertEquals("", slot("input").editableText())
        assertEquals(listOf(InputReason.ClearPress), reasons)
        slot("input").performKeyInput { pressKey(Key.Escape) }
        assertEquals(listOf(InputReason.ClearPress), reasons)
    }

    @Test
    fun disabledAndReadOnlyDoNotEdit() = runComposeUiTest {
        setContent {
            Column {
                Input(Modifier.size(100.dp, 30.dp), defaultValue = "a", disabled = true)
                Input(Modifier.size(100.dp, 30.dp), defaultValue = "b", readOnly = true)
            }
        }
        val nodes = onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot("input"))
        assertNotNull(nodes[0].prop(SemanticsProperties.Disabled))
        try {
            nodes[1].performTextInput("x")
        } catch (_: AssertionError) {
            // Read-only fields expose no text-insertion action.
        }
        assertEquals("b", nodes[1].editableText())
        assertEquals("a", nodes[0].editableText())
    }

    @Test
    fun enterRunsOnSubmit() = runComposeUiTest {
        var submitted = 0
        setContent { Input(Modifier.size(100.dp, 30.dp), onSubmit = { submitted++ }) }
        slot("input").focus()
        slot("input").performKeyInput { pressKey(Key.Enter) }
        assertEquals(1, submitted)
    }

    @Test
    fun decorationBoxReceivesTheState() = runComposeUiTest {
        val filled = mutableListOf<Boolean>()
        setContent {
            Input(Modifier.size(100.dp, 30.dp), decorationBox = { inner, state ->
                filled += state.filled
                inner()
            })
        }
        slot("input").performTextInput("a")
        waitForIdle()
        assertEquals(listOf(false, true), filled.distinct())
    }

    @Test
    fun groupClearButtonEmptiesAndKeepsFocus() = runComposeUiTest {
        val reasons = mutableListOf<InputReason>()
        setContent {
            InputGroup(Modifier.size(200.dp, 40.dp)) {
                Column {
                    Input(Modifier.size(100.dp, 30.dp), defaultValue = "abc", onValueChange = { _, d -> reasons += d.reason })
                    InputClear(Modifier.size(20.dp)) { Box(Modifier.size(20.dp)) }
                }
            }
        }
        slot("input-clear").performMouseInput { click() }
        waitForIdle()
        assertEquals("", slot("input").editableText())
        assertEquals(listOf(InputReason.ClearPress), reasons)
        assertTrue(slot("input").hasFocus())
    }

    @Test
    fun clearButtonIsComposedOnlyWithTextToClear() = runComposeUiTest {
        var disabled by mutableStateOf(false)
        var readOnly by mutableStateOf(false)
        setContent {
            InputGroup(Modifier.size(200.dp, 60.dp)) {
                Column {
                    Input(Modifier.size(100.dp, 30.dp), disabled = disabled, readOnly = readOnly)
                    InputClear(Modifier.size(20.dp)) { Box(Modifier.size(20.dp)) }
                }
            }
        }
        onAllNodes(hasSlot("input-clear")).assertCountEquals(0)
        slot("input").performTextInput("a")
        onAllNodes(hasSlot("input-clear")).assertCountEquals(1)
        disabled = true
        onAllNodes(hasSlot("input-clear")).assertCountEquals(0)
        disabled = false
        readOnly = true
        onAllNodes(hasSlot("input-clear")).assertCountEquals(0)
    }

    @Test
    fun groupPressFocusesTheInput() = runComposeUiTest {
        setContent {
            InputGroup(Modifier.size(200.dp, 60.dp)) { Input(Modifier.size(100.dp, 30.dp)) }
        }
        slot("input-group").performMouseInput { click(androidx.compose.ui.geometry.Offset(190f, 55f)) }
        waitForIdle()
        assertTrue(slot("input").hasFocus())
    }

    @Test
    fun controllerSetsAndClears() = runComposeUiTest {
        val reasons = mutableListOf<InputReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<InputApi>>()
        setContent {
            val c = rememberInputController()
            apis += c
            Input(Modifier.size(100.dp, 30.dp), controller = c, onValueChange = { _, d -> reasons += d.reason })
        }
        waitForIdle()
        assertEquals(true, apis.last().call { it.setValue("hi") })
        waitForIdle()
        assertEquals("hi", slot("input").editableText())
        assertEquals("hi", apis.last().call { it.value })
        assertEquals(false, apis.last().call { it.setValue("hi") })
        assertEquals(true, apis.last().call { it.clear() })
        runOnIdle { apis.last().call { it.focus() } } // focus is moved on the UI thread only
        waitForIdle()
        assertTrue(slot("input").hasFocus())
        assertEquals(listOf(InputReason.Imperative, InputReason.Imperative), reasons)
    }

    @Test
    fun fieldLabelFocusesAndNamesTheInput() = runComposeUiTest {
        setContent {
            Field {
                FieldLabel(text = "Email") { Box(Modifier.size(20.dp)) }
                Input(Modifier.size(100.dp, 30.dp))
            }
        }
        assertEquals(listOf("Email"), slot("input").prop(SemanticsProperties.ContentDescription))
        slot("field-label").performMouseInput { click() }
        waitForIdle()
        assertTrue(slot("input").hasFocus())
    }

    @Test
    fun invalidFieldExposesTheErrorOnTheInput() = runComposeUiTest {
        setContent {
            Field(invalid = true) {
                Input(Modifier.size(100.dp, 30.dp))
                FieldError(message = "Required") {}
            }
        }
        assertEquals("Required", slot("input").prop(SemanticsProperties.Error))
        assertFalse(slot("input").hasFocus())
    }
}
