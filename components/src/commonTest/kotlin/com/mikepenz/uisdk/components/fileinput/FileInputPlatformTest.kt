package com.mikepenz.uisdk.components.fileinput

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import com.mikepenz.uisdk.compose.platform.rememberAnnouncer
import com.mikepenz.uisdk.core.change.Controller
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakePlatform : FilePlatform {
    val picked = mutableListOf<FileRequest>()
    var clipboard: List<FileEntry>? = null

    override fun pickFiles(request: FileRequest, onResult: (List<FileEntry>) -> Unit) {
        picked += request
        onResult(listOf(FileEntry("picked.txt", 1)))
    }

    override fun readClipboard(request: FileRequest, onResult: (List<FileEntry>) -> Unit): Boolean {
        val files = clipboard?.takeIf { it.isNotEmpty() } ?: return false
        onResult(files)
        return true
    }
}

@OptIn(ExperimentalTestApi::class)
class FileInputPlatformTest {
    private fun ComposeUiTest.paste(tag: String) {
        onNodeWithTag(tag).focus()
        onNodeWithTag(tag).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.V) } }
        waitForIdle()
    }

    @Test
    fun theTriggerAndAnOutsideTriggerOpenThePlatformPicker() = runComposeUiTest {
        val platform = FakePlatform()
        val values = mutableListOf<Pair<List<String>, FileInputReason>>()
        lateinit var controller: Controller<FileInputApi>
        setContent {
            CompositionLocalProvider(LocalFilePlatform provides platform) {
                controller = rememberFileInputController()
                Column {
                    FileInputTrigger(controller, Modifier.size(20.dp).testTag("outside")) { BasicText("Attach") }
                    FileInput(
                        controller = controller,
                        multiple = true,
                        accept = ".txt",
                        onValueChange = { v, d -> values += v.map { it.name } to d.reason },
                    ) { FileInputTrigger(Modifier.size(20.dp).testTag("inside")) {} }
                }
            }
        }
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(FileRequest(".txt", true, false, null)), platform.picked)
        assertEquals(listOf(listOf("picked.txt") to FileInputReason.Picker), values)
        runOnIdle { controller.call { it.focus() } }
        waitForIdle()
        assertTrue(onNodeWithTag("inside").hasFocus())
    }

    @Test
    fun aPasteTakesClipboardFilesAndLeavesTextAlone() = runComposeUiTest {
        val platform = FakePlatform()
        val values = mutableListOf<Pair<List<String>, FileInputReason>>()
        setContent {
            CompositionLocalProvider(LocalFilePlatform provides platform) {
                val controller = rememberFileInputController()
                AnnouncerHost(rememberAnnouncer()) {
                    Column {
                        Box(Modifier.size(20.dp).filePasteTarget(controller).testTag("message").focusable())
                        FileInput(
                            controller = controller,
                            multiple = true,
                            onValueChange = { v, d -> values += v.map { it.name } to d.reason },
                        ) { FileInputDropzone { _ -> Box(Modifier.size(20.dp).testTag("zone").focusable()) } }
                    }
                }
            }
        }
        paste("zone")
        assertEquals(emptyList(), values)
        platform.clipboard = listOf(FileEntry("a.png", 1))
        paste("zone")
        platform.clipboard = listOf(FileEntry("b.png", 2))
        paste("message")
        assertEquals(
            listOf(listOf("a.png") to FileInputReason.Paste, listOf("a.png", "b.png") to FileInputReason.Paste),
            values,
        )
        onNodeWithTag(com.mikepenz.uisdk.compose.platform.POLITE_REGION_TAG).assertExists()
    }

    @Test
    fun aPasteCanLoadItsFilesLater() = runComposeUiTest {
        var deliver: ((List<FileEntry>) -> Unit)? = null
        val platform = object : FilePlatform {
            override fun pickFiles(request: FileRequest, onResult: (List<FileEntry>) -> Unit) = Unit

            override fun readClipboard(request: FileRequest, onResult: (List<FileEntry>) -> Unit): Boolean {
                deliver = onResult
                return true
            }
        }
        val values = mutableListOf<Pair<List<String>, FileInputReason>>()
        setContent {
            CompositionLocalProvider(LocalFilePlatform provides platform) {
                FileInput(onValueChange = { v, d -> values += v.map { it.name } to d.reason }) {
                    FileInputDropzone { Box(Modifier.size(20.dp).testTag("zone").focusable()) }
                }
            }
        }
        paste("zone")
        assertTrue(values.isEmpty())
        runOnIdle { checkNotNull(deliver)(listOf(FileEntry("late.png", 3))) }
        waitForIdle()
        assertEquals(listOf(listOf("late.png") to FileInputReason.Paste), values)
    }

    @Test
    fun announcementDescribesAChange() {
        val file = FileEntry("a.txt", 1)
        val rejected = FileRejection(file, listOf(FileRejectionReason.FileType))
        assertEquals("1 file added. 1 file rejected.", fileInputAnnouncement(FileInputChange(listOf(file), emptyList(), listOf(rejected))))
        assertEquals("Removed a.txt.", fileInputAnnouncement(FileInputChange(emptyList(), listOf(file), emptyList())))
        assertNull(fileInputAnnouncement(FileInputChange(emptyList(), emptyList(), emptyList())))
    }

    @Test
    fun aDropAddsFilesAndAnUnreadableDragOnlyShowsDragging() {
        val model = FileModel().also { it.accept = ".txt" }
        val drop = FileDrop(model)
        drop.over(emptyList())
        assertEquals(FileInputDropzoneState(true, false, false, false), model.dropzone())
        drop.over(listOf(FileEntry("a.png", 1)))
        assertTrue(model.dropzone().dragReject)
        assertEquals(false, drop.drop(null))
        assertTrue(drop.drop(listOf(FileEntry("a.txt", 1))))
        assertEquals(listOf("a.txt"), model.value.map { it.name })
        assertEquals(false, model.dropzone().dragging)
    }
}
