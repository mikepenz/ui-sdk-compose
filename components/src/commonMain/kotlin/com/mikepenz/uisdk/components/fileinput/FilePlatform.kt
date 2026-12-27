package com.mikepenz.uisdk.components.fileinput

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.keys.isPrimaryModifier
import com.mikepenz.uisdk.compose.platform.LocalIsApple
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller

/**
 * The platform side of a [FileInput]: Compose has no common file picker, dropped files or clipboard files. Provide one
 * through [LocalFilePlatform] and `FileInputTrigger` opens the picker, `FileInputDropzone` takes drops and Ctrl/Cmd+V
 * pastes by itself. Each target ships one ([rememberFilePlatform]). Without one the host wires them to the
 * [FileInputApi].
 */
public interface FilePlatform {
    /** Opens a picker matching [request] and hands the chosen files to [onResult] (not at all when canceled). */
    public fun pickFiles(request: FileRequest, onResult: (List<FileEntry>) -> Unit)

    /**
     * The files of a drag or drop [event]: `null` when it carries none (dragged text), empty when it carries files that
     * can't be read before the drop.
     */
    public fun files(event: DragAndDropEvent, request: FileRequest): List<FileEntry>? = null

    /**
     * Takes a drop: hands its files to [onResult], now or once they are loaded, and returns `false` when it carries
     * none. Override where reading is asynchronous; the default passes on [files].
     */
    public fun readDrop(event: DragAndDropEvent, request: FileRequest, onResult: (List<FileEntry>) -> Unit): Boolean =
        deliver(files(event, request), onResult)

    /**
     * Takes a paste: hands the files of the clipboard to [onResult], now or once they are loaded. Returns whether the
     * key press is consumed; return `false` when the clipboard holds no files, so that text is left to the focused field.
     */
    public fun readClipboard(request: FileRequest, onResult: (List<FileEntry>) -> Unit): Boolean = false
}

internal fun deliver(files: List<FileEntry>?, onResult: (List<FileEntry>) -> Unit): Boolean {
    if (files.isNullOrEmpty()) return false
    onResult(files)
    return true
}

/** The [FilePlatform] of the running target, to provide through [LocalFilePlatform]. */
@Composable
public expect fun rememberFilePlatform(): FilePlatform

/** The [FilePlatform] file inputs use, `null` (the default) for none. */
public val LocalFilePlatform: ProvidableCompositionLocal<FilePlatform?> = staticCompositionLocalOf { null }

/** What a drop target does with the files the platform reads off the drag events. */
internal class FileDrop(private val model: FileModel) {
    fun over(files: List<FileEntry>?) {
        model.drag(files.orEmpty())
    }

    fun end() {
        model.drag(null)
    }

    fun drop(files: List<FileEntry>?): Boolean {
        model.drag(null)
        if (model.disabled || files.isNullOrEmpty()) return false
        model.add(files, FileInputReason.Drop, ChangeSource.Mouse)
        return true
    }
}

@Composable
internal fun Modifier.dropFiles(model: () -> FileModel?, platform: FilePlatform?): Modifier {
    if (platform == null) return this
    val target = remember(platform) {
        object : DragAndDropTarget {
            private fun read(event: DragAndDropEvent) = model()?.let { platform.files(event, it.fileRequest()) }

            override fun onStarted(event: DragAndDropEvent) = Unit

            override fun onEntered(event: DragAndDropEvent) {
                model()?.let { FileDrop(it).over(read(event)) }
            }

            override fun onExited(event: DragAndDropEvent) {
                model()?.let { FileDrop(it).end() }
            }

            override fun onEnded(event: DragAndDropEvent) {
                model()?.let { FileDrop(it).end() }
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                val current = model() ?: return false
                current.drag(null)
                if (current.disabled) return false
                return platform.readDrop(event, current.fileRequest()) { FileDrop(current).drop(it) }
            }
        }
    }
    return dragAndDropTarget(
        shouldStartDragAndDrop = { event ->
            val current = model()
            current != null && !current.disabled && platform.files(event, current.fileRequest()) != null
        },
        target = target,
    )
}

@Composable
internal fun Modifier.pasteFiles(model: () -> FileModel?, platform: FilePlatform?): Modifier {
    if (platform == null) return this
    val isApple = LocalIsApple.current
    return onPreviewKeyEvent { event ->
        if (!event.isKeyDown || event.key != Key.V || !event.isPrimaryModifier(isApple)) return@onPreviewKeyEvent false
        val current = model()?.takeIf { !it.disabled } ?: return@onPreviewKeyEvent false
        platform.readClipboard(current.fileRequest()) { current.add(it, FileInputReason.Paste, ChangeSource.Keyboard) }
    }
}

/**
 * Takes files dropped on this element for the `FileInput` of [controller] (ui-sdk `Dropzone target="document"` when
 * put on the root of the window). Needs a [LocalFilePlatform].
 */
@Composable
public fun Modifier.fileDropTarget(controller: Controller<FileInputApi>): Modifier =
    dropFiles({ controller.target?.model }, LocalFilePlatform.current)

/**
 * Takes files pasted while focus is inside this element (a message field, say) for the `FileInput` of [controller]
 * (ui-sdk `pasteTarget`); text pastes are left alone. Needs a [LocalFilePlatform].
 */
@Composable
public fun Modifier.filePasteTarget(controller: Controller<FileInputApi>): Modifier =
    pasteFiles({ controller.target?.model }, LocalFilePlatform.current)
