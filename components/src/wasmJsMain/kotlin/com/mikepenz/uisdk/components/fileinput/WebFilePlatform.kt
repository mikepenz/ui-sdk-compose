@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.components.fileinput

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.domDataTransferOrNull
import org.w3c.dom.DataTransfer

/**
 * The browser [FilePlatform]: an `<input type="file">`, files dropped from the system and files pasted from the
 * clipboard. Each [FileEntry.handle] is the JS `File`.
 *
 * A browser shows the files of a drag only on drop, and hands out the clipboard only in its `paste` event, so Ctrl/Cmd+V
 * is left to the browser and the files arrive with that event.
 */
public class WebFilePlatform : FilePlatform {
    override fun pickFiles(request: FileRequest, onResult: (List<FileEntry>) -> Unit) {
        val capture = when (request.capture) {
            FileCapture.Environment -> "environment"
            FileCapture.User -> "user"
            FileCapture.Any -> ""
            null -> null
        }
        openFileInput(request.accept, request.multiple, request.directory, capture) { onResult(entries(it)) }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun files(event: DragAndDropEvent, request: FileRequest): List<FileEntry>? {
        val transfer = event.transferData?.domDataTransferOrNull ?: return null
        return if (hasFiles(transfer)) emptyList() else null
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun readDrop(event: DragAndDropEvent, request: FileRequest, onResult: (List<FileEntry>) -> Unit): Boolean {
        val transfer = event.transferData?.domDataTransferOrNull?.takeIf(::hasFiles) ?: return false
        dropped(transfer, request.directory) { files -> if (files.length > 0) onResult(entries(files)) }
        return true
    }

    override fun readClipboard(request: FileRequest, onResult: (List<FileEntry>) -> Unit): Boolean {
        onPaste { onResult(entries(it)) }
        return false
    }

    private fun entries(files: JsArray<JsAny>): List<FileEntry> = List(files.length) { index ->
        val file = checkNotNull(files[index])
        val name = fileName(file)
        val size = fileSize(file).toLong()
        val modified = fileModified(file).toLong()
        val path = filePath(file).ifEmpty { null }
        FileEntry(name, size, fileType(file), modified, path, file)
    }
}

@Composable
public actual fun rememberFilePlatform(): FilePlatform = remember { WebFilePlatform() }

private fun openFileInput(accept: String, multiple: Boolean, directory: Boolean, capture: String?, onFiles: (JsArray<JsAny>) -> Unit): Unit = js(
    """{
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = accept;
    input.multiple = multiple;
    if (directory) input.webkitdirectory = true;
    if (capture != null) input.setAttribute('capture', capture);
    input.style.display = 'none';
    input.onchange = () => { input.remove(); if (input.files.length) onFiles(Array.from(input.files)); };
    input.oncancel = () => input.remove();
    document.body.appendChild(input);
    input.click();
    }""",
)

private fun hasFiles(transfer: DataTransfer): Boolean = js("Array.from(transfer.types).includes('Files')")

// The entries of a drop can only be taken during the event; reading folders then goes on afterwards.
private fun dropped(transfer: DataTransfer, directory: Boolean, onFiles: (JsArray<JsAny>) -> Unit): Unit = js(
    """{
    const items = Array.from(transfer.items).filter(i => i.kind === 'file')
        .map(i => ({ entry: i.webkitGetAsEntry ? i.webkitGetAsEntry() : null, file: i.getAsFile() }));
    const walk = entry => new Promise(done => {
        if (entry.isFile) {
            entry.file(file => { file.uiSdkPath = entry.fullPath.slice(1); done([file]); }, () => done([]));
            return;
        }
        const reader = entry.createReader();
        const all = [];
        const next = () => reader.readEntries(batch => {
            if (batch.length) { all.push(...batch); next(); return; }
            all.sort((a, b) => a.name.localeCompare(b.name));
            done(Promise.all(all.map(walk)).then(found => found.flat()));
        }, () => done([]));
        next();
    });
    Promise.all(items.map(i => i.entry && i.entry.isDirectory ? (directory ? walk(i.entry) : []) : [i.file]))
        .then(found => onFiles(found.flat()));
    }""",
)

private fun onPaste(onFiles: (JsArray<JsAny>) -> Unit): Unit = js(
    """{
    if (globalThis.uiSdkPaste) document.removeEventListener('paste', globalThis.uiSdkPaste, true);
    const listener = event => {
        document.removeEventListener('paste', listener, true);
        const files = Array.from(event.clipboardData ? event.clipboardData.files : []);
        if (files.length) { event.preventDefault(); onFiles(files); }
    };
    globalThis.uiSdkPaste = listener;
    document.addEventListener('paste', listener, true);
    setTimeout(() => document.removeEventListener('paste', listener, true), 1000);
    }""",
)

private fun fileName(file: JsAny): String = js("file.name")

private fun fileSize(file: JsAny): Double = js("file.size")

private fun fileType(file: JsAny): String = js("file.type")

private fun fileModified(file: JsAny): Double = js("file.lastModified")

private fun filePath(file: JsAny): String = js("file.uiSdkPath || file.webkitRelativePath || ''")
