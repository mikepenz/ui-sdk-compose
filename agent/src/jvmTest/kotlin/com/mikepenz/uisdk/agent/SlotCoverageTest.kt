package com.mikepenz.uisdk.agent

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Reads the component sources, so that a new slot cannot go unnoticed by the agent's table. */
class SlotCoverageTest {
    private val root = File(System.getProperty("user.dir")).parentFile
    private val sources = File(root, "components/src/commonMain/kotlin").walk().filter { it.extension == "kt" }
        .associate { it.name to it.readText() }
    private val components = File(root, "site/content/components").listFiles().orEmpty()
        .filter { it.extension == "md" }.map { it.nameWithoutExtension }.filter { it != "index" }

    /** Components without any element of their own. */
    private val withoutUi = setOf("preferences")

    @Test
    fun everySlotPassedToUiSlotIsMapped() {
        val used = sources.values.flatMap { text -> Regex("""(?:uiSlot\(|\bslot = )"([a-z0-9-]+)"""").findAll(text).map { it.groupValues[1] } }
        assertTrue(used.size > 100, "found only ${used.size} slots, is the source directory right?")
        assertEquals(emptyList(), (used.toSet() - SLOTS.keys).sorted())
    }

    /** Slot names are also handed to shared parts as plain strings. */
    @Test
    fun everyStringNamedAfterAComponentIsMapped() {
        assertTrue(components.size >= 50, components.toString())
        val name = Regex(""""((?:${components.joinToString("|")})(?:-[a-z0-9]+)*)"""")
        val used = sources.values.flatMap { text -> name.findAll(text).map { it.groupValues[1] } }.toSet()
        assertEquals(emptyList(), (used - SLOTS.keys).sorted())
    }

    @Test
    fun theSharedPickerPartsAreMappedForEveryPicker() {
        val picker = sources.getValue("Picker.kt")
        val suffixes = Regex("""\${'$'}prefix-([a-z-]+)""").findAll(picker).map { it.groupValues[1] }.toSet()
        assertTrue("item" in suffixes && "content" in suffixes, suffixes.toString())
        val missing = listOf("select", "combobox", "autocomplete").flatMap { family -> suffixes.map { "$family-$it" } } - SLOTS.keys
        assertEquals(emptyList(), missing)
    }

    @Test
    fun everyComponentHasAnEntry() {
        val missing = components.filter { component ->
            component !in withoutUi && SLOTS.keys.none { it == component || it.startsWith("$component-") }
        }
        assertEquals(emptyList(), missing.sorted())
    }
}
