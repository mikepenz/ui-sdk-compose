@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.pagination.Pagination
import com.mikepenz.uisdk.components.pagination.PaginationEntry
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentSecret
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

abstract class ClosedPlacesTest(private val via: Via) {
    private var tab by mutableStateOf("general")
    private var digest by mutableStateOf(false)
    private var folded by mutableStateOf(false)
    private var page by mutableStateOf(1)

    @Composable
    private fun Digest(label: String) {
        Switch(Modifier.size(40.dp, 20.dp).agentLabel(label), checked = digest, onCheckedChange = { next, _ -> digest = next }) { Box(Modifier.size(10.dp)) }
    }

    @Composable
    private fun Settings(mailModifier: Modifier = Modifier, secondDigest: Boolean = false) {
        Tabs<String>(value = Controlled(tab), onValueChange = { next, _ -> tab = next!! }) {
            TabsList {
                listOf("general" to "General", "mail" to "Mail", "team" to "Team").forEach { (value, label) ->
                    TabsTab(value, Modifier.size(60.dp, 20.dp).named(via, label).then(if (value == "mail") mailModifier else Modifier)) { BasicText(label) }
                }
            }
            TabsPanel("general") { BasicText("Nothing here") }
            TabsPanel("mail") {
                Collapsible(open = folded, onOpenChange = { next, _ -> folded = next }) {
                    CollapsibleTrigger(Modifier.size(80.dp, 20.dp).named(via, "Email")) { BasicText("Email") }
                    CollapsiblePanel { Digest("Weekly digest") }
                }
            }
            TabsPanel("team") { if (secondDigest) Digest("Weekly digest") }
        }
    }

    @Test
    fun aStepLooksBehindTabsAndSectionsAndStaysThere() = agentTest(via, content = { Settings() }) {
        ok(set("Weekly digest", "true"))
        assertTrue(digest)
        assertEquals("mail" to true, tab to folded)
    }

    @Test
    fun aPlaceNamesTheTab() = agentTest(via, content = { Settings(secondDigest = true) }) {
        val refused = act(set("Weekly digest", "true"))
        assertTrue(refused.isError)
        assertContains(refused.text, "2 closed places")
        assertEquals("general" to false, tab to folded)
        ok(set("Team > Weekly digest", "true"))
        assertEquals("team", tab)
    }

    @Test
    fun aNameNowhereLeavesEverythingAsItWas() = agentTest(via, content = { Settings() }) {
        assertTrue(act(click("Coupon")).isError)
        assertEquals("general" to false, tab to folded)
    }

    @Test
    fun aQueryReadsClosedPlacesAndPutsThemBack() = agentTest(via, content = { Settings() }) {
        assertFalse("Weekly digest" in query("""{"text":"digest"}"""))
        val found = query("""{"text":"digest","closed":true}""")
        assertContains(found, "Weekly digest")
        assertContains(found, "behind \"Mail > Email\"")
        assertEquals("general" to false, tab to folded)
    }

    @Test
    fun aHiddenTabIsNeverOpened() = agentTest(via, content = { Settings(mailModifier = Modifier.agentHidden()) }) {
        assertTrue(act(set("Weekly digest", "true")).isError)
        assertFalse("digest" in query("""{"text":"digest","closed":true}"""))
        assertFalse(digest)
        assertEquals("general", tab)
    }

    @Test
    fun thePolicyDecidesEachOpening() = agentTest(via, AgentPolicy(allow = { false }), content = { Settings() }) {
        assertTrue(act(set("Weekly digest", "true")).isError)
        assertEquals("general", tab)
    }

    @Test
    fun aConfirmMarkedTabStaysClosedWithoutAPolicy() = agentTest(via, content = { Settings(mailModifier = Modifier.agentConfirm("Open mail")) }) {
        assertTrue(act(set("Weekly digest", "true")).isError)
        assertEquals("general", tab)
    }

    @Test
    fun otherPagesAreLookedThrough() = agentTest(
        via,
        content = {
            Pagination(pageCount = 8, page = page, onPageChange = { next, _ -> page = next }) {
                PaginationList { list ->
                    PaginationPrevious(Modifier.size(20.dp)) { BasicText("<") }
                    list.filterIsInstance<PaginationEntry.Page>().forEach {
                        PaginationLink(it.number, Modifier.size(20.dp)) { _ -> BasicText("${it.number}") }
                    }
                    PaginationNext(Modifier.size(20.dp)) { BasicText(">") }
                }
            }
            if (page == 6) Digest("Weekly digest")
        },
    ) {
        assertContains(query("""{"text":"digest","closed":true}"""), "behind \"6\"")
        assertEquals(1, page)
        ok(set("Weekly digest", "true"))
        assertEquals(6, page)
    }

    @Test
    fun expectChecksWithoutChanging() = agentTest(via, content = { Settings() }) {
        ok(step("General", "expect", "true"))
        ok(set("Weekly digest", "true"), step("Weekly digest", "expect", "true"))
        val wrong = act(step("Weekly digest", "expect", "false"), set("Weekly digest", "false"))
        assertTrue(wrong.isError)
        assertContains(wrong.text, "failed at step 1/2")
        assertTrue(digest)
        assertContains(act(step("General", "expect")).text, "needs a")
    }

    @Test
    fun aSecretIsNotChecked() = agentTest(via, content = { Box(Modifier.agentSecret()) { Settings() } }) {
        assertTrue(act(step("General", "expect", "true")).isError)
    }

    @Test
    fun aQueryPagesWithFrom() = agentTest(via, content = { Settings() }) {
        val first = query("""{"kind":"option","limit":2}""")
        assertContains(first, "\"from\":2")
        val rest = query("""{"kind":"option","limit":2,"from":2}""")
        assertContains(rest, "Team")
        assertFalse("General" in rest)
        assertContains(query("""{"kind":"option","from":9}"""), "no more: 3")
    }
}

class SemanticsClosedPlacesTest : ClosedPlacesTest(Via.Semantics)

class RegistryClosedPlacesTest : ClosedPlacesTest(Via.Registry)
