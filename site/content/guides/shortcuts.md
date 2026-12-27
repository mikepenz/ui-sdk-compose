---
title: Shortcuts and input hints
description: App-wide keyboard shortcuts with scopes and popup precedence, shortcut labels for the platform, and the keyboard a text field should ask for.
section: guides
order: 5
---
`Modifier.shortcut` (see [Keyboard and focus](/guides/keyboard-and-focus)) runs while focus is inside one element. For shortcuts that work anywhere in the app, like ui-sdk's `registerShortcut`, put a `ShortcutHost` at the root, **around** `PopupHost`, and declare shortcuts where the feature lives:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-shortcuts"
```

A shortcut exists for as long as the call is composed. Declare shortcuts inside `PopupHost`: one declared above it can't tell that a modal popup is open.

## What runs when

| Rule | How |
|---|---|
| Two shortcuts share keys | The one in the topmost layer wins, then the one declared last. |
| A modal popup is open | Page shortcuts pause; those declared inside the popup's content keep working. `persistent = true` runs over everything. |
| A popup's own keys | Declare them in its content, or wrap them in `ShortcutLayer(modal) { }` to give them a level of their own. |
| Focus is in a text field | Only keys with Ctrl, Meta or Alt run, and only if the field didn't use them. `allowInInput = ShortcutInput.Always` also takes plain keys, `Never` keeps the shortcut quiet. |
| A key is held down | Runs once, unless `repeat = true`. |
| A shortcut belongs to an area | Give it a `scope` and put `Modifier.shortcutScope(name)` on the area: it runs while focus is inside. |
| It only applies sometimes | `condition = { ... }` is checked on every press; while `false` the keys pass on. |

The host hears the keys nothing below it used, so a control's own keys keep working. It takes focus when nothing inside it has it, which lets shortcuts work before the first click; pass `captureKeys = false` if something else owns that. Mark a custom editor that is not a text field with `Modifier.shortcutInput()`.

`mod` is Meta when `LocalIsApple` is true, else Ctrl. `rememberShortcutHint(keys)` gives the label (`⌘K` or `Ctrl+K`) and the `aria-keyshortcuts` value, and `LocalShortcutRegistry.current?.list()` returns what can run now with its descriptions, for a help screen.

## Alt chords

Where Alt composes characters (Option on macOS, iOS and browsers on them; the left Alt of an Android key map), a chord names the key and not the character: Option+A is `a`, not `å`, so `"alt+a"` matches and a recorded chord reads `⌥A`. Elsewhere Alt composes nothing and AltGr types what it types, so the character stays. An Option shortcut takes the key from a focused field too (Option+L is `@` on a German Mac): pick `mod` for shortcuts that must not get in the way of typing.

| Platform | How the letter or digit is named |
|---|---|
| Desktop JVM | By AWT's key code, which follows the layout: the German `z` is `z`, the French `a` is `a`. On macOS the dead-key combinations (Option+E, I, N, U on a US keyboard) arrive as dead keys and match no letter. |
| Android | By the layout's own unmodified character. |
| Web | By the DOM `keyCode` of the press, which follows the layout. |
| iOS | **By the key's position on a US keyboard**: Compose does not report what the layout types without Option, so on a German iPad keyboard Option+Z is named `y`. Chords without Option use the typed character as before. |

A key the layout puts no letter or digit on keeps its composed character (Option+, stays `≤`), except on Android.

## Keys typed before a field is there

Between the key that opens a search popup and the moment its field has focus, typed keys are lost. `rememberEarlyKeys(text, onEnter)` (`compose.keys`) keeps them: `arm()` it where you open the popup, give it the key events that reach you meanwhile with `offer(event)`, and put `Modifier.earlyKeysTarget(keys)` on the field.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-early-keys"
```

The capture swallows what it keeps, so it ends by itself: when the field takes focus or leaves, on Escape, Tab or Enter, and when the window loses focus. On the web it also reads keys from the page while nothing in the canvas has focus. IME composition needs the real field.

## Recording a shortcut

For a "change shortcut" setting, `rememberChordRecorder(onRecord, onCancel = ...)` (`compose.keys`) hears the next chord. Apply `Modifier.chordRecorder(recorder)` before the element's own `press` or `focusable` and call `start()`:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-chord-recorder"
```

While `recording`, the element keeps the keys: Shift, Ctrl, Alt and Meta alone are ignored, Escape and losing focus cancel. A `Modifier.shortcut` on an ancestor runs on the way down and still hears its keys.

### Keys without what Shift composed

A chord is named by the typed character, so Cmd+Shift+1 on a US keyboard is recorded as `!`. Where shortcuts are registered by key, such as system-wide ones, pass `rememberChordRecorder(onRecord, unshiftedKey = true)`, or call `event.toKeyChord(unshiftedKey = true)`: the chord is then `1` with `shift`, and Shift+A is `a`. Chords without Shift do not change.

| Platform | Digit keys with Shift | Letters with Shift | Punctuation with Shift |
|---|---|---|---|
| Desktop JVM | The digit, also on a French keyboard, where the key types `&` without Shift. | The typed letter, lower-cased. | What Shift typed: `<` for Shift+`,` on a US keyboard. |
| Android | The layout's ASCII character without Shift: French gives `&`, but its `é` key gives the `2` that Shift types. | The layout's letter. | The layout's character without Shift: `,`. |
| Web | By the DOM `keyCode` of the press. | By the DOM `keyCode` of the press. | What Shift typed. |
| iOS | The digit. | The typed letter, lower-cased. | What Shift typed. |

Numpad digits are digits. The numpad keys follow what the system reports: on a French Mac Shift turns the decimal `,` into `.`, which stays `.`. Physical key positions are not read.

`Modifier.shortcut`, `rememberShortcut` and `matchesShortcut(event.toKeyChord(), ...)` compare the typed character, so on a US keyboard `"mod+shift+1"` does not fire in them. To match a recorded chord yourself, convert the event with `unshiftedKey = true` as well.

## Input hints

`InputHintKind` names what a field is for, like ui-sdk's `inputHints`. It picks the keyboard type, capitalization, autocorrect, the Enter key and what autofill may offer:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-input-history"
```

`kind.keyboardOptions(enter)` goes to the text field's `keyboardOptions` and `Modifier.inputHints(kind)` sets the autofill content type. The field above also uses `inputHistory`, ui-sdk's `createInputHistory`: ArrowUp brings back earlier messages and ArrowDown returns to what was being typed.
