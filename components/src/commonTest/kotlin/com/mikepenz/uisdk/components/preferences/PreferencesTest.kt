package com.mikepenz.uisdk.components.preferences

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class PreferencesTest {
    private val view = Preference(listOf("list", "grid"), "list", "view")

    @Composable
    private fun Readout(tag: String, name: String) {
        BasicText(preferenceValue(name) ?: "none", Modifier.testTag(tag))
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.text(): String =
        fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString("") { it.text }

    @Test
    fun preferencesProvideTheChosenValueAsAnAttributeAndFollowChanges() = runComposeUiTest {
        setContent {
            Preferences(listOf(view)) {
                Readout("value", "view")
                Box(Modifier.size(40.dp).testTag("toggle").clickableToggle(view))
            }
        }
        assertEquals("list", onNodeWithTag("value").text())
        onNodeWithTag("toggle").performMouseInput { click() }
        waitForIdle()
        assertEquals("grid", onNodeWithTag("value").text())
        onNodeWithTag("toggle").performMouseInput { click() }
        waitForIdle()
        assertEquals("list", onNodeWithTag("value").text())
    }

    @Test
    fun theAttributeIsAbsentOutsideThePreferences() = runComposeUiTest {
        setContent {
            Readout("outside", "view")
            Preferences(listOf(view)) { Readout("inside", "view") }
        }
        assertEquals("none", onNodeWithTag("outside").text())
        assertEquals("list", onNodeWithTag("inside").text())
    }

    @Test
    fun sharedInstancesShowTheSameValueEverywhere() = runComposeUiTest {
        setContent {
            Preferences(listOf(view)) { Readout("a", "view") }
            Preferences(listOf(view)) { Readout("b", "view") }
        }
        runOnIdle { view.set("grid", PreferenceReason.Press) }
        waitForIdle()
        assertEquals("grid", onNodeWithTag("a").text())
        assertEquals("grid", onNodeWithTag("b").text())
    }

    @Test
    fun nestedPreferencesInherit() = runComposeUiTest {
        val density = Preference(listOf("comfortable", "compact"), "comfortable", "density")
        lateinit var attrs: PreferenceValues
        setContent {
            Preferences(listOf(density)) {
                Preferences(listOf(view)) {
                    Readout("density", "density")
                    Readout("view", "view")
                    attrs = LocalPreferenceValues.current
                }
            }
        }
        assertEquals("comfortable", onNodeWithTag("density").text())
        assertEquals("list", onNodeWithTag("view").text())
        assertEquals(setOf("density", "view"), attrs.all.keys)
        assertNull(attrs["other"])
    }

    @Test
    fun rememberPreferenceReadsTheSavedValueAndRecomposes() = runComposeUiTest {
        val storage = InMemoryPreferenceStorage("grid")
        val p = Preference(listOf("list", "grid"), "list", "view", storage = storage)
        val seen = mutableListOf<PreferenceState>()
        setContent { seen += rememberPreference(p) }
        waitForIdle()
        assertEquals("grid", seen.last().value)
        runOnIdle { p.set("list") }
        waitForIdle()
        assertEquals("list", seen.last().value)
        runOnIdle { storage.external("grid") }
        waitForIdle()
        assertEquals("grid", seen.last().value)
    }

    @Test
    fun colorSchemeStateExposesSystemAndResolvedAndFollowsTheDeviceInput() = runComposeUiTest {
        val scheme = ColorSchemePreference()
        var dark by mutableStateOf(false)
        val seen = mutableListOf<PreferenceState>()
        setContent {
            FollowSystemColorScheme(scheme, isDark = dark)
            Preferences(listOf(scheme)) {
                seen += rememberPreference(scheme)
                Readout("scheme", "color-scheme")
            }
        }
        waitForIdle()
        assertEquals(PreferenceState("system", SystemScheme.Light, SystemScheme.Light), seen.last())
        assertEquals("system", onNodeWithTag("scheme").text())
        runOnIdle { dark = true }
        waitForIdle()
        assertEquals(SystemScheme.Dark, seen.last().resolved)
        runOnIdle { scheme.set("light", PreferenceReason.ItemPress) }
        waitForIdle()
        assertEquals(PreferenceState("light", SystemScheme.Dark, SystemScheme.Light), seen.last())
        // The attribute carries the choice, not the resolved scheme, so CSS-like styling can still follow the system.
        assertEquals("light", onNodeWithTag("scheme").text())
    }

    @Test
    fun unsubscribesWhenLeavingTheComposition() = runComposeUiTest {
        val storage = InMemoryPreferenceStorage()
        val p = Preference(listOf("list", "grid"), "list", "view", storage = storage)
        var shown by mutableStateOf(true)
        setContent { if (shown) Preferences(listOf(p)) { Readout("v", "view") } }
        waitForIdle()
        runOnIdle { shown = false }
        waitForIdle()
        // No subscriber left: a change elsewhere is not synced.
        runOnIdle { storage.external("grid") }
        assertEquals("list", p.value)
        // While shown it does sync.
        runOnIdle { shown = true }
        waitForIdle()
        runOnIdle { storage.external("grid") }
        assertEquals("grid", p.value)
    }

    @Test
    fun aSavedValueReadInTheCompositionStillReportsRestoreOnce() = runComposeUiTest {
        val reasons = mutableListOf<Pair<String, PreferenceReason>>()
        val saved = Preference(listOf("list", "grid"), "list", "view", storage = InMemoryPreferenceStorage("grid")) { v, d ->
            reasons += v to d.reason
        }
        setContent {
            Preferences(listOf(saved)) {
                Readout("value", "view")
                BasicText(rememberPreference(saved).value, Modifier.testTag("hook"))
            }
        }
        waitForIdle()
        assertEquals(listOf("grid" to PreferenceReason.Restore), reasons)
        assertEquals("grid", onNodeWithTag("value").text())
        assertEquals("grid", onNodeWithTag("hook").text())
    }

    @Test
    fun aCanceledRestoreKeepsTheDefault() = runComposeUiTest {
        val storage = InMemoryPreferenceStorage("grid")
        val saved = Preference(listOf("list", "grid"), "list", "view", storage = storage) { _, d -> d.cancel() }
        setContent { BasicText(rememberPreference(saved).value, Modifier.testTag("hook")) }
        waitForIdle()
        assertEquals("list", onNodeWithTag("hook").text())
        assertEquals("list", saved.value)
        assertEquals("grid", storage.read())
    }

    private fun Modifier.clickableToggle(p: Preference): Modifier =
        this.clickable { p.set(if (p.value == "list") "grid" else "list", PreferenceReason.Press) }
}
