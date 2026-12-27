package com.mikepenz.uisdk.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Drives real components end to end. Every test runs once on the semantics tree (desktop, Android) and once on the slot
 * registry (iOS, web), see the two subclasses.
 */
abstract class FlowTest(private val via: Via) {
    private fun form(
        policy: AgentPolicy = AgentPolicy(),
        state: FormHandle = FormHandle(),
        block: suspend AgentHarness.(FormHandle) -> Unit,
    ) = agentTest(via, policy, { FormScreen(state, via) }) { block(state) }

    @Test
    fun snapshotListsComponents() = form {
        assertEquals(
            """
            e1 input "Title" =""
            e2 select "Priority" closed [Low|Medium|High|Urgent(disabled)]
            e3 combobox "Country" closed [21 options: ui_query]
            e4 switch "Wi-Fi" off
            e5 checkbox-group
              e6 checkbox "${cheese()}" =cheese checked
              e7 checkbox "${olives()}" =olives unchecked
              e8 checkbox "${basil()}" =basil unchecked disabled
            e9 slider "Volume" =30
            e10 date-picker "Due" closed
            e11 tabs [*${tab("General")}|${tab("Advanced")}]
            e12 menu "Actions" closed
            e13 button "Edit profile"
            e14 button "Save"
            """.trimIndent(),
            snapshot(),
        )
    }

    private fun cheese() = if (via == Via.Semantics) "Cheese" else "cheese"

    private fun olives() = if (via == Via.Semantics) "Olives" else "olives"

    private fun basil() = if (via == Via.Semantics) "Basil" else "basil"

    private fun tab(name: String) = if (via == Via.Semantics) name else name.lowercase()

    @Test
    fun typesIntoInput() = form { state ->
        val reply = ok(set("Title", str("Buy milk")))
        assertEquals("ok 1/1\nchanged: e1 \"Title\" \"\" -> \"Buy milk\"", reply)
        assertEquals("Buy milk", state.title)
    }

    @Test
    fun flipsSwitch() = form { state ->
        assertEquals("ok 1/1\nchanged: e4 \"Wi-Fi\" off -> on", ok(step("Wi-Fi", "toggle")))
        assertTrue(state.wifi)
        assertEquals("ok 1/1\nno visible change", ok(set("e4", "true")))
        ok(click("e4"))
        assertEquals(false, state.wifi)
    }

    @Test
    fun choosesInSelect() = form { state ->
        assertEquals("ok 1/1\nchanged: e2 \"Priority\" - -> High", ok(set("Priority", str("High"))))
        assertEquals(listOf("high"), state.priority)
        assertTrue("e2 select \"Priority\" =High closed" in snapshot())
    }

    @Test
    fun choosesInCombobox() = form { state ->
        ok(set("Country", str("Norway")))
        assertEquals(listOf("norway"), state.country)
        assertTrue("e3 combobox \"Country\" =Norway closed" in snapshot(), snapshot())
        ok(set("Country", str("Peru")))
        assertEquals(listOf("peru"), state.country)
    }

    @Test
    fun picksFromMenuAndSubmenu() = form { state ->
        ok(click("Actions > New file"))
        assertTrue(state.menu.startsWith("new "), state.menu)
        ok(step("Actions", "open"), step("Send to", "open"), click("Email"))
        assertTrue(state.menu.startsWith("email "), state.menu)
    }

    @Test
    fun worksThroughADialog() = form(policy = AgentPolicy(allow = { true })) { _ ->
        val opened = ok(click("Edit profile"))
        assertTrue("appeared: " in opened && "dialog \"Profile\"" in opened, opened)
        val inside = snapshot()
        assertTrue(inside.startsWith("behind dialog \"Profile\": "), inside)
        assertTrue("text \"Change your name.\"" in inside, inside)
        assertTrue("input \"Name\" =Ada" in inside, inside)
        ok(set("Name", str("Grace")), click("Cancel"))
        assertTrue("dialog" !in snapshot(), snapshot())
    }

    @Test
    fun switchesTabs() = form { state ->
        val reply = ok(set("e11", str("Advanced")))
        assertEquals("advanced", state.tab)
        assertTrue("button \"Reset\"" in reply, reply)
        ok(click("Reset"))
        assertEquals(listOf("reset"), state.log)
        ok(click("General"))
        assertEquals("general", state.tab)
    }

    @Test
    fun movesSlider() = form { state ->
        assertEquals("ok 1/1\nchanged: e9 \"Volume\" 30 -> 75", ok(set("Volume", "75")))
        assertEquals(75.0, state.volume)
        val refused = act(set("Volume", "175"))
        assertTrue(refused.isError && "takes 0 to 100" in refused.text, refused.text)
    }

    @Test
    fun setsACheckboxGroup() = form { state ->
        ok(set("e5", "[\"${olives()}\"]"))
        assertEquals(setOf("olives"), state.toppings)
        ok(step(olives(), "toggle"))
        assertEquals(emptySet(), state.toppings)
        ok(click(cheese()))
        assertEquals(setOf("cheese"), state.toppings)
    }

    @Test
    fun setsADate() = form { state ->
        assertEquals("ok 1/1\nchanged: e10 \"Due\" - -> 2026-12-24", ok(set("Due", str("2026-12-24"))))
        assertEquals("2026-12-24", state.due)
        val early = act(set("Due", str("2025-01-01")))
        assertTrue(early.isError && "cannot be picked" in early.text, early.text)
        val garbage = act(set("Due", str("tomorrow")))
        assertTrue(garbage.isError && "YYYY-MM-DD" in garbage.text, garbage.text)
        ok(set("Due", str("")))
        assertEquals("-", state.due)
    }

    @Test
    fun runsStepsInOneCallAndStopsAtTheFirstFailure() = form { state ->
        val reply = act(set("Title", str("A")), step("Wi-Fi", "toggle"), click("Nope"), click("Save"))
        assertTrue(reply.isError)
        assertTrue(reply.text.startsWith("failed at step 3/4: "), reply.text)
        assertTrue("changed: e1" in reply.text && "changed: e4 \"Wi-Fi\" off -> on" in reply.text, reply.text)
        assertEquals("A", state.title)
        assertEquals(0, state.saved)
    }
}

class SemanticsFlowTest : FlowTest(Via.Semantics)

class RegistryFlowTest : FlowTest(Via.Registry)
