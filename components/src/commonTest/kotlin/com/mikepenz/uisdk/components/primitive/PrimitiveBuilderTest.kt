package com.mikepenz.uisdk.components.primitive

import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.focus.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class PrimitiveBuilderTest {
    private val arrows = PartKeys.Handled(setOf(NavKey.ArrowUp, NavKey.ArrowDown))

    private fun problems(
        name: String = "thing",
        secret: Boolean = false,
        declare: PrimitiveBuilder.() -> Unit,
    ): List<String> {
        val builder = PrimitiveBuilder(name, secret)
        builder.declare()
        val error = assertFailsWith<IllegalArgumentException> { builder.build() }
        return error.message!!.lines().drop(1)
    }

    private fun assertProblem(problems: List<String>, part: String, vararg words: String) {
        assertTrue(
            problems.any { line -> line.startsWith("$part: ") && words.all { it in line } },
            "no problem of $part with ${words.toList()} in:\n${problems.joinToString("\n")}",
        )
    }

    @Test
    fun aDefinitionKeepsItsParts() {
        val builder = PrimitiveBuilder("value-stepper")
        val root = builder.part(role = UiRole.Spinner, focus = PartFocus.TabStop, keys = arrows, reads = PartReading.Range)
        val value = builder.part("value", agent = AgentPartRole.Skip)
        val more = builder.part("increment", role = UiRole.Button, focus = PartFocus.Owner(root), press = PartPress.Repeat())
        val definition = builder.build()

        assertEquals("value-stepper", definition.name)
        assertEquals(false, definition.secret)
        assertEquals(listOf(root, value, more), definition.parts)
        assertEquals(listOf("value-stepper", "value-stepper-value", "value-stepper-increment"), definition.parts.map { it.slot })
        assertEquals("value-stepper/increment", more.toString())
        assertEquals(
            listOf(AgentPartRole.Group, AgentPartRole.Skip, AgentPartRole.Action),
            definition.parts.map { it.agent.role },
        )
        assertEquals(listOf("value-stepper", "value-stepper", "button"), definition.parts.map { it.agent.kind })
        assertTrue(definition.parts.all { it.agent.component == "value-stepper" })
    }

    @Test
    fun agentDefaultsFollowTheRole() {
        val builder = PrimitiveBuilder("chooser")
        val root = builder.part(role = UiRole.Listbox, keys = arrows, focus = PartFocus.TabStop)
        val option = builder.part(
            "option", role = UiRole.Option, focus = PartFocus.ActiveDescendant, press = PartPress.Press, repeated = true,
        )
        val button = builder.part("clear", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press)
        val plain = builder.part("hint")
        val own =
            builder.part("apply", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press, agentKind = "link")
        builder.build()

        assertEquals(
            listOf(AgentPartRole.Group, AgentPartRole.Item, AgentPartRole.Control, AgentPartRole.Part, AgentPartRole.Control),
            listOf(root, option, button, plain, own).map { it.agent.role },
        )
        assertEquals(listOf("chooser", "option", "button", "chooser", "link"), listOf(root, option, button, plain, own).map { it.agent.kind })
    }

    @Test
    fun agentDefaultsMatchTheShippedWidgets() {
        val press = PartPress.Toggle
        val builder = PrimitiveBuilder("form-bits")
        // checkbox, switch and combobox in the agent bridge's slot table
        val parts = listOf(
            builder.part(role = UiRole.Combobox, focus = PartFocus.TabStop),
            builder.part("check", role = UiRole.Checkbox, focus = PartFocus.TabStopEach, press = press),
            builder.part("toggle", role = UiRole.Switch, focus = PartFocus.TabStopEach, press = press),
            builder.part("input", role = UiRole.Combobox, focus = PartFocus.Native),
            builder.part("open", role = UiRole.Combobox, focus = PartFocus.TabStopEach),
        )
        builder.build()

        assertEquals(
            listOf(
                AgentPartRole.Group to "form-bits",
                AgentPartRole.Control to "checkbox",
                AgentPartRole.Control to "switch",
                AgentPartRole.Field to "input",
                AgentPartRole.Trigger to "button",
            ),
            parts.map { it.agent.role to it.agent.kind },
        )
    }

    @Test
    fun everyProblemIsReportedAtOnce() {
        val other = PrimitiveBuilder("other").part(keys = arrows, focus = PartFocus.TabStop)
        val problems = problems("Bad Name") {
            part("Also_Bad", role = UiRole.Button)
            part("twice")
            part("twice")
        }
        assertProblem(problems, "Bad Name/root", "kebab-case")
        assertProblem(problems, "Bad Name/root", "no root")
        assertProblem(problems, "Bad Name/Also_Bad", "kebab-case")
        assertProblem(problems, "Bad Name/Also_Bad", "focus")
        assertProblem(problems, "Bad Name/Also_Bad", "press")
        assertProblem(problems, "Bad Name/twice", "2 times")
        assertEquals(6, problems.size, problems.joinToString("\n"))

        val owners = problems {
            val root = part()
            part("foreign", role = UiRole.Button, focus = PartFocus.Owner(other), press = PartPress.Press)
            part("silent", role = UiRole.Button, focus = PartFocus.Owner(root), press = PartPress.Press)
        }
        assertProblem(owners, "thing/foreign", "another builder")
        assertProblem(owners, "thing/silent", "handles no keys")
    }

    @Test
    fun rolesDemandWhatTheyNeed() {
        val needsFocus = listOf(
            UiRole.Button, UiRole.Option, UiRole.Tab, UiRole.MenuItem, UiRole.TreeItem, UiRole.Radio, UiRole.Checkbox,
            UiRole.Switch, UiRole.Slider, UiRole.Spinner, UiRole.Combobox,
        )
        val needsPress = listOf(
            UiRole.Button, UiRole.Option, UiRole.Tab, UiRole.MenuItem, UiRole.Radio, UiRole.Checkbox, UiRole.Switch,
        )
        val needsKeys = listOf(
            UiRole.Listbox, UiRole.TabList, UiRole.Menu, UiRole.Menubar, UiRole.Tree, UiRole.RadioGroup, UiRole.Toolbar,
            UiRole.Slider, UiRole.Spinner,
        )
        val needsReads = listOf(UiRole.Slider, UiRole.Spinner)
        for (role in UiRole.entries) {
            val builder = PrimitiveBuilder("thing")
            builder.part(role = role)
            val said = runCatching { builder.build() }.exceptionOrNull()?.message.orEmpty()
            assertEquals(role in needsFocus, "needs a focus" in said, "$role focus: $said")
            assertEquals(role in needsPress, "needs a press" in said, "$role press: $said")
            assertEquals(role in needsKeys, "needs keys" in said, "$role keys: $said")
            assertEquals(role in needsReads, "(reads)" in said, "$role reads: $said")
        }
    }

    @Test
    fun saidOnPurposeIsNotMissing() {
        val builder = PrimitiveBuilder("thing")
        builder.part(
            role = UiRole.Switch,
            focus = PartFocus.None("the row around it takes focus"),
            press = PartPress.None("the row around it is pressed"),
        )
        builder.build()
    }

    @Test
    fun valuesThatDoNotFitTheRole() {
        val problems = problems {
            part(reads = PartReading.Text)
            part("flip", role = UiRole.Radio, focus = PartFocus.TabStop, press = PartPress.Toggle)
            part("why", focus = PartFocus.None(" "), press = PartPress.None(""), keys = PartKeys.None(""))
            part("empty", keys = PartKeys.Handled(emptySet()))
            part("fast", press = PartPress.Repeat(interval = 0.milliseconds))
            part("now", press = PartPress.Hold(0.milliseconds))
            part("roving", focus = PartFocus.Roving)
            part("highlighted", focus = PartFocus.ActiveDescendant)
        }
        assertProblem(problems, "thing/root", "reads")
        assertProblem(problems, "thing/flip", "Toggle")
        assertEquals(3, problems.count { it.startsWith("thing/why: ") && "reason" in it })
        assertProblem(problems, "thing/empty", "empty set")
        assertProblem(problems, "thing/fast", "Repeat")
        assertProblem(problems, "thing/now", "Hold")
        for (part in listOf("roving", "highlighted")) assertProblem(problems, "thing/$part", "repeated")
    }

    @Test
    fun onlyOnePartIsTheTabStop() {
        val problems = problems {
            part(focus = PartFocus.TabStop)
            part("cancel", role = UiRole.Button, focus = PartFocus.TabStop, press = PartPress.Press)
            part("confirm", role = UiRole.Button, focus = PartFocus.TabStop, press = PartPress.Press)
        }
        assertEquals(2, problems.size, problems.joinToString("\n"))
        for (part in listOf("cancel", "confirm")) {
            assertProblem(problems, "thing/$part", "after thing", "PartFocus.TabStopEach", "PartFocus.Roving")
        }

        // Each a Tab stop of its own, next to the one Tab stop or without one.
        val builder = PrimitiveBuilder("thing")
        builder.part(focus = PartFocus.TabStop)
        builder.part("cancel", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press)
        builder.part("confirm", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press)
        builder.build()
    }

    @Test
    fun keysNeedAPartThatTakesFocus() {
        val problems = problems {
            part(keys = arrows)
            part("option", focus = PartFocus.ActiveDescendant, repeated = true)
        }
        assertProblem(problems, "thing/root", "no part takes focus")

        val builder = PrimitiveBuilder("thing")
        builder.part(keys = arrows)
        builder.part("field", focus = PartFocus.Native)
        builder.build()
    }

    @Test
    fun actionNamesAreUniqueAndKeptFromSkippedAndSecretParts() {
        val move = AgentActionSpec("move")
        val problems = problems {
            part(actions = listOf(move))
            part("column", actions = listOf(move))
            part("hidden", agent = AgentPartRole.Skip, actions = listOf(AgentActionSpec("other")))
        }
        assertProblem(problems, "thing/column", "move", "twice")
        assertProblem(problems, "thing/hidden", "skip")
        assertEquals(2, problems.size, problems.joinToString("\n"))

        assertProblem(problems(secret = true) { part(actions = listOf(move)) }, "thing/root", "secret")
    }

    @Test
    fun aShippedComponentsNameIsTaken() {
        // Every family of the agent bridge's slot table.
        val families = (
            "accordion alert-dialog autocomplete avatar button calendar carousel checkbox checkbox-group collapsible " +
                "color-picker combobox command date-input date-picker dialog drawer field field-set file-input form hover-card " +
                "image-cropper input menu menu-sub menubar meter navigation-menu number-input otp-input " +
                "pagination password-input popover progress radio-group rating resizable segmented-control select " +
                "separator slider stepper switch tabs time-input timeline toast toggle toggle-group token-input " +
                "toolbar tooltip tree trigger-menu waterfall"
            ).split(" ")
        for (family in families) assertProblem(problems(family) { part() }, "$family/root", "shipped component")
    }

    @Test
    fun aPartCannotBeAddedOnceBuilt() {
        val builder = PrimitiveBuilder("thing")
        builder.part()
        builder.build()
        assertFailsWith<IllegalStateException> { builder.part("late") }
    }
}
