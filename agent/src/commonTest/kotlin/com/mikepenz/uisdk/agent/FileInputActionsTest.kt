@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.fileinput.FileEntry
import com.mikepenz.uisdk.components.fileinput.FileInput
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val FILE_ACTIONS = listOf("removeFile", "clear", "open").map { "file-input.$it" }.toSet()

/** The named actions of a file input, through the bridge. */
abstract class FileInputActionsTest(private val via: Via) {
    private var files = listOf(FileEntry("report.pdf", 10), FileEntry("photo.png", 20))
    private var requests = 0

    @Test
    fun aFileIsRemovedByItsName() = agentTest(
        via,
        AgentPolicy(actions = FILE_ACTIONS),
        content = {
            FileInput(
                Modifier.agentLabel("Attachments"),
                defaultValue = files,
                multiple = true,
                onRequestFiles = { requests++ },
                onValueChange = { next, _ -> files = next },
            ) {
                FileInputTrigger { BasicText("Choose") }
                FileInputList { list ->
                    list.forEachIndexed { i, f -> FileInputItem(f, i, Modifier.size(100.dp, 20.dp)) { BasicText(f.name) } }
                }
            }
        },
    ) {
        assertTrue("run=[removeFile(item...)|clear|open]" in snapshot(), snapshot())
        ok(runStep("Attachments", "removeFile", "report.pdf"))
        assertEquals(listOf("photo.png"), files.map { it.name })
        ok(runStep("Attachments", "open"), runStep("Attachments", "clear"))
        assertEquals(1, requests)
        assertEquals(emptyList(), files)
    }
}

class SemanticsFileInputActionsTest : FileInputActionsTest(Via.Semantics)

class RegistryFileInputActionsTest : FileInputActionsTest(Via.Registry)
