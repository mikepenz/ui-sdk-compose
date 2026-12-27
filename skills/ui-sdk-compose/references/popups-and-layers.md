# Popups and layers

Everything that opens (Select, Menu, Popover, Dialog, AlertDialog, Drawer, Tooltip, HoverCard, Combobox, Autocomplete, DatePicker, TriggerMenu) is the same
behavior: a popup handle (open state, delays, Escape, outside press, focus return) plus a trigger and content, rendered by `PopupHost` above everything else.

## Rules

1. `PopupHost` once near the root, **below** your theme providers. Create `rememberPopup`, `rememberLayer`, `rememberSwipeActions` and every popup component **below** it:
   they bind to its layer stack at creation. Without a host `PopupContent` falls back to a plain Compose `Popup` with no modality, shared stack or window-blur dismissal. Popups stay open when the window loses focus unless `PopupHost(closeOnWindowBlur = true)`.
2. Popup content sees the `CompositionLocal`s of its call site. `PopupContent(providers = arrayOf(LocalX provides x))` sets more for the content only.
3. State: `open`/`defaultOpen`/`onOpenChange(open, ChangeDetails<PopupReason>)`, `onOpenChangeComplete(open)` after the transition.
   `dismissible = false` plus `onDismissAttempt` refuses Escape, outside press and focus-out (an explicit Close part and the controller still close it).
4. Reasons (`PopupReason`, each has `.id`): `TriggerPress` `trigger-press`, `TriggerHover`, `TriggerFocus`, `EscapeKey` `escape-key`, `OutsidePress`, `TriggerRelease` (menus), `FocusOut`, `WindowBlur`, `ClosePress`,
   `Imperative`, `Back`, `Swipe`, `AnchorHidden`, `Shortcut`, `ParentClose`, `Action`, `ItemPress`, `SubmenuSwitch`, `Unmount`. Nested popups close in order (topmost first).
5. Focus: on close the SDK returns focus to the trigger, or to what was focused right before when code or a shortcut opened it. After an outside press or focus-out focus is left alone on purpose.
   Do not hand-restore focus; override only with `PopupFinalFocus.Trigger/PreviouslyFocused/None/Element(requester)` and `PopupInitialFocus.Auto/Content/None/Element(requester)`.
6. Modal popups (`Dialog`, `AlertDialog`) make the rest of the tree inert; presses on a modal layer are swallowed. `AlertDialog` never closes on outside press, focuses its first Close part, so put Cancel first.
7. Tooltips: wrap related ones in `TooltipProvider` so moving between triggers skips the delay.
8. Several triggers for one popup need distinct `key`s (`popupTrigger(handle, key = "a")`).
9. Do not nest a `clickable`/`focusable` on a `popupTrigger` node; set `focusable = false` only when the element wraps something already focusable.
   For a text field use `popupTrigger(handle, openOnArrowKeys = true, observePress = true)` and `PopupContent(handle, initialFocus = PopupInitialFocus.None)`.

## Build your own popup

```kotlin
@Composable
fun InfoBubble(log: (String) -> Unit) {
    val handle = rememberPopup(popoverPreset, onOpenChange = { open, details -> log("$open:${details.reason.id}") })
    BasicText("Info", Modifier.popupTrigger(handle, key = "info"))
    PopupContent(handle) { BasicText("Details") }
}
```

`popupTrigger` anchors the popup to the node, handles press/Enter/Space and exposes expanded/collapsed semantics. `PopupContent` accepts `side`, `align`, `sideOffset`, `collisionPadding`,
`initialFocus`, `finalFocus`, `backdrop`, `title`. Presets: `popoverPreset`, `dialogPreset`, `tooltipPreset`, `hoverCardPreset`, `menuPreset` (data class, use `.copy(...)`).
Your own layer (a drawer, a palette) that is not a popup: `rememberLayer(active, modal, closeOnBlur, contains, onDismiss)` + `Modifier.layer(layer)`.

## Test it

Keys and focus return, with the reason ids: see the popup test in [testing.md](testing.md). Add an `outside`-tagged box away from the trigger for outside-press tests.
