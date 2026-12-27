package com.mikepenz.uisdk.agent

import com.mikepenz.uisdk.components.primitive.PrimitiveBuilder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * `:ui-sdk-components` cannot see the agent's table, so `PrimitiveBuilder` keeps a copy of the component families to
 * refuse their names. A name the copy misses would let a custom component inherit what an app's policy allows for the
 * shipped one.
 */
class ShippedFamiliesTest {
    @Test
    fun aCustomComponentCannotTakeTheNameOfAShippedFamily() {
        for (family in SHIPPED_FAMILIES) {
            val builder = PrimitiveBuilder(family)
            val _ = builder.part()
            val error = assertFailsWith<IllegalArgumentException>("\"$family\" is not refused") { builder.build() }
            assertTrue("shipped component" in error.message.orEmpty(), "$family: ${error.message}")
        }
    }

    /** The other way round, which no behavior can list: a name in the copy that no component has anymore. */
    @Test
    fun theCopyHasNoNameOfItsOwn() {
        val source = File(File(System.getProperty("user.dir")).parentFile, "$COPY_IN/PrimitiveBuilder.kt").readText()
        val list = Regex("""SHIPPED_FAMILIES: Set<String> = \((.*?)\)\.split""", RegexOption.DOT_MATCHES_ALL).find(source)
        val copied = Regex(""""([^"]*)"""").findAll(requireNotNull(list) { "the list is not where it was" }.groupValues[1])
            .joinToString("") { it.groupValues[1] }
            .split(' ')
            .filter { it.isNotEmpty() }
        assertEquals(SHIPPED_FAMILIES.sorted(), copied.sorted())
    }

    private companion object {
        const val COPY_IN = "components/src/commonMain/kotlin/com/mikepenz/uisdk/components/primitive"
    }
}
