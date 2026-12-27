@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.field.ClaimField
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.field.fieldControl
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.components.field.fieldGroupControl
import com.mikepenz.uisdk.components.form.FormControlEffect
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.primitive.PartFocus
import com.mikepenz.uisdk.components.primitive.PartKeys
import com.mikepenz.uisdk.components.primitive.PartPress
import com.mikepenz.uisdk.components.primitive.PartReading
import com.mikepenz.uisdk.components.primitive.PartValue
import com.mikepenz.uisdk.components.primitive.PrimitiveBuilder
import com.mikepenz.uisdk.components.primitive.UiPrimitive
import com.mikepenz.uisdk.components.primitive.partRoving
import com.mikepenz.uisdk.components.primitive.uiPart
import com.mikepenz.uisdk.components.primitive.uiPartDeclared
import com.mikepenz.uisdk.components.roving.rememberRovingRegistry
import com.mikepenz.uisdk.components.roving.rovingRegistry
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.select.SelectScope
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.number.rememberSlider
import com.mikepenz.uisdk.compose.number.sliderControl
import com.mikepenz.uisdk.compose.number.sliderThumb
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.number.NumberRange
import com.mikepenz.uisdk.testing.checkPattern
import com.mikepenz.uisdk.testing.onSlot
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

// The Kotlin examples of the guide on building your own component (site/content/guides/build-your-own-component.md)
// and of the skill's create-component reference. Public API only, as a consumer would write it.

// region own-render
/** Stands for your design system's surface: any composable that takes a modifier and content. */
@Composable
fun Frame(modifier: Modifier = Modifier, strong: Boolean = false, content: @Composable () -> Unit) {
    Box(modifier.border(if (strong) 2.dp else 1.dp, Color.Gray).padding(4.dp)) { content() }
}

@Composable
fun DrinkSelect(onValueChange: (String?) -> Unit = {}) {
    val drinks = listOf(ListOption("tea", "Tea"), ListOption("coffee", "Coffee"))
    Select(items = drinks, onValueChange = { key, _ -> onValueChange(key) }) {
        // The trigger's element is yours. Behavior, semantics and keys come with `modifier`.
        SelectTrigger(
            Modifier.width(160.dp),
            render = { modifier, state, content -> Frame(modifier, strong = state.open) { content() } },
        ) { SelectValue(placeholder = "Pick a drink") }
        SelectFavorite("coffee")
        SelectContent {
            SelectList { option -> SelectItem(option.value, Modifier.size(160.dp, 28.dp)) { SelectItemText() } }
        }
    }
}
// endregion own-render

// region own-scope-part
/** A part of your own inside `Select`: the scope's `api` does what the shipped parts do. */
@Composable
fun SelectScope<String>.SelectFavorite(value: String, modifier: Modifier = Modifier) {
    val chosen = api.value == setOf(value)
    BasicText(
        if (chosen) "★" else "☆",
        modifier
            .press { val _ = api.setValue(setOf(value)) }
            .semantics { contentDescription = "Favorite: $value" },
    )
}
// endregion own-scope-part

// region own-render-text
/** A text field part takes a `TextPartRender`: give your `BasicTextField` everything in `field`. */
@Composable
fun FramedInput(onValueChange: (String) -> Unit = {}) {
    Input(
        onValueChange = { text, _ -> onValueChange(text) },
        render = { modifier, field ->
            Frame {
                BasicTextField(
                    state = field.state,
                    modifier = modifier.width(160.dp),
                    enabled = !field.disabled,
                    readOnly = field.readOnly,
                    inputTransformation = field.inputTransformation,
                    outputTransformation = field.outputTransformation,
                    keyboardOptions = field.keyboardOptions,
                    onKeyboardAction = field.onKeyboardAction,
                    lineLimits = field.lineLimits,
                )
            }
        },
    )
}
// endregion own-render-text

// region own-definition
/** What the component is made of. Built once: `build()` reports every mistake at once. */
object HourStepperParts {
    private val builder = PrimitiveBuilder("hour-stepper")

    /** A named action: an agent may run it once the app's policy lists `hour-stepper.shift`. */
    val shift = AgentActionSpec("shift", listOf(AgentArg("hours", accepts = { it.toIntOrNull() in -23..23 })))

    val root = builder.part(
        role = UiRole.Spinner,
        focus = PartFocus.TabStop,
        keys = PartKeys.Handled(setOf(NavKey.ArrowUp, NavKey.ArrowDown, NavKey.Home, NavKey.End)),
        reads = PartReading.Range,
        labelRequired = true,
        actions = listOf(shift),
    )
    val value = builder.part("value", agent = AgentPartRole.Skip)
    val earlier = builder.part(
        "earlier",
        role = UiRole.Button,
        focus = PartFocus.Owner(root), // not a Tab stop: the root's keys do the same
        press = PartPress.Repeat(), // steps again while held
        labelRequired = true,
    )
    val later = builder.part(
        "later",
        role = UiRole.Button,
        focus = PartFocus.Owner(root),
        press = PartPress.Repeat(),
        labelRequired = true,
    )
    val definition = builder.build()
}
// endregion own-definition

// region own-component
enum class HourStepperReason { EarlierPress, LaterPress, Key, Reset, Imperative }

/** An hour of the day that wraps from 23:00 to 0:00. */
@Composable
fun HourStepper(
    modifier: Modifier = Modifier,
    label: String? = null,
    value: Int? = null,
    defaultValue: Int = 9,
    onValueChange: ((Int, ChangeDetails<HourStepperReason>) -> Unit)? = null,
    disabled: Boolean = false,
) {
    UiPrimitive(HourStepperParts.definition) {
        val state = rememberControllable(value, defaultValue, onValueChange)
        val off = fieldDisabled(disabled) // its own flag, a Field or a FieldSet
        val hour = state.value.mod(24)

        fun go(target: Int, reason: HourStepperReason, source: ChangeSource = ChangeSource.Programmatic): Boolean =
            !off && state.change(target.mod(24), reason, source)

        // Read at event time: a held button keeps stepping.
        fun by(hours: Int, reason: HourStepperReason, source: ChangeSource): Boolean = go(state.value + hours, reason, source)

        FormControlEffect(
            values = { listOf<Any>(state.value) },
            disabled = off,
            onReset = { val _ = go(defaultValue, HourStepperReason.Reset) },
        )

        Row(
            modifier
                .fieldControl(disabled = off) // before uiPart, so that a Field's name wins over `label`
                .uiPart(
                    HourStepperParts.root,
                    disabled = off,
                    label = label,
                    value = PartValue.Range(
                        current = hour.toFloat(),
                        range = 0f..23f,
                        text = "$hour:00",
                        onSet = { go(it.roundToInt(), HourStepperReason.Imperative) },
                    ),
                    onKey = { event ->
                        val _ = when (event.key) {
                            NavKey.ArrowUp -> by(1, HourStepperReason.Key, ChangeSource.Keyboard)
                            NavKey.ArrowDown -> by(-1, HourStepperReason.Key, ChangeSource.Keyboard)
                            NavKey.Home -> go(0, HourStepperReason.Key, ChangeSource.Keyboard)
                            else -> go(23, HourStepperReason.Key, ChangeSource.Keyboard) // End
                        }
                        true // consumed; only the declared keys arrive here
                    },
                    actions = listOf(
                        AgentAction(HourStepperParts.shift, label = "Shift hours") { (hours) ->
                            when {
                                off -> "it is disabled"
                                by(hours.toInt(), HourStepperReason.Imperative, ChangeSource.Agent) -> null
                                else -> "the change was refused"
                            }
                        },
                    ),
                ),
        ) {
            Box(
                Modifier.uiPart(
                    HourStepperParts.earlier,
                    disabled = off,
                    label = "Earlier",
                    onStep = { by(-1, HourStepperReason.EarlierPress, it) },
                ),
            ) { BasicText("-", Modifier.size(24.dp)) }
            Box(Modifier.uiPart(HourStepperParts.value)) { BasicText("$hour:00", Modifier.width(48.dp)) }
            Box(
                Modifier.uiPart(
                    HourStepperParts.later,
                    disabled = off,
                    label = "Later",
                    onStep = { by(1, HourStepperReason.LaterPress, it) },
                ),
            ) { BasicText("+", Modifier.size(24.dp)) }
        }
    }
}
// endregion own-component

// region own-usage
/** Controlled, inside a `Field`: the label names it, pressing the label focuses it. */
@Composable
fun OpeningTime(opens: Int, onOpensChange: (Int) -> Unit) {
    Field {
        FieldLabel(text = "Opens")
        HourStepper(value = opens, onValueChange = { next, _ -> onOpensChange(next) })
    }
}
// endregion own-usage

// region own-declared
object OpeningHoursParts {
    private val builder = PrimitiveBuilder("opening-hours")
    val root = builder.part(role = UiRole.Group, labelRequired = true)
    val thumb = builder.part(
        "thumb",
        role = UiRole.Slider,
        focus = PartFocus.TabStopEach,
        keys = PartKeys.Handled(
            setOf(
                NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowLeft, NavKey.ArrowRight,
                NavKey.PageUp, NavKey.PageDown, NavKey.Home, NavKey.End,
            ),
        ),
        reads = PartReading.Range,
        repeated = true, // needs a key
        labelRequired = true,
    )
    val definition = builder.build()
}

/** Two thumbs on one track: `rememberSlider` drives them, the definition names and checks them. */
@Composable
fun OpeningHours(modifier: Modifier = Modifier) {
    UiPrimitive(OpeningHoursParts.definition) {
        // Remembered inside UiPrimitive, so a secret definition would redact its changes too.
        val slider = rememberSlider(defaultValues = listOf(8.0, 18.0), range = NumberRange(0.0, 24.0))
        Box(
            modifier
                .uiPart(OpeningHoursParts.root, label = "Opening hours")
                .width(240.dp)
                .height(24.dp)
                .sliderControl(slider),
        ) {
            for ((index, name) in listOf("Opens", "Closes").withIndex()) {
                Box(
                    Modifier
                        .offset(x = (slider.fraction(index) * 220).dp)
                        .size(20.dp)
                        .border(1.dp, Color.Gray)
                        .sliderThumb(slider, index) // focus, keys, drag and slider semantics
                        .uiPartDeclared(OpeningHoursParts.thumb, key = index, label = name), // no second behavior
                )
            }
        }
    }
}
// endregion own-declared

// region own-roving
object PriorityPickerParts {
    private val builder = PrimitiveBuilder("priority-picker")
    val root = builder.part(
        role = UiRole.RadioGroup,
        keys = PartKeys.Handled(
            setOf(NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowLeft, NavKey.ArrowRight, NavKey.Home, NavKey.End),
        ),
        labelRequired = true,
    )
    val option = builder.part(
        "option",
        role = UiRole.Radio,
        focus = PartFocus.Roving,
        press = PartPress.Press,
        repeated = true,
        labelRequired = true,
    )
    val definition = builder.build()
}

enum class PriorityReason { ItemPress, ListNavigation }

@Composable
fun PriorityPicker(
    modifier: Modifier = Modifier,
    label: String? = null,
    disabled: Boolean = false,
    onValueChange: ((String, ChangeDetails<PriorityReason>) -> Unit)? = null,
) {
    val options = listOf("Low", "Normal", "High")
    UiPrimitive(PriorityPickerParts.definition) {
        val state = rememberControllable(null, "Normal", onValueChange)
        val off = fieldDisabled(disabled)
        fun pick(option: String, reason: PriorityReason, source: ChangeSource) {
            if (!off) state.change(option, reason, source)
        }
        // One Tab stop, on the chosen option; arrows, Home and End move and choose.
        val roving = rememberRovingRegistry(
            orientation = RovingOrientation.Both,
            loop = true,
            preferredValue = state.value,
            onMove = { moved -> pick(moved as String, PriorityReason.ListNavigation, ChangeSource.Keyboard) },
            remember = false,
        )
        Row(
            modifier
                // A group control takes the Field's name itself; pressing the label focuses it.
                .fieldGroupControl(disabled = off, required = false) { val _ = roving.focus(state.value) }
                .uiPart(PriorityPickerParts.root, disabled = off, label = label)
                .rovingRegistry(roving),
        ) {
            ClaimField { // the options do not take the field's name too
                for (option in options) {
                    Box(
                        Modifier.uiPart(
                            PriorityPickerParts.option,
                            key = option,
                            disabled = off,
                            label = option,
                            selected = state.value == option,
                            roving = partRoving(roving, option),
                            onPress = { pick(option, PriorityReason.ItemPress, it) },
                        ),
                    ) { BasicText(if (state.value == option) "[$option]" else option, Modifier.padding(4.dp)) }
                }
            }
        }
    }
}
// endregion own-roving

class SnippetsOwnComponentTest {
    @Test
    fun aReplacedTriggerStillOpensAndChooses() = runComposeUiTest {
        var chosen: String? = null
        setContent { AppRoot { DrinkSelect { chosen = it } } }
        onSlot("select-trigger").requestFocus()
        onSlot("select-trigger").performKeyInput { pressKey(Key.Enter) }
        onNode(hasText("Tea"), useUnmergedTree = true).performClick()
        waitForIdle()
        assertEquals("tea", chosen)
        onNode(hasContentDescription("Favorite: coffee")).performClick()
        waitForIdle()
        assertEquals("coffee", chosen)
    }

    @Test
    fun aReplacedTextFieldStillReportsTyping() = runComposeUiTest {
        var text = ""
        setContent { FramedInput { text = it } }
        onSlot("input").performTextInput("hello")
        waitForIdle()
        assertEquals("hello", text)
    }

    // region own-check
    @Test
    fun theHourStepperKeepsItsContract() = runComposeUiTest {
        var opens by mutableStateOf(9) // a controlled component needs an owner that takes its changes
        setContent { OpeningTime(opens) { opens = it } }
        // Every declared part: roles, names, focus, keys and presses, by really pressing them.
        checkPattern(onSlot("hour-stepper"), HourStepperParts.definition)
    }
    // endregion own-check

    @Test
    fun theHourStepperWrapsAndIsControlled() = runComposeUiTest {
        var opens by mutableStateOf(23)
        setContent { OpeningTime(opens) { opens = it } }
        onSlot("hour-stepper").requestFocus()
        onSlot("hour-stepper").performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
        assertEquals(0, opens)
        onSlot("hour-stepper-earlier").performClick()
        waitForIdle()
        assertEquals(23, opens)
        onSlot("hour-stepper").assertIsFocused()
        val name = onSlot("hour-stepper").fetchSemanticsNode().config[SemanticsProperties.ContentDescription]
        assertEquals(listOf("Opens"), name)
    }

    @Test
    fun theOpeningHoursKeepTheirContract() = runComposeUiTest {
        setContent { OpeningHours() }
        checkPattern(onSlot("opening-hours"), OpeningHoursParts.definition)
    }

    @Test
    fun thePriorityPickerKeepsItsContract() = runComposeUiTest {
        setContent {
            Field {
                FieldLabel(text = "Priority")
                PriorityPicker()
            }
        }
        checkPattern(onSlot("priority-picker"), PriorityPickerParts.definition)
    }

    @Test
    fun thePriorityPickerChoosesAsFocusMoves() = runComposeUiTest {
        val reported = mutableListOf<Pair<String, PriorityReason>>()
        setContent { Column { PriorityPicker(label = "Priority") { value, details -> reported += value to details.reason } } }
        onNode(hasContentDescription("Normal"), useUnmergedTree = true).requestFocus()
        onNode(hasContentDescription("Normal"), useUnmergedTree = true).performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        onNode(hasContentDescription("High"), useUnmergedTree = true).assertIsFocused()
        assertEquals(listOf("High" to PriorityReason.ListNavigation), reported)
    }
}
