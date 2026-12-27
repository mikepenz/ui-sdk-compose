package com.mikepenz.uisdk.core.platform

import com.mikepenz.uisdk.core.change.DevelopmentWarnings
import kotlin.test.Test
import kotlin.test.assertEquals

class ShortcutWarningTest {
    @Test
    fun aShortcutRegisteredTwiceWarns() {
        val before = DevelopmentWarnings.handler
        val warnings = mutableListOf<String>()
        DevelopmentWarnings.handler = { warnings += it }
        try {
            val registry = ShortcutRegistry()
            val _ = registry.register("mod+k") {}
            val _ = registry.register("mod+j") {}
            val _ = registry.register("mod+k", ShortcutOptions(scope = "editor")) {}
            assertEquals(0, warnings.size)
            val _ = registry.register("mod+k") {}
            assertEquals(1, warnings.size)
        } finally {
            DevelopmentWarnings.handler = before
        }
    }
}
