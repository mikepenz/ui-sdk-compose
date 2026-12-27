# Build an interface from components

Prefer an existing component. Only if none fits, build that one piece with [create-component.md](create-component.md); never hand-roll focus,
typeahead, selection or popup dismissal. Look each chosen component up in `docs/API-INDEX.md` (parts, parameters, slots, reasons) before writing it.

## 1. Which component for which need

| Need | Use | Notes |
|---|---|---|
| Pick one/many from a list in a popup | `Select` | items as data, `MultiSelect` for several, optional `SelectInput` search |
| Filter as you type, value is an option | `Combobox` | `MultiCombobox` for several, with chips; `allowCustomValue` |
| Suggest values, value is free text | `Autocomplete` | `inlineComplete`, `onSubmit` |
| Command palette | `Command` | `items = listOf(CommandAction(...), CommandGroup(...))` |
| `@mention` or `/command` menu in an editor | `TriggerMenu` | caret anchored |
| Visible list of options, no popup | `LazyColumn` + `rememberOptionList` | groups, single/multi via `rememberSelection` |
| One of N | `RadioGroup`, `SegmentedControl`, `ToggleGroup` | one tab stop, arrows move |
| On/off | `Switch` (Space only), `Checkbox`/`CheckboxGroup`, `Toggle` | Enter never toggles a switch or checkbox |
| Switch views | `Tabs` | `activation = Automatic/Manual`, `TabsPanel(keepMounted)` |
| Expand and collapse | `Accordion`, `Collapsible`, `Tree`, `Waterfall` | |
| Steps, history, paging | `Stepper`, `Timeline`, `Pagination`, `Carousel` | |
| Text entry | `Input` (multiline too), `PasswordInput`, `NumberInput`, `OtpInput`, `TokenInput`, `FileInput`, `DateInput`, `TimeInput` | wrap in `Field` for label, description, error |
| Numeric, continuous | `Slider`, `Rating`, `Meter`, `Progress` | |
| Date, color | `Calendar`, `DatePicker`, `ColorPicker` | `today` is the clock's date; pass it in tests |
| Modal task, confirmation, side sheet | `Dialog`, `AlertDialog` (+ `confirm()` with one `OverlayHost`), `Drawer` | below `PopupHost` |
| Anchored overlays | `Popover`, `Tooltip` (+ `TooltipProvider`), `HoverCard` | below `PopupHost` |
| Action menus | `Menu`, `Menubar`, `NavigationMenu`, `Toolbar` | `Toolbar` = one tab stop for mixed controls |
| Notifications | `ToastRegion()` + `toast()` | announced through the live region |
| Layout helpers | `Resizable`, `Separator`, `Avatar`, `ImageCropper` | |
| Wiring | `Field`/`FieldSet`/`FieldGroup`, `Label`, `Button`, `Preferences` | `Button.onClick` is `suspend` and tracks `pending` |

All live in `com.mikepenz.uisdk.components.<name>` (lowercase component name, e.g. `components.select`). Part members (`SelectTrigger`,
`TabsList`) come from the root's content scope, not from imports.

## 2. Put the parts together

- A root takes `modifier` and state parameters; its `content` lambda has a part scope as receiver, whose members are the parts. Overlay and popup
  roots (`Dialog`, `AlertDialog`, `Drawer`, `Popover`, `Tooltip`, `HoverCard`, `Menu`, `Select`, `Combobox`, `Autocomplete`, `TriggerMenu`,
  `DatePicker`) take no `modifier`: they add no layout node, so the trigger or input sits directly in your layout. Nest parts as the
  component's `### name` entry in `docs/API-INDEX.md` lists them (`Select` > `SelectTrigger`, `SelectContent` > `SelectList` > `SelectItem`).
- A part takes `modifier` and a `content` lambda that receives its state object. It draws nothing and has no size: give it one
  (`Modifier.size(...)`) or let its content (text) provide it.
- Data-driven lists: pass `items = listOf(ListOption(value, label, disabled = ...), ListGroup(...), ListSeparator)` and render each option inside the
  list part (`SelectList { option -> SelectItem(option.value) { ... } }`).
- Reach in from outside with a controller: `val c = rememberSwitchController()`, pass `controller = c`, then `c.call { api -> api.setChecked(false) }`
  (returns `null` until attached, never throws; write methods return `false` when refused).
- Style with [styling.md](styling.md); anything that opens: [popups-and-layers.md](popups-and-layers.md).

## 3. State

Default first (`defaultChecked`, `defaultValue`, `defaultOpen`); control only when the app needs the value:

| | uncontrolled | controlled |
|---|---|---|
| value | `defaultValue = x` | `value = x, onValueChange = { v, details -> x = v }` |
| open (popups) | `defaultOpen = true` | `open = x, onOpenChange = { o, details -> x = o }` |

`onXChange` runs first and may `details.cancel()` (uncontrolled only). Controlled UI changes only when you echo the value. `details.reason`
and `details.source` say why and how. `Select` and `Combobox` take `K?`, their `Multi` twins `Set<K>`.
Typed fields take an owner's silence for a refusal after `LocalOwnerAnswerTimeout` (500 ms): for a value that comes back through a
flow or a network, provide a longer one or `Duration.INFINITE` around the form and refuse with `details.cancel()`.

Which reason you get (verified): `Select` Enter/click on an item -> `SelectReason.ItemPress`; typing on the closed trigger -> `ListNavigation`; arrows in the open list only move the highlight and report nothing;
`Switch` Space/click -> `SwitchReason.Press`; popups -> `PopupReason` (`trigger-press`, `escape-key`, ...).

## 4. Forms

- One control per `Field`. `FieldLabel(text = "...")` names it (the `text` is the accessible name; pressing the label focuses or toggles the control).
  `FieldDescription(text = ...)` joins the description. Label, title and description parts draw their `text` themselves; pass `content` only to style it.
- `Field(validate = { value -> errorOrNull })` with `FieldError()` shows the error and keeps a `Form` from submitting; `FieldError(message = ...)` shows when the field is invalid (`Field(invalid = true)`) or `match = true`.
- `Field` stacks its children in a `Column`; pass `render` for another layout.
- Controls inside a `Field` (`Input`, `Switch`, `Checkbox`, `Select`, `Slider`...) wire themselves to it; for a custom control use `FieldControl { controlModifier, state -> ... }` and apply `controlModifier`.
- `FieldSet(disabled = true)` disables every field inside.
- Submit, reset and required values: wrap the fields in `Form` (`components.form`) and give each a `name`; see [forms-and-app-wide.md](forms-and-app-wide.md).
  The DOM-only parts of `<form>` (action, native validation) do not exist.

## 5. Recipes (each compiled and driven by real input)

### Settings form: Field + Select + Switch + confirm dialog

```kotlin
@Composable
fun SettingsForm(onDeleteAccount: () -> Unit) {
    var density by remember { mutableStateOf("comfortable") }
    var notifications by remember { mutableStateOf(true) }
    val densities = listOf(ListOption("compact", "Compact"), ListOption("comfortable", "Comfortable"))
    Column(Modifier.width(240.dp)) {
        Field {
            Column {
                FieldLabel(text = "Density")
                Select(
                    items = densities,
                    value = Controlled(density),
                    onValueChange = { key, _ -> key?.let { density = it } },
                ) {
                    SelectTrigger(Modifier.size(160.dp, 32.dp)) { SelectValue() }
                    SelectContent {
                        SelectList { option ->
                            SelectItem(option.value, Modifier.size(160.dp, 28.dp)) { SelectItemText() }
                        }
                    }
                }
            }
        }
        Field {
            Row {
                FieldLabel(text = "Notifications")
                Switch(checked = notifications, onCheckedChange = { on, _ -> notifications = on }) {
                    SwitchThumb { state -> Box(Modifier.size(if (state.checked) 24.dp else 12.dp, 12.dp)) }
                }
            }
        }
        AlertDialog {
            AlertDialogTrigger { BasicText("Delete account") }
            AlertDialogBackdrop(Modifier.fillMaxSize())
            AlertDialogContent {
                Column {
                    AlertDialogTitle(text = "Delete account?")
                    AlertDialogDescription(text = "This cannot be undone.")
                    AlertDialogClose { BasicText("Cancel") }
                    AlertDialogClose(value = CONFIRM_VALUE, onAction = { onDeleteAccount() }) { BasicText("Delete") }
                }
            }
        }
    }
}
```

Keyboard: the trigger opens with Enter/Space/ArrowDown, arrows move the highlight, Enter chooses and closes, focus returns to the trigger. Space toggles the
switch, Enter does not. The alert dialog opens on Enter, focuses the first `AlertDialogClose` (Cancel), closes on Escape without running anything;
the `Delete` close runs its suspend `action`, then closes. Code-driven questions: `val c = rememberOverlayController()`, `AlertDialog(controller = c)`,
one `OverlayHost { options -> parts }`, then `if (confirm(ConfirmOptions("Delete?", destructive = true))) ...` in a coroutine (true only for the `CONFIRM_VALUE` close).

### Row menu from data

```kotlin
@Composable
fun RowMenu(actions: List<Pair<String, String>>, onAction: (String) -> Unit) {
    Menu(onAction = { value, _ -> onAction(value) }) {
        MenuTrigger { BasicText("Actions") }
        MenuContent {
            actions.forEach { (value, label) ->
                MenuItem(value, label = label) { BasicText(label) }
            }
        }
    }
}
```

`onAction` receives the item `value`. Arrow keys move, Home/End jump, typing finds an item, Escape closes, an item press closes and returns focus to the trigger.
Checkbox and radio items: `MenuCheckboxItem`, `MenuRadioGroup`/`MenuRadioItem` with `onCheckedChange`/`onValueChange`; submenus: `MenuSub`.
`onAction` and `onSelect` may suspend (the item is pending, the menu closes when they return, an exception keeps it open). A press outside only closes the menu
(`modal = false` lets it through). `Menu(items = listOf(MenuData.Item(...)))` with `MenuContent()` describes it as data, which agents can use while it is closed.

### Tabs

```kotlin
@Composable
fun AccountTabs() {
    Tabs(defaultValue = "profile") {
        TabsList {
            Row {
                TabsTab("profile") { BasicText("Profile") }
                TabsTab("billing") { BasicText("Billing") }
            }
        }
        TabsPanel("profile") { BasicText("Profile panel") }
        TabsPanel("billing") { BasicText("Billing panel") }
    }
}
```

Arrows move focus and (default `TabsActivation.Automatic`) select. Use `value`/`onValueChange` to control; `value = Controlled(selected)`, also for `null`.

### Visible list, multi-select

```kotlin
@Composable
fun ProduceList(onChange: (List<String>) -> Unit) {
    val fruit = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana"), ListOption("cherry", "Cherry"))
    val selection = rememberSelection(
        fruit.map { it.value },
        multiple = true,
        toggleOnPress = true,
        onValueChange = { keys, _ -> onChange(keys) },
    )
    val list = rememberOptionList(fruit, selection = selection)
    LazyColumn(Modifier.heightIn(max = 240.dp).optionList(list), list.listState) {
        optionListItems(list) { option ->
            BasicText(
                if (list.isSelected(option.value)) "[x] ${option.label}" else "[ ] ${option.label}",
                Modifier.testTag(option.value).optionListItem(list, option.value),
            )
        }
    }
}
```

`list.isSelected(key)` recomposes only the option it concerns. Space toggles; arrows move focus.

### Text field with an error

```kotlin
@Composable
fun DisplayNameField(name: String, onNameChange: (String) -> Unit) {
    Field(invalid = if (name.isBlank()) true else null) {
        Column {
            FieldLabel(text = "Display name")
            Input(Modifier.size(200.dp, 28.dp), value = name, onValueChange = { text, _ -> onNameChange(text) }, required = true)
            FieldError(message = "Name is required") { BasicText("Name is required") }
        }
    }
}
```

Controlled text: `value` + `onValueChange(text, details)` (reason `InputReason.InputChange`, `ClearPress` for Escape on a filled field).

### Async action with feedback

```kotlin
@Composable
fun SaveAction(save: suspend () -> Unit) {
    val toaster = remember { Toaster() }
    Button(onClick = {
        save()
        toaster.success("Saved")
    }) { state -> BasicText(if (state.pending) "Saving" else "Save") }
    ToastRegion(toaster) { item, _ ->
        Toast(item) {
            ToastTitle { BasicText(it.text) }
            ToastClose { BasicText("Dismiss") }
        }
    }
}
```

`Button(onClick)` is `suspend`: while it runs the button is `pending` (presses ignored, focus kept) and an exception lands in `state.error`.
`toaster.success/info/error(title, description)` queue toasts; `ToastRegion` renders them (F6 jumps focus to the region).

### Reach a component from outside

```kotlin
@Composable
fun ResettableSwitch() {
    val controller = rememberSwitchController()
    Switch(controller = controller) { Box(Modifier.size(24.dp)) }
    Button(onClick = { controller.call { api -> api.setChecked(false) } }) { BasicText("Reset") }
}
```

## 6. Test it

Every interface needs tests that press real keys: [testing.md](testing.md). Verify part and parameter names against `docs/API-INDEX.md` before you finish.
