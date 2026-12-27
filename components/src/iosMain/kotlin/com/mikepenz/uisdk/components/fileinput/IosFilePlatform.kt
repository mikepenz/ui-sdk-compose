@file:OptIn(ExperimentalForeignApi::class)

package com.mikepenz.uisdk.components.fileinput

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSFileSize
import platform.Foundation.NSItemProvider
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIDragItem
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UniformTypeIdentifiers.UTType
import platform.UniformTypeIdentifiers.UTTypeAudio
import platform.UniformTypeIdentifiers.UTTypeData
import platform.UniformTypeIdentifiers.UTTypeFolder
import platform.UniformTypeIdentifiers.UTTypeImage
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.UniformTypeIdentifiers.UTTypeMovie
import platform.UniformTypeIdentifiers.UTTypeText
import platform.UniformTypeIdentifiers.conformsToType
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * The iOS [FilePlatform]: the document picker (Files), files dropped from other apps and files or images on the
 * pasteboard. Each [FileEntry.handle] is an `NSURL`. Picked, dropped and pasted files are copies in the app's temporary
 * directory; a picked folder stays in place with its security scope open. [FileRequest.capture] is ignored and the
 * photo library is not offered: for those, open your own picker in `FileInput(onRequestFiles = ...)`.
 *
 * Drops and pastes load after the event, so their files arrive a moment later.
 *
 * @param presenter the view controller that presents the picker.
 */
public class IosFilePlatform(private val presenter: () -> UIViewController? = ::topViewController) : FilePlatform {
    // The picker holds its delegate weakly.
    private var delegate: PickerDelegate? = null

    override fun pickFiles(request: FileRequest, onResult: (List<FileEntry>) -> Unit) {
        val host = presenter() ?: return
        val picker = if (request.directory) {
            UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeFolder))
        } else {
            UIDocumentPickerViewController(forOpeningContentTypes = contentTypes(request.accept), asCopy = true)
        }
        picker.allowsMultipleSelection = request.multiple && !request.directory
        val handler = PickerDelegate { urls ->
            val files = if (request.directory) urls.flatMap(::folder) else urls.map { entry(it) }
            if (files.isNotEmpty()) onResult(files)
        }
        delegate = handler
        picker.delegate = handler
        host.presentViewController(picker, animated = true, completion = null)
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun files(event: DragAndDropEvent, request: FileRequest): List<FileEntry>? =
        if (event.items.filterIsInstance<UIDragItem>().any { fileType(it.itemProvider) != null }) emptyList() else null

    @OptIn(ExperimentalComposeUiApi::class)
    override fun readDrop(event: DragAndDropEvent, request: FileRequest, onResult: (List<FileEntry>) -> Unit): Boolean =
        load(event.items.map { it.itemProvider }, onResult)

    override fun readClipboard(request: FileRequest, onResult: (List<FileEntry>) -> Unit): Boolean =
        load(UIPasteboard.generalPasteboard.itemProviders.filterIsInstance<NSItemProvider>(), onResult)

    /** The type to load [provider] as; `null` for text and links, which are left to text fields. */
    private fun fileType(provider: NSItemProvider): String? {
        val types = provider.registeredTypeIdentifiers.filterIsInstance<String>()
        // A text file has a name; dragged or copied text has none.
        val named = provider.suggestedName != null
        return types.firstOrNull { id ->
            val type = UTType.typeWithIdentifier(id) ?: return@firstOrNull false
            type.conformsToType(UTTypeData) && (named || !type.conformsToType(UTTypeText)) && id != "public.url"
        }
    }

    private fun load(providers: List<NSItemProvider>, onResult: (List<FileEntry>) -> Unit): Boolean {
        val wanted = providers.mapNotNull { provider -> fileType(provider)?.let { provider to it } }
        if (wanted.isEmpty()) return false
        val loaded = arrayOfNulls<FileEntry>(wanted.size)
        var left = wanted.size
        wanted.forEachIndexed { index, (provider, type) ->
            val _ = provider.loadFileRepresentationForTypeIdentifier(type) { url, _ ->
                // The file is gone when this block returns.
                val copy = url?.let(::copy)
                dispatch_async(dispatch_get_main_queue()) {
                    loaded[index] = copy?.let { entry(it) }
                    if (--left == 0) loaded.filterNotNull().let { if (it.isNotEmpty()) onResult(it) }
                }
            }
        }
        return true
    }

    private fun copy(url: NSURL): NSURL? {
        val directory = NSTemporaryDirectory() + NSUUID().UUIDString
        val manager = NSFileManager.defaultManager
        manager.createDirectoryAtPath(directory, withIntermediateDirectories = true, attributes = null, error = null)
        val target = NSURL.fileURLWithPath("$directory/${url.lastPathComponent.orEmpty()}")
        return target.takeIf { manager.copyItemAtURL(url, toURL = target, error = null) }
    }

    private fun folder(url: NSURL): List<FileEntry> {
        val _ = url.startAccessingSecurityScopedResource()
        val root = url.path ?: return emptyList()
        val manager = NSFileManager.defaultManager
        return manager.subpathsAtPath(root).orEmpty().filterIsInstance<String>().sorted().mapNotNull { sub ->
            val full = "$root/$sub"
            val attributes = manager.attributesOfItemAtPath(full, error = null)
            if (attributes == null || attributes["NSFileType"] != "NSFileTypeRegular") return@mapNotNull null
            entry(NSURL.fileURLWithPath(full), "${url.lastPathComponent.orEmpty()}/$sub")
        }
    }

    private fun entry(url: NSURL, path: String? = null): FileEntry {
        val attributes = url.path?.let { NSFileManager.defaultManager.attributesOfItemAtPath(it, error = null) }
        val modified = attributes?.get(NSFileModificationDate) as? NSDate
        return FileEntry(
            name = url.lastPathComponent.orEmpty(),
            size = (attributes?.get(NSFileSize) as? NSNumber)?.longLongValue ?: 0L,
            type = url.pathExtension?.let { UTType.typeWithFilenameExtension(it)?.preferredMIMEType }.orEmpty(),
            lastModified = modified?.let { (it.timeIntervalSince1970 * 1000).toLong() } ?: 0L,
            path = path,
            handle = url,
            key = url.path.orEmpty(),
        )
    }
}

private class PickerDelegate(private val onPick: (List<NSURL>) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        onPick(didPickDocumentsAtURLs.filterIsInstance<NSURL>())
    }
}

/** The picker's filter, any item when a token of [accept] has no known type. */
private fun contentTypes(accept: String): List<UTType> {
    val any = listOf(UTTypeItem)
    val tokens = accept.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    return tokens.map { token ->
        when {
            token.startsWith(".") -> UTType.typeWithFilenameExtension(token.drop(1))
            token == "image/*" -> UTTypeImage
            token == "video/*" -> UTTypeMovie
            token == "audio/*" -> UTTypeAudio
            token == "text/*" -> UTTypeText
            else -> UTType.typeWithMIMEType(token)
        } ?: return any
    }.ifEmpty { any }
}

private fun topViewController(): UIViewController? {
    val windows = UIApplication.sharedApplication.connectedScenes.filterIsInstance<UIWindowScene>()
        .flatMap { it.windows.filterIsInstance<UIWindow>() }
    var top = (windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull())?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}

@Composable
public actual fun rememberFilePlatform(): FilePlatform = remember { IosFilePlatform() }
