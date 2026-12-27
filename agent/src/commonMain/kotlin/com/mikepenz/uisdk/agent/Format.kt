package com.mikepenz.uisdk.agent

// The compact text the agent reads: one line per entry, indented under its container.

internal const val SNAPSHOT_LINES = 100
private const val INLINE_ITEMS = 10
internal const val MAX_LABEL = 60
private const val MAX_VALUE = 80
private const val MAX_TEXT = 200

/** Groups whose options are too many, or too plain, to be worth listing. */
private val UNLISTED = setOf("calendar", "date-picker", "rating", "date", "time")

/** Groups that show their value next to their options; the others mark the chosen option instead. */
private val VALUED = setOf("select", "combobox", "autocomplete", "color", "file", "tokens", "number", "password", "otp", "slider")

/** Groups of commands: nothing in them is chosen, and what they offer while closed is found with `ui_query`. */
internal val MENUS = setOf("menu", "submenu", "context-menu")

internal val TEXT_REGIONS = setOf("dialog", "alertdialog", "drawer", "popover", "toast")

/**
 * Controls (line breaks and escapes among them), line and paragraph separators, and the marks that reorder text on a
 * terminal: none of them may let app text look like another line of a reply.
 */
private fun Char.isUnsafe(): Boolean = isISOControl() ||
    this == '\u2028' ||
    this == '\u2029' ||
    this == '\u061c' ||
    this == '\u200e' ||
    this == '\u200f' ||
    this in '\u202a'..'\u202e' ||
    this in '\u2066'..'\u2069'

internal fun String.clip(max: Int): String {
    val flat = map { if (it.isUnsafe()) ' ' else if (it == '"') '\'' else it }.joinToString("").trim()
    return if (flat.length <= max) flat else flat.take(max - 1) + "…"
}

internal fun String.quoted(max: Int = MAX_LABEL): String = "\"${clip(max)}\""

private fun String.asValue(): String =
    if (isNotEmpty() && length <= MAX_VALUE && all { it.isLetterOrDigit() || it in "_.:%+-/" }) "=$this" else "=${quoted(MAX_VALUE)}"

internal fun Entry.shownValue(): String? {
    if (secret) {
        // Also what is chosen or ticked: which option is picked is the value.
        val filled = !value.isNullOrEmpty() || toggle != null || selected || items.any { it.selected }
        return if (filled) REDACTED else value
    }
    return value ?: "".takeIf { kind == "input" }
}

/** The value as an error message may tell it. */
internal fun Entry.told(): String = if (secret) REDACTED else value.orEmpty().clip(MAX_VALUE)

internal const val REDACTED = "[redacted]"

/** The value and state of an entry, as compared and printed. */
internal fun Entry.state(listItems: Boolean = true): List<String> = buildList {
    val listed = listItems && !secret && items.size in 1..INLINE_ITEMS && kind !in UNLISTED
    val marked = listed && kind !in VALUED && items.any { it.selectable }
    val shown = shownValue()
    if (shown != null && !(marked && toggle == null) && !(spec?.role == Role.Group && shown.isEmpty())) {
        add(if (shown == REDACTED) "=$REDACTED" else shown.asValue())
    }
    toggle?.takeUnless { secret }?.let {
        add(
            when {
                mixed -> "mixed"
                kind == "checkbox" || kind == "radio" -> if (it) "checked" else "unchecked"
                else -> if (it) "on" else "off"
            },
        )
    }
    if (mixed && toggle == null && !secret) add("mixed")
    if (selected && !secret) add("selected")
    open?.let { if (it) add("open") else if (kind != "button" && kind != "link") add("closed") }
    if (disabled) add("disabled")
    if (busy) add("busy")
    error?.let { add("error=${it.quoted()}") }
    if (confirm != null) add("confirm")
    if (offscreen) add("offscreen")
}

/** Quoted when it could be read as the end of an entry, or as one of the marks in front of it or behind it. */
private fun String.asOption(): String =
    if (isEmpty() || any { it in "|[]" } || first() in "*+-" || endsWith("(disabled)")) "\"$this\"" else this

/** `[*A|B|C(disabled)]`, or how many there are. */
internal fun Entry.itemList(marks: Boolean = kind !in VALUED): String? = when {
    items.isEmpty() || kind in UNLISTED || secret -> null
    kind in MENUS && items.none { it.element != null } -> null
    items.size > INLINE_ITEMS -> "[${items.size} options: ui_query]"
    else -> items.joinToString("|", "[", "]") { item ->
        buildString {
            if (marks && item.selected) append('*')
            item.open?.let { append(if (it) '-' else '+') }
            append(item.name.clip(40).asOption())
            if (item.disabled) append("(disabled)")
        }
    }
}

internal fun Entry.line(listItems: Boolean = true): String = buildString {
    if (isText) {
        append("text ").append(label.orEmpty().quoted(MAX_TEXT))
        return@buildString
    }
    append(ref).append(' ').append(kind)
    label?.let { append(' ').append(it.quoted()) }
    state(listItems).forEach { append(' ').append(it) }
    if (listItems) itemList()?.let { append(' ').append(it) }
    if (actions.isNotEmpty()) append(actions.joinToString("|", " run=[", "]") { it.spec.signature() })
    // Without this an agent cannot know that the rows have controls of their own.
    if (listItems && insideOptions > 0) append(" +").append(insideOptions).append(" controls in options: ui_query within ").append(ref)
}

/** Whether a text is worth a line: a heading, or what a dialog or toast says. */
private fun Entry.textListed(): Boolean =
    heading || parent?.kind in TEXT_REGIONS || element.spec?.role == Role.Text

/** The lines of [entries] and their children, with their nesting depth. */
internal fun lines(entries: List<Entry>, allText: Boolean, depth: Int = 0): List<Pair<Int, Entry>> = buildList {
    for (entry in entries) {
        val shown = entry.printed && !entry.covered && (!entry.isText || allText || entry.textListed())
        if (shown) add(depth to entry)
        addAll(lines(entry.children, allText, if (shown) depth + 1 else depth))
    }
}

internal fun formatSnapshot(screen: Screen, within: Entry?): String = buildString {
    val roots = if (within != null) listOf(within) else screen.roots
    if (within == null) {
        val behind = screen.controls().count { it.covered && it.printed }
        if (behind > 0) {
            val modal = screen.modal
            append("behind ").append(modal?.kind ?: "a modal")
            modal?.label?.let { append(' ').append(it.quoted()) }
            append(": ").append(behind).append(" controls, not reachable\n")
        }
    }
    val all = lines(roots, allText = false) + lines(within?.panel.orEmpty(), allText = true, depth = 1)
    for ((depth, entry) in all.take(SNAPSHOT_LINES)) {
        repeat(depth) { append("  ") }
        append(entry.line()).append('\n')
    }
    if (all.size > SNAPSHOT_LINES) append('+').append(all.size - SNAPSHOT_LINES).append(" more: use ui_query\n")
    if (all.isEmpty()) append("nothing on screen\n")
}.trimEnd()

/** What an agent could see of one entry, kept to report what a call changed. */
internal class Seen(
    val ref: String,
    val entry: Entry,
    /** Whether a reply would list it; a control inside an option is there without being listed. */
    val printed: Boolean,
    val label: String?,
    val state: List<String>,
    val items: String?,
)

internal class Observation(
    val controls: Map<String, Seen>,
    val texts: List<String>,
    /** Behind a modal: not told as new once it is revealed. */
    val coveredTexts: List<String>,
)

internal fun observe(screen: Screen): Observation = Observation(
    screen.controls().associate { it.ref to Seen(it.ref, it, it.printed, it.label, it.state(listItems = false), it.itemList()) },
    screen.all().filter { it.isText && !it.covered }.mapNotNull { it.label }.toList(),
    screen.all().filter { it.isText && it.covered }.mapNotNull { it.label }.toList(),
)

private const val DELTA_LINES = 30
private const val MAX_NAME_IN_CHANGE = 40

/**
 * Only what differs between two observations. Controls a modal revealed are listed like new ones unless [told] has their
 * ref: then the agent knows them already.
 */
internal fun formatDelta(before: Observation, after: Observation, told: Set<String>): String {
    val changed = mutableListOf<String>()
    for ((ref, now) in after.controls) {
        val old = before.controls[ref]?.takeIf { it.printed } ?: continue
        // What goes on behind a modal is left out, what this call did before the modal came up is not.
        if (now.entry.covered && old.entry.covered) continue
        val parts = mutableListOf<String>()
        if (old.label != now.label) parts += "${old.label.orEmpty().quoted()} -> ${now.label.orEmpty().quoted()}"
        val gone = old.state - now.state.toSet()
        var added = now.state - old.state.toSet()
        // What is only said when it holds would read as "open -> -".
        if ("open" in gone && now.entry.open == false && "closed" !in added) added = listOf("closed") + added
        if ("disabled" in gone && "disabled" !in added) added = listOf("enabled") + added
        if (gone.isNotEmpty() || added.isNotEmpty()) {
            fun List<String>.text() = if (isEmpty()) "-" else joinToString(" ") { it.removePrefix("=") }
            parts += "${gone.text()} -> ${added.text()}"
        }
        // A secret value that changed reads the same before and after.
        val rawChanged = old.entry.value != now.entry.value
        if (now.entry.secret && rawChanged && gone.isEmpty() && added.isEmpty()) parts += "value changed $REDACTED"
        if (old.items != now.items && now.items != null) parts += now.items
        val name = now.label?.takeIf { it == old.label }?.let { " " + it.quoted(MAX_NAME_IN_CHANGE) }.orEmpty()
        if (parts.isNotEmpty()) changed += "$ref$name ${parts.joinToString(", ")}"
    }

    val appearedRefs = after.controls.values.filter { now ->
        val old = before.controls[now.ref]
        now.printed && (old == null || !old.printed || (old.entry.covered && !now.entry.covered && now.ref !in told))
    }.map { it.ref }.toSet()
    val appeared = mutableListOf<String>()
    fun appear(entry: Entry, depth: Int) {
        if (!entry.printed || entry.covered) return
        appeared += "  ".repeat(depth) + entry.line()
        entry.children.filter { !it.isText }.forEach { appear(it, depth + 1) }
        entry.children.filter { it.isText && entry.kind in TEXT_REGIONS }.forEach { appeared += "  ".repeat(depth + 1) + it.line() }
    }
    for (ref in appearedRefs) {
        val entry = after.controls.getValue(ref).entry
        if (generateSequence(entry.parent) { it.parent }.any { it.ref in appearedRefs }) continue
        appear(entry, 0)
    }
    // Text that is new and not already listed inside something that appeared.
    val listed = appearedRefs.mapNotNull { after.controls.getValue(it).entry }
        .filter { it.kind in TEXT_REGIONS }
        .flatMap { region -> region.children.filter { it.isText }.mapNotNull { it.label } }
        .toHashSet()
    val remaining = (before.texts + before.coveredTexts).toMutableList()
    for (text in after.texts) {
        if (!remaining.remove(text) && text !in listed) appeared += "text ${text.quoted(MAX_TEXT)}"
    }

    val goneRefs = before.controls.values.filter { it.printed && it.ref !in after.controls }.map { it.ref }.toSet()
    val gone = goneRefs.map { before.controls.getValue(it) }
        .filterNot { seen -> generateSequence(seen.entry.parent) { it.parent }.any { it.ref in goneRefs } }
        .filterNot { it.entry.covered }
        .map { "${it.ref} ${it.entry.kind}" + (it.label?.let { label -> " " + label.quoted() } ?: "") }

    return buildString {
        fun section(title: String, rows: List<String>) {
            rows.take(DELTA_LINES).forEach { append(title).append(": ").append(it).append('\n') }
            if (rows.size > DELTA_LINES) append(title).append(": +").append(rows.size - DELTA_LINES).append(" more\n")
        }
        section("changed", changed)
        // Nested lines keep their indentation under one `appeared:`.
        appeared.take(DELTA_LINES).forEach { row ->
            if (row.startsWith("  ")) append(row).append('\n') else append("appeared: ").append(row).append('\n')
        }
        if (appeared.size > DELTA_LINES) append("appeared: +").append(appeared.size - DELTA_LINES).append(" more\n")
        section("gone", gone)
    }.trimEnd()
}
