package com.mikepenz.uisdk.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShortcutRegistryTest {
    private val registry = ShortcutRegistry()
    private val ran = mutableListOf<String>()

    private fun register(keys: String, name: String, options: ShortcutOptions = ShortcutOptions()) =
        registry.register(keys, options) { ran += name }

    private fun press(key: String, ctrl: Boolean = false, shift: Boolean = false, inInput: Boolean = false, repeated: Boolean = false) =
        registry.handle(KeyChord(key, ctrl = ctrl, shift = shift), inInput, repeated)

    @Test
    fun theMostRecentRegistrationWinsAndRemovingItRestoresTheOlderOne() {
        register("mod+k", "first")
        val remove = register("mod+k", "second")

        assertTrue(press("k", ctrl = true))
        remove()
        assertTrue(press("k", ctrl = true))
        assertFalse(press("k"))
        assertEquals(listOf("second", "first"), ran)
    }

    @Test
    fun plainKeysWaitWhileSomeoneIsTyping() {
        register("j", "next")
        register("mod+s", "save")
        register("escape", "clear", ShortcutOptions(allowInInput = ShortcutInput.Always))
        register("mod+z", "undo", ShortcutOptions(allowInInput = ShortcutInput.Never))

        assertFalse(press("j", inInput = true))
        assertTrue(press("s", ctrl = true, inInput = true))
        assertTrue(press("Escape", inInput = true))
        assertFalse(press("z", ctrl = true, inInput = true))
        assertTrue(press("j"))
        assertTrue(press("z", ctrl = true))
        assertEquals(listOf("save", "clear", "next", "undo"), ran)
    }

    @Test
    fun aHeldKeyRunsAgainOnlyWithRepeat() {
        register("e", "archive")
        register("j", "next", ShortcutOptions(repeat = true))

        press("e")
        assertTrue(press("e", repeated = true))
        press("j")
        press("j", repeated = true)

        assertEquals(listOf("archive", "next", "next"), ran)
    }

    @Test
    fun conditionAndScopeDecideWhetherItRunsAndIsListed() {
        var draft = ""
        register("mod+enter", "send", ShortcutOptions(description = "Send", condition = { draft.isNotBlank() }))
        register("x", "cut", ShortcutOptions(description = "Cut", scope = "editor"))

        assertFalse(press("Enter", ctrl = true))
        assertFalse(press("x"))
        assertEquals(emptyList(), registry.list())

        draft = "hi"
        registry.setScope("editor", true)

        assertTrue(registry.isScopeActive("editor"))
        assertEquals(listOf("Send", "Cut"), registry.list().map { it.description })
        assertEquals("\u200ECtrl+Enter\u200E", registry.list().first().hint)
        assertEquals("Control+Enter", registry.list().first().ariaKeyshortcuts)
        assertTrue(press("x"))
    }

    @Test
    fun aModalLayerPausesWhatIsBelowIt() {
        register("c", "page")
        register("t", "toast", ShortcutOptions(persistent = true))
        val dialog = registry.openLayer(modal = true)
        register("c", "dialog", ShortcutOptions(layer = dialog))
        register("p", "page-p")

        press("c")
        press("t")
        assertFalse(press("p"))
        registry.closeLayer(dialog)
        press("c")
        press("p")

        assertEquals(listOf("dialog", "toast", "page", "page-p"), ran)
    }

    @Test
    fun theTopmostLayerWinsEvenWhenRegisteredFirst() {
        val popover = registry.openLayer(modal = false)
        register("s", "popover", ShortcutOptions(layer = popover))
        register("s", "page")

        press("s")

        assertEquals(listOf("popover"), ran)
    }

    @Test
    fun aSymbolMatchesWithOrWithoutShift() {
        register("?", "help")

        assertTrue(press("?", shift = true))
        assertTrue(press("?"))
    }

    @Test
    fun badKeysFailAtRegistration() {
        assertFailsWith<IllegalArgumentException> { register("hyper+k", "x") }
    }
}
