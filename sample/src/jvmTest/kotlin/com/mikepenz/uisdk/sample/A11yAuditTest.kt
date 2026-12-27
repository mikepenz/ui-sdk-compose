package com.mikepenz.uisdk.sample

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Automated semantics audit: on every screen (and with each overlay open) every node a user or assistive technology can
 * operate must expose a role (a Compose `Role`, or the collection/range/edit semantics the SDK uses for roles Compose
 * lacks) and an accessible name.  There is no allow-list: every SDK part must satisfy it.
 */
@OptIn(ExperimentalTestApi::class)
class A11yAuditTest {
    private fun assertClean(audits: List<AuditResult>) {
        audits.forEach { assertTrue(it.checked > 3, "${it.label}: expected to audit several interactive nodes, found ${it.checked}") }
        val problems = audits.flatMap { it.problems }
        assertEquals(emptyList(), problems, problems.joinToString("\n"))
    }

    @Test
    fun everyInteractiveNodeHasARoleAndANameOnEveryScreen() = runComposeUiTest {
        val vm = launch()
        val audits = ArrayList<AuditResult>()
        vm.selected = listOf("t2")
        waitForIdle()
        audits += audit("tasks+form")
        vm.screen = Screen.Projects
        waitForIdle()
        audits += audit("projects")
        vm.screen = Screen.Settings
        waitForIdle()
        slotAt("accordion-trigger", 1).performClickIt()
        slotAt("accordion-trigger", 2).performClickIt()
        audits += audit("settings (all sections open)")
        assertClean(audits)
    }

    @Test
    fun overlaysAreAuditedToo() = runComposeUiTest {
        val vm = launch()
        val audits = ArrayList<AuditResult>()
        vm.selected = listOf("t2")
        waitForIdle()
        clickText("Bulk actions ▾")
        audits += audit("bulk menu open")
        press(Key.Escape)
        clickTag("menu-t2")
        audits += audit("row menu open")
        press(Key.Escape)
        press(Key.K, ctrl = true)
        audits += audit("command palette")
        press(Key.Escape)
        clickTag("priority")
        audits += audit("select open")
        press(Key.Escape)
        clickTag("labels")
        audits += audit("combobox open")
        press(Key.Escape)
        vm.requestDelete(listOf("t1"))
        waitForIdle()
        audits += audit("alert dialog")
        press(Key.Escape)
        vm.notifier(Notice("Saved", "All changes saved", "Undo") {})
        waitForIdle()
        audits += audit("toast")
        assertClean(audits)
    }

    @Test
    fun theAuditItselfFlagsAnUnlabelledControl() = runComposeUiTest {
        setContent {
            Box(Modifier.size(40.dp).clickable { })
            Box(Modifier.size(40.dp).clickable { })
            Box(Modifier.size(40.dp).clickable { })
            Box(Modifier.size(40.dp).clickable { })
        }
        waitForIdle()
        val result = audit("negative control")
        assertEquals(4, result.checked)
        assertEquals(8, result.problems.size, "each unlabelled, role-less clickable is reported twice: ${result.problems}")
    }
}
