# Build a component or behavior the SDK lacks

A new component is **behaviors bound to parts**, never new interaction logic. Take the first of these that does the job:

| You need | Do | Section |
|---|---|---|
| A shipped component with your design system's element for a part | pass the part's `render` | 2 |
| One more part inside a shipped component | an extension on its part scope, using `api` | 2 |
| A component the SDK does not have | behaviors + a definition (`PrimitiveBuilder`, `uiPart`) | 3, 4 |

## Read first

1. `docs/AGENT-GUIDE.md` section 1b (need -> binding) and section 2 (how `Switch`, `Select`, `Tabs` are assembled); `docs/API-INDEX.md` section 2
   (`:ui-sdk-compose` bindings), its `primitive` package, and the KDoc of each binding you use.
2. The ui-sdk behavior page for the interaction: `https://ui-sdk.dev/docs/core/behaviors/<kebab-name>`; for a sibling component
   `https://ui-sdk.dev/docs/react/components/<slug>`.
3. The nearest existing component: copy its structure (`Switch` smallest, `Tabs` roving, `Select` popup + listbox).
4. Only public API is available outside `:ui-sdk-components` (`uiPress` and `rememberRovingGroup` are `internal`; use `Modifier.press` and `rememberRovingRegistry`).

Packages (`com.mikepenz.uisdk.`): `components.primitive` (definitions), `components.field` / `components.form` (field and form wiring),
`components.roving` (self-registering roving groups), `components.common` (`uiSlot`, `PartRender`, helpers), `compose.interaction` (`press`,
interaction state), `compose.semantics` (`UiRole`, agent actions), `testing`.

## 1. Write the spec before any code

- [ ] The WAI-ARIA pattern (APG): roles, states, keys. Pick the closest `UiRole` or Compose `Role`; Compose has no listbox/option/menuitem `Role`, so add `stateDescription`.
- [ ] **Tab stop and focus on open:** is the group one tab stop (roving)? Where does focus land when it opens?
- [ ] **Selection vs focus:** does selection follow focus (radio, tabs `Automatic`) or do arrows only move focus and Space/Enter select (listbox multi, grid)?
- [ ] **Escape ownership:** popups close on Escape; a field consumes Escape only when it has something to clear.
- [ ] **Disabled vs readOnly:** disabled blocks input and focus; readOnly stays focusable but cannot change. Disabled items inside a group stay reachable by arrows in most components.
- [ ] **Reasons:** which events change the value (`Press`, `ListNavigation`, `Imperative`...)? Reuse a core enum when one fits (`SelectionReason`, `SliderReason`, `PopupReason`).
- [ ] **Keys with no APG rule:** pick one and state it in your report.

## 2. Draw a part yourself, or add one

`render` gets the `modifier` that makes an element the part. Put it on exactly one element, call `content()` inside, and give that element no
click or focus of its own (a design system `Button(onClick)` is a second Tab stop). The part's `modifier` parameter stays on a node around it.
Parts without an element (`Select`, `Dialog`, `Menu`, `Tooltip` roots), `*Entries` loops, lazy lists, `OverlayHost` and `TooltipProvider` cannot be replaced.

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-render -->
```kotlin
/** Stands for your design system's surface: any composable that takes a modifier and content. */
@Composable
fun Frame(modifier: Modifier = Modifier, strong: Boolean = false, content: @Composable () -> Unit) {
    Box(modifier.border(if (strong) 2.dp else 1.dp, Color.Gray).padding(4.dp)) { content() }
}

@Composable
fun DrinkSelect(onValueChange: (String?) -> Unit = {}) {
    val drinks = listOf(ListOption("tea", "Tea"), ListOption("coffee", "Coffee"))
    Select(items = drinks, onValueChange = { key, _ -> onValueChange(key) }) {
        // The trigger's element is yours. Behavior, semantics and keys come with `modifier`.
        SelectTrigger(
            Modifier.width(160.dp),
            render = { modifier, state, content -> Frame(modifier, strong = state.open) { content() } },
        ) { SelectValue(placeholder = "Pick a drink") }
        SelectFavorite("coffee")
        SelectContent {
            SelectList { option -> SelectItem(option.value, Modifier.size(160.dp, 28.dp)) { SelectItemText() } }
        }
    }
}
```

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-scope-part -->
```kotlin
/** A part of your own inside `Select`: the scope's `api` does what the shipped parts do. */
@Composable
fun SelectScope<String>.SelectFavorite(value: String, modifier: Modifier = Modifier) {
    val chosen = api.value == setOf(value)
    BasicText(
        if (chosen) "★" else "☆",
        modifier
            .press { val _ = api.setValue(setOf(value)) }
            .semantics { contentDescription = "Favorite: $value" },
    )
}
```

A text field part takes a `TextPartRender`; leaving out `inputTransformation` silences it, leaving out `outputTransformation` shows a password:

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-render-text -->
```kotlin
/** A text field part takes a `TextPartRender`: give your `BasicTextField` everything in `field`. */
@Composable
fun FramedInput(onValueChange: (String) -> Unit = {}) {
    Input(
        onValueChange = { text, _ -> onValueChange(text) },
        render = { modifier, field ->
            Frame {
                BasicTextField(
                    state = field.state,
                    modifier = modifier.width(160.dp),
                    enabled = !field.disabled,
                    readOnly = field.readOnly,
                    inputTransformation = field.inputTransformation,
                    outputTransformation = field.outputTransformation,
                    keyboardOptions = field.keyboardOptions,
                    onKeyboardAction = field.onKeyboardAction,
                    lineLimits = field.lineLimits,
                )
            }
        },
    )
}
```

## 3. Bind behaviors, do not rewrite them

| Need | Binding (`:ui-sdk-compose`) |
|---|---|
| One tab stop, arrows/Home/End move real focus | `rememberRovingFocus(keys, orientation, loop, disabled, preferred, onMove, ...)` + `Modifier.rovingFocusGroup(c)` / `rovingFocusItem(c, key)` |
| 2-D grid focus | `rememberGridFocus` + `gridFocusGroup` / `gridFocusItem` |
| Arrow navigation by on-screen position | `rememberSpatialBounds` + `spatialItem` |
| Highlighted option list with filter, typeahead, Page keys | `rememberOptionList(items, query, filter, focus = ListFocus.Real/Virtual)` + `Modifier.optionList/optionListKeyboard/optionListItem` |
| Selection rules (click, Ctrl, Shift, Ctrl+A, lasso) | `rememberSelection` + `selectableItem` / `selectionKeys` / `rememberLasso` |
| Anything that opens | `rememberPopup(preset)` + `Modifier.popupTrigger(handle)` + `PopupContent(handle)` below `PopupHost` |
| Your own layer on the dismissal stack | `rememberLayer` + `Modifier.layer(layer)` |
| Position beside an anchor, flip and shift | `AnchoredBox` |
| Type to select | `rememberTypeahead` + `Modifier.typeaheadTarget` |
| Tree rows | `rememberTree` + `Modifier.tree/treeItem/treeItemIndicator/treeItemCheckbox` |
| Reorder, kanban, tree reorder | `rememberReorder`, `rememberTransfer`, `rememberTreeReorder` |
| Move, resize, spans, 2-D area, hold, repeat, swipe | `rememberMove`, `rememberResize`, `rememberSpans`, `rememberArea`, `rememberHold`, `rememberRepeat`, `rememberSwipeActions` |
| Open/close presence with exit animation | `rememberPanel` + `panelPresence`, `rememberEnterExit` |
| hover/press/focus/focusVisible for styling | `rememberInteractionState(disabled, selected)` + `Modifier.interactionTracking(state, focusable)` |
| A button of your own, without looks | `Modifier.press(disabled, focusable, role, keys, onPress)` |
| Announcements | `rememberAnnouncer`, `AnnouncerHost`, `LocalAnnouncer` |
| Keyboard shortcuts | `Modifier.shortcut("mod+k") { }`, `Modifier.shortcuts(...)` |
| Long lists, chat log, inline edit, pan/zoom | `rememberVirtualizer`, `rememberStickToBottom`, `rememberInlineEdit`, `rememberViewport` |
| Own a value, expose an imperative API | `rememberControllable`, `rememberController` + `controller.AttachEffect(api)` |
| ARIA roles | `Modifier.uiRole(UiRole.X, selected, checked, expanded, disabled, label, ...)` |

If a binding you need is missing, implement the gap `internal` in your own package, and report it. Do not widen or fork library code.

## 4. Define the component

A definition names the parts and what each needs. `uiPart` adds the slot, the semantics of the role, focus, press and the declared keys, and
changes no state: your callbacks do, through `rememberControllable` and `state.change`. An hour stepper that wraps, with one named agent action:

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-definition -->
```kotlin
/** What the component is made of. Built once: `build()` reports every mistake at once. */
object HourStepperParts {
    private val builder = PrimitiveBuilder("hour-stepper")

    /** A named action: an agent may run it once the app's policy lists `hour-stepper.shift`. */
    val shift = AgentActionSpec("shift", listOf(AgentArg("hours", accepts = { it.toIntOrNull() in -23..23 })))

    val root = builder.part(
        role = UiRole.Spinner,
        focus = PartFocus.TabStop,
        keys = PartKeys.Handled(setOf(NavKey.ArrowUp, NavKey.ArrowDown, NavKey.Home, NavKey.End)),
        reads = PartReading.Range,
        labelRequired = true,
        actions = listOf(shift),
    )
    val value = builder.part("value", agent = AgentPartRole.Skip)
    val earlier = builder.part(
        "earlier",
        role = UiRole.Button,
        focus = PartFocus.Owner(root), // not a Tab stop: the root's keys do the same
        press = PartPress.Repeat(), // steps again while held
        labelRequired = true,
    )
    val later = builder.part(
        "later",
        role = UiRole.Button,
        focus = PartFocus.Owner(root),
        press = PartPress.Repeat(),
        labelRequired = true,
    )
    val definition = builder.build()
}
```

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-component -->
```kotlin
enum class HourStepperReason { EarlierPress, LaterPress, Key, Reset, Imperative }

/** An hour of the day that wraps from 23:00 to 0:00. */
@Composable
fun HourStepper(
    modifier: Modifier = Modifier,
    label: String? = null,
    value: Int? = null,
    defaultValue: Int = 9,
    onValueChange: ((Int, ChangeDetails<HourStepperReason>) -> Unit)? = null,
    disabled: Boolean = false,
) {
    UiPrimitive(HourStepperParts.definition) {
        val state = rememberControllable(value, defaultValue, onValueChange)
        val off = fieldDisabled(disabled) // its own flag, a Field or a FieldSet
        val hour = state.value.mod(24)

        fun go(target: Int, reason: HourStepperReason, source: ChangeSource = ChangeSource.Programmatic): Boolean =
            !off && state.change(target.mod(24), reason, source)

        // Read at event time: a held button keeps stepping.
        fun by(hours: Int, reason: HourStepperReason, source: ChangeSource): Boolean = go(state.value + hours, reason, source)

        FormControlEffect(
            values = { listOf<Any>(state.value) },
            disabled = off,
            onReset = { val _ = go(defaultValue, HourStepperReason.Reset) },
        )

        Row(
            modifier
                .fieldControl(disabled = off) // before uiPart, so that a Field's name wins over `label`
                .uiPart(
                    HourStepperParts.root,
                    disabled = off,
                    label = label,
                    value = PartValue.Range(
                        current = hour.toFloat(),
                        range = 0f..23f,
                        text = "$hour:00",
                        onSet = { go(it.roundToInt(), HourStepperReason.Imperative) },
                    ),
                    onKey = { event ->
                        val _ = when (event.key) {
                            NavKey.ArrowUp -> by(1, HourStepperReason.Key, ChangeSource.Keyboard)
                            NavKey.ArrowDown -> by(-1, HourStepperReason.Key, ChangeSource.Keyboard)
                            NavKey.Home -> go(0, HourStepperReason.Key, ChangeSource.Keyboard)
                            else -> go(23, HourStepperReason.Key, ChangeSource.Keyboard) // End
                        }
                        true // consumed; only the declared keys arrive here
                    },
                    actions = listOf(
                        AgentAction(HourStepperParts.shift, label = "Shift hours") { (hours) ->
                            when {
                                off -> "it is disabled"
                                by(hours.toInt(), HourStepperReason.Imperative, ChangeSource.Agent) -> null
                                else -> "the change was refused"
                            }
                        },
                    ),
                ),
        ) {
            Box(
                Modifier.uiPart(
                    HourStepperParts.earlier,
                    disabled = off,
                    label = "Earlier",
                    onStep = { by(-1, HourStepperReason.EarlierPress, it) },
                ),
            ) { BasicText("-", Modifier.size(24.dp)) }
            Box(Modifier.uiPart(HourStepperParts.value)) { BasicText("$hour:00", Modifier.width(48.dp)) }
            Box(
                Modifier.uiPart(
                    HourStepperParts.later,
                    disabled = off,
                    label = "Later",
                    onStep = { by(1, HourStepperReason.LaterPress, it) },
                ),
            ) { BasicText("+", Modifier.size(24.dp)) }
        }
    }
}
```

In a `Field` (the label names it):

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-usage -->
```kotlin
/** Controlled, inside a `Field`: the label names it, pressing the label focuses it. */
@Composable
fun OpeningTime(opens: Int, onOpensChange: (Int) -> Unit) {
    Field {
        FieldLabel(text = "Opens")
        HourStepper(value = opens, onValueChange = { next, _ -> onOpensChange(next) })
    }
}
```

Rules `build()` and `uiPart` enforce (each fails with a message): kebab-case names, not a shipped component's; widget roles need `focus` /
`press` / `keys` / `reads` (or `None(why)`); at most one `TabStop`; a `Roving` part takes `roving = partRoving(...)`; a `Repeat` part takes
`onStep`, not `onPress`; a repeated part takes a `key`; every declared action is bound, with a label; every part is used inside `UiPrimitive`.
`fieldControl()` / `fieldGroupControl()` go **before** `uiPart`, so a field's name wins over `label`.
`PrimitiveBuilder(name, secret = true)` redacts everything inside; remember behaviors inside `UiPrimitive` or their changes are not redacted.

A group with one Tab stop whose items rove (selection follows focus, field helpers for a group control):

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-roving -->
```kotlin
object PriorityPickerParts {
    private val builder = PrimitiveBuilder("priority-picker")
    val root = builder.part(
        role = UiRole.RadioGroup,
        keys = PartKeys.Handled(
            setOf(NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowLeft, NavKey.ArrowRight, NavKey.Home, NavKey.End),
        ),
        labelRequired = true,
    )
    val option = builder.part(
        "option",
        role = UiRole.Radio,
        focus = PartFocus.Roving,
        press = PartPress.Press,
        repeated = true,
        labelRequired = true,
    )
    val definition = builder.build()
}

enum class PriorityReason { ItemPress, ListNavigation }

@Composable
fun PriorityPicker(
    modifier: Modifier = Modifier,
    label: String? = null,
    disabled: Boolean = false,
    onValueChange: ((String, ChangeDetails<PriorityReason>) -> Unit)? = null,
) {
    val options = listOf("Low", "Normal", "High")
    UiPrimitive(PriorityPickerParts.definition) {
        val state = rememberControllable(null, "Normal", onValueChange)
        val off = fieldDisabled(disabled)
        fun pick(option: String, reason: PriorityReason, source: ChangeSource) {
            if (!off) state.change(option, reason, source)
        }
        // One Tab stop, on the chosen option; arrows, Home and End move and choose.
        val roving = rememberRovingRegistry(
            orientation = RovingOrientation.Both,
            loop = true,
            preferredValue = state.value,
            onMove = { moved -> pick(moved as String, PriorityReason.ListNavigation, ChangeSource.Keyboard) },
            remember = false,
        )
        Row(
            modifier
                // A group control takes the Field's name itself; pressing the label focuses it.
                .fieldGroupControl(disabled = off, required = false) { val _ = roving.focus(state.value) }
                .uiPart(PriorityPickerParts.root, disabled = off, label = label)
                .rovingRegistry(roving),
        ) {
            ClaimField { // the options do not take the field's name too
                for (option in options) {
                    Box(
                        Modifier.uiPart(
                            PriorityPickerParts.option,
                            key = option,
                            disabled = off,
                            label = option,
                            selected = state.value == option,
                            roving = partRoving(roving, option),
                            onPress = { pick(option, PriorityReason.ItemPress, it) },
                        ),
                    ) { BasicText(if (state.value == option) "[$option]" else option, Modifier.padding(4.dp)) }
                }
            }
        }
    }
}
```

Where a behavior modifier already gives the element its focus, keys and semantics (`sliderThumb`, `optionListItem`, `popupTrigger`,
`selectableItem`, `movable`, `gridFocusItem`), name it with `uiPartDeclared` and add no second behavior:

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-declared -->
```kotlin
object OpeningHoursParts {
    private val builder = PrimitiveBuilder("opening-hours")
    val root = builder.part(role = UiRole.Group, labelRequired = true)
    val thumb = builder.part(
        "thumb",
        role = UiRole.Slider,
        focus = PartFocus.TabStopEach,
        keys = PartKeys.Handled(
            setOf(
                NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowLeft, NavKey.ArrowRight,
                NavKey.PageUp, NavKey.PageDown, NavKey.Home, NavKey.End,
            ),
        ),
        reads = PartReading.Range,
        repeated = true, // needs a key
        labelRequired = true,
    )
    val definition = builder.build()
}

/** Two thumbs on one track: `rememberSlider` drives them, the definition names and checks them. */
@Composable
fun OpeningHours(modifier: Modifier = Modifier) {
    UiPrimitive(OpeningHoursParts.definition) {
        // Remembered inside UiPrimitive, so a secret definition would redact its changes too.
        val slider = rememberSlider(defaultValues = listOf(8.0, 18.0), range = NumberRange(0.0, 24.0))
        Box(
            modifier
                .uiPart(OpeningHoursParts.root, label = "Opening hours")
                .width(240.dp)
                .height(24.dp)
                .sliderControl(slider),
        ) {
            for ((index, name) in listOf("Opens", "Closes").withIndex()) {
                Box(
                    Modifier
                        .offset(x = (slider.fraction(index) * 220).dp)
                        .size(20.dp)
                        .border(1.dp, Color.Gray)
                        .sliderThumb(slider, index) // focus, keys, drag and slider semantics
                        .uiPartDeclared(OpeningHoursParts.thumb, key = index, label = name), // no second behavior
                )
            }
        }
    }
}
```

Other public helpers: `takesOfferedName()` (a wrapping label tooltip names your control; `uiPart` does it), `uiGroup(UiGroup(...))` (loose parts
of one component), `detachedLocals()` (pass as `PopupContent(providers = ...)`), `HandedOver { }`, `ControlledEcho<T>` (text with a slow owner).

## 5. Check it

Add `com.mikepenz.uisdk:ui-sdk-testing` to the tests. `checkPattern(root, definition)` presses every declared part with real keys and clicks and
reports names, roles, focus, dead keys, wrong Home/End, presses that never arrive and disabled parts that fire:

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsOwnComponentTest.kt#own-check -->
```kotlin
@Test
fun theHourStepperKeepsItsContract() = runComposeUiTest {
    var opens by mutableStateOf(9) // a controlled component needs an owner that takes its changes
    setContent { OpeningTime(opens) { opens = it } }
    // Every declared part: roles, names, focus, keys and presses, by really pressing them.
    checkPattern(onSlot("hour-stepper"), HourStepperParts.definition)
}
```

It does not know what Enter, Space, Escape or typeahead should do, nor your value ownership: test those yourself ([testing.md](testing.md)).
Give a controlled component an owner that takes the change.

## 6. Named agent actions

An agent already presses and sets what parts declare. For what that does not reach, declare `AgentActionSpec` on a part and bind `AgentAction` in
`uiPart(actions = ...)` as above. The action returns `null` when done, else why it refused; refuse what a person could not do, and pass
`ChangeSource.Agent`. Nothing runs until the app lists `component.name` in `AgentPolicy(actions = ...)` ([agent-ready.md](agent-ready.md)).
An action or an `onSet` that changes options it does not name (a "clear all") marks each with `Modifier.agentOption(key)`, leaves those in
`hiddenAgentOptions()` as they are, and sets `unnamedItems = true` on its spec so that their `agentConfirm` is asked. A value whose text is
made of options is published with `Modifier.agentValue { }`, which leaves those in `hiddenAgentOptions()` out of it.

## 7. Controller (optional)

`controller: Controller<NameApi>? = null` parameter, `controller?.AttachEffect(api)` in the root, and `fun rememberNameController() = rememberController<NameApi>()`.
API write methods return `false` when refused and report reason `Imperative`.

## 8. Compose ours with yours

- **Yours inside ours:** pass `open`/`value` from your state and forward `onOpenChange`/`onValueChange` into your own state, e.g. a picker inside a `Popover`.
- **Ours inside yours:** wrap an SDK component, keep its parameters, supply visuals in `content`/`modifier`/`render`. Reach it from outside with its controller.
- Never attach your behavior to a node an SDK part already owns (two `rovingFocusItem`s or two `popupTrigger`s on one node).

## 9. Rules

- Public API only; no `internal` of the SDK, no reflection. Keys are stable and unique. Consume handled keys. No colors or fixed visual sizes in a reusable component.
- Typeahead uses `KeyEvent.typedCodePoint`, never physical keys. The primary shortcut modifier comes from `LocalIsApple`.
- If you contribute the component to the SDK itself: `explicitApi`, KDoc on every public symbol, warnings are errors, ktlint, a `commonTest` UI test; see the repository's `AGENTS.md`.

## When you're done

- [ ] [SKILL.md](../SKILL.md) checklist, plus [testing.md](testing.md): `checkPattern` passes, keys per the spec, callbacks with reason and source, controlled echo, `cancel()`, disabled/readOnly.
- [ ] Break the behavior on purpose (skip `.change`, drop a key from `onKey`) and watch a test fail.
- [ ] Report any binding you had to write because the SDK lacks it, and any custom behavior an existing binding should have covered.
