package com.mikepenz.uisdk.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShortcutTest {
    @Test
    fun modIsMetaOnAppleAndCtrlElsewhere() {
        assertTrue(matchesShortcut(KeyChord("b", meta = true), "mod+b", isApple = true))
        assertFalse(matchesShortcut(KeyChord("b", ctrl = true), "mod+b", isApple = true))
        assertTrue(matchesShortcut(KeyChord("b", ctrl = true), "mod+b", isApple = false))
        assertFalse(matchesShortcut(KeyChord("b", meta = true), "mod+b", isApple = false))
    }

    @Test
    fun modifiersMustMatchExactly() {
        assertFalse(matchesShortcut(KeyChord("z", ctrl = true, shift = true), "mod+z", false))
        assertTrue(matchesShortcut(KeyChord("z", ctrl = true, shift = true), "mod+shift+z", false))
        assertFalse(matchesShortcut(KeyChord("z", ctrl = true), "mod+shift+z", false))
        assertFalse(matchesShortcut(KeyChord("z"), "mod+z", false))
        assertFalse(matchesShortcut(KeyChord("z", ctrl = true, alt = true), "mod+z", false))
    }

    @Test
    fun keyMatchingIsCaseInsensitive() {
        assertTrue(matchesShortcut(KeyChord("Z", ctrl = true, shift = true), "mod+shift+z", false))
        assertTrue(matchesShortcut(KeyChord("b", ctrl = true), "Mod+B", false))
    }

    @Test
    fun alternativesAreSpaceSeparated() {
        val spec = "mod+shift+z mod+y"
        assertTrue(matchesShortcut(KeyChord("y", ctrl = true), spec, false))
        assertTrue(matchesShortcut(KeyChord("z", ctrl = true, shift = true), spec, false))
        assertFalse(matchesShortcut(KeyChord("z", ctrl = true), spec, false))
        assertFalse(matchesShortcut(KeyChord("y"), "", false))
    }

    @Test
    fun explicitModifierAliases() {
        assertTrue(matchesShortcut(KeyChord("y", ctrl = true), "control+y", true))
        assertTrue(matchesShortcut(KeyChord("k", meta = true, alt = true), "cmd+option+k", false))
        assertTrue(matchesShortcut(KeyChord("k", meta = true), "super+k", false))
    }

    @Test
    fun keyAliases() {
        assertTrue(matchesShortcut(KeyChord(" "), "space", false))
        assertTrue(matchesShortcut(KeyChord("Escape"), "esc", false))
        assertTrue(matchesShortcut(KeyChord("ArrowUp", alt = true), "alt+up", false))
        assertTrue(matchesShortcut(KeyChord("Enter", ctrl = true), "ctrl+return", false))
        assertTrue(matchesShortcut(KeyChord("+", ctrl = true), "mod++", false))
        assertTrue(matchesShortcut(KeyChord("+", ctrl = true), "mod+plus", false))
        assertTrue(matchesShortcut(KeyChord("Delete"), "del", false))
    }

    @Test
    fun unknownModifierFails() {
        assertFailsWith<IllegalArgumentException> { parseShortcuts("hyper+x", false) }
    }

    @Test
    fun parseProducesNormalizedShortcuts() {
        assertEquals(listOf(Shortcut("b", meta = true), Shortcut("enter", ctrl = true, shift = true)), parseShortcuts("mod+B  ctrl+shift+Enter", true))
    }

    @Test
    fun formatApple() {
        assertEquals("⌘B", formatShortcut("mod+b", true, bidiIsolate = false))
        assertEquals("⌃⌥⇧⌘K", formatShortcut("ctrl+alt+shift+meta+k", true, bidiIsolate = false))
        assertEquals("⌘↵", formatShortcut("mod+enter", true, bidiIsolate = false))
        assertEquals("⇧↑", formatShortcut("shift+up", true, bidiIsolate = false))
    }

    @Test
    fun formatOther() {
        assertEquals("Ctrl+B", formatShortcut("mod+b", false, bidiIsolate = false))
        assertEquals("Ctrl+Alt+Shift+K", formatShortcut("ctrl+alt+shift+k", false, bidiIsolate = false))
        assertEquals("Ctrl+Space", formatShortcut("mod+space", false, bidiIsolate = false))
        assertEquals("Esc", formatShortcut("esc", false, bidiIsolate = false))
        assertEquals("Alt+PageUp", formatShortcut("alt+pageup", false, bidiIsolate = false))
    }

    @Test
    fun formatUsesFirstAlternativeAndBidiMarks() {
        assertEquals("\u200ECtrl+Shift+Z\u200E", formatShortcut("mod+shift+z mod+y", false))
        assertEquals("", formatShortcut("", false))
    }

    @Test
    fun ariaKeyshortcuts() {
        assertEquals("Meta+B", ariaKeyshortcuts("mod+b", true))
        assertEquals("Control+B", ariaKeyshortcuts("mod+b", false))
        assertEquals("Control+Shift+Z Control+Y", ariaKeyshortcuts("mod+shift+z mod+y", false))
        assertEquals("Control+Alt+Shift+Meta+ArrowUp", ariaKeyshortcuts("ctrl+alt+shift+meta+up", false))
        assertEquals("Space", ariaKeyshortcuts("space", false))
        assertEquals("Escape", ariaKeyshortcuts("esc", false))
        assertEquals("", ariaKeyshortcuts("", false))
    }
}
