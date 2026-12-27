# Agent bridge

Lets an AI agent operate a running ui-sdk-compose app through its components: read what is on screen in a few hundred tokens and
perform several steps in one call. The counterpart of ui-sdk's `createAgent` / `snapshot` / `act` / `query`, for Android, iOS,
wasmJs and desktop.

## Modules

| Module | What | Depends on |
|---|---|---|
| `:ui-sdk-agent-protocol` | wire protocol, tool schemas, the app-side connection (dials the host) | coroutines, serialization-json |
| `:ui-sdk-agent` | reads the UI, runs steps, formats replies; `UiAgent` | `:ui-sdk-components`, protocol |
| `:ui-sdk-agent-host` | JVM MCP server (stdio) that debug apps connect to | protocol only |
| `:ui-sdk-compose` | only the annotations and the registry slot nodes report to (no way to drive an app) | |

An app that does not depend on `:ui-sdk-agent` cannot be driven. [Keep it out of release builds](#debug-builds-only).

## App API

```kotlin
val agent = rememberUiAgent(policy = AgentPolicy(allow = { step -> true }))
UiAgentRoot(agent) { PopupHost { App() } }                // observes the UI below it; keep it outside the PopupHost
UiAgentConnection(agent, AgentEndpoint(token = "..."), "my-app")   // dials the host; reconnects. Or AgentEndpoint { read() }
agent.tools()                                             // the protocol module's AgentTools: for an in-app assistant
agent.handle("ui_act", json)                              // same calls without any transport
```

`UiAgent` implements `AgentRequestHandler`. `AgentPolicy(allow, settleTimeout = 5.seconds, approvalTimeout = 45.seconds, actions = emptySet())`;
`AgentStep` is what `allow` is asked about. `UiAgent(policy, registry, source)` takes a `UiSource` of your own, for example the semantics owners of an
`ImageComposeScene`.

Annotations (in `:ui-sdk-compose`, harmless in release): `Modifier.agentLabel(text)`, `agentHidden()`, `agentSecret()`,
`agentConfirm(reason)`, and the composable `AgentScope(hidden, secret, confirm) { }`. Password and OTP values are secret by default. A component of your own publishes what cannot be read
from the tree with `Modifier.agentPart(name, value, items, owner, set, fallbackName)`; apply it at most once per element.

Setup for your own app, with compiled examples: the site page "Agent bridge" (`site/content/agents/bridge.md`) and the
skills `skills/ui-sdk-compose/references/agent-ready.md` (building) and `skills/ui-sdk-compose-drive-apps/` (driving).

## Reading the UI

| Target | Source | Fidelity |
|---|---|---|
| Desktop | `ComposeWindow.semanticsOwners` | full tree, all text |
| Android | `RootForTest` views (`WindowInspector`) | full tree, all text |
| iOS, wasmJs | registry fed by a node in `Modifier.uiSlot` (no public API gives the semantics owner), named by the platform's accessibility tree | tagged components only, with their text |

Entries are **components**, not semantics nodes: parts of one component (trigger, content, items) merge into one entry. What
each `uiSlot` means is a table (`ComponentTable.kt`); a test fails when a component gains a slot that is not in it.

### What a screen reader is not given

The agent is not given it either: not listed, not found by `ui_query`, not operated by a step or a named action, and no part
of a name or a value.

| Left out | On iOS and the web |
|---|---|
| Content that is composed and measured but **not placed**: copies a layout makes only to measure them, rows a lazy list composed ahead | the same |
| Everything **below** `Modifier.clearAndSetSemantics`; the element itself stays, with what it says | only where the element reports to the registry, see below |
| What is hidden from accessibility (`hideFromAccessibility`, `hideSubtreeFromAccessibility`), with everything below it | your own `hideFromAccessibility` on an element that does not report is not seen |

Content scrolled out of view is placed, so it stays listed, as `offscreen`. A popup's content is composed under the
`PopupHost`: what is cleared around its trigger does not hide a popup that is open, as a screen reader gets it too. The page
behind a modal layer is kept from screen readers but still read, and reported as covered.

**Data is not the screen.** An option below a cleared node is left out of its component's item data and values like one
marked `agentHidden`. A modifier that clears the option's own element drops what identifies it, and an option that is not
composed or not placed is not known either: data given as `items` still tells those. Mark the [data](#hidden-data), or leave
the entry out of it, to keep it from an agent.

**iOS and the web** have no semantics tree to read, and the registry only learns of a clearing on an element that reports to
it. That covers ui-sdk parts (also when the `modifier` you pass to one clears), elements with a `uiSlot` or an `agent*`
modifier, and `hideSubtreeFromAccessibility`. On any other element of your own, add `agentNode()` to it
(`Modifier.clearAndSetSemantics { }.agentNode()`, in either order), or use `agentHidden()`: `clearAndSetSemantics` alone is
not seen there, and the parts below it stay listed.

### Names on iOS and the web

Compose mirrors its whole semantics tree, text included, into the platform: the UIKit accessibility elements on iOS, the DOM
below `#cmp_a11y_root` on the web. The bridge matches those elements to the registered parts by their place in the window, so
a `Button { BasicText("Save") }` is `button "Save"` there too. Consequences:

- The platform tree lags behind the UI, so on these targets every call first waits until the names stopped changing.
- What the platform tree leaves out has no text to match: a `ComposeViewport` with `isA11YEnabled = false`, or content that an
  accessibility service would not reach either (behind another element that has a name or a role). Such a part falls back to
  its `label` or `value` argument, or has no name; `agentLabel("Save")` always works.
- The page behind a modal layer is left out too. A part there keeps the name it had before the layer opened; one that was
  only ever behind it has no name until it closes.
- Still not seen: anything that is not an SDK component, including plain text outside of one and UI built on the bindings of
  `:ui-sdk-compose` alone, until it carries an agent modifier.

## Tools

- `ui_snapshot({within?})`: the current screen, one line per component, at most 100.
- `ui_act({steps:[{on, do, value?, action?}]})`: `on` is a ref (`e7`) or a name (`"Save"`, `"Dialog > Save"`); `do` is
  `click | set | toggle | open | close | run | expect` (`run` with `action`, see [Named actions](#named-actions)). `close` also dismisses a dialog, drawer, popover or command palette the way Escape
  does, so a layer that is not dismissible, or whose `onOpenChange` cancels, stays. `set` opens what it must, and a path opens the closed menus and sections on the way
  (`"Actions > New file"`). Dates are `YYYY-MM-DD`, times `HH:mm`, several values a list. Steps stop at the first failure.
  A name is matched exactly, then by its words (`"Settings"` is the tab `⚙ Settings` before it is a part of
  `Refactor settings`).
  `expect` changes nothing: it fails, and stops the steps after it, unless the control holds `value` now (its value or
  option label, `true`/`false` for checked and chosen, else words of its row). A secret cannot be checked.
  A name that fits nothing on screen is looked for behind closed sections, then other tabs and pages: each is opened in
  turn and put back, `allow` being asked before each (a confirm-marked one stays closed without a policy). The one place
  holding it is opened again and the step runs there; several are refused and listed, and `"Tab > Name"` picks one.
  `agentHidden` tabs and sections are never opened.
- `ui_query({text?, kind?, within?, limit?, from?, closed?})`: find controls and list options that a snapshot left out; `from` skips that many matches; `kind: "text"` reads
  plain text. A menu item is written as a path (`"Actions for Read a book > Delete…"`, submenus included:
  `"File > Share > Email"`). A menu composes its items only while open, so a closed one has them only when it was given them
  as data: `Menu(items = ...)` (and `MenuSub(items = ...)`, submenus of data included). Then they are searched and acted on
  while it is closed, the menu and its submenus being opened as needed. An `agentHidden` entry is never told (nor anything
  under an `agentHidden` group or submenu), `agentConfirm` on an entry, group or submenu asks before it runs, and marks on the
  trigger or around the `Menu` cover all of it. A mark on `MenuContent` or on an item's modifier exists only while composed.
  Another component says what it has with `Modifier.agentPart(items = { listOf(AgentItem("delete", "Delete…")) })`; that
  list is what the agent is told, so mark hidden entries `hidden = true` in it.
  A query opens nothing unless `closed: true`: then it reads behind closed sections, tabs and pages the way a step does,
  puts them back, and ends each such line with `behind "Tab > Section"` instead of a ref.

```
e1 input "Title" =""
e2 select "Priority" closed [Low|Medium|High|Urgent(disabled)]
e3 combobox "Country" closed [21 options: ui_query]
e4 switch "Wi-Fi" off
e5 checkbox-group
  e6 checkbox "Cheese" checked
e13 button "Delete account" confirm
+12 more: use ui_query
```

Lists of up to 10 options are printed inline. Controls drawn inside an option (a row's menu) are counted on the list's line
(`+8 controls in options: ui_query within e11`) and addressed by their own name (`"Actions for Read a book > Delete…"`); one that is open
is listed. A reply to `ui_act` contains only what changed:

```
ok 4/4
changed: e1 "Title" "" -> Milk
changed: e2 "Priority" - -> High
appeared: e15 toast "Saved"
gone: e13 button "Delete account"
```

When a modal closes, what was behind it counts as `appeared` if no reply has named it yet (a tab switched in the same call
that opened the dialog); what the agent already knows is not repeated. What a call changed before a modal came up is in its
reply, though the control is covered by then.

Errors name the step and list candidates when a name is ambiguous. Refs are minted by the bridge, stay with a control while it
exists and are never reused.

### What it costs

Kept in check by `SizeTest`, in characters:

| | Size |
|---|---|
| Snapshot of a form with 12 components (14 lines) | 431 |
| Reply to four `set`/`toggle` steps on it | 133 |
| The three tool definitions | about 900 |

## Named actions

A component can declare actions that no press or value reaches (`moveCard`). The app lists the ones an agent may run;
nothing else is listed or runs.

```kotlin
val move = AgentAction(
    AgentActionSpec("moveCard", listOf(AgentArg("card", item = true), AgentArg("column", accepts = { it in columns }))),
    label = "Move card",                                   // for a person
) { (card, column) -> if (board.move(card, column)) null else "that column is full" }

Column(Modifier.semantics { this[AgentPartKey] = AgentPartSpec(AgentPartRole.Region, "board") }.agentActions(listOf(move))) { }

AgentPolicy(allow = { step -> ask(step) }, actions = setOf("board.moveCard"))
```

```
e7 board "Sprint board" [Fix login|Write docs] run=[moveCard(card,column)]
ui_act {"steps":[{"on":"Sprint board","do":"run","action":"moveCard","value":["Fix login","done"]}]}
```

The permission is `component.name`. The component is that of the element that declares the action: `AgentPartSpec.component`,
else the family of its `uiSlot` (`number-input`, `alert-dialog`). An element with neither offers nothing, and neither does one
whose `AgentPartSpec` takes the name of a shipped family, so it cannot inherit what was allowed for that one. Parts of a
component declare for it; an option does not (give the action an item argument instead). Elements of a custom component are
read by `AgentPartSpec` as shipped parts are by their slot, and a structural element with an offered action gets a line of its
own.

Shipped components declare the actions below; each one's KDoc says when it refuses. An action is refused where a person could
not do the same now (disabled, read-only, out of range, unavailable) and reports `ChangeSource.Agent`, with the `Imperative`
reason where the callback has one. `item` is a label or value of an option, `…` any number of them, and `item*` an argument
that names an option by its value or label. The options of `accordion`, `checkbox-group`, `toggle-group` and `navigation-menu`
are their triggers, boxes and toggles, which keep their own lines (the first three with `=value`). Closing dismisses as
Escape does, so a popup or picker that is not dismissible, runs a Close action or cancels the change stays; only a trigger opens one of
the overlays, and in a suppressed `PopupHost` no popup or picker opens, closes or searches for an agent. Actions the app
declares on the same element replace the component's.

An option that is hidden from the agent cannot be named, by value either, and no named action or `set` changes it:
`selectAll`, `openAll`, `setAll`, `collapseAll` and the like pass over it, and a replacing `setValue` or a `clear` keeps it as
it is. Where that is not possible the step is refused: a single choice that would be emptied, a `slider.setValue` with a
hidden thumb, a new text for a token input with a hidden token, a resize of a hidden panel by name. `set` refuses to pick a
hidden day and keeps the picked ones of a calendar that takes several. What a person does with what the app shows stays
possible: a new single choice takes the place of a hidden one, and a checkbox drawn as the parent of others, a clear button
or a resize handle still changes what is hidden.

A value made of options leaves the hidden ones out: the days of a calendar or date picker (a range with a hidden end is not
told at all), the tokens of a token input, the panels of a resizable group (`setLayout` then also takes the sizes of the
shown ones only), the chosen options of a picker, and the text of a combobox or autocomplete field that names one.

An option below a node that clears its semantics (see [what a screen reader is not given](#what-a-screen-reader-is-not-given))
is hidden in the same way while it is on screen.

#### Hidden data

A mark on a modifier exists only while its element is composed: it says nothing of a closed popup, a month that is not
shown or a row a lazy list left out. Mark the data instead. It holds also for a popup that was never opened.

On a row of a lazy list or tree (an item of a `XList`, `TreeItems`, `optionListItems` or a lazy layout of your own inside
a picker or tree) `agentHidden()`, `agentSecret()`, `agentConfirm()` and an `AgentScope` around the row **throw**, naming the
data field to set. Containers, controls inside a row and eagerly composed groups take them as before.

**Not checked:** a lazy list of your own whose rows use the compose bindings (`Modifier.treeItem`, `listItem`, ...) outside
the parts above. A mark there, `AgentScope` included, does not throw and holds only while the row is composed. Keep what an
agent must not miss on the data.

| Component | Hidden | Secret, confirm |
|---|---|---|
| `Select`, `Combobox`, `Autocomplete` | `ListOption(agentHidden = true)`, `ListGroup(agentHidden = true)` | `agentSecret`, `agentConfirm` of both |
| `Command` | `CommandAction(agentHidden = true)` (with its page), `CommandGroup(agentHidden = true)` | `agentSecret`, `agentConfirm` of both, the same reach |
| `TriggerMenu` | `TriggerItem(agentHidden = true)`, `TriggerArgument(agentHiddenItems = setOf(...))` | `TriggerItem(agentSecret, agentConfirm)`, its suggestions included |
| `Tree` | `TreeItemData(agentHidden = true)` (with everything under it) | `agentSecret`, `agentConfirm`, the same reach |
| `Waterfall` | `WaterfallItem(agentHidden = true)` (with everything under it) | a modifier on its row |
| `Calendar`, `DatePicker` | `agentHidden = DateMatcher...` | a modifier on a day |
| `Menu` | `MenuData` entries with `agentHidden = true` | `agentConfirm` of the entries |
| Your own component | `AgentItem(hidden = true)` in `agentPart(items = ...)` | `AgentItem(secret, confirm)` |

A tree row has one set of marks: there is none for its checkbox alone.

`agentSecret` in data: the label is told as `[redacted]` and cannot be named by it, the component's value is redacted while
such an entry is chosen, and the component offers no named actions. `agentConfirm` in data: an action that chooses,
unchooses, checks or collapses such an entry asks, composed or not; a group's or branch's reason covers what is in it, and
an entry's own wins.

#### What hidden means

Such an entry is not told or listed, cannot be named, and no action or `set` changes it (another single choice still
takes its place). Text that names a hidden choice (a field, a trigger's value, a chip) is not told. The bridge remembers no
marks: keep a chosen option in the data while it is chosen, also when you load options as the user types. Text a person can
type, an agent can still write (`Autocomplete`, a free `Combobox` query).

`agentSecret()` on a trigger, a container or an `AgentScope` keeps a component's value while closed. On a popup's content
it redacts no value, open or closed.

| `component` | Actions |
|---|---|
| `switch`, `checkbox` | `setChecked(checked)` |
| `dialog`, `alert-dialog`, `popover`, `tooltip`, `hover-card` | `setOpen(open)`, on the trigger and on the content |
| `drawer` | `setOpen(open)` on the trigger and on the content, `setSnapPoint(point)` on the content (`content`, `0.5`, `320px`, `50%`, `20rem`) |
| `menu` | `setOpen(open)`, on the triggers |
| `menubar` | `close` |
| `navigation-menu` | `setValue(item)` (the trigger whose panel opens), `close` |
| `toast` | `pause(paused)`, on the region while it has toasts |
| `select` | `setOpen(open)`, `setValue(item…)`, `clear`, `setQuery(query)` (while open with a search field), on the trigger |
| `combobox` | `setOpen(open)`, `setValue(item…)`, `clear`, `setQuery(query)`, on the trigger, else the input |
| `autocomplete` | `setOpen(open)`, `setValue(text)`, `clear`, on the trigger, else the input |
| `command` | `run(item)`, `setValue(item)` (highlight), `setQuery(query)`, `setPages(page…)` (back only; `run` opens a page) |
| `trigger-menu` | `setOpen(open)`, `insert(text)`, `choose(item)` (while open), on `TriggerMenuInput` |
| `input` | `setValue(text)`, `clear`; none with a password keyboard type |
| `number-input` | `setValue(number)`, `increment`, `decrement`; a change is committed at once |
| `date-picker` | `setOpen(open)`, `setValue(date…)`, `clear`, `setMonth(month)`, `previous`, `next` (the last three while open), on the trigger, else the input |
| `date-input`, `time-input` | `setValue(value)`, `clear` |
| `token-input` | `setValue(text)`, `insert(text)`, `removeToken(item…)` (tokens drawn with `TokenInputToken`), `clear` |
| `color-picker` | `setValue(color)` |
| `file-input` | `removeFile(item…)`, `clear`, `open` (the picker); nothing that adds a file |
| `accordion` | `setValue(item…)`, `open(item…)`, `close(item…)`, `toggle(item…)`, `openAll`, `closeAll` |
| `calendar` | `setValue(date…)`, `setMonth(month)`, `previous`, `next` |
| `carousel` | `setPage(page)`, `next`, `previous`, `setPlaying(playing)`, `play`, `pause` |
| `checkbox-group` | `setValue(item…)`, `setAll(checked)` |
| `collapsible` | `setOpen(open)` |
| `image-cropper` | `setCrop(x,y,width,height)`, `rotate(direction)`, `flip(axis)`, `setZoom(zoom)` |
| `pagination` | `setPage(page)`, `next`, `previous`, `first`, `last` |
| `radio-group`, `segmented-control`, `stepper`, `tabs` | `setValue(item*)` |
| `rating` | `setValue(number)` |
| `resizable` | `setLayout(size…)`, `collapse(panel)`, `expand(panel)` |
| `slider` | `setValue(number…)` |
| `toggle` | `setPressed(pressed)` |
| `toggle-group` | `setValue(item…)`, `toggle(item)` |
| `tree` | `setExpanded(item*…)`, `expand(item*)`, `collapse(item*)`, `expandAll`, `collapseAll`, `setValue(item*…)`, `setChecked(item*…)` |
| `waterfall` | `setValue(item*)`, `setExpanded(item*…)`, `expand(item*)`, `collapse(item*)`, `expandAll`, `collapseAll` |

`password-input` and `otp-input` declare none, and neither do `field`, `form` and `label`.

- **Off by default.** An action that `AgentPolicy.actions` does not list is neither shown nor run.
- **Never around secrets.** Nothing is offered when the declaring element or its component is secret, lies in something
  secret (a password or one-time code component included), or holds something secret: hidden parts, loose parts and open
  popups count. The component is all of it: its root and triggers of the same name around the declaring element, and what
  they hold, also when the root has no line of its own.
- **One name, one declaration.** A name declared on two parts of a component is not offered.
- **The target is a component** that is shown, enabled and not behind a modal, never one of its options.
- **Arguments** are positional and checked before anyone is asked: their number, `maxLength` (at most 200 values for
  `rest`), no control characters or direction overrides (lines and tabs only where `maxLength` was raised above 200), and
  `accepts`. An item argument is the value or label of exactly one composed, enabled option with a value
  (`agentPart(value = ...)`); the action gets the value. A closed popup is opened for it, which `allow` is asked about first
  as an `open` step, and closed again. No reply repeats an argument, and the SDK logs none; what the action itself returns or
  throws is told, clipped.
- **Confirmation.** `AgentStep.confirm` holds every `agentConfirm` reason on the component, on what is inside it and in its
  open popups, and on the options that the action names or that are selected, open or checked, half checked included (all
  of them with `allItems`, or with `unnamedItems`: an action that can change options it does not name, like
  `file-input.clear` or a `calendar.setValue` that gives its day as text), plus the action's label with `confirm = true`;
  joined by `; `. With a reason and no `allow` the
  step is refused.
  `allow` is asked like for any step, with `name`, `actionLabel`, `component`, `values` and `labels`.
- **What to show the person.** `AgentStep.labels` has one entry per value: the label of the option the value stands for,
  else the value itself, so an id like `c1` reads `Fix login`. A `set` that picks options has them too. Act on `values`,
  show `labels`. They are redacted wherever values are and for a secret option, and a hidden option is never named. A `set`
  whose option reads differently after the answer is refused, as a `run` is.
- **What was approved is what runs.** After `allow` the component, its value, the declaration, the named options and the
  reasons have to be unchanged, and the policy still has to list the action.
- **The action runs** on the UI thread under `ChangeSource.Agent`, synchronously, and returns `null` or why it did nothing.
  It is app code: it has to refuse what a person could not do now (read-only, out of range) itself. It cannot see
  `agentHidden`: an action that changes options it does not name marks each with `Modifier.agentOption(key)` and leaves
  those in `hiddenAgentOptions()` as they are, and sets `unnamedItems` on its spec so that their approval is asked.
- **A value made of options** is published with `Modifier.agentValue { }` instead of as a text: it is read each time it is
  told, with the hidden options in `hiddenAgentOptions()`, and leaves them out.

What is not seen: a mark or a secret that exists only inside a closed popup or a part of a lazy list that is not composed
(use `confirm = true` where that matters), and on iOS and the web the app's own elements that are no ui-sdk part and carry no
`agent*` modifier (a bare secure text field of your own: add `agentSecret()`). `allItems` needs the options as data
(`agentPart(items = ...)`), and hidden ones are left out of that list. An option of a lazy list takes its marks from the
[data](#hidden-data).

`setValue`, `clear` and the tree's bulk actions cover every row, composed or not, and decide from the data: hidden and
disabled rows stay as they are, confirm rows that would change are asked about.

Pressing select-all, or toggling a tree row with rows under it, asks when an option or row it changes has `agentConfirm` in
its data, on screen or not. The parent checkbox of a `CheckboxGroup` does **not** ask for a box marked with the modifier: put
`agentConfirm` on the parent too, or on the group.

An app of 0.2.x rejects a step with `action` before running any.

## Settling

After each step: wait frame by frame until the tree is unchanged twice and nothing reports being busy, with a timeout; report
`pending` when the timeout hits. While a recomposer still has work, the tree has to stay unchanged for 20 frames or 500 ms (an
animation can keep it busy without changing anything). Where names come from the platform's accessibility tree it also has to
stay unchanged for 160 ms. No fixed sleeps.

## Safety

- The app dials the host. Each side proves that it holds the shared token before the other accepts anything; the token is never sent.
- `allow(step)` is asked before every step; `confirm` controls are refused unless `allow` approves them. Without a policy
  every other step runs. A step that reaches a confirm-marked control through its container (a menu item, a checkbox of a
  group, a clear button) asks again for that control. A `set` on a confirm-marked select, combobox or menu is one question:
  the options in its popup are not asked about again under the same reason, as long as the values name them in full (value
  or label). An option with a reason of its own, or one a value only hints at (`"yearly"` for "Team yearly"), is asked about
  too. After `allow` returns, the screen settles before the step goes on.
  An approval is for the control as it was asked about: the same element, state, row text and surrounding dialog. Give list rows a
  `key()` anyway; on iOS and web the bridge cannot see untagged row text. `allow` may ask the person in the app's own dialog. It has `approvalTimeout` (45 s from when the call reached the app,
  waiting for earlier calls included) to answer; then it is cancelled and the step refused, so nothing runs after the agent has
  given up. Keep it below the host's `--timeout`.
- An approval is for what was asked about: afterwards the same ref and option are taken again, never looked up by name, and
  the step is refused when they are gone or say something else. Every press of a step is checked against the screen as it is by
  then, so a modal or a disabled state that an earlier press caused stops the later ones.
- A call that is given up (MCP cancellation, the host's timeout, a lost connection) is cancelled in the app: no further step
  runs. What already ran stays done.
- `agentHidden`, `agentSecret` and `agentConfirm` on a container reach the popups opened from inside it (menus, selects,
  popovers, dialogs, drawers), although those are drawn under the `PopupHost`. They travel through the elements in the
  container that open the popup: a trigger, an input, an anchor. **A popup root is no element, so a popup without any of
  those (a `Dialog`, `AlertDialog` or `Drawer` opened only by state) takes nothing from the container around its
  declaration.** Use `AgentScope` there, or mark its content part (`DialogContent(Modifier.agentSecret())`). A popup built
  from the bindings takes a container's marks through its `popupTrigger` or `popupAnchor`.
- `AgentScope(hidden, secret, confirm) { }` marks through composition: everything declared inside, every popup included
  (also without a `PopupHost`), with no layout node. Marks only accumulate; an inner scope or modifier removes none, an inner
  reason only replaces the outer one for its own content. Two carriers: a composition local that the node behind `uiSlot`
  and the `agent*` modifiers reads (all targets), and the `LocalViewConfiguration` of each layout node, which the semantics
  reader picks up for the app's own elements (desktop, Android). Limits: a window of the platform's own
  (`androidx.compose.ui.window.Dialog` or `Popup` written by the app) or a replaced `LocalViewConfiguration` drops the
  second carrier, and an `AgentScope { }` inside it brings the marks back. On iOS and the web plain text inside a scope
  has no element, so a component around the scope may take it as its name (put `agentSecret()` on a container of such text).
- What a host composes takes the marks where the host is, not where the code asks: the `ToastRegion` for toasts, the
  `OverlayHost` for `mount` and `confirm()`. Put an `AgentScope` around the host or inside the mounted content.
  `ConfirmOptions(agentConfirm = "...")` guards one question, its whole dialog; `agentConfirm` on the confirm button in the
  host's slot guards the confirming of every question.
- App text is printed without control characters or line separators, and an option label that could read as list syntax is
  quoted, so content cannot look like more of the reply.
- Disabled, hidden and modal-covered controls are refused, and closed popups that stay composed are not listed. Nor is
  anything else [a screen reader is not given](#what-a-screen-reader-is-not-given). A `CollapsiblePanel(keepMounted = true)`
  is listed while it is placed, because hiding it is the app's job.
- A secret element shows `=[redacted]`: no value, chosen option or text, and no inline option list. The labels of a secret
  group's options can still be found (`ui_query`, and the error for an unknown option), so that it can be set. Values the
  app's own `ChangeObserver` receives are not affected; mark those `redacted` on the component.
- Changes made through the bridge report `ChangeSource.Agent`, so callbacks can cancel them. This covers what happens in
  the call itself, not what a callback launches later.

## Wire protocol (version 1)

One JSON object per line over TCP (desktop, Android via `adb reverse`, iOS simulator), one per text frame over WebSocket (web).

| Direction | Message |
|---|---|
| app to host | `{"type":"hello","protocol":1,"app":"name","platform":"desktop","nonce":"<appNonce>"}` |
| host to app | `{"type":"auth","nonce":"<hostNonce>","proof":"<hostProof>"}` |
| app to host | `{"type":"ready","proof":"<appProof>"}` |
| host to app | `{"type":"call","id":1,"tool":"ui_act","arguments":{...}}` |
| host to app | `{"type":"cancel","id":1}`, when nobody waits for the call any more; the app sends no result |
| app to host | `{"type":"result","id":1,"text":"...","isError":false}` |

The host answers MCP `tools/list` itself, from the schemas in the protocol module, before any app is connected.

### Handshake

Mutual challenge-response; `AgentHandshake` in the protocol module computes both sides.

- A nonce is 32 bytes from the platform's secure random generator, as 64 lowercase hex digits. New for every connection.
- `hostProof = HMAC-SHA256(token, "host|" + appNonce + "|" + hostNonce)`, `appProof = HMAC-SHA256(token, "app|" + hostNonce + "|" + appNonce)`,
  over UTF-8 bytes, as 64 lowercase hex digits. Fixed-length nonces and a different label and order per direction keep a
  proof from being replayed on another connection or reflected back.
- The app verifies `hostProof` before it sends `ready`, and accepts no `call` before that. Proofs are compared in constant time.
- The host lists an app, selects it and sends it calls only after `appProof` verified. Until then a connection cannot displace
  the newest app, and nothing it sent reaches the agent.
- Before the other side is proven, a message is at most 4 KiB, and the whole handshake has 10 s. The host keeps at most 16
  unproven connections, dropping the oldest for a new one.

## Running the host and connecting an app

### Host

```bash
./gradlew -Pdev :ui-sdk-agent-host:hostJar   # agent-host/build/libs/ui-sdk-agent-host.jar, needs Java 25+
```

Register it with the agent client; [`agent-host/mcp.example.json`](../agent-host/mcp.example.json) is a `.mcp.json` to copy to
the project root:

```json
{"mcpServers": {"ui-sdk-agent": {"command": "java", "args": ["-jar", "agent-host/build/libs/ui-sdk-agent-host.jar"]}}}
```

Scripts and smoke tests can make one call without MCP. It listens itself, waits up to 15 s for an app, prints the reply and
exits with 0, or 1 for a failed call:

```bash
java -jar agent-host/build/libs/ui-sdk-agent-host.jar call ui_snapshot
java -jar agent-host/build/libs/ui-sdk-agent-host.jar call ui_act '{"steps":[{"on":"Save","do":"click"}]}'
```

| Option | Default |
|---|---|
| `--port <n>` | 47817. Apps pass the same number to `AgentEndpoint` |
| `--token <secret>` | `$UI_SDK_AGENT_TOKEN`, else a new random one on every run. `--token` shows in the process list. A secret of your own must be long and random; it is not written to the file |
| `--token-file <path>` | `~/.ui-sdk-agent/token`, or `token-<port>` with another `--port`. Written once the host listens, readable by its owner only; the path is printed to stderr |
| `--allow-origin <origin>` | none; `localhost`, `127.0.0.1` and `[::1]` pages are always accepted |
| `--app <name\|platform>` | `call` only; MCP tools take an `app` argument. The newest connection wins without it |
| `--wait <seconds>` | how long a call waits for an app: 6, for `call` 15 |
| `--timeout <seconds>` | 60. An app that does not answer in time is disconnected |

Only one host can listen on a port. A second one still answers MCP, but each call reports the port as taken until it is free,
so `call` cannot run beside a connected MCP host on the same port. Only the host that listens writes the token file.

### The token

Each run of the host makes a new 256-bit token, so one that leaked (a browser history, a process list) ends with that run.
An agent client starts a host per session, and the apps then need that session's token. They redial on their own (every 5 s
at most); how they get the token differs:

| App | After the host restarted |
|---|---|
| Desktop | nothing to do: it reads the file for every connection |
| Android | write the file again (the `run-as` command below); the running app reads it on its next try |
| iOS simulator | launch it again with the new token: its environment is fixed |
| Web | put the new token after `#agentToken=` in the address bar; the page reads it again, without a reload |

Android, iOS and web apps therefore need a host that is already running. Each `call` is a run of its own: a desktop app
follows it, any other has to be given the token first, which the run has not made yet. For scripting those, set one token for
both sides, which the host then neither replaces nor writes: `export UI_SDK_AGENT_TOKEN="$(openssl rand -hex 32)"`.

### Debug builds only

The builds you hand out must not **contain** `:ui-sdk-agent`; checking a debuggable flag or leaving out the token at runtime
is not enough. Put the dependency and the only code that uses it where a release build cannot see them, and give the rest of
the app one function with two definitions:

```kotlin
@Composable fun WithAgent(token: String?, content: @Composable () -> Unit)
// developer build: rememberUiAgent + UiAgentRoot(agent) { content() } + UiAgentConnection, when there is a token
// every other build: content()
```

**Android** has build types. Wire it in the application module (the Kotlin Multiplatform library plugin has none, so a shared
module stays free of the agent and takes the wrapper as a parameter):

```kotlin
// androidApp/build.gradle.kts
dependencies {
    implementation(project(":shared"))
    debugImplementation("com.mikepenz.uisdk:ui-sdk-agent:<version>")   // in this repository: project(":ui-sdk-agent")
}
```

```
androidApp/src/debug/kotlin/WithAgent.kt      // connects the agent
androidApp/src/release/kotlin/WithAgent.kt    // content()
androidApp/src/debug/AndroidManifest.xml      // <uses-permission android:name="android.permission.INTERNET" />
```

In a debug build whoever can start the activity chooses the token, including another app on the same device.

**iOS, desktop, web** have no build types in Gradle: Kotlin source sets are the same for a debug and a release binary. Add the
dependency only when a property asks for it, and pick the source directory with it. For iOS:

```kotlin
val agentBuild = providers.gradleProperty("agent").isPresent   // the sample's property is `sampleAgent`

kotlin.sourceSets.iosMain {
    if (agentBuild) {
        kotlin.srcDir("src/iosAgent/kotlin")      // WithAgent connects
        dependencies { implementation("com.mikepenz.uisdk:ui-sdk-agent:<version>") }
    } else {
        kotlin.srcDir("src/iosPublic/kotlin")     // WithAgent is content()
    }
}
```

`jvmMain` and `wasmJsMain` are the same. Pass `-Pagent` to the developer commands only (`run`, the framework your Xcode Debug
configuration links, the local web build), never in `gradle.properties` or a release job.

The sample does all of this: [`sample/androidApp`](../sample/androidApp) for Android, `-PsampleAgent` in
[`sample/build.gradle.kts`](../sample/build.gradle.kts) for the others. Check a release APK with
`apkanalyzer dex packages app.apk | grep uisdk.agent` (or `dexdump`), a Gradle classpath with
`./gradlew :shared:dependencies --configuration iosArm64CompileKlibraries`.

### App

Every platform connects the same way, in developer builds only; what differs is how the token gets into the app:

```kotlin
UiAgentConnection(agent, AgentEndpoint(token = token), "my-app")   // underneath: serveAgentHost(endpoint, appName, agent)
UiAgentConnection(agent, AgentEndpoint { readToken() }, "my-app")  // read for every connection: follows a restarted host
```

The function of the second form runs on `Dispatchers.Default`; while it returns `null` or a blank string, or throws, the app
accepts nothing and tries again. The app redials after 250 ms, doubling up to 5 s, so host and app can start in either order. `handle` runs in the coroutine
context `serveAgentHost` was called from.

**Desktop.** No setup. Read the host's file for every connection:

```kotlin
val file = File(System.getProperty("user.home"), ".ui-sdk-agent/token")   // token-<port> for another port
val endpoint = AgentEndpoint { file.readText().trim() }
```

A token passed in instead, such as `$UI_SDK_AGENT_TOKEN`, stays fixed until the app is started again.

**Android** (emulator or USB device). The debug manifest needs `<uses-permission android:name="android.permission.INTERNET" />`.
The connection is a plain socket to loopback, so it needs no cleartext traffic configuration and no `ACCESS_LOCAL_NETWORK`.
Forward the port to the computer (again after a device restart; add `-s <serial>` with several devices), write the token into
the app's private files, and start the app (after a host restart, only write the token again):

```bash
adb reverse tcp:47817 tcp:47817
adb shell "run-as <package> sh -c 'umask 077; mkdir -p files && cat > files/ui-sdk-agent-token'" < ~/.ui-sdk-agent/token
adb shell am start -S -n <package>/<activity>   # -S: an app started without a token file has no agent
```

```kotlin
// In the activity; connect only when it is not null.
val file = File(filesDir, "ui-sdk-agent-token")
val endpoint = if (file.isFile) AgentEndpoint { file.readText().trim() } else null
```

Do not take the token from an intent extra: any app on the device can start an exported activity, and with a token and a port
of its own it would drive your UI. `run-as` works for debuggable builds only, and the token stays out of process arguments.

**iOS simulator.** The simulator shares the computer's loopback. POSIX sockets are outside App Transport Security, and no local
network prompt applies to loopback, so `Info.plist` needs nothing. Pass the token in the environment (and launch again after a
host restart):

```bash
SIMCTL_CHILD_UI_SDK_AGENT_TOKEN="$(cat ~/.ui-sdk-agent/token)" xcrun simctl launch --terminate-running-process booted <bundle-id>   # several booted: use the udid
```

```kotlin
val token = NSProcessInfo.processInfo.environment["UI_SDK_AGENT_TOKEN"] as? String
```

**Web (wasmJs).** A page cannot read files or the environment. Open it with the token in the URL fragment, which is not sent to
the web server (it does stay in the browser history, and in the process list when a browser is started with it):

```
http://localhost:8080/#agentToken=<contents of the token file>
```

With `AgentEndpoint { agentToken() }` the page follows a restarted host once the new token is in its address bar.

```kotlin
@OptIn(ExperimentalWasmJsInterop::class)
private fun agentToken(): String? = js("new URLSearchParams(location.hash.slice(1)).get('agentToken')")
```

A page served from anywhere but the computer itself needs `--allow-origin https://your.host`, and a Content Security Policy must
allow `connect-src ws://127.0.0.1:47817`.

### Limits of the authentication

- Whoever holds the token is trusted: on the computer that is every process running as you, which can read the token file.
- The file keeps the last run's token after the host ends, until the next run replaces it. A token of your own lasts as long
  as you use it.
- The handshake authenticates the two ends of a connection, not the messages after it, which are neither signed nor encrypted.
  A process that sits between the two (it has to own the port the app dials and also reach a host) can relay the handshake and
  then read or change calls and results.
- Anyone who can connect to the host gets one `hostProof` per connection and can try tokens against it offline. That is
  hopeless against the generated 256-bit token and easy against a short one.
- Connections that never prove themselves cannot use the bridge, but flooding the port with them can still delay a real app.

## The sample app, per platform

`:sample` (the Quill Tasks app) contains the agent only in a developer build (Android: the debug build type; elsewhere:
`-PsampleAgent`), and connects only when it can get a token (desktop: the host's file or `$UI_SDK_AGENT_TOKEN`; the others
as above). [`scripts/agent-e2e.py`](../scripts/agent-e2e.py) starts
the host, runs one task through MCP on stdio (create a task in a dialog, edit it, open a delete confirmation, be refused its
confirm-marked Delete and cancel it, find an item of a closed menu, open and close the command palette, change the theme and
density, all by label), checks each reply and prints its size and time. The confirmation's Delete carries `agentConfirm` and
the sample has no `AgentPolicy`, so an agent is told to leave it to a person. Run from the repository root, after
`./gradlew -Pdev :ui-sdk-agent-host:hostJar`. The host makes its own token, as it does for an agent client; the launch command
gets it from the file (`{token_file}`), so a run replaces the token of the file. Without `--port` it takes 47817;
`--screenshot '<cmd> {path}'` adds two screenshots, and `--restart` then restarts the host and expects the running app back
with the new token. A desktop app reads it from the file; an Android app needs it written again, which `--reconnect '<cmd>'`
does once the new host is up (same placeholders as `--launch`). An iOS app is told its token at launch, so it cannot
reconnect, and the script has no command of its own for a web page's address.

**Desktop**

```bash
python3 scripts/agent-e2e.py --wait 200 --restart --launch './gradlew -Pdev -PsampleAgent :sample:run --console=plain -q'
```

**Android** (emulator; `<serial>` from `adb devices`). Only the debug APK contains the agent.

```bash
./gradlew :sample:androidApp:assembleDebug
adb -s <serial> install -r sample/androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb -s <serial> reverse tcp:47817 tcp:47817  # another host port: tcp:47817 tcp:<port>, and pass --port to the script
give='adb -s <serial> shell "run-as com.mikepenz.uisdk.sample sh -c \"umask 077; mkdir -p files && cat > files/ui-sdk-agent-token\"" < {token_file}'
python3 scripts/agent-e2e.py --restart --reconnect "$give" \
  --launch "$give && adb -s <serial> shell am start -W -S -n com.mikepenz.uisdk.sample/com.mikepenz.uisdk.sample.android.MainActivity"
```

**iOS simulator** (Apple silicon; `<udid>` of a booted one). The script builds the framework (with `-PsampleAgent`) and the SwiftUI shell in
[`sample/iosApp`](../sample/iosApp) with `swiftc` and installs the app.

```bash
scripts/ios-sample.sh <udid>
python3 scripts/agent-e2e.py --launch 'SIMCTL_CHILD_UI_SDK_AGENT_TOKEN="$(cat {token_file})" SIMCTL_CHILD_UI_SDK_AGENT_PORT={port} xcrun simctl launch --terminate-running-process <udid> com.mikepenz.uisdk.sample'
```

**Web.** Only a build with `-PsampleAgent` can connect; it goes to `sample/build/wasmDemoAgent`. The public demo
(`:sample:wasmDemo` without the property) contains no agent code.

```bash
./gradlew :sample:wasmDemo -PsampleAgent
python3 -m http.server 8790 --bind 127.0.0.1 --directory sample/build/wasmDemoAgent   # in another terminal
python3 scripts/agent-e2e.py --launch '"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --user-data-dir="$(mktemp -d)" --no-first-run "http://127.0.0.1:8790/index.html#agentToken={token}&agentPort={port}"'
```

An iOS or Android app stays running after the script and keeps dialling the port with its old token, which the next host
reports as a handshake that did not complete. Stop it first (`xcrun simctl terminate <udid> com.mikepenz.uisdk.sample`,
`adb -s <serial> shell am force-stop com.mikepenz.uisdk.sample`).

## Not supported

Not supported: screenshots (run it beside Compose Hot Reload's MCP for pixels), physical iOS devices, WebMCP.
