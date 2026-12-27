package com.mikepenz.uisdk.components.triggermenu

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextRange
import com.mikepenz.uisdk.core.token.Token
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** The text before the caret and the offset where that text starts in the editor. */
public class TextBefore(public val text: String, public val offset: Int)

/**
 * What a [TriggerMenu][com.mikepenz.uisdk.components.triggermenu.TriggerMenu] needs from a text editor (ui-sdk
 * `TextEditorAdapter`): the text before the caret, the selection, where a text offset is on screen, a way to replace a
 * range (one undo step) and edit notifications. Use [textFieldAdapter] for a `BasicTextField`'s `TextFieldState`.
 */
public interface TextEditorAdapter {
    /** Up to [length] characters before the caret (and where they start), or `null` while the editor has no caret. */
    public fun textBefore(length: Int): TextBefore?

    /** The selection as text offsets, or `null` when the editor is not focused. */
    public fun selection(): TextRange?

    /** The rectangle of the text at [offset] in root (window) pixels, used to anchor the popup; `null` anchors to the editor. */
    public fun rectAt(offset: Int): Rect?

    /** Replaces `[start, end)` with [content] as one undo step and puts the caret after it. */
    public fun replace(start: Int, end: Int, content: String)

    /** Listens for text edits and caret moves; the listener gets `true` for edits the user made. Returns the cleanup. */
    public fun subscribe(listener: (user: Boolean) -> Unit): () -> Unit

    /** Whether an input method composition is running (the menu waits for it to end). */
    public fun composing(): Boolean = false

    /** Sends the content, for items with [TriggerAfter.Submit]. */
    public fun submit() {}

    /**
     * Whether the editor holds tokens (a token input): a chosen item then becomes one through [replaceWithToken], unless
     * its trigger has an `insert` of its own.
     */
    public val takesTokens: Boolean get() = false

    /**
     * Replaces `[start, end)` with [token] as one undo step and puts the caret after it. Returns the stored token (with
     * its id), or `null` when the editor refused.
     */
    public fun replaceWithToken(start: Int, end: Int, token: Token): Token? = null

    /** Replaces the token [id] with [resolved], or removes it when `null`; not an undo step. */
    public fun resolveToken(id: String, resolved: Token?) {}
}

/**
 * A [TextEditorAdapter] over [state]. [rectAt] maps a text offset to root pixels (pass the text layout's cursor rect plus
 * the field's position); without it the popup anchors to the editor element. [onSubmit] runs for `after = Submit` items.
 */
public fun textFieldAdapter(
    state: TextFieldState,
    scope: CoroutineScope,
    rectAt: (Int) -> Rect? = { null },
    onSubmit: () -> Unit = {},
): TextEditorAdapter = TextFieldStateAdapter(state, scope, rectAt, onSubmit)

/** Remembers a [textFieldAdapter] bound to the composition's coroutine scope. */
@Composable
public fun rememberTextFieldAdapter(
    state: TextFieldState,
    rectAt: (Int) -> Rect? = { null },
    onSubmit: () -> Unit = {},
): TextEditorAdapter {
    val scope = rememberCoroutineScope()
    return remember(state, scope) { TextFieldStateAdapter(state, scope, rectAt, onSubmit) }
}

private class TextFieldStateAdapter(
    private val state: TextFieldState,
    private val scope: CoroutineScope,
    private val rect: (Int) -> Rect?,
    private val submitAction: () -> Unit,
) : TextEditorAdapter {
    override fun textBefore(length: Int): TextBefore? {
        val selection = state.selection
        if (!selection.collapsed) return null
        val caret = selection.end
        val start = (caret - length).coerceAtLeast(0)
        return TextBefore(state.text.substring(start, caret), start)
    }

    override fun selection(): TextRange = state.selection

    override fun rectAt(offset: Int): Rect? = rect(offset)

    override fun replace(start: Int, end: Int, content: String) {
        state.edit {
            replace(start, end, content)
            this.selection = TextRange(start + content.length)
        }
    }

    override fun subscribe(listener: (user: Boolean) -> Unit): () -> Unit {
        var text = state.text.toString()
        val job = scope.launch {
            snapshotFlow { Triple(state.text.toString(), state.selection, state.composition) }
                .distinctUntilChanged()
                .collect { (now, _, _) ->
                    // A caret move is not the user typing.
                    listener(now != text)
                    text = now
                }
        }
        return { job.cancel() }
    }

    override fun composing(): Boolean = state.composition != null

    override fun submit() {
        submitAction()
    }
}
