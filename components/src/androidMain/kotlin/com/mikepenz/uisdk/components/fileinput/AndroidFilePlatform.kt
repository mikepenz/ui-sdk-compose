package com.mikepenz.uisdk.components.fileinput

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.view.DragEvent
import android.webkit.MimeTypeMap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.platform.LocalContext
import kotlin.concurrent.thread

internal fun Context.activity(): Activity? = generateSequence(this) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()

/**
 * The Android [FilePlatform]: the system document picker (opened from an invisible activity the library declares),
 * content dropped from other apps and content on the clipboard. Each [FileEntry.handle] is the `content:`
 * `android.net.Uri`. [FileRequest.capture] is ignored: for the camera, open it in `FileInput(onRequestFiles = ...)`.
 *
 * What a drag holds is unknown until the drop, so dragged text also shows as dragging.
 *
 * @param context an activity, or a context wrapping one, for drops from other apps to be readable.
 */
public class AndroidFilePlatform(private val context: Context) : FilePlatform {
    override fun pickFiles(request: FileRequest, onResult: (List<FileEntry>) -> Unit) {
        val pick = if (request.directory) {
            Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, request.multiple)
                .also { intent -> mimeTypes(request.accept)?.let { intent.putExtra(Intent.EXTRA_MIME_TYPES, it) } }
        }
        FilePickerActivity.start(context, pick) { result ->
            // A folder can hold many documents, each a query to its provider.
            thread {
                val files = if (request.directory) result.data?.let(::tree).orEmpty() else uris(result).mapNotNull { entry(it) }
                if (files.isNotEmpty()) Handler(Looper.getMainLooper()).post { onResult(files) }
            }
        }
    }

    override fun files(event: DragAndDropEvent, request: FileRequest): List<FileEntry>? {
        val drag = event.toAndroidDragEvent()
        if (drag.action != DragEvent.ACTION_DROP) {
            return if ((drag.clipDescription?.mimeTypeCount ?: 0) > 0) emptyList() else null
        }
        val clip = drag.clipData ?: return null
        // Kept until the activity is destroyed, so the app can read the files later.
        context.activity()?.requestDragAndDropPermissions(drag)
        return entries(clip)
    }

    override fun readClipboard(request: FileRequest, onResult: (List<FileEntry>) -> Unit): Boolean {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        return deliver(clipboard.primaryClip?.let(::entries), onResult)
    }

    private fun entries(clip: ClipData): List<FileEntry> =
        (0 until clip.itemCount).mapNotNull { index -> clip.getItemAt(index).uri?.takeIf { it.scheme == "content" }?.let { entry(it) } }

    private fun uris(result: Intent): List<Uri> {
        val clip = result.clipData ?: return listOfNotNull(result.data)
        return (0 until clip.itemCount).map { clip.getItemAt(it).uri }
    }

    /** `null` when the provider refuses to describe [uri]. */
    private fun entry(uri: Uri, path: String? = null): FileEntry? = runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            fun column(name: String): Int? = cursor.getColumnIndex(name).takeIf { it >= 0 && !cursor.isNull(it) }
            FileEntry(
                name = column(OpenableColumns.DISPLAY_NAME)?.let(cursor::getString) ?: uri.lastPathSegment.orEmpty(),
                size = column(OpenableColumns.SIZE)?.let(cursor::getLong) ?: 0L,
                type = context.contentResolver.getType(uri).orEmpty(),
                lastModified = column(DocumentsContract.Document.COLUMN_LAST_MODIFIED)?.let(cursor::getLong) ?: 0L,
                path = path,
                handle = uri,
                key = uri.toString(),
            )
        }
    }.getOrNull()

    private fun tree(root: Uri): List<FileEntry> {
        val rootId = DocumentsContract.getTreeDocumentId(root)
        val rootName = entry(DocumentsContract.buildDocumentUriUsingTree(root, rootId))?.name.orEmpty()
        val files = ArrayList<FileEntry>()
        fun walk(id: String, path: String) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(root, id)
            val columns = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val child = cursor.getString(0)
                    val childPath = "$path/${cursor.getString(1)}"
                    if (cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(child, childPath)
                    } else {
                        entry(DocumentsContract.buildDocumentUriUsingTree(root, child), childPath)?.let(files::add)
                    }
                }
            }
        }
        val _ = runCatching { walk(rootId, rootName) }
        return files.sortedBy { it.path }
    }
}

/** The picker's MIME filter, `null` (everything) when a token of [accept] has no known type. */
private fun mimeTypes(accept: String): Array<String>? {
    val tokens = accept.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    val types = tokens.map {
        if (it.startsWith(".")) MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.drop(1)) ?: return null else it
    }
    return types.takeIf { it.isNotEmpty() }?.toTypedArray()
}

@Composable
public actual fun rememberFilePlatform(): FilePlatform {
    val context = LocalContext.current
    return remember(context) { AndroidFilePlatform(context) }
}
