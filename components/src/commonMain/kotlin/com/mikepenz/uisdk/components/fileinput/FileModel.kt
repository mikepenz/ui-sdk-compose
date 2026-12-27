package com.mikepenz.uisdk.components.fileinput

/**
 * A file offered to a [FileInput]. Compose has no common file type, so the host describes the file: [name], [size] in
 * bytes, MIME [type] (may be empty), [lastModified] and, for directory picks, the [path] relative to the picked
 * folder. [handle] carries the platform object (`java.io.File`, `NSURL`, a JS `File`...) back to the app untouched.
 */
public data class FileEntry(
    val name: String,
    val size: Long,
    val type: String = "",
    val lastModified: Long = 0L,
    val path: String? = null,
    val handle: Any? = null,
    val key: String = "$name:$size:$lastModified:${path.orEmpty()}",
)

/** ui-sdk `relativePath(file)`: the path relative to the picked folder, or the plain name. */
public fun relativePath(file: FileEntry): String = file.path ?: file.name

/**
 * ui-sdk `formatFileSize`: `512 B`, `1.5 KB`, `3 MB` (base 1024, at most one decimal, no trailing `.0`).
 */
public fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB", "PB")
    var value = bytes / 1024.0
    var unit = 0
    while (value >= 1024.0 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    val tenths = kotlin.math.round(value * 10.0).toLong()
    val text = if (tenths % 10 == 0L) (tenths / 10).toString() else "${tenths / 10}.${tenths % 10}"
    return "$text ${units[unit]}"
}

/** Why a file was rejected (ui-sdk rejection reasons). */
public sealed interface FileRejectionReason {
    /** The file does not match `accept`. */
    public data object FileType : FileRejectionReason

    /** The file is larger than `maxSize`. */
    public data object FileTooLarge : FileRejectionReason

    /** The file is smaller than `minSize`. */
    public data object FileTooSmall : FileRejectionReason

    /** The file would exceed `maxFiles` (or the single-file limit). */
    public data object TooManyFiles : FileRejectionReason

    /** A reason returned by the `validate` callback. */
    public data class Custom(val reason: String) : FileRejectionReason
}

/** A rejected [file] with every [reasons] it failed. */
public data class FileRejection(val file: FileEntry, val reasons: List<FileRejectionReason>)

/** Result of [filterFiles]. */
public data class FileFilterResult(val accepted: List<FileEntry>, val rejected: List<FileRejection>)

/**
 * Whether [file] matches an `accept` list: comma separated MIME types (`image/png`), type wildcards (the type, a slash, then a star) and
 * extensions (`.pdf`); case-insensitive. A blank list accepts everything.
 */
public fun matchesAccept(file: FileEntry, accept: String): Boolean {
    val tokens = accept.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return true
    val type = file.type.lowercase()
    val name = file.name.lowercase()
    return tokens.any { t ->
        when {
            t.startsWith(".") -> name.endsWith(t)
            t.endsWith("/*") -> type.startsWith(t.dropLast(1))
            else -> type == t
        }
    }
}

/**
 * Applies the ui-sdk validation order to a batch of [candidates]: `accept` (type), then `minSize`/`maxSize`, then
 * `validate` (which sees the files of this batch that passed so far), then `maxFiles`, which keeps the first files
 * that passed everything else and rejects the rest with [FileRejectionReason.TooManyFiles].
 *
 * [capacity] is how many more files fit (for `multiple` the free slots of `maxFiles`, for single-file inputs `1`).
 */
public fun filterFiles(
    candidates: List<FileEntry>,
    accept: String = "",
    minSize: Long? = null,
    maxSize: Long? = null,
    validate: ((file: FileEntry, accepted: List<FileEntry>) -> List<String>)? = null,
    capacity: Int = Int.MAX_VALUE,
): FileFilterResult {
    val accepted = ArrayList<FileEntry>()
    val rejected = ArrayList<FileRejection>()
    for (file in candidates) {
        val reasons = ArrayList<FileRejectionReason>()
        if (!matchesAccept(file, accept)) reasons += FileRejectionReason.FileType
        if (minSize != null && file.size < minSize) reasons += FileRejectionReason.FileTooSmall
        if (maxSize != null && file.size > maxSize) reasons += FileRejectionReason.FileTooLarge
        if (validate != null) validate(file, accepted.toList()).forEach { reasons += FileRejectionReason.Custom(it) }
        if (reasons.isEmpty()) {
            if (accepted.size < capacity) accepted += file else rejected += FileRejection(file, listOf(FileRejectionReason.TooManyFiles))
        } else {
            rejected += FileRejection(file, reasons)
        }
    }
    return FileFilterResult(accepted, rejected)
}
