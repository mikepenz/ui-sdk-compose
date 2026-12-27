# Styling

The SDK draws nothing and decides no look: no colors, no `dp` for appearance, no shapes, no ripples. You style by (a) the `modifier` you pass to each part and
(b) the immutable **part state** object each part hands to its `content`. Defaults in the SDK are structural only (`PopupContent(sideOffset = 4.dp, collisionPadding = 8.dp)`).

## Hooks

| Hook | What it is | Use it for |
|---|---|---|
| `Modifier.uiSlot("select-trigger")` | A semantics key (`UiSlotKey`) on every part: root `name`, parts `name-part` (overlay and popup roots are no element, so they have none) | Design systems, tests (`hasSlot`), tooling. Not for drawing |
| Part state object | `SwitchState(checked, disabled, readOnly, required, invalid, interaction)`, `TabsTabState(selected, disabled, orientation, direction, interaction)`, `SelectTriggerState(open, disabled, readOnly, required, placeholder, interaction)`, `OptionState(selected, highlighted, disabled)`, `ListPopupState(open, side, align, anchorWidth, anchorHeight, availableWidth, availableHeight, startingStyle, endingStyle)` | Everything ui-sdk exposes as `data-*` attributes and CSS variables |
| `InteractionState` | `hovered, pressed, focused, focusVisible, selected, disabled, dragging` (+ `pressOffset` for ripples) | Hover/press/focus looks |
| `modifier` | Per part | Size, shape, background, padding, border |
| `render` | Parts that emit an element: `render = { modifier, state, content -> MySurface(modifier) { content() } }` | Your design system's own element as the part ([create-component.md](create-component.md) section 2) |

Exact state classes and slot names per component: `docs/API-INDEX.md`.

Rules:

- Draw the focus ring from `focusVisible` (keyboard-originated), never from `focused`. `focusVisible` is only right below `InputModalityProvider`. Touch never sets `hovered`.
- Give every part a size or content that has one; a part with an empty `Box` and no `size` cannot be hit by tests or pointers.
- Open/close presence is exposed as flags (`startingStyle`, `endingStyle` on popup states, `PanelHandle`, `EnterExitHandle`); you animate, the SDK keeps the element mounted
  (`rememberPopup(animated = true)` + `completeTransition()`) until you finish.
- Popup content sees the `CompositionLocal`s of its call site, so a theme provided around a popup applies inside it too.

## Design-layer pattern

Keep looks in your design layer as plain functions of state, then read them in `content`. The SDK never learns about them.

```kotlin
fun pillTrackColor(checked: Boolean, interaction: InteractionState): Color = when {
    interaction.disabled -> Color(0xFFDDDDDD)
    interaction.pressed -> if (checked) Color(0xFF1E40AF) else Color(0xFF6B7280)
    interaction.hovered -> if (checked) Color(0xFF2563EB) else Color(0xFF9CA3AF)
    else -> if (checked) Color(0xFF3B82F6) else Color(0xFFD1D5DB)
}

@Composable
fun PillSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Switch(modifier, checked = checked, onCheckedChange = { value, _ -> onCheckedChange(value) }) { state ->
        val shape = RoundedCornerShape(11.dp)
        Box(
            Modifier
                .size(40.dp, 22.dp)
                .background(pillTrackColor(state.checked, state.interaction), shape)
                .then(if (state.interaction.focusVisible) Modifier.border(2.dp, Color(0xFF111827), shape) else Modifier),
        ) {
            SwitchThumb(Modifier.offset(x = if (state.checked) 20.dp else 2.dp, y = 2.dp)) {
                Box(Modifier.size(18.dp).background(Color.White, CircleShape))
            }
        }
    }
}
```

`pillTrackColor` is a pure function `(checked, InteractionState) -> Color`: unit-testable without UI. `Switch` keeps its behavior (Space, label press, `Field` wiring); you own pixels.
To restyle a whole library, write your own `Switch` that calls the SDK `Switch(...)` with the same parameters and supplies the visuals in `content` and `modifier`
(see `sample/src/commonMain/kotlin/com/mikepenz/uisdk/sample/design/` for a complete pseudo design system: tokens, an `InteractionSpec`, wrappers for each component).

## Verify what is painted

Assert the pixels the user sees, not the color you set:

```kotlin
@Test
fun styledSwitchPaintsFromPartState() = runComposeUiTest {
    var checked by mutableStateOf(false)
    setContent { UiRoot { PillSwitch(checked, { checked = it }, Modifier.testTag("styled")) } }
    waitForIdle()
    fun pixel(x: Int, y: Int) = onNodeWithTag("styled", useUnmergedTree = true).captureToImage().toPixelMap()[x, y]
    assertEquals(pillTrackColor(false, InteractionState()), pixel(30, 11), "idle, unchecked")
    slot("switch").requestFocus()
    assertEquals(pillTrackColor(false, InteractionState()), pixel(1, 11), "programmatic focus is not focus-visible: no ring")
    press(Key.Spacebar)
    assertEquals(true, checked)
    assertEquals(Color(0xFF111827), pixel(1, 11), "after a key press the focus is visible: ring")
    assertEquals(pillTrackColor(true, InteractionState()), pixel(10, 11), "checked track")
}

```

`captureToImage().toPixelMap()` gives real pixels on JVM. Note the middle step: `requestFocus()` is programmatic and does not make focus visible; a key press does.
For contrast, measure each painted foreground/background pair in every state (hover, focus, selected, disabled, invalid) and theme; the SDK picks no colors, so the check is yours.
