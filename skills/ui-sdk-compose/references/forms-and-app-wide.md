# Forms, change history, shortcuts and more

## Form

`Form` (`components.form`) stands in for `<form>`: every control inside with a `name`, or in a `Field` with one, is
submitted. `required` blocks the submission and focuses the first empty one. Enter in a single-line input submits.

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-form-basic -->
```kotlin
@Composable
fun P3FormBasic() {
    var submitted by remember { mutableStateOf("") }
    Form(onSubmit = { data -> submitted = "Signed up ${data["email"]}" }) {
        Column {
            Field(name = "email") {
                Column {
                    FieldLabel(text = "Email")
                    Input(Modifier.size(200.dp, 24.dp), required = true)
                    FieldError(message = "Enter your email") { BasicText("Enter your email") }
                }
            }
            Checkbox(Modifier.size(20.dp).background(Color.LightGray), name = "news") { CheckboxIndicator {} }
            Row {
                Button(onClick = null, type = ButtonType.Submit) { BasicText("Sign up") }
                Button(onClick = null, type = ButtonType.Reset) { BasicText("Reset") }
            }
            BasicText(submitted)
        }
    }
}
```

`rememberForm()` gives `submit(validate = true)`, `reset()`, `data()` and `restore(map)`. `FormData`: `data["x"]`,
`getAll("x")`, `"x" in data`; values keep their types (`Double` for sliders, ISO text for dates). Your own control joins
with `FormControlEffect(values, name, ...)`.

## Observing changes and undo

`ObserveChanges(observer)` above `PopupHost` hears every change a control asks for; `HistoryRecorder` is an observer
that undoes. `ChangeScope(ref, label, component, redacted)` names a control. Without it changes have no label. Passwords
and OTPs arrive redacted. `withSource(ChangeSource.Agent) { }` tags changes, `recorder.undoSource(ChangeSource.Agent)`
takes back only those.

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-observe -->
```kotlin
@Composable
fun P5Undo(recorder: HistoryRecorder) {
    val scope = rememberCoroutineScope()
    ObserveChanges(recorder) {
        Column {
            ChangeScope(ref = "wifi", label = "Wi-Fi", component = "switch") {
                Switch(Modifier.testTag("wifi").size(44.dp, 24.dp)) {}
            }
            BasicText("Undo", Modifier.clickable { scope.launch { recorder.undo() } })
        }
    }
}

/** An assistant's edits, told apart from the user's so they can be taken back on their own. */
fun p5AgentAction(change: () -> Unit) {
    withSource(ChangeSource.Agent) { change() }
}
```

## App-wide shortcuts

`Modifier.shortcut("mod+k") { }` works while focus is inside the element (a trigger, menu or command item `shortcut` also works from anywhere inside a `ShortcutHost`). For the whole app put `ShortcutHost` around
`PopupHost` and declare `rememberShortcut(keys, description, scope, allowInInput, repeat, persistent, condition, onTrigger)`
inside it. A modal popup pauses page shortcuts; `rememberShortcutHint(keys).text` is the label (`⌘K` / `Ctrl+K`).
`alt+a` names the key, also where Option composes `å` (Mac); on iOS an Option chord is named by its US position.

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP5Test.kt#p5-shortcuts -->
```kotlin
@Composable
fun P5Shortcuts(onSearch: () -> Unit) {
    // Around PopupHost, so keys pressed inside popups reach it too.
    ShortcutHost {
        PopupHost {
            rememberShortcut("mod+k", description = "Search", onTrigger = onSearch)
            val hint = rememberShortcutHint("mod+k")
            BasicText("Search ${hint.text}")
        }
    }
}
```

## Look here before building it yourself

Compiled examples in `sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/`; read the named `// region`.

| Need | Use | Region (file) |
|---|---|---|
| Select or dialog as a bottom sheet | `presentation = Presentation.Auto/Sheet` | `p1-select-sheet` (P1), `p2-dialog-sheet` (P2) |
| Selected option over the trigger | `SelectContent(alignItemWithTrigger = true)` | `p1-select-align` (P1) |
| Options from a server, paged | `rememberAsyncOptions(minLength, loader)` | `p1-combobox-async` (P1) |
| "Create X" row | `ComboboxCreate` | `p1-combobox-create` (P1) |
| Menu from data with shortcuts | `MenuData`, `MenuItems`, `shortcutBindings` | `p1-menu-data` (P1) |
| Shared navigation panel | `NavigationMenuViewport` | `p1-navigation-viewport` (P1) |
| Keep popup content alive | `keepMounted = true` | `p2-popover-keep-mounted` (P2) |
| Title, description, close of a custom popup | `Modifier.popupTitle/popupDescription/popupClose` | `p2-popup-parts` (P2) |
| Scrolling or animated dialog | `DialogViewport`, `animated` + `completeTransition()` | `p2-dialog-viewport`, `p2-dialog-animated` (P2) |
| Usable above a modal | `PersistentLayer` | `p2-persistent-layer` (P2) |
| Lazy tree branches | `Tree(loadChildren = ...)` | `p4-tree-async` (P4) |
| Carousel controls outside it | `rememberCarouselController()` | `p4-carousel-outside` (P4) |
| Typed dates, time zone "today" | `DatePickerTextInput`, `timeZone =` | `p4-datepicker-text`, `p4-calendar-timezone` (P4) |
| File dialog, drop and paste (all targets) | `rememberFilePlatform()`, `fileDropTarget` | `p3-file-platform` (P3) |
| Cropped image bytes | `cropImage`, `encodeImage` | `image-cropper-crop` (Data) |
| Field around a radio or checkbox group | `Field`/`FieldSet` | `p3-field-groups` (P3) |
| Wires, cell ranges, live preview, scroll picker, input history, focus after removal, drag preview | `:compose` behaviors | `p5-*` (P5) |

Also: `Modifier.press(disabled, focusable, role, keys) { source -> }` is a button behavior without looks
(`compose.interaction`), `rememberSlider` + `sliderControl/sliderTrack/sliderThumb` the slider as a binding
(`compose.number`), and `Tooltip(openOnLongPress = true)` opens tooltips on touch.
