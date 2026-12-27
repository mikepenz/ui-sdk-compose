---
title: Rating
description: A radio group of stars to score something, with half steps, hover preview and a read-only display.
section: components
group: Forms
order: 30
react: https://ui-sdk.dev/docs/react/components/rating
---

# Rating

Use a Rating to let people score something (1 to 5 stars, or half stars), or to display a score such as an average (read-only). It follows the radio group pattern:
one focus target, arrow keys check the adjacent score. You draw the stars: each `RatingItem` hands you how much of the star the shown score covers (`fill`, 0 to 1).

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.rating.rememberRatingController
import com.mikepenz.uisdk.core.rating.RatingReason
```

## Composition

```text
Rating            Rating(value, onValueChange, max, step, ...) { info -> ... }      slot rating
└── RatingItem    RatingScope.RatingItem(index) { item -> ... }                      slot rating-item (one per star)
```

`Rating` holds the score and handles the keyboard; call `RatingItem(index)` once per star (`0 until info.max`). The root is a `Box`: lay the stars out yourself (a `Row`).

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#rating-basic"
```

`item.fill` is how much of the star the shown score (or the hover preview) covers; `item.filled`, `item.partial`, `item.checked` (the star the score ends in) and
`item.highlighted` (covered by the hover preview) are derived flags. A click or tap scores the star; the stars are not individual tab stops: the whole rating is one
focus target and Left/Right/Up/Down move the score.

### Half steps and deselecting

`step` is the smallest change as a fraction of a star (in `(0, 1]`); `0.5` scores the half of the star that was pressed. With `deselectable`, pressing the checked score (or Space on it) clears the score to `null`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#rating-half-steps"
```

### Read-only

`readOnly` shows any score in `0..max` (an average such as `4.2`) as a single image named by `getValueLabel`. Nothing is focusable or pressable.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#rating-read-only"
```

### Controlled and value label

Pass `value` to control the score. It is `Controlled(score)`, also for `null`. `getValueLabel(score, max)` names the score, and each star, for assistive technology (default `"3 stars"`, `"1 star"`, `"2.5 stars"`).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#rating-controlled"
```

`disabled` makes every star inert and unfocusable (it also follows a surrounding `Field`'s disabled state); `required` is exposed in `RatingState` and blocks a [Form](/guides/forms) without a score.
`previewOnHover` (default `true`) shows the score a mouse or pen pointer would pick as `highlighted`; touch never previews and a tap selects at once. `loop` makes arrow keys wrap.

### Controller

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#rating-controller"
```

`setValue` returns `false` for a score no star can show (off the `step` grid or above `max`), for a disabled/read-only rating, when canceled and when unchanged.

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `rating` | root | `RatingState` in `content`; the root `modifier` |
| `rating-item` | `RatingItem` | `RatingItemState` (`fill`, `filled`, `partial`, `checked`, `highlighted`, `interaction`) |

### RatingState

| Field | Type | Meaning |
|---|---|---|
| `value` | `Controlled<Double?>?` | The score; `null` while unrated. |
| `highlighted` | `Double?` | The hover-previewed score; `null` while none. |
| `max` | `Int` | Number of stars. |
| `disabled`, `readOnly`, `required` | `Boolean` | The flags (`disabled` includes a disabled `Field`). |

### RatingItemState

| Member | Type | Meaning |
|---|---|---|
| `item` | `RatingItemFill` | Core state: `index`, `fill`, `checked`, `highlighted`, `disabled`, `readOnly`, `filled`, `partial`. |
| `interaction` | `InteractionState` | Hover/focus state of the star. |
| `fill`, `checked`, `highlighted`, `filled`, `partial` | | Shortcuts to the same fields of `item`. |

## API Reference

### Rating

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root (slot `rating`). |
| `value` | `Controlled<Double?>?` | `null` | The score; makes the rating controlled. |
| `defaultValue` | `Double?` | `null` | The initial score when uncontrolled. |
| `onValueChange` | `((Double?, ChangeDetails<RatingReason>) -> Unit)?` | `null` | Called before the change is applied; `details.cancel()` keeps the score. |
| `max` | `Int` | `5` | Number of stars (must be at least 1). |
| `step` | `Double` | `1.0` | Smallest change as a fraction of a star, in `(0, 1]`. |
| `deselectable` | `Boolean` | `false` | Pressing the checked score clears it. |
| `disabled` | `Boolean` | `false` | No focus, no change. |
| `readOnly` | `Boolean` | `false` | Display only (an image). |
| `required` | `Boolean` | `false` | Exposed in `RatingState`; blocks a `Form` without a score. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `loop` | `Boolean` | `false` | Arrow keys wrap at the ends. |
| `previewOnHover` | `Boolean` | `true` | Hover previews the score. |
| `getValueLabel` | `(Double, Int) -> String` | `defaultRatingLabel` | Names a score (`value`, `max`): each star, the state description and the read-only image. |
| `controller` | `Controller<RatingApi>?` | `null` | From `rememberRatingController()`. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `content` | `@Composable RatingScope.(RatingState) -> Unit` | required | The stars. |

### RatingScope.RatingItem

| Parameter | Type | Default | Description |
|---|---|---|---|
| `index` | `Int` | required | 0-based star. An index past `max` composes nothing. |
| `modifier` | `Modifier` | `Modifier` | Size the star here (slot `rating-item`). |
| `content` | `@Composable (RatingItemState) -> Unit` | required | Draws the star. |

### RatingApi (`rememberRatingController(): Controller<RatingApi>`)

| Method | Description |
|---|---|
| `value: Double?` | Current score. |
| `setValue(score: Double?, reason = Imperative): Boolean` | Sets the score, reporting `reason`. |
| `focus()` | Focuses the rating. |

### RatingReason (`com.mikepenz.uisdk.core.rating`)

`ItemPress` (pointer press or Space), `ListNavigation` (arrows, Home, End), `Reset`, `Restore` (from a [Form](/guides/forms)) and `Imperative` (controller).

## Accessibility

The root is a radio group (`selectableGroup`) with the current score as its `stateDescription`; each star is `Role.RadioButton` with `selected` (the checked star) and a content description such as `"3 stars"`;
a click action is exposed on every star the pointer could press. A read-only rating clears the semantics of the stars and exposes one `Role.Image` named by `getValueLabel`. Disabled and read-only ratings are not interactive.

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | Moves focus into the rating (one tab stop), next Tab leaves. |
| `ArrowRight` / `ArrowUp` | Check the next score (`step` further). Left/Right swap in RTL. |
| `ArrowLeft` / `ArrowDown` | Check the previous score. |
| `Home` / `End` | Check the first / last score. |
| `Space` | Check the focused score, or clear it when it is checked and `deselectable`. |
| `Enter` | Not handled (left to a surrounding form/shortcut). |

Arrows stop at the ends unless `loop`.

## Differences from ui-sdk React

- The stars are not separate radio buttons with their own focus: the **root** is the single focus target and the keyboard moves the score; each star only carries radio semantics.
- No `form` attribute; a [Form](/guides/forms) receives the score as a `Double`. No `debug`; no `data-*`/`--rating-fill` (read `RatingItemState.fill`).
- `getValueLabel` is `(Double, Int) -> String` (same shape), the controller is `Controller<RatingApi>` (`controller.call { it.setValue(4.0) }`), `max < 1` or `step` outside `(0, 1]` throws.
- Hover preview is for mouse/pen pointers only; touch selects on tap (as in React).

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/rating
