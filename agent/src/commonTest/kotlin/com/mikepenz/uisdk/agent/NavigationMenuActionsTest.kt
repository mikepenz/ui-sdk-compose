@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenu
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenuReason
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenuScope
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentSecret
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val NAVIGATION = "Site"

/** `navigation-menu.setValue` and `navigation-menu.close`, through the bridge. */
abstract class NavigationMenuActionsTest(private val via: Via) {
    private val calls = mutableListOf<Triple<String?, NavigationMenuReason, ChangeSource>>()
    private val listed = AgentPolicy(actions = setOf("navigation-menu.close"))
    private val opening = AgentPolicy(actions = setOf("navigation-menu.setValue"))
    private val asked = mutableListOf<AgentStep>()
    private val asking = AgentPolicy(
        allow = { step ->
            asked += step
            true
        },
        actions = setOf("navigation-menu.setValue"),
    )
    private val links = mutableListOf<String>()

    @Composable
    private fun Site(defaultValue: String? = "products", cancel: Boolean = false, controlled: Boolean = false) {
        var value by remember { mutableStateOf(defaultValue) }
        NavigationMenu(
            modifier = Modifier.agentLabel(NAVIGATION),
            value = if (controlled) Controlled(value) else null,
            defaultValue = defaultValue,
            onValueChange = { next, details ->
                calls += Triple(next, details.reason, details.source)
                if (cancel) details.cancel() else value = next
            },
        ) {
            NavigationMenuList {
                Column {
                    NavigationMenuItem("products") {
                        NavigationMenuTrigger(Modifier.agentLabel("Products")) { BasicText("Products") }
                        NavigationMenuContent {
                            NavigationMenuLink(onClick = {}, Modifier.agentLabel("Editor")) { BasicText("Editor") }
                        }
                    }
                }
            }
        }
    }

    /** Three triggers beside a plain link: `Pricing` as said, `Admin` disabled. */
    @Composable
    private fun Menu(
        pricing: Modifier = Modifier,
        cancel: Boolean = false,
        viewport: Boolean = false,
    ) {
        NavigationMenu(
            modifier = Modifier.agentLabel(NAVIGATION),
            onValueChange = { next, details ->
                calls += Triple(next, details.reason, details.source)
                if (cancel) details.cancel()
            },
        ) {
            NavigationMenuList {
                Column {
                    Entry("products", "Products", "Editor")
                    Entry("pricing", "Pricing", "Plans", pricing)
                    Entry("admin", "Admin", "Users", disabled = true)
                    NavigationMenuItem("docs") {
                        NavigationMenuLink(onClick = { links += "docs" }, Modifier.agentLabel("Docs")) { BasicText("Docs") }
                    }
                }
            }
            if (viewport) NavigationMenuViewport()
        }
    }

    @Composable
    private fun NavigationMenuScope.Entry(
        value: String,
        label: String,
        link: String,
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
    ) {
        NavigationMenuItem(value) {
            NavigationMenuTrigger(modifier.agentLabel(label), disabled) { BasicText(label) }
            NavigationMenuContent {
                NavigationMenuLink(onClick = { links += value }, Modifier.agentLabel(link)) { BasicText(link) }
            }
        }
    }

    private fun close(): String = runStep(NAVIGATION, "close")

    private fun open(item: String): String = runStep(NAVIGATION, "setValue", item)

    private fun opened(value: String) = Triple<String?, _, _>(value, NavigationMenuReason.Imperative, ChangeSource.Agent)

    @Test
    fun theTriggersStayButtonsThatAreNamedAndClickedAsBefore() = agentTest(via, content = { Menu() }) {
        val before = snapshot()
        assertFalse("run=" in before || "=products" in before, before)
        assertEquals("e2 button \"Products\"", line("\"Products\"").trim())
        // Not listed: refused.
        refusedStep(open("Products"), "has no action")
        assertEquals(emptyList(), calls)
        ok(click("Products"))
        assertTrue("\"Editor\"" in snapshot(), snapshot())
        assertEquals("products", calls.single().first)
    }

    @Test
    fun listingOnlyCloseDoesNotListSetValue() = agentTest(via, listed, content = { Menu() }) {
        assertTrue("run=[close]" in line("\"$NAVIGATION\""), snapshot())
        refusedStep(open("Products"), "has no action")
        assertEquals(emptyList(), calls)
    }

    private fun opensByName(viewport: Boolean) = agentTest(via, opening, content = { Menu(viewport = viewport) }) {
        val before = snapshot()
        assertTrue("run=[setValue(item)]" in line("\"$NAVIGATION\""), before)
        // The menu lists no options of its own, and no trigger tells a value.
        assertFalse("[Products" in before || "=products" in before, before)
        ok(open("Pricing"))
        assertTrue("\"Plans\"" in snapshot(), snapshot())
        assertTrue("button \"Pricing\" open" in line("\"Pricing\""), snapshot())
        // By item value, and from one panel to the other.
        ok(open("products"))
        assertTrue("\"Editor\"" in snapshot(), snapshot())
        assertFalse("\"Plans\"" in snapshot(), snapshot())
        // Already open: done, without another change.
        ok(open("Products"))
        assertEquals<List<Any>>(listOf(opened("pricing"), opened("products")), calls)
        assertEquals(emptyList(), links)
    }

    @Test
    fun itOpensThePanelOfTheNamedTriggerAsTheAgent() = opensByName(viewport = false)

    @Test
    fun itOpensThePanelInAViewport() = opensByName(viewport = true)

    @Test
    fun aDisabledTriggerALinkAndAnUnknownNameAreRefused() = agentTest(via, opening, content = { Menu() }) {
        refusedStep(open("Admin"), "names a disabled option")
        refusedStep(open("admin"), "names a disabled option")
        refusedStep(open("Docs"), "names no option")
        refusedStep(open("Editor"), "names no option")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aHiddenTriggerIsNeverNamed() = agentTest(via, opening, content = { Menu(pricing = Modifier.agentHidden()) }) {
        val refused = act(open("Nothing")).text
        assertTrue("options: \"Products\", \"Admin\"" in refused, refused)
        assertFalse("Pricing" in refused || "pricing" in refused, refused)
        refusedStep(open("Pricing"), "names no option")
        refusedStep(open("pricing"), "names no option")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aMenuWithASecretTriggerOffersNothing() = agentTest(via, opening, content = { Menu(pricing = Modifier.agentSecret()) }) {
        assertFalse("run=" in snapshot(), snapshot())
        refusedStep(open("Products"), "has no action")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun aMarkOnATriggerIsAskedAboutForEveryActionOfTheMenu() =
        agentTest(via, asking, content = { Menu(pricing = Modifier.agentConfirm("shows prices")) }) {
            ok(open("Products"))
            ok(open("pricing"))
            assertEquals(listOf("shows prices", "shows prices"), asked.map { it.confirm })
            assertEquals(listOf("Pricing"), asked.last().labels)
            assertEquals(listOf("pricing"), asked.last().values)
            assertEquals<List<Any>>(listOf(opened("products"), opened("pricing")), calls)
        }

    @Test
    fun aCanceledOpenIsAFailedStep() = agentTest(via, opening, content = { Menu(cancel = true) }) {
        refusedStep(open("Products"), "the change was refused")
        assertFalse("\"Editor\"" in snapshot(), snapshot())
    }

    @Test
    fun itIsNeitherListedNorRunUntilThePolicyListsIt() = agentTest(via, content = { Site() }) {
        assertFalse("run=" in snapshot(), snapshot())
        refusedStep(close(), "has no action")
        assertEquals(emptyList(), calls)
    }

    @Test
    fun itClosesThePanelAsTheAgent() = agentTest(via, listed, content = { Site() }) {
        assertTrue("run=[close]" in line("\"$NAVIGATION\""), snapshot())
        ok(close())
        assertFalse("Editor" in snapshot(), snapshot())
        ok(close())
        assertEquals<List<Any>>(listOf(Triple(null, NavigationMenuReason.Imperative, ChangeSource.Agent)), calls)
    }

    private fun canceled(controlled: Boolean) = agentTest(via, listed, content = { Site(cancel = true, controlled = controlled) }) {
        refusedStep(close(), "the change was refused")
        assertTrue("Editor" in snapshot(), snapshot())
    }

    @Test
    fun aCanceledCloseIsAFailedStep() = canceled(controlled = false)

    @Test
    fun aCanceledControlledCloseIsAFailedStep() = canceled(controlled = true)
}

class SemanticsNavigationMenuActionsTest : NavigationMenuActionsTest(Via.Semantics)

class RegistryNavigationMenuActionsTest : NavigationMenuActionsTest(Via.Registry)
