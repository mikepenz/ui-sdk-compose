# API cheatsheet

Most-used signatures, checked against the sources (parameters trimmed to the ones you use; `...` = more, see [api-index.md](api-index.md) for every name and part).
Packages: `com.mikepenz.uisdk.core.<area>`, `.compose.<area>`, `.components.<name>`.

## Where to import from

| Symbols | Package (`com.mikepenz.uisdk.` + ...) |
|---|---|
| A component and its parts' state types (`Switch`, `SwitchReason`, `SwitchApi`, `rememberSwitchController`) | `components.<lowercase name>` (`components.switch`, `components.select`, `components.alertdialog`) |
| `rememberOverlayController` | `components.overlay` |
| `uiSlot`, `UiSlotKey`, `UiPartScope`, `PartRender`, `TextPartRender`, `detachedLocals`, `takesOfferedName`, `uiGroup` | `components.common` |
| `PrimitiveBuilder`, `UiPrimitive`, `uiPart`, `uiPartDeclared`, `PartFocus`, `PartPress`, `PartKeys`, `PartReading`, `PartValue`, `partRoving` | `components.primitive` |
| `fieldDisabled`, `fieldInvalid`, `fieldControl`, `fieldGroupControl`, `ClaimField`, `fieldLabelText` | `components.field` |
| `rememberRovingRegistry`, `rovingRegistry`, `rovingRegistryItem` | `components.roving` |
| `checkPattern`, `UiPattern`, `checkDirection`, `announcements`, `onSlot` (module `ui-sdk-testing`) | `testing` |
| `AgentAction`, `AgentActionSpec`, `AgentArg`, `agentActions` | `compose.semantics` |
| `ChangeDetails`, `ChangeSource`, `Controller` | `core.change` |
| `ListOption`, `ListGroup`, `ListSeparator`, `ListEntry` | `core.list` |
| `InteractionState` | `core.interaction` |
| `CheckedState` | `core.number` |
| `RovingOrientation` | `core.focus` |
| `PopupReason`, `popoverPreset`, `dialogPreset`, ... | `core.popup` |
| `rememberControllable`, `ControllableState`, `rememberController`, `AttachEffect` | `compose.change` |
| `rememberRovingFocus`, `rovingFocusGroup`, `rovingFocusItem`, `RovingFocusHandle` | `compose.focus` |
| `rememberInteractionState`, `interactionTracking`, `InputModalityProvider` | `compose.interaction` |
| `PopupHost`, `rememberLayer`, `layer` | `compose.layer` |
| `rememberPopup`, `popupTrigger`, `PopupContent`, `PopupFinalFocus` | `compose.popup` |
| `ProvideIsApple`, `isApplePlatform`, `shortcut`, `rememberAnnouncer`, `LocalAnnouncer` | `compose.platform` |
| `uiRole`, `UiRole`, `agentLabel`, `agentHidden`, `agentSecret`, `agentConfirm`, `agentPart`, `AgentScope` | `compose.semantics` |
| `Form`, `rememberForm`, `FormData`, `FormControlEffect` | `components.form` |
| `ObserveChanges`, `ChangeScope` | `compose.change` |
| `HistoryRecorder` | `core.history` |
| `ShortcutHost`, `rememberShortcut`, `rememberShortcutHint`, `ShortcutLayer` | `compose.platform` |
| `UiAgentRoot`, `rememberUiAgent`, `AgentPolicy`, `UiAgentConnection` (module `ui-sdk-agent`) | `agent` |
| `AgentEndpoint` | `agent.protocol` |
| `isKeyDown`, `typedCodePoint`, `toChangeSource` | `compose.keys` |
| `rememberOptionList`, `rememberSelection`, `rememberTypeahead` | `compose.list`, `compose.selection`, `compose.typeahead` |

## Value ownership (core.change, compose.change)

| Symbol | Shape |
|---|---|
| `ChangeDetails<R>` | `reason: R`, `source: ChangeSource`, `canceled`, `cancel()` |
| `ChangeSource` | `Mouse, Touch, Pen, Keyboard, Virtual, Programmatic, Agent` |
| `rememberControllable(value, defaultValue, onChange, sourceResolver, controlled = value != null)` | `ControllableState<T, R>`: `.value`, `.isControlled`, `.change(new, reason, source?): Boolean` (`false` when unchanged or canceled), `.request(...)`: `ChangeResult`, `.set(v)` |
| `rememberController<T>()` / `Controller<T>` | pass as `controller =`; `controller.call { api -> ... }: V?` (`null` until attached); inside a component `controller?.AttachEffect(api)` |
| `rememberChange`, `rememberCommit` | change/commit reporters bound to a state |

Callbacks: `onXChange: (value, ChangeDetails<XReason>) -> Unit`, `onXCommit: (value, CommitDetails<R>) -> Unit` (once when a drag/entry ends).

## Roots (`modifier` is the first parameter, except `Select` (`items` first), `Button` (`onClick` first), `Menu` (no modifier); `content` is last)

| Root | Value / state parameters | Parts scope |
|---|---|---|
| `Switch` | `checked: Boolean?`, `defaultChecked`, `onCheckedChange(Boolean, ChangeDetails<SwitchReason>)`, `disabled, readOnly, required, invalid`, `controller: Controller<SwitchApi>` | `SwitchThumb` |
| `Checkbox` | `checked: CheckedState?` (`Unchecked, Checked, Indeterminate`), `defaultChecked`, `onCheckedChange`, `value: Any?`, `parent` | `CheckboxIndicator` |
| `RadioGroup<T>` | `value: Controlled<T?>?`, `defaultValue`, `onValueChange(T?, ...)` | `Radio` > `RadioIndicator` |
| `Select<K>` / `MultiSelect<K>` | `items: List<ListEntry<K>>` first, `value: Controlled<K?>?` (multi: `Set<K>?`), `defaultValue`, `onValueChange(K?, ...)`, `open`, `onOpenChange`, `itemToLabel`, `disabled` | `SelectTrigger`, `SelectValue`, `SelectContent` > `SelectList`, `SelectItem`, `SelectItemText`, `SelectEmpty` |
| `Combobox<K>` / `MultiCombobox<K>` | `items` first (or `options: AsyncOptions<K>`), `value: Controlled<K?>?` (multi: `Set<K>?`), `onValueChange`, `query`, `onQueryChange(String, ...)`, `filter`, `autoHighlight`, `allowCustomValue` (single only), `onLoadMore`, `name` | `ComboboxInput`, `ComboboxTrigger`, `ComboboxContent` > `ComboboxList`, `ComboboxItem`, `ComboboxItemText`, `ComboboxEmpty` |
| `DatePicker` / `DateRangePicker` | `value: Controlled<IsoDate?>?` (`Controlled<DateRange?>?`), `defaultValue`, `onValueChange`, `open`, `month`, `onMonthChange`, `min`, `max`, `unavailable`, `locale`, `today`, `name` | `DatePickerTrigger`, `DatePickerContent`, `DatePickerInput`; `CalendarMonth` draws the grid |
| `Form` | `state: FormHandle = rememberForm()`, `onSubmit(FormData)`, `onInvalid(List<String>)`, `onReset` | `Field`s and any control with `name` |
| `UiSdkRoot` | `isApple`, `shortcuts`, `layers`, `captureKeys`, `suppressed`, `closeOnWindowBlur`, `overlayHost`, `toastRegion` | the app |
| `Tabs<T>` | `value: Controlled<T?>?`, `defaultValue`, `onValueChange(T?, ...)`, `orientation`, `activation` | `TabsList` > `TabsTab(value)`; `TabsPanel(value, keepMounted)` |
| `Slider` | `value: Double?`, `defaultValue`, `onValueChange(Double, ...)`, `onValueCommit`, `min, max, step` | see index |
| `Input` | `value: String?`, `defaultValue`, `onValueChange(String, ...)`, `onSubmit`, `decorationBox` | none (single part) |
| `Field` | `name`, `disabled`, `invalid: Boolean?`, `validate: (FieldValue) -> String?` | `FieldLabel(text)`, `FieldControl`, `FieldDescription(text)`, `FieldError(match, message)`; all draw their text |
| `Button` | `onClick: (suspend (ButtonPress) -> Unit)?` first, `disabled`, `focusableWhenDisabled` | content gets `ButtonState(disabled, pending, error, interaction)` |
| `Dialog`, `AlertDialog`, `Popover`, `Tooltip` | `open`, `defaultOpen`, `onOpenChange(Boolean, ChangeDetails<PopupReason>)`, `dismissible`, `controller: Controller<OverlayApi>` | where present: `XTrigger`, `XContent`, `XClose`, `XTitle`, `XDescription`, `XBackdrop` (`Tooltip` has `TooltipTrigger`/`TooltipContent` and `text`, `delay`) |
| `Menu` | `onAction(String, MenuActionDetails)`, `onCheckedChange`, `onValueChange`, `open`, `loop` | `MenuTrigger`, `MenuContent` > `MenuItem(value, label)`, `MenuCheckboxItem`, `MenuRadioGroup`, `MenuSeparator` |
| `ToastRegion(toaster = shared)` | content `(ToastItem, ToastRegionState)`; `toast(title, description)` on the shared `toaster`, or `Toaster()`; `toaster.show/success/info/error(title, description)` | `Toast(item)` > `ToastTitle`, `ToastDescription`, `ToastAction`, `ToastClose` |

Items: `ListOption(value, label = value.toString(), keywords, disabled, agentHidden, agentSecret, agentConfirm)`, `ListGroup(label, items, agentHidden, agentSecret, agentConfirm)`, `ListSeparator`. Overlay controller: `rememberOverlayController()`;
`suspend confirm(ConfirmOptions(...)): Boolean` needs one `OverlayHost { options -> parts }` inside `PopupHost`;
`confirm(ConfirmOptions(title, description, confirmLabel))` asks from any coroutine. Per-component controllers: `rememberSwitchController()`, `rememberSelectController<K>()`, ...

## Behaviors (compose.*)

| Binding | Shape |
|---|---|
| Roving focus | `rememberRovingFocus(keys, orientation, loop, rtl, disabled, focusable, remember, preferred, move, onMove, initial, reveal): RovingFocusHandle<K>`; `Modifier.rovingFocusGroup(c)`, `Modifier.rovingFocusItem(c, key)`. `RovingMove(key, from, shift)`. `RovingOrientation.Horizontal/Vertical/Both` |
| Popup | `rememberPopup(preset, open, defaultOpen, onOpenChange, onOpenChangeComplete, modal, openOnHover, delay, closeDelay, dismissible, onDismissAttempt, presentation, disabled, role, animated, group): PopupHandle`; `Modifier.popupTrigger(handle, key = "trigger", payload, disabled, focusable, openOnLongPress, openOnArrowKeys, observePress)`; `PopupContent(handle, modifier, anchor, side, align, sideOffset, alignOffset, collisionPadding, initialFocus, finalFocus, title, backdrop, providers) { handle -> }` |
| Host | `PopupHost(modifier, host, contentPassesThrough, suppressed, content)` (`suppressed` hides every layer but keeps its state, for app lock; `LayerHost.suppressed`), `rememberLayerHost()`, `rememberLayer(active, modal, closeOnBlur, contains, onDismiss)` + `Modifier.layer(layer)` |
| Interaction | `rememberInteractionState(interactionSource, disabled, selected, isTextInput): InteractionHandle` (`.value: InteractionState`); `Modifier.interactionTracking(state, isTextInput, focusable)` |
| Option list | `rememberOptionList(items, query, filter, loop, focus, typeahead, selection, ..., highlighted, onHighlightedChange, listState)`; `LazyListScope.optionListItems(list)`; `Modifier.optionList / optionListKeyboard / optionListItem`; `list.isSelected(key)`; `OptionListSemantics.Highlighted` |
| Selection | `rememberSelection(keys, multiple, selectable, value, defaultValue, onValueChange)`; `Modifier.selectableItem(state, key, disabled, onPress)`, `Modifier.selectionKeys(state, focused)` |
| Typeahead | `rememberTypeahead(delay, clock)`; `Modifier.typeaheadTarget(state, labels, currentIndex, isDisabled, disabled, onMatch)` |
| Semantics | `Modifier.uiRole(role: UiRole, selected, checked, mixed, expanded, disabled, label, stateDescription, index, count, level, valueNow, valueRange, steps, ...)`; `UiRole`: `Listbox, Option, TabList, Tab, TabPanel, Menu, MenuItem, Tree, TreeItem, Slider, Switch, Checkbox, Radio, RadioGroup, Dialog, Alert, Status, Button, Spinner, Group, Toolbar, Menubar, Combobox, AlertDialog` |
| Screen reader words | `LocalScreenReaderStrings provides ScreenReaderStrings(...)` translates what the SDK itself says (state text, part names, date field errors, a calendar day's date with `calendarDay`); `label`, `title`, `announcement`, `message` parameters are set on their parts |
| Press on a day | `CalendarDay(date, onPress = { source -> })` hears every press, also on the selected day, which `onValueChange` does not report |
| Shortcuts | `Modifier.shortcut(spec, disabled) { }`, e.g. `"mod+k"` (`mod` = Meta if `LocalIsApple` else Ctrl) |
| Menu shortcuts | `shortcut` on the item (`MenuData` or `MenuItem`) runs while the menu is open; for the closed menu add `Modifier.shortcuts(*data.shortcutBindings(onAction).toTypedArray())` to a focused ancestor |
| Announce | `rememberAnnouncer`, `AnnouncerHost(announcer) { }`, `LocalAnnouncer.current?.announce(text)` |
| Keys | `KeyEvent.isKeyDown`, `.typedCodePoint`, `.toChangeSource()`, `.isPrimaryModifier(isApple)` (`compose.keys`) |
| Parts | `Modifier.uiSlot(name)`, `@UiPartScope`, `UiSlotKey`, `hasSlot` = `SemanticsMatcher.expectValue(UiSlotKey, name)` (`components.common`) |
| App shortcuts | `ShortcutHost { }` around `PopupHost`; `rememberShortcut(keys, description, scope, ...) { }`; `Modifier.shortcutScope(name)`, `shortcutInput()` |
| Forms | `Form(modifier, state, onSubmit: (FormData) -> Unit, onInvalid: (List<String>) -> Unit, onReset) { }`; `FormHandle.submit(validate)`, `reset()`, `data()`, `restore(map)` |
| Press | `Modifier.press(disabled, focusable, role, keys) { source -> }` (`compose.interaction`; `keys = PressKeys.SpaceOnly` for a checkbox or switch) |
| Platform | `ProvideIsApple(isApple) { }`, `isApplePlatform(name)`, `InputModalityProvider { }` |

## Own elements and own components

| Task | Shape |
|---|---|
| Your element for a part | `render = { modifier, state, content -> ... }` (`PartRender<S>`); text fields `{ modifier, field -> BasicTextField(state = field.state, ...) }` (`TextPartRender`) |
| A part of your own in a shipped component | `@Composable fun SelectScope<K>.MyPart() { api.setValue(...) }`; every part scope has `api` |
| Define | `PrimitiveBuilder(name, secret)`, `part(name, role, focus, press, keys, reads, repeated, labelRequired, agent, agentKind, actions)`, `build()` |
| Use | `UiPrimitive(definition) { Modifier.uiPart(part, key, disabled, label, selected, checked, expanded, highlighted, value, keys, roving, interaction, onKey, onPress, onStep, actions) }` |
| Behavior-driven element | `Modifier.uiPartDeclared(part, key, label, pressCount, actions)` |
| Check | `checkPattern(onSlot("name"), definition)` |

Everything else (grid focus, tree, reorder, transfer, move, resize, spans, area, hold, repeat, swipe, viewport, virtualizer, inline edit, panel/enter-exit): `docs/API-INDEX.md` section 2.
