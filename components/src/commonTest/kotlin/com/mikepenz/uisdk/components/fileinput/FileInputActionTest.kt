@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.fileinput

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.components.listpopup.declarations
import com.mikepenz.uisdk.components.listpopup.item
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val A = FileEntry("a.txt", 1, key = "a")
private val B = FileEntry("b.txt", 2, key = "b")

class FileInputActionTest {
    private class Call(val files: List<FileEntry>, val removed: List<FileEntry>, val reason: FileInputReason, val source: ChangeSource)

    private val calls = mutableListOf<Call>()
    private var disabled by mutableStateOf(false)
    private var controlled: List<FileEntry>? = null
    private var requests = 0
    private var cancel = false

    private fun ComposeUiTest.show(picker: Boolean = true) {
        setContent {
            FileInput(
                value = controlled,
                defaultValue = listOf(A, B),
                multiple = true,
                disabled = disabled,
                onRequestFiles = if (picker) ({ requests++ }) else null,
                onValueChange = { files, d ->
                    calls += Call(files, d.change.removed, d.reason, d.source)
                    if (cancel) d.cancel()
                },
            ) {
                FileInputTrigger { BasicText("Choose") }
                FileInputList { files ->
                    files.forEachIndexed { i, f -> FileInputItem(f, i, Modifier.size(80.dp, 20.dp)) { BasicText(f.name) } }
                }
            }
        }
    }

    private fun ComposeUiTest.run(name: String, vararg args: String): String? {
        val result = act("file-input", name, *args)
        waitForIdle()
        return result
    }

    @Test
    fun theRootDeclaresItsRowAndNothingThatAddsAFile() = runComposeUiTest {
        show()
        assertEquals(listOf("removeFile", "clear", "open"), actions("file-input").map { it.spec.name })
        assertEquals(listOf(item(rest = true)), actions("file-input")[0].spec.args)
        assertEquals(mapOf("removeFile" to 1, "clear" to 1, "open" to 1), declarations())
    }

    @Test
    fun itRemovesClearsAndOpensAsTheAgent() = runComposeUiTest {
        show()
        assertNull(run("removeFile", "a"))
        assertNull(run("open"))
        assertEquals(1, requests)
        assertNull(run("clear"))
        assertNull(run("clear"))
        assertEquals(listOf(listOf(B), emptyList()), calls.map { it.files })
        assertEquals(setOf(FileInputReason.Imperative to ChangeSource.Agent), calls.map { it.reason to it.source }.toSet())
    }

    @Test
    fun severalFilesAreRemovedAsOneChangeAlsoWhenControlled() = runComposeUiTest {
        controlled = listOf(A, B)
        show()
        assertNull(run("removeFile", "a", "b"))
        assertEquals(listOf(listOf(A, B)), calls.map { it.removed })
        assertEquals(emptyList(), calls.single().files)
    }

    @Test
    fun whatIsNotPossibleIsRefused() = runComposeUiTest {
        show(picker = false)
        assertEquals(AgentRefusal.NO_OPTION, run("removeFile", "c"))
        assertEquals(AgentRefusal.UNAVAILABLE, run("open"))
        cancel = true
        assertEquals(AgentRefusal.CANCELED, run("removeFile", "a"))
        assertEquals(AgentRefusal.CANCELED, run("clear"))
        val before = calls.size
        disabled = true
        waitForIdle()
        for (name in listOf("clear", "open")) assertEquals(AgentRefusal.DISABLED, run(name), name)
        assertEquals(AgentRefusal.DISABLED, run("removeFile", "a"))
        assertEquals(before, calls.size)
    }
}
