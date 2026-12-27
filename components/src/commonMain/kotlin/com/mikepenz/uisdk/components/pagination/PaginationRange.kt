package com.mikepenz.uisdk.components.pagination

/** One entry of a page window: a page number or a gap marker (ui-sdk `"ellipsis-start" | "ellipsis-end"`). */
public sealed interface PaginationEntry {
    /** Page [number] (1-based). */
    public data class Page(val number: Int) : PaginationEntry

    /** The gap after the leading boundary pages. */
    public data object EllipsisStart : PaginationEntry

    /** The gap before the trailing boundary pages. */
    public data object EllipsisEnd : PaginationEntry
}

/**
 * The page window of ui-sdk's `paginationRange({ page, pageCount, siblings, boundaries })`.
 *
 * Shows [boundaries] pages at each end and [siblings] pages on each side of [page]; the gaps in between become
 * ellipses. Near an end the window slides rather than shrinking (the length stays constant), and a gap of exactly one
 * page shows that page instead of an ellipsis. [page] beyond the end counts as the last page.
 */
public fun paginationRange(page: Int, pageCount: Int, siblings: Int = 1, boundaries: Int = 1): List<PaginationEntry> {
    val count = pageCount.coerceAtLeast(1)
    val current = page.coerceIn(1, count)
    val sib = siblings.coerceAtLeast(0)
    val bound = boundaries.coerceAtLeast(0)

    val startPages = (1..minOf(bound, count)).toList()
    val endPages = (maxOf(count - bound + 1, bound + 1)..count).toList()

    val siblingsStart = maxOf(minOf(current - sib, count - bound - sib * 2 - 1), bound + 2)
    val siblingsEnd = minOf(maxOf(current + sib, bound + sib * 2 + 2), if (endPages.isNotEmpty()) endPages.first() - 2 else count - 1)

    val out = ArrayList<PaginationEntry>()
    startPages.forEach { out += PaginationEntry.Page(it) }
    when {
        siblingsStart > bound + 2 -> out += PaginationEntry.EllipsisStart
        bound + 1 < count - bound -> out += PaginationEntry.Page(bound + 1)
    }
    for (p in siblingsStart..siblingsEnd) out += PaginationEntry.Page(p)
    when {
        siblingsEnd < count - bound - 1 -> out += PaginationEntry.EllipsisEnd
        count - bound > bound -> out += PaginationEntry.Page(count - bound)
    }
    endPages.forEach { out += PaginationEntry.Page(it) }
    return out
}
