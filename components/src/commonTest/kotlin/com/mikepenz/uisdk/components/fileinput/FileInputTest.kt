package com.mikepenz.uisdk.components.fileinput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FileModelTest {
    private fun f(name: String, size: Long = 10, type: String = "") = FileEntry(name, size, type)

    @Test
    fun formatsSizes() {
        assertEquals("0 B", formatFileSize(0))
        assertEquals("1023 B", formatFileSize(1023))
        assertEquals("1 KB", formatFileSize(1024))
        assertEquals("1.5 KB", formatFileSize(1536))
        assertEquals("3 MB", formatFileSize(3L * 1024 * 1024))
        assertEquals("2.3 GB", formatFileSize((2.3 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun acceptMatchesMimeWildcardAndExtension() {
        assertTrue(matchesAccept(f("a.png", type = "image/png"), "image/*"))
        assertTrue(matchesAccept(f("a.png", type = "image/png"), "image/png"))
        assertTrue(matchesAccept(f("A.PDF"), ".pdf"))
        assertTrue(matchesAccept(f("a.txt"), ""))
        assertEquals(false, matchesAccept(f("a.txt", type = "text/plain"), "image/*, .pdf"))
    }

    @Test
    fun validationOrderTypeSizeCustomThenMaxFiles() {
        val files = listOf(
            f("a.png", 5, "image/png"),
            f("big.png", 500, "image/png"),
            f("doc.txt", 5, "text/plain"),
            f("b.png", 5, "image/png"),
            f("c.png", 5, "image/png"),
            f("bad.png", 5, "image/png"),
        )
        val result = filterFiles(
            files,
            accept = "image/*",
            maxSize = 100,
            validate = { file, _ -> if (file.name == "bad.png") listOf("no-bad") else emptyList() },
            capacity = 2,
        )
        assertEquals(listOf("a.png", "b.png"), result.accepted.map { it.name })
        val byName = result.rejected.associate { it.file.name to it.reasons }
        assertEquals(listOf<FileRejectionReason>(FileRejectionReason.FileTooLarge), byName["big.png"])
        assertEquals(listOf<FileRejectionReason>(FileRejectionReason.FileType), byName["doc.txt"])
        assertEquals(listOf<FileRejectionReason>(FileRejectionReason.TooManyFiles), byName["c.png"])
        assertEquals(listOf<FileRejectionReason>(FileRejectionReason.Custom("no-bad")), byName["bad.png"])
    }

    @Test
    fun minSizeAndMultipleReasons() {
        val r = filterFiles(listOf(f("t.txt", 1, "text/plain")), accept = "image/*", minSize = 5)
        assertEquals(listOf(FileRejectionReason.FileType, FileRejectionReason.FileTooSmall), r.rejected.single().reasons)
    }

    @Test
    fun validateSeesTheFilesAcceptedSoFar() {
        val seen = mutableListOf<List<String>>()
        filterFiles(listOf(f("a"), f("b"), f("c")), validate = { _, accepted -> seen += accepted.map { it.name }; emptyList() })
        assertEquals(listOf(emptyList(), listOf("a"), listOf("a", "b")), seen)
    }

    @Test
    fun relativePathPrefersThePath() {
        assertEquals("dir/a.txt", relativePath(FileEntry("a.txt", 1, path = "dir/a.txt")))
        assertEquals("a.txt", relativePath(f("a.txt")))
    }
}

@OptIn(ExperimentalTestApi::class)
class FileInputTest {
    private val infos = mutableListOf<FileInputState>()
    private val dropzones = mutableListOf<FileInputDropzoneState>()
    private val a = FileEntry("a.png", 1500, "image/png")
    private val b = FileEntry("b.png", 2500, "image/png")
    private val c = FileEntry("c.txt", 100, "text/plain")

    @androidx.compose.runtime.Composable
    private fun FileInputScope.Parts(info: FileInputState) {
        infos += info
        Column {
            FileInputTrigger(Modifier.size(40.dp, 20.dp).testTag("trigger")) { Box(Modifier.size(40.dp, 20.dp)) }
            FileInputDropzone(Modifier.size(40.dp, 20.dp)) { dropzones += it }
            FileInputList { files ->
                Column {
                    files.forEachIndexed { i, file ->
                        FileInputItem(file, i, Modifier.size(60.dp, 20.dp).testTag("item-${file.name}")) {
                            FileInputItemRemove(Modifier.size(10.dp).testTag("remove-${file.name}")) { Box(Modifier.size(10.dp)) }
                        }
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.item(name: String): SemanticsNodeInteraction = onNodeWithTag("item-$name")

    @Test
    fun triggerAsksTheHostForFiles() = runComposeUiTest {
        val requests = mutableListOf<FileRequest>()
        setContent { FileInput(accept = "image/*", multiple = true, onRequestFiles = { requests += it }) { Parts(it) } }
        onNodeWithTag("trigger").performMouseInput { click() }
        onNodeWithTag("trigger").focus()
        onNodeWithTag("trigger").performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf(FileRequest("image/*", multiple = true, directory = false, capture = null)), requests.distinct())
        assertEquals(2, requests.size)
    }

    @Test
    fun pickedFilesAreValidatedAndReported() = runComposeUiTest {
        val changes = mutableListOf<Triple<List<String>, FileInputChange, FileInputReason>>()
        val rejects = mutableListOf<List<FileRejection>>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<FileInputApi>>()
        setContent {
            val ctl = rememberFileInputController()
            apis += ctl
            FileInput(
                controller = ctl,
                accept = "image/*",
                multiple = true,
                onValueChange = { v, d -> changes += Triple(v.map { it.name }, d.change, d.reason) },
                onReject = { r, _ -> rejects += r },
            ) { Parts(it) }
        }
        waitForIdle()
        val rejected = apis.last().call { it.addFiles(listOf(a, c, b), FileInputReason.Picker) }!!
        waitForIdle()
        assertEquals(listOf(listOf("a.png", "b.png")), changes.map { it.first })
        assertEquals(FileInputReason.Picker, changes.single().third)
        assertEquals(listOf(a, b), changes.single().second.added)
        assertEquals(listOf(FileRejectionReason.FileType), rejected.single().reasons)
        assertEquals(1, rejects.size)
        assertEquals(listOf(a, b), infos.last().value)
        item("a.png").assertExists()
    }

    @Test
    fun singleModeReplacesAndRejectsTheRest() = runComposeUiTest {
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<FileInputApi>>()
        setContent {
            val ctl = rememberFileInputController()
            apis += ctl
            FileInput(controller = ctl, defaultValue = listOf(c)) { Parts(it) }
        }
        waitForIdle()
        val rejected = apis.last().call { it.addFiles(listOf(a, b)) }!!
        waitForIdle()
        assertEquals(listOf(a), infos.last().value)
        assertEquals(listOf(FileRejectionReason.TooManyFiles), rejected.single().reasons)
    }

    @Test
    fun maxFilesCountsTheCurrentFiles() = runComposeUiTest {
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<FileInputApi>>()
        setContent {
            val ctl = rememberFileInputController()
            apis += ctl
            FileInput(controller = ctl, multiple = true, maxFiles = 2, defaultValue = listOf(a)) { Parts(it) }
        }
        waitForIdle()
        val rejected = apis.last().call { it.addFiles(listOf(b, c)) }!!
        waitForIdle()
        assertEquals(listOf(a, b), infos.last().value)
        assertEquals(c, rejected.single().file)
    }

    @Test
    fun dropAndPasteUseTheirReasons() = runComposeUiTest {
        val reasons = mutableListOf<FileInputReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<FileInputApi>>()
        setContent {
            val ctl = rememberFileInputController()
            apis += ctl
            FileInput(controller = ctl, multiple = true, onValueChange = { _, d -> reasons += d.reason }) { Parts(it) }
        }
        waitForIdle()
        apis.last().call { it.drop(listOf(a)) }
        apis.last().call { it.paste(listOf(b)) }
        waitForIdle()
        assertEquals(listOf(FileInputReason.Drop, FileInputReason.Paste), reasons)
    }

    @Test
    fun dropzoneStateTellsAcceptOrReject() = runComposeUiTest {
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<FileInputApi>>()
        setContent {
            val ctl = rememberFileInputController()
            apis += ctl
            FileInput(controller = ctl, accept = "image/*") { Parts(it) }
        }
        waitForIdle()
        assertEquals(false, dropzones.last().dragging)
        apis.last().call { it.drag(listOf(a)) }
        waitForIdle()
        assertTrue(dropzones.last().dragging && dropzones.last().dragAccept && !dropzones.last().dragReject)
        apis.last().call { it.drag(listOf(c)) }
        waitForIdle()
        assertTrue(dropzones.last().dragReject && !dropzones.last().dragAccept)
        apis.last().call { it.drag(null) }
        waitForIdle()
        assertEquals(false, dropzones.last().dragging)
    }

    @Test
    fun removeButtonRemovesWithRemovePressAndIsNotFocusable() = runComposeUiTest {
        val reasons = mutableListOf<FileInputReason>()
        setContent { FileInput(multiple = true, defaultValue = listOf(a, b), onValueChange = { _, d -> reasons += d.reason }) { Parts(it) } }
        assertEquals(listOf("Remove a.png"), onNodeWithTag("remove-a.png", useUnmergedTree = true).prop(SemanticsProperties.ContentDescription))
        onNodeWithTag("remove-a.png", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(b), infos.last().value)
        assertEquals(listOf(FileInputReason.RemovePress), reasons)
    }

    @Test
    fun listIsOneTabStopWithArrowsHomeEndAndDelete() = runComposeUiTest {
        setContent { FileInput(multiple = true, defaultValue = listOf(a, b, c)) { Parts(it) } }
        item("a.png").focus()
        item("a.png").performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertTrue(item("b.png").hasFocus())
        item("b.png").performKeyInput { pressKey(Key.MoveEnd) }
        waitForIdle()
        assertTrue(item("c.txt").hasFocus())
        item("c.txt").performKeyInput { pressKey(Key.MoveHome) }
        waitForIdle()
        assertTrue(item("a.png").hasFocus())
        item("a.png").performKeyInput { pressKey(Key.Backspace) }
        waitForIdle()
        assertEquals(listOf(b, c), infos.last().value)
        assertTrue(item("b.png").hasFocus())
        item("b.png").performKeyInput { pressKey(Key.Delete) }
        waitForIdle()
        assertEquals(listOf(c), infos.last().value)
    }

    @Test
    fun itemsAreNamedWithPathAndSize() = runComposeUiTest {
        setContent { FileInput(multiple = true, defaultValue = listOf(a)) { Parts(it) } }
        assertEquals(listOf("a.png, 1.5 KB"), item("a.png").prop(SemanticsProperties.ContentDescription))
        assertEquals(1, slot("file-input-list").prop(SemanticsProperties.CollectionInfo)!!.rowCount)
        assertEquals(1, onAllNodes(hasSlot("file-input-item")).fetchSemanticsNodes().size)
    }

    @Test
    fun controlledFilesAndCancel() = runComposeUiTest {
        var files by mutableStateOf(listOf(a))
        var accept = false
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<FileInputApi>>()
        setContent {
            val ctl = rememberFileInputController()
            apis += ctl
            FileInput(controller = ctl, value = files, multiple = true, onValueChange = { v, _ -> if (accept) files = v }) { Parts(it) }
        }
        waitForIdle()
        apis.last().call { it.addFiles(listOf(b)) }
        waitForIdle()
        assertEquals(listOf(a), infos.last().value)
        accept = true
        apis.last().call { it.addFiles(listOf(b)) }
        waitForIdle()
        assertEquals(listOf(a, b), files)
        assertEquals(listOf(a, b), infos.last().value)
    }

    @Test
    fun cancelAndDisabledBlockChanges() = runComposeUiTest {
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<FileInputApi>>()
        setContent {
            val ctl = rememberFileInputController()
            apis += ctl
            Column {
                FileInput(controller = ctl, onValueChange = { _, d -> d.cancel() }) { Parts(it) }
            }
        }
        waitForIdle()
        apis.last().call { it.addFiles(listOf(a)) }
        waitForIdle()
        assertEquals(emptyList(), infos.last().value)
    }

    @Test
    fun disabledInputIgnoresTriggerAndFiles() = runComposeUiTest {
        var requested = 0
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<FileInputApi>>()
        setContent {
            val ctl = rememberFileInputController()
            apis += ctl
            FileInput(controller = ctl, disabled = true, onRequestFiles = { requested++ }) { Parts(it) }
        }
        waitForIdle()
        onNodeWithTag("trigger").performMouseInput { click() }
        assertEquals(0, requested)
        assertTrue(apis.last().call { it.addFiles(listOf(a)) }!!.isEmpty())
        assertEquals(emptyList(), infos.last().value)
    }

    @Test
    fun controllerSetsRemovesAndClears() = runComposeUiTest {
        val reasons = mutableListOf<FileInputReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<FileInputApi>>()
        setContent {
            val ctl = rememberFileInputController()
            apis += ctl
            FileInput(controller = ctl, multiple = true, onValueChange = { _, d -> reasons += d.reason }) { Parts(it) }
        }
        waitForIdle()
        assertEquals(true, apis.last().call { it.setValue(listOf(a, b)) })
        assertEquals(true, apis.last().call { it.remove(a) })
        assertEquals(false, apis.last().call { it.remove(a) })
        assertEquals(listOf(b), apis.last().call { it.value })
        assertEquals(true, apis.last().call { it.clear() })
        assertTrue(reasons.all { it == FileInputReason.Imperative })
        assertEquals(false, apis.last().call { it.open() })
        slot("file-input").assertExists()
    }
}
