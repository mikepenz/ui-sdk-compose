package com.mikepenz.uisdk.agent

import com.mikepenz.uisdk.compose.semantics.AgentNameKey

internal const val SECTION = "section"
internal const val TABS = "tabs"
internal const val PAGINATION = "pagination"

/**
 * Something closed that may hide components: a section, or with [item] a tab or page that is not the chosen one. [nth]
 * tells apart those of one kind and name.
 */
internal data class Door(val kind: String, val label: String?, val nth: Int, val item: String? = null) {
    /** What a `"Place > Name"` calls it. */
    val place: String get() = item ?: label ?: kind

    fun sameGroup(other: Door): Boolean = kind == other.kind && label == other.label && nth == other.nth
}

private fun Screen.alike(kind: String, label: String?): List<Entry> = controls().filter { it.kind == kind && it.label == label }.toList()

internal fun Screen.find(door: Door): Entry? = alike(door.kind, door.label).getOrNull(door.nth)

/** The page a pagination link goes to. */
internal fun Item.page(): Int? = element?.get(AgentNameKey)?.toIntOrNull()

/** What can be opened now: closed sections first, then other tabs, then other pages. */
internal fun Screen.doors(): List<Door> {
    fun of(kind: String): List<Pair<Entry, Int>> = controls()
        .filter { it.kind == kind && !it.covered && !it.disabled }
        .map { entry -> entry to alike(kind, entry.label).indexOf(entry) }
        .toList()
    val sections = of(SECTION).filter { it.first.open == false }.map { (entry, nth) -> Door(SECTION, entry.label, nth) }
    val others = listOf(TABS, PAGINATION).flatMap { kind ->
        of(kind).flatMap { (entry, nth) ->
            entry.items
                .filter { !it.selected && !it.disabled && it.element != null && (kind == TABS || it.page() != null) }
                .map { Door(kind, entry.label, nth, it.label) }
        }
    }
    return sections + others
}

/** The page each pagination is on. */
internal fun Screen.chosenPages(): List<Door> = controls().filter { it.kind == PAGINATION }.flatMap { entry ->
    val nth = alike(PAGINATION, entry.label).indexOf(entry)
    entry.items.filter { it.selected }.map { Door(PAGINATION, entry.label, nth, it.label) }
}.toList()
