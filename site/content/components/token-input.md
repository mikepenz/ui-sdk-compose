---
title: Token Input
description: A rich text editor that mixes plain text with atomic tokens such as mentions and files.
section: components
group: Forms
order: 31
react: https://ui-sdk.dev/docs/react/components/token-input
---

# Token Input

Use a Token Input for a prompt or message box where text is mixed with inline tokens (an `@mention`, a file, a skill). The caret never rests inside a token: every token is one caret step,
Backspace/Delete treat it as a unit, and copy/paste round-trips through a text codec. The editor is key-driven: it draws nothing itself, you render each run of text and each token.
The value is a list of `TokenInputItem.Text` and `TokenInputItem.Chip`.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.components.tokeninput.rememberTokenInputController
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputValue
```

`TokenDeletion`, `SubmitShortcut`, `TokenCopy`, `TokenCodec`, `TokenInputReason`, `TokenStatus` and `toText`/`fromText`/`toLabel` are in `com.mikepenz.uisdk.core.token`.

## Composition

```text
TokenInput                       TokenInput(value, onValueChange, onSubmit, ...) { info -> ... }     slot token-input
└── TokenInputEditor             TokenInputScope.TokenInputEditor(placeholder, renderText, renderToken)   slot token-input-editor
    ├── (text runs)              renderText = { run -> ... }                                          slot token-input-text
    └── (tokens)                 renderToken = { info -> ... }  (a TokenScope)
        ├── TokenInputToken      TokenScope.TokenInputToken { }                                       slot token-input-token
        └── TokenInputTokenRemove TokenScope.TokenInputTokenRemove { }                                slot token-input-token-remove
```

`TokenInput` holds the value, history and key handling; `TokenInputEditor` is the one focusable node. It lays text runs and tokens out in a `FlowRow` and normalizes them to
`Text, Chip, Text, ..., Text`, so every caret position lives in some (possibly empty) text run.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#token-input-basic"
```

`renderText` receives a [`TokenTextRun`](#tokentextrun): draw `run.text`, and the caret at `run.caret` (an offset in the run, `null` when the caret is elsewhere) and the selection at `run.selection`.
`run.editorEmpty` plus `run.placeholder` tell you when to draw the placeholder. `renderToken` receives a [`TokenInputTokenState`](#tokeninfo) and calls `TokenInputToken` (and optionally `TokenInputTokenRemove`).
Clicking a token selects it, clicking a text run puts the caret at its end, clicking elsewhere puts it at the end of the editor. Remove buttons are not focusable and keep focus in the editor.

### Submit and controlled value

`onSubmit` runs on the submit shortcut: `Enter` (Shift+Enter inserts a newline) or, with `SubmitShortcut.ModEnter`, Ctrl/Cmd+Enter (Enter then inserts a newline). Use `toText(value)`
to get the codec text (default syntax `[@label](type:value)`). Pass `value` to control the editor: store what `onValueChange` reports.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#token-input-submit"
```

`menuOpen = true` hands Enter to an external suggestion menu (not consumed, not submitted); `insideForm` without `onSubmit` lets Enter through so a surrounding form can handle it.

### Deleting tokens

`tokenDeletion` decides what Backspace/Delete do next to a token: `Whole` (default) removes it in one press, `Select` selects it first (`TokenInputTokenState.selected`) and removes it on the second press,
`Revert` turns it back into its label as plain text.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#token-input-deletion"
```

### Controller, pending tokens and undo

The controller covers what key events cannot: inserting tokens (from a suggestion menu or a drop), settling pending tokens, undo/redo, paste. A token with `status = TokenStatus.Pending` shows `TokenInputTokenState.pending`;
`resolveToken(id, resolved)` replaces it (or removes it when `resolved` is `null`) without an undo step; `updateToken` changes status/label/data, also not undoable.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#token-input-controller"
```

### Read-only and disabled

`readOnly` keeps focus, caret movement and selection but refuses typing, deleting, pasting and cutting. `disabled` removes the editor from the focus order and exposes it as disabled (a disabled `Field` has the same effect).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#token-input-read-only"
```

### Pending tokens and input methods

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-token-insert"
```

### With a Trigger Menu

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-token-menu"
```

## Own elements

Every part that has an element takes `render`, which draws that element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `TokenInputEditor` draws through `renderText` and `renderToken` instead. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot | Part | What to read |
|---|---|---|
| `token-input` | root | `TokenInputState` |
| `token-input-editor` | `TokenInputEditor` | the editor `modifier` (size it, give it `heightIn`); focus via `info.focused` |
| `token-input-text` | each text run | `TokenTextRun` |
| `token-input-token` | `TokenInputToken` | `TokenInputTokenState` (`selected`, `pending`, `unresolved`) |
| `token-input-token-remove` | `TokenInputTokenRemove` | `TokenInputTokenState` |

### TokenInputState

| Field | Type | Meaning |
|---|---|---|
| `value` | `TokenInputValue` | Text and tokens. |
| `text` | `String` | The value as people read it (labels). |
| `empty` | `Boolean` | No text and no tokens. |
| `disabled`, `readOnly`, `required` | `Boolean` | The flags. |
| `focused` | `Boolean` | The editor has focus. |

### TokenTextRun

| Field | Type | Meaning |
|---|---|---|
| `text` | `String` | The characters of the run (may be empty). |
| `startCell` | `Int` | Cell index of the first character (a token is one cell). |
| `caret` | `Int?` | Caret offset inside the run; `null` when elsewhere or unfocused. |
| `selection` | `IntRange?` | Selected character range inside the run. |
| `focused` | `Boolean` | The editor has focus. |
| `editorEmpty` | `Boolean` | No text and no tokens: show the placeholder. |
| `placeholder` | `String?` | The `placeholder` of the editor. |

### TokenInputTokenState

| Field | Type | Meaning |
|---|---|---|
| `token` | `Token` | `type`, `value`, `label`, `id` (generated when blank), `status`, `data`. |
| `cell` | `Int` | Cell index of the token. |
| `selected` | `Boolean` | Exactly this token is selected (or selected for removal). |
| `pending`, `unresolved` | `Boolean` | `status` is `Pending` / `Unresolved`. |
| `disabled`, `readOnly` | `Boolean` | The flags. |

## API Reference

### TokenInput

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root (slot `token-input`). |
| `value` | `TokenInputValue?` | `null` | Controls the value (`null` = uncontrolled). |
| `defaultValue` | `TokenInputValue` | `emptyList()` | Initial value. |
| `onValueChange` | `((TokenInputValue, TokenInputChangeDetails) -> Unit)?` | `null` | Called first on every change; `cancel()` refuses it. `details.change` (`TokenChange`) has `removed: Token?` and `inputType: String?`. |
| `onSubmit` | `((TokenInputValue) -> Unit)?` | `null` | Runs on the submit shortcut. |
| `submitShortcut` | `SubmitShortcut` | `Enter` | `Enter` or `ModEnter`. |
| `tokenDeletion` | `TokenDeletion` | `Whole` | `Whole`, `Select`, `Revert`. |
| `copy` | `TokenCopy` | `Codec` | What copy/cut write: codec text or labels. |
| `codec` | `TokenCodec` | `TokenCodec.Default` | `format`, `parse`, `escape`; default `[@label](type:value)`. |
| `historyLimit` | `Int` | `100` | Undo steps kept. |
| `historyGroupDelay` | `Duration` | `500.milliseconds` | Typing within this pause is one undo step. |
| `getTokenDescription` | `((Token) -> String?)?` | `null` | Extra text announced with a token's label. |
| `menuOpen` | `Boolean` | `false` | An external menu owns Enter. |
| `insideForm` | `Boolean` | `false` | Enter without `onSubmit` is left to the form. |
| `disabled` | `Boolean` | `false` | Not focusable, no edits. |
| `readOnly` | `Boolean` | `false` | Focusable, no edits. |
| `required` | `Boolean` | `false` | Exposed in `TokenInputState` only. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `ime` | `Boolean` | `true` on Android and iOS, else `false` | Adds an invisible text field so soft keyboards and input methods can type. |
| `dropText` | `((DragAndDropEvent) -> String?)?` | `null` | Reads dragged text off a platform event and enables dropping it (reason `Drop`). |
| `editorAdapter` | `TokenInputEditorAdapter?` | `null` | Connects a `TriggerMenu`. |
| `controller` | `Controller<TokenInputApi>?` | `null` | From `rememberTokenInputController()`. |
| `content` | `@Composable TokenInputScope.(TokenInputState) -> Unit` | required | Usually one `TokenInputEditor`. |

### TokenInputScope.TokenInputEditor

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the focusable editor (slot `token-input-editor`). |
| `placeholder` | `String?` | `null` | Passed to `TokenTextRun.placeholder` and used as the content description. |
| `renderText` | `@Composable (TokenTextRun) -> Unit` | required | Draws a text run. |
| `renderToken` | `@Composable TokenScope.(TokenInputTokenState) -> Unit` | required | Draws a token. |

### TokenScope

| Part | Parameters |
|---|---|
| `TokenInputToken` | `modifier: Modifier = Modifier`, `content: @Composable (TokenInputTokenState) -> Unit` (announced as label + optional description, `selected` exposed) |
| `TokenInputTokenRemove` | `modifier: Modifier = Modifier`, `content: @Composable (TokenInputTokenState) -> Unit` (reason `RemovePress`; not focusable; hidden from assistive technology) |

### TokenInputApi (`rememberTokenInputController(): Controller<TokenInputApi>`)

| Method | Description |
|---|---|
| `value: TokenInputValue`, `text: String`, `label: String` | Value, codec text, label text. |
| `setValue(value): Boolean` | Replace the whole value (one undoable step). |
| `insert(content: TokenInputValue): Boolean` | Insert text and tokens at the selection. |
| `insertToken(token: Token): Token?` | Insert a token (plus a trailing space); returns the stored token with its id. |
| `removeToken(id: String): Boolean` | Remove a token. |
| `updateToken(id, status = null, label = null, data = null): Boolean` | Change a token; not undoable. |
| `resolveToken(id: String, resolved: Token?): Boolean` | Settle a pending token (`null` removes it). |
| `paste(text: String): Boolean` | Paste at the selection; codec text becomes tokens. |
| `drop(text: String): Boolean` | Same with reason `Drop`. |
| `insert(content, at: TokenPosition, reason)` | Insert at `Caret`, `Start`, `End` or `Range(start, end)` (cells). |
| `insertToken(token, at, reason, resolve): Token?` | With `resolve` the token is pending until it returns, and removed if it throws. |
| `text(codec: TokenCodec): String` | The value written by another codec. |
| `focus(at: TokenPosition)` | Puts the caret there and focuses. |
| `clear(): Boolean`, `undo(): Boolean`, `redo(): Boolean`, `canUndo: Boolean`, `canRedo: Boolean` | History and clearing. |
| `focus()` | Focus the editor. |

### Core types

| Type | Members |
|---|---|
| `Token` | `type: String`, `value: String`, `label: String`, `id: String = ""`, `status: TokenStatus? = null`, `data: Any? = null` |
| `TokenInputItem` | `Text(text)`, `Chip(token)` |
| `TokenStatus` | `Pending`, `Unresolved` |
| `TokenDeletion` | `Whole`, `Select`, `Revert` |
| `SubmitShortcut` | `Enter`, `ModEnter` |
| `TokenCopy` | `Codec`, `Label` |
| `TokenInputReason` | `InputChange`, `Paste`, `Drop`, `Cut`, `Undo`, `Redo`, `RemovePress`, `ItemPress`, `Reset`, `Restore`, `Imperative` (the editor emits `InputChange`, `Paste`, `Cut`, `Undo`, `Redo`, `RemovePress`, `Imperative`) |

## Accessibility

The editor exposes `editableText` (the label text) and, when given, the placeholder as its content description; it is focusable unless disabled and is marked disabled when disabled. Each token has a content description
(label plus `getTokenDescription`) and `selected`. The remove button is hidden from assistive technology: keyboard users delete with Backspace/Delete. There is no `textbox` role (Compose has none for a custom editor).

Without `ime`, text arrives from key events. **Soft keyboards and input methods need `ime`**, which is on by default on Android and iOS; `TokenTextRun.composing` is the text still being composed.

### Keyboard

| Key | Effect |
|---|---|
| Typing | Inserts the character at the caret (grouped into one undo step within `historyGroupDelay`). |
| `Backspace` / `Delete` | Delete before/after the caret; next to a token per `tokenDeletion`. With Alt or Ctrl/Cmd: delete a word (stops at tokens). |
| `ArrowLeft` / `ArrowRight` | Move the caret one cell (a token is one cell); with Shift extend the selection. |
| `Home` / `End` | Caret to start / end; with Shift extend the selection. |
| `Enter` | Submit (`Enter` shortcut) or newline (`ModEnter` shortcut). |
| `Shift+Enter` | Newline (`Enter` shortcut). |
| `Ctrl/Cmd+Enter` | Submit (`ModEnter` shortcut). |
| `Ctrl/Cmd+A` | Select everything. |
| `Ctrl/Cmd+C` / `X` / `V` | Copy / cut / paste through the codec (via the platform clipboard). |
| `Ctrl/Cmd+Z`, `Ctrl/Cmd+Shift+Z`, `Ctrl+Y` | Undo, redo, redo. |

## Differences from ui-sdk React

- Input methods need `ime = true` on desktop and web (the default on Android and iOS); there is no browser spell check.
- No `form` attribute; a [Form](/guides/forms) submits the codec text, resets and restores it. No `history` option object (`historyLimit` and `historyGroupDelay` instead), no `debug`.
- A `TriggerMenu` is connected with `editorAdapter` and wraps the token input (ui-sdk puts the menu inside). A chosen item becomes a token (`TriggerDefinition.type`, `"mention"` when unset); a trigger with `insert` writes that text instead, which the codec may read as tokens. The popup is anchored to the editor, not the caret.
- Dropping needs `dropText`, which reads the platform event.
- `copy`, `codec`, `submitShortcut`, `tokenDeletion` keep their meaning; enums are `TokenCopy`, `TokenCodec`, `SubmitShortcut`, `TokenDeletion`. No `textbox`/`aria-multiline` roles.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/token-input
