package com.mikepenz.uisdk.components.triggermenu

import com.mikepenz.uisdk.core.list.ListFilter
import com.mikepenz.uisdk.core.list.containsFilter

/** Where a trigger text may begin. */
public enum class TriggerBoundary {
    /** Anywhere, even inside a word (`a@b`). */
    Any,

    /** At the start of the text or after whitespace (the default: `"hi @bob"`, not `"mail@bob"`). */
    Word,

    /** Only at the start of the text or of a line, so a leading space escapes it (slash commands). */
    Start,
}

/** What happens after an item was chosen and inserted (ui-sdk `TriggerAfter`). */
public enum class TriggerAfter {
    /** The menu closes and the user keeps composing. */
    Compose,

    /** The menu stays open for another item of the same trigger (the trigger text is inserted again). */
    Continue,

    /** The editor is asked to send its content. Choosing with Tab inserts the item but never sends. */
    Submit,
}

/**
 * A typed argument of a [TriggerItem], requested in order after the item was chosen. [hint] is the ghost text shown at
 * the caret (default `<name>`), [required] `false` lets Enter finish without it, [items] are suggestions (without them
 * it is free text with no list) and [allowCustomValue] accepts text that matches no suggestion. The suggestions in
 * [agentHiddenItems] are never told to the agent bridge.
 */
public class TriggerArgument(
    public val name: String,
    public val hint: String = "<$name>",
    public val required: Boolean = true,
    public val items: List<String>? = null,
    public val allowCustomValue: Boolean = false,
    public val agentHiddenItems: Set<String> = emptySet(),
)

/** An item of a trigger's list: [value] identifies it, [label] is shown, matched and inserted, [after] says what follows, [arguments] are asked in order, [group] names its heading.
 * An [agentHidden] item, with the suggestions of its arguments, is never told to the agent bridge. [agentSecret] and
 * [agentConfirm] redact it and ask the app before choosing it, its suggestions too; its row is lazy, so the modifiers fail there. */
public class TriggerItem(
    public val value: String,
    public val label: String = value,
    public val keywords: List<String> = emptyList(),
    public val disabled: Boolean = false,
    public val after: TriggerAfter = TriggerAfter.Compose,
    public val arguments: List<TriggerArgument> = emptyList(),
    /** The heading it is listed under (ui-sdk `TriggerMenuGroup`); items of one group are kept together. */
    public val group: String? = null,
    public val agentHidden: Boolean = false,
    public val agentSecret: Boolean = false,
    public val agentConfirm: String? = null,
)

/**
 * A text that opens a menu (ui-sdk `TriggerDefinition`): [char] starts a match (`"@"`, `"/"`, `"[["`), [boundary] says
 * where it may begin, [spaces] how many spaces the query may contain, [pattern] which characters it may contain
 * (tested one at a time), [maxLength] its longest length and [type] the kind of token inserted where tokens exist
 * (`"mention"` when unset).
 * [items] are the data (narrowed by [filter], capped by [maxVisible]); a [loader] supplies them for the query instead
 * (its results are not filtered). [insert] builds the replacement of the trigger text and query. Without it an editor
 * that takes tokens (a token input) gets one, replacing the whole match with its arguments: `type` as said, the item's
 * value, its label followed by the argument values, and `data` mapping `"trigger"` to [char] and, with arguments,
 * `"arguments"` to them. A plain text editor gets the trigger, the item label and a space (nothing changes for an item
 * with arguments, whose text is already typed).
 */
public class TriggerDefinition(
    public val char: String,
    public val boundary: TriggerBoundary = TriggerBoundary.Word,
    public val spaces: Int = 0,
    public val pattern: ((Char) -> Boolean)? = null,
    public val maxLength: Int? = null,
    public val type: String? = null,
    public val items: List<TriggerItem> = emptyList(),
    public val loader: (suspend (query: String) -> List<TriggerItem>)? = null,
    public val filter: ListFilter<String> = containsFilter(),
    public val maxVisible: Int? = null,
    public val insert: ((item: TriggerItem, arguments: Map<String, String>) -> String)? = null,
)

/** A trigger text found before the caret: [start] is the offset of the trigger text, [query] what follows it up to [end] (the caret). */
public class TriggerMatch(public val trigger: TriggerDefinition, public val start: Int, public val query: String, public val end: Int)

/**
 * Finds the trigger match that ends at the caret: [textBefore] is the text before the caret, [offset] its offset in the
 * editor. Of all [triggers] the match that starts closest to the caret wins; a trigger matches when its text is at an
 * allowed [TriggerBoundary] and the text after it up to the caret respects `spaces`, `pattern` and `maxLength`.
 */
public fun findTriggerMatch(textBefore: String, triggers: List<TriggerDefinition>, offset: Int = 0): TriggerMatch? {
    var best: TriggerMatch? = null
    for (trigger in triggers) {
        if (trigger.char.isEmpty()) continue
        var from = textBefore.length - trigger.char.length
        while (from >= 0) {
            val index = textBefore.lastIndexOf(trigger.char, from)
            if (index < 0) break
            val query = textBefore.substring(index + trigger.char.length)
            if (!queryAllowed(trigger, query)) {
                // Everything further back has an even longer query that contains this one.
                if (query.length > (trigger.maxLength ?: Int.MAX_VALUE) || query.count { it.isWhitespace() } > trigger.spaces) break
                from = index - 1
                continue
            }
            if (boundaryAllowed(trigger.boundary, textBefore, index)) {
                val match = TriggerMatch(trigger, offset + index, query, offset + textBefore.length)
                if (best == null || match.start > best.start) best = match
                break
            }
            from = index - 1
        }
    }
    return best
}

private fun queryAllowed(trigger: TriggerDefinition, query: String): Boolean {
    if (trigger.maxLength != null && query.length > trigger.maxLength) return false
    if (query.count { it.isWhitespace() } > trigger.spaces) return false
    if (query.any { it == '\n' }) return false
    val pattern = trigger.pattern ?: return true
    return query.all { it.isWhitespace() || pattern(it) }
}

private fun boundaryAllowed(boundary: TriggerBoundary, text: String, index: Int): Boolean = when (boundary) {
    TriggerBoundary.Any -> true
    TriggerBoundary.Word -> index == 0 || text[index - 1].isWhitespace()
    TriggerBoundary.Start -> index == 0 || text[index - 1] == '\n'
}
