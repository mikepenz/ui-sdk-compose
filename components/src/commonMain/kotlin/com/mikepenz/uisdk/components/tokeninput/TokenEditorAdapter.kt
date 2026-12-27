package com.mikepenz.uisdk.components.tokeninput

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextRange
import com.mikepenz.uisdk.components.triggermenu.TextBefore
import com.mikepenz.uisdk.components.triggermenu.TextEditorAdapter
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputReason
import com.mikepenz.uisdk.core.token.TokenInputValue
import com.mikepenz.uisdk.core.token.fromText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Stands in for a token in the text a suggestion menu reads, so offsets are the editor's cell indices. */
private const val TOKEN_CHAR = '\uFFFC'

/**
 * Connects a `TriggerMenu` to a [TokenInput] (ui-sdk puts the menu inside the token input). Pass it to both:
 *
 * ```
 * val editor = rememberTokenInputEditorAdapter()
 * TriggerMenu(triggers, editor = editor) {
 *     TokenInput(editorAdapter = editor, modifier = keys()) { ... }
 *     TriggerMenuContent { ... }
 * }
 * ```
 *
 * Offsets count cells (a character or a whole token). A chosen item becomes a token (reason `ItemPress`), see
 * `TriggerDefinition.type`. A trigger with an `insert` of its own writes that instead, read with the input's `TokenCodec`:
 * codec text (`[@Ada](mention:ada) `) makes tokens, plain text stays text. The popup is anchored to the editor, not to
 * the caret.
 */
@Stable
public class TokenInputEditorAdapter internal constructor(private val scope: CoroutineScope) : TextEditorAdapter {
    internal var runtime: TokenRuntime? by mutableStateOf(null)

    private fun cells(value: TokenInputValue): String = value.joinToString("") {
        when (it) {
            is TokenInputItem.Text -> it.text
            is TokenInputItem.Chip -> TOKEN_CHAR.toString()
        }
    }

    override fun textBefore(length: Int): TextBefore? {
        val core = runtime?.core ?: return null
        if (core.selectionStart != core.selectionEnd) return null
        val caret = core.selectionStart
        val start = (caret - length).coerceAtLeast(0)
        return TextBefore(cells(core.value).substring(start, caret), start)
    }

    override fun selection(): TextRange? {
        val current = runtime?.takeIf { it.focused } ?: return null
        return TextRange(current.core.selectionStart, current.core.selectionEnd)
    }

    override fun rectAt(offset: Int): Rect? = null

    override fun replace(start: Int, end: Int, content: String) {
        runtime?.mutate {
            it.setSelection(start, end)
            it.insert(fromText(content, it.codec), TokenInputReason.ItemPress)
        }
    }

    override val takesTokens: Boolean get() = true

    override fun replaceWithToken(start: Int, end: Int, token: Token): Token? = runtime?.mutate {
        it.setSelection(start, end)
        it.insertToken(token, TokenInputReason.ItemPress)
    }

    override fun resolveToken(id: String, resolved: Token?) {
        runtime?.settle { it.resolveToken(id, resolved) }
    }

    override fun subscribe(listener: (user: Boolean) -> Unit): () -> Unit {
        var content = runtime?.core?.value
        val job = scope.launch {
            snapshotFlow {
                runtime?.let {
                    it.revision.read()
                    listOf(it.core.value, it.core.selectionStart, it.core.selectionEnd, it.focused)
                }
            }.distinctUntilChanged()
                .collect {
                    val now = runtime?.core?.value
                    // Attaching the editor, a caret move or focus is not the user typing.
                    listener(content != null && now != null && now != content)
                    content = now
                }
        }
        return { job.cancel() }
    }

    override fun composing(): Boolean = runtime?.composing != null

    override fun submit() {
        runtime?.submit?.invoke()
    }
}

/** Remembers a [TokenInputEditorAdapter]. */
@Composable
public fun rememberTokenInputEditorAdapter(): TokenInputEditorAdapter {
    val scope = rememberCoroutineScope()
    return remember(scope) { TokenInputEditorAdapter(scope) }
}
