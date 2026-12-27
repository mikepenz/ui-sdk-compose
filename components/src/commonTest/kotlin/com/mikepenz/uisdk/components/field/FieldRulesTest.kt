package com.mikepenz.uisdk.components.field

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FieldRulesTest {
    private fun ((FieldValue) -> String?).of(vararg values: Any): String? = this(FieldValue(values.toList()))

    @Test
    fun emptyPassesEveryRule() {
        val rules = FieldRules.all(
            FieldRules.email("e"),
            FieldRules.url("u"),
            FieldRules.minLength(3, "s"),
            FieldRules.min(1.0, "m"),
        )
        assertNull(rules.of(""))
        assertNull(rules.of())
    }

    @Test
    fun emailAndUrl() {
        assertNull(FieldRules.email("e").of("a.b+c@d-e.example"))
        assertNull(FieldRules.email("e").of("a@localhost"))
        listOf("a", "a@", "@b", "a b@c", "a@-c", "a@c.").forEach { assertEquals("e", FieldRules.email("e").of(it), it) }
        assertNull(FieldRules.url("u").of("https://example.com/a?b"))
        listOf("example.com", "http:", "http://a b").forEach { assertEquals("u", FieldRules.url("u").of(it), it) }
    }

    @Test
    fun patternMatchesTheWholeText() {
        val rule = FieldRules.pattern(Regex("[0-9]{3}"), "p")
        assertNull(rule.of("123"))
        assertEquals("p", rule.of("1234"))
    }

    @Test
    fun lengthAndRangeIncludeTheirBounds() {
        val length = FieldRules.all(FieldRules.minLength(2, "short"), FieldRules.maxLength(3, "long"))
        assertEquals("short", length.of("a"))
        assertNull(length.of("ab"))
        assertNull(length.of("abc"))
        assertEquals("long", length.of("abcd"))
        val range = FieldRules.all(FieldRules.min(2.0, "low"), FieldRules.max(3.0, "high"))
        assertNull(range.of(2.0, 3.0))
        assertEquals("low", range.of(1.9))
        assertEquals("high", range.of(2.0, 3.1))
    }

    @Test
    fun allReportsTheFirstError() {
        assertEquals("s", FieldRules.all(FieldRules.minLength(5, "s"), FieldRules.email("e")).of("a"))
    }
}
