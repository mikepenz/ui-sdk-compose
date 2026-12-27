package com.mikepenz.uisdk.components.primitive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.compose.change.ChangeScope
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.ObserveChanges
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.number.rememberSlider
import com.mikepenz.uisdk.compose.number.sliderControl
import com.mikepenz.uisdk.compose.number.sliderThumb
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.compose.selection.selectableItem
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.withAgentScope
import com.mikepenz.uisdk.core.change.ChangeObserver
import com.mikepenz.uisdk.core.change.ObservedChange
import com.mikepenz.uisdk.core.history.REDACTED_VALUE
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A component with a part driven by a behavior and parts in a popup of its own. */
private class Vault(name: String, secret: Boolean) {
    private val builder = PrimitiveBuilder(name, secret)
    val root = builder.part()
    val thumb = builder.part("thumb", role = UiRole.Slider, focus = PartFocus.TabStop, keys = PartKeys.None("the slider's"), reads = PartReading.Range)
    val slot = builder.part("slot", focus = PartFocus.TabStopEach, repeated = true)
    val trigger = builder.part("trigger", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press)
    val choose = builder.part("choose", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press)
    val definition = builder.build()
}

private val secretVault = Vault("pin-vault", secret = true)
private val openVault = Vault("open-vault", secret = false)

private enum class Reason { Chosen }

@OptIn(ExperimentalTestApi::class)
class SecretAndPopupTest {
    private val changes = mutableListOf<ObservedChange>()
    private val observer = object : ChangeObserver {
        override fun onChange(change: ObservedChange) {
            changes += change
        }

        override fun onRemoved(ref: String) = Unit
    }

    private lateinit var inPopup: ControllableState<Int, Reason>

    @Composable
    private fun Body(vault: Vault) {
        UiPrimitive(vault.definition) {
            Column(Modifier.testTag("root").uiPart(vault.root)) {
                val slider = rememberSlider(defaultValues = listOf(10.0))
                Column(Modifier.sliderControl(slider).size(200.dp, 20.dp)) {
                    Spot("thumb", Modifier.sliderThumb(slider, label = "Amount").uiPartDeclared(vault.thumb))
                }
                val selection = rememberSelection(listOf("a", "b"))
                for (key in listOf("a", "b")) {
                    Spot(key, Modifier.selectableItem(selection, key).uiPartDeclared(vault.slot, key = key))
                }
                val popup = rememberPopup(popoverPreset)
                Spot("trigger", Modifier.popupTrigger(popup).uiPartDeclared(vault.trigger))
                PopupContent(popup) {
                    val chosen = rememberControllable<Int, Reason>(null, 0, null)
                    inPopup = chosen
                    Column {
                        Spot(
                            "choose",
                            Modifier.uiPart(vault.choose, label = "Choose", onPress = {
                                val _ = chosen.change(chosen.value + 1, Reason.Chosen)
                            }),
                        )
                        BasicText("app text", Modifier.testTag("text"))
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.isSecret(tag: String): Boolean = onNodeWithTag(tag).prop(AgentSecretKey) != null

    /** What the agent bridge reads of an element it has no modifier on. */
    private fun ComposeUiTest.isSecretByScope(tag: String): Boolean {
        val node = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        return AgentSecretKey in node.config.withAgentScope(node.layoutInfo.viewConfiguration)
    }

    private fun ComposeUiTest.act() {
        onNodeWithTag("thumb").focus()
        press(Key.DirectionRight)
        click("b")
        click("trigger")
        click("choose")
    }

    private fun run(vault: Vault, host: Boolean, check: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            ObserveChanges(observer) {
                ChangeScope(ref = "vault-7", label = "Vault") {
                    if (host) PopupHost { Body(vault) } else Body(vault)
                }
            }
        }
        act()
        check()
    }

    private fun secretSurvives(host: Boolean) = run(secretVault, host) {
        for (tag in listOf("root", "thumb", "a", "b", "trigger", "choose")) assertTrue(isSecret(tag), "$tag is secret")
        assertTrue(isSecretByScope("text"), "the scope reaches the app's own elements in the popup")
        assertEquals(1, inPopup.value)
        // The selection, the popup's open state and the value held inside the popup.
        assertEquals(listOf("value", "open", "value"), changes.map { it.key })
        for (change in changes) {
            assertTrue(change.redacted, "${change.key} is redacted")
            assertEquals(REDACTED_VALUE, change.value)
            assertEquals(REDACTED_VALUE, change.previous)
            assertEquals("Vault", change.label)
            assertEquals("vault-7", change.ref)
        }
        val part = onNodeWithTag("choose").prop(UiPartKey)!!
        assertTrue(part.instance === onNodeWithTag("root").prop(UiPartKey)!!.instance)
    }

    @Test
    fun aSecretReachesBehaviorsAndPopupsWithAHost() = secretSurvives(host = true)

    @Test
    fun aSecretReachesBehaviorsAndPopupsWithoutAHost() = secretSurvives(host = false)

    private fun plainStaysPlain(host: Boolean) = run(openVault, host) {
        for (tag in listOf("root", "thumb", "a", "choose")) assertTrue(!isSecret(tag), "$tag is not secret")
        assertTrue(!isSecretByScope("text"))
        assertTrue(changes.isNotEmpty() && changes.none { it.redacted })
        val part = onNodeWithTag("choose").prop(UiPartKey)!!
        assertTrue(part.instance === onNodeWithTag("root").prop(UiPartKey)!!.instance)
        assertEquals("open-vault-choose", part.part.slot)
    }

    @Test
    fun partsReachAPopupWithAHost() = plainStaysPlain(host = true)

    @Test
    fun partsReachAPopupWithoutAHost() = plainStaysPlain(host = false)

    @Test
    fun aComponentInsideASecretOneStaysRedacted() = runComposeUiTest {
        lateinit var inner: ControllableState<Int, Reason>
        setContent {
            ObserveChanges(observer) {
                UiPrimitive(secretVault.definition) {
                    UiPrimitive(openVault.definition) {
                        inner = rememberControllable(null, 0, null)
                        Spot("inner", Modifier.uiPart(openVault.root))
                    }
                }
            }
        }
        runOnIdle {
            val _ = inner.change(3, Reason.Chosen)
        }
        assertTrue(changes.single().redacted)
        assertEquals("pin-vault", changes.single().component)
        assertTrue(isSecretByScope("inner"))
    }

    @Test
    fun thePartsOwnMarkNeedsNothingAroundIt() = runComposeUiTest {
        // Modifiers made inside the instance and put on elements outside it, where no scope reaches.
        var applied: Modifier = Modifier
        var declared: Modifier = Modifier
        setContent {
            UiPrimitive(secretVault.definition) {
                applied = Modifier.uiPart(secretVault.root)
                declared = Modifier.uiPartDeclared(secretVault.thumb)
            }
            Spot("applied", applied)
            Spot("declared", declared)
        }
        assertTrue(isSecret("applied"))
        assertTrue(isSecret("declared"))
    }

    @Test
    fun theAppsOwnChangeScopeInsideASecretOneStaysRedacted() = runComposeUiTest {
        lateinit var inner: ControllableState<Int, Reason>
        setContent {
            ObserveChanges(observer) {
                UiPrimitive(secretVault.definition) {
                    ChangeScope(ref = "own", label = "My name") { inner = rememberControllable(null, 0, null) }
                }
            }
        }
        runOnIdle {
            val _ = inner.change(3, Reason.Chosen)
        }
        val change = changes.single()
        assertTrue(change.redacted)
        assertEquals(REDACTED_VALUE, change.value)
        assertEquals("own", change.ref)
        assertEquals("My name", change.label)
    }
}
