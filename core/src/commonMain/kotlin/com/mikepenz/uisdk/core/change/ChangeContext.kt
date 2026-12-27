package com.mikepenz.uisdk.core.change

import com.mikepenz.uisdk.core.layer.ChangeReason

/** What [ChangeDetails] built right now should report. UI thread only, like the state it describes. */
internal object ChangeContext {
    var source: ChangeSource? = null
    var event: Any? = null
}

/**
 * Runs [block] and makes every change made inside it report [source] (ui-sdk `withSource`): each [ChangeDetails] and
 * [CommitDetails] created while it runs, and so every observed change and history entry, whatever source the component
 * would have named. An agent bridge wraps its actions in `withSource(ChangeSource.Agent) { ... }`.
 *
 * Only the synchronous part of [block] is covered: work it launches, or does after a suspension, runs later with its own
 * source, so wrap those calls again. Call it on the UI thread. Blocks nest; the innermost wins.
 */
public fun <T> withSource(source: ChangeSource, block: () -> T): T {
    val previous = ChangeContext.source
    ChangeContext.source = source
    try {
        return block()
    } finally {
        ChangeContext.source = previous
    }
}

/** Runs [block] with [event] as the [ChangeDetails.event] of the changes made inside it. */
public fun <T> withChangeEvent(event: Any?, block: () -> T): T {
    val previous = ChangeContext.event
    ChangeContext.event = event
    try {
        return block()
    } finally {
        ChangeContext.event = previous
    }
}

/**
 * The kebab-case id ui-sdk uses for a change reason: the [ChangeReason.id] when there is one, otherwise the name of the
 * enum entry or object, so `ItemPress` becomes `item-press`.
 */
public fun reasonId(reason: Any): String = if (reason is ChangeReason) reason.id else kebabCase(reason.toString().substringBefore('('))

internal fun kebabCase(name: String): String = buildString {
    name.forEachIndexed { index, c ->
        if (c.isUpperCase()) {
            val boundary = index > 0 && (!name[index - 1].isUpperCase() || name.getOrNull(index + 1)?.isLowerCase() == true)
            if (boundary) append('-')
            append(c.lowercaseChar())
        } else {
            append(c)
        }
    }
}

/** The [ChangeReason.id] of the core reason enums: their entry name in kebab case. */
internal fun reasonIdOfName(name: String): String = kebabCase(name)
