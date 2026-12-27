package com.mikepenz.uisdk.components.fileinput

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.awtTransferable
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.io.File
import java.nio.file.Files
import javax.swing.JFileChooser
import javax.swing.SwingUtilities

/**
 * The desktop [FilePlatform]: the AWT file dialog (a Swing chooser for folders), files dropped from the system and
 * files copied to the system clipboard. Each [FileEntry.handle] is the `java.io.File`.
 *
 * `CompositionLocalProvider(LocalFilePlatform provides remember { DesktopFilePlatform() }) { ... }`
 *
 * @param owner the window the dialogs belong to.
 */
public class DesktopFilePlatform(
    private val owner: Frame? = null,
    private val clipboard: () -> Clipboard = { Toolkit.getDefaultToolkit().systemClipboard },
) : FilePlatform {
    override fun pickFiles(request: FileRequest, onResult: (List<FileEntry>) -> Unit) {
        // Later, so the press that asked for the dialog is finished before the modal loop starts.
        SwingUtilities.invokeLater {
            val picked = if (request.directory) pickFolder() else pickDialog(request.multiple)
            if (picked.isNotEmpty()) onResult(fileEntries(picked, request.directory))
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun files(event: DragAndDropEvent, request: FileRequest): List<FileEntry>? = files(event.awtTransferable, request)

    override fun readClipboard(request: FileRequest, onResult: (List<FileEntry>) -> Unit): Boolean = deliver(
        runCatching { clipboard().getContents(null)?.let { files(it, request) } }.getOrNull(),
        onResult,
    )

    internal fun files(transferable: Transferable, request: FileRequest): List<FileEntry>? {
        if (!transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) return null
        // Some systems only hand the list out on drop.
        val files = runCatching {
            (transferable.getTransferData(DataFlavor.javaFileListFlavor) as List<*>).filterIsInstance<File>()
        }.getOrElse { return emptyList() }
        return fileEntries(files, request.directory)
    }

    private fun pickDialog(multiple: Boolean): List<File> {
        val dialog = FileDialog(owner, "", FileDialog.LOAD)
        dialog.isMultipleMode = multiple
        dialog.isVisible = true
        return dialog.files.toList()
    }

    private fun pickFolder(): List<File> {
        val chooser = JFileChooser().apply { fileSelectionMode = JFileChooser.DIRECTORIES_ONLY }
        return if (chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) listOfNotNull(chooser.selectedFile) else emptyList()
    }
}

@Composable
public actual fun rememberFilePlatform(): FilePlatform = remember { DesktopFilePlatform() }

/** Describes [files]; folders contribute their files (with relative paths) when [directory] is set, else nothing. */
internal fun fileEntries(files: List<File>, directory: Boolean): List<FileEntry> = files.flatMap { file ->
    when {
        !file.isDirectory -> listOf(fileEntry(file, null))
        directory -> file.walkTopDown()
            .filter { it.isFile }
            .sortedBy { it.path }
            .map { fileEntry(it, it.relativeTo(file.absoluteFile.parentFile).invariantSeparatorsPath) }
            .toList()
        else -> emptyList()
    }
}

private fun fileEntry(file: File, path: String?): FileEntry = FileEntry(
    name = file.name,
    size = file.length(),
    type = runCatching { Files.probeContentType(file.toPath()) }.getOrNull().orEmpty(),
    lastModified = file.lastModified(),
    path = path,
    handle = file,
    key = file.absolutePath,
)
