package com.mikepenz.uisdk.agent

/** What a step or query names: an entry, or one option of it. */
internal class Target(val entry: Entry, val item: Item? = null) {
    /** `e3 select "Priority"`, or `option "Low" of e3 select "Priority"`. */
    fun describe(): String {
        val owner = buildString {
            append(entry.ref).append(' ').append(entry.kind)
            entry.label?.let { append(' ').append(it.quoted()) }
        }
        return if (item == null) owner else "option ${item.name.quoted()} of $owner"
    }
}

/** A step or call that cannot be done; the message is what the agent reads. */
internal open class AgentFailure(message: String) : Exception(message)

/** The name fits nothing on the screen; it may fit something behind a closed section, tab or page. */
internal class NothingCalled(message: String) : AgentFailure(message)

/** The name fits more than one. */
internal class Ambiguous(message: String) : AgentFailure(message)

private const val MAX_CANDIDATES = 8
internal val REF = Regex("e\\d+")

/** The words of [text]; glyphs standing alone (an icon before a tab's name) are not words. */
private fun words(text: String): List<String> = text.lowercase()
    .split(' ', '-', '_', ',', '.', ':', '/', '(', ')', '?', '!')
    .filter { word -> word.any { it.isLetterOrDigit() } }

private fun sameWords(text: String?, name: String): Boolean = text != null && words(name).let { it.isNotEmpty() && words(text) == it }

/** Whether [name]'s words appear in [text] as a run of whole words. */
internal fun containsWords(text: String, name: String): Boolean {
    val all = words(text)
    val wanted = words(name)
    if (wanted.isEmpty() || wanted.size > all.size) return false
    return (0..all.size - wanted.size).any { all.subList(it, it + wanted.size) == wanted }
}

private fun Entry.ancestors(): Sequence<Entry> = generateSequence(parent) { it.parent }

private fun Entry.isNamed(name: String): Boolean =
    ref == name || kind.equals(name, ignoreCase = true) || label?.let { containsWords(it, name) } == true

/**
 * Finds what [on] means: a ref, or a name, optionally scoped as `"Dialog > Save"`. Exact names beat partial ones,
 * entries beat options; only what can be reached counts, and an ambiguous name is refused with the candidates.
 * A name only finds the entries [accept] takes.
 */
internal fun resolve(screen: Screen, on: String, accept: (Entry) -> Boolean = { true }): Target {
    val trimmed = on.trim()
    if (REF.matches(trimmed)) {
        val entry = screen.byRef(trimmed) ?: throw AgentFailure("$trimmed is not on screen any more; take a ui_snapshot")
        return reachable(screen, listOf(Target(entry)), trimmed)
    }
    val path = trimmed.split('>').map { it.trim() }.filter { it.isNotEmpty() }
    val name = path.lastOrNull() ?: throw AgentFailure("\"on\" names nothing")
    val places = path.dropLast(1)
    val entries = screen.controls()
        .filter(accept)
        .filter { entry -> places.all { place -> entry.ancestors().any { it.isNamed(place) } } }
        .toList()

    fun items(matches: (String) -> Boolean): List<Target> = entries.flatMap { entry ->
        // Options can also be scoped by the group that holds them ("Priority > Low").
        entry.items.filter { matches(it.label) }.map { Target(entry, it) }
    }
    val scopedItems: (String) -> List<Target> = { wanted ->
        if (places.isEmpty()) {
            emptyList()
        } else {
            screen.controls()
                .filter(accept)
                .flatMap { entry ->
                    fun holds(place: String) = entry.isNamed(place) || entry.ancestors().any { it.isNamed(place) }
                    // A closed submenu is a place too.
                    entry.items
                        .filter { item ->
                            item.label.equals(wanted, ignoreCase = true) &&
                                places.all { place -> holds(place) || item.path.any { containsWords(it, place) } }
                        }
                        .map { Target(entry, it) }
                }
                .toList()
        }
    }
    fun entries(nested: Boolean, matches: (String) -> Boolean): List<Target> =
        entries.filter { entry -> entry.nested == nested && entry.label?.let(matches) == true }.map { Target(it) }

    val levels = listOf<() -> List<Target>>(
        { entries.filter { it.label.equals(name, ignoreCase = true) }.map { Target(it) } },
        { items { it.equals(name, ignoreCase = true) } },
        { scopedItems(name) },
        // "Settings" is the tab "⚙ Settings", before it is part of anything longer.
        { entries(false) { sameWords(it, name) } },
        { items { sameWords(it, name) } },
        { entries(false) { containsWords(it, name) } },
        { items { containsWords(it, name) } },
        // A control inside a row is named after the row ("Actions for Refactor settings"): last, not first.
        { entries(true) { containsWords(it, name) } },
        { entries.filter { it.kind.equals(name, ignoreCase = true) }.map { Target(it) } },
    )
    for (level in levels) {
        val found = level()
        if (found.isNotEmpty()) return reachable(screen, found, trimmed)
    }
    val names = screen.controls().filter { !it.covered && it.printed }.mapNotNull { it.label }.distinct().take(MAX_CANDIDATES)
    val listed = names.toList()
    val hint = if (listed.isEmpty()) "" else "; on screen: " + listed.joinToString { it.quoted(30) }
    throw NothingCalled("nothing is called ${trimmed.quoted()}$hint")
}

private fun reachable(screen: Screen, found: List<Target>, name: String): Target {
    val open = found.filter { !it.entry.covered }
    if (open.isEmpty()) {
        val modal = screen.modal
        val over = modal?.let { "the ${it.kind}${it.label?.let { label -> " " + label.quoted() }.orEmpty()}" } ?: "a modal"
        throw AgentFailure("${found.first().describe()} is behind $over; close that first")
    }
    if (open.size == 1) return open.single()
    open.filter { !it.entry.disabled && it.item?.disabled != true }.singleOrNull()?.let { return it }
    val candidates = open.take(MAX_CANDIDATES).joinToString(", ") { target ->
        val place = target.entry.ancestors().firstOrNull { it.label != null }
        target.describe() + (place?.let { " in ${it.kind} ${it.label.orEmpty().quoted(30)}" } ?: "")
    }
    throw Ambiguous("${name.quoted()} matches ${open.size}: $candidates. Use a ref or \"Place > Name\"")
}
