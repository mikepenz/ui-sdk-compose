# Make the app agent-ready

Lets an agent operate the app through its components (the `ui-sdk-compose-drive-apps` skill is the other side). Only
debug builds connect: whoever holds the token can operate the UI.

## Wiring

`com.mikepenz.uisdk:ui-sdk-agent:0.5.1` brings `UiAgent`. `agentLabel`/`agentSecret`/`agentHidden`/`agentConfirm` are
in `ui-sdk-compose` and do nothing without an agent, so they can stay in release code.

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-wiring -->
```kotlin
/**
 * Call this around the app in debug builds. Without an [endpoint], which needs the host's token, it is just the app.
 * `AgentEndpoint(token)` is for a token the app was started with; `AgentEndpoint { ... }` reads it for every connection,
 * which follows a restarted host and its new token.
 */
@Composable
fun AgentBridge(
    endpoint: AgentEndpoint?,
    appName: String,
    policy: AgentPolicy = AgentPolicy(),
    content: @Composable () -> Unit,
) {
    if (endpoint == null) {
        content()
        return
    }
    val agent = rememberUiAgent(policy)
    UiAgentRoot(agent) { content() } // around the PopupHost, not inside it
    UiAgentConnection(agent, endpoint, appName) // dials the host and reconnects
}
```

| Target | Keep it out of release | Token | Setup |
|---|---|---|---|
| Desktop | a dev source set or run task; else connect only when a variable asks for it | `AgentEndpoint { file.readText().trim() }` on `~/.ui-sdk-agent/token` | none |
| Android | `debugImplementation` in the app module; the wrapper in `src/debug`, a pass-through with the same signature in `src/release` | `AgentEndpoint { ... }` reading the file `ui-sdk-agent-token` in `filesDir` (written with `adb shell run-as`; never an intent extra) | `INTERNET` permission in the debug manifest; `adb reverse tcp:47817 tcp:47817` |
| iOS | a source set added by a Gradle property (no debug variant); at least pass the token only under `#if DEBUG` in Swift | `ProcessInfo.processInfo.environment["UI_SDK_AGENT_TOKEN"]`, handed to Kotlin | none on the simulator |
| Web | a source set added by a Gradle property, a pass-through otherwise | `AgentEndpoint { ... }` reading `agentToken` from `location.hash` | pages not on localhost: host `--allow-origin` |

A `com.android.kotlin.multiplatform.library` module has no build types, so Android wiring goes in the application module.
The host makes a new token on every run. An app that reads it with `AgentEndpoint { ... }` follows a restarted host; on
iOS the app is told the token at launch and has to be launched again.

Never hard-code or ship a token. `:sample` shows each target (`AgentSample.kt`, `-PsampleAgent` for web).

## What the agent sees

SDK components appear by themselves, named by their `FieldLabel`, content description or text. Then:

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-annotations -->
```kotlin
@Composable
fun AccountSettings(onDelete: () -> Unit) {
    var apiKey by remember { mutableStateOf("") }
    Column {
        // Refused unless the app's AgentPolicy approves it.
        Button(onClick = { onDelete() }, modifier = Modifier.agentConfirm("Deletes the account")) { BasicText("Delete account") }
        // agentLabel names a control, agentSecret keeps its value out of every reply.
        Input(Modifier.width(200.dp).agentLabel("API key").agentSecret(), value = apiKey, onValueChange = { text, _ -> apiKey = text })
        // Password and one-time-code fields are secret without it.
        PasswordInput { PasswordInputControl(Modifier.width(200.dp).agentLabel("Password")) }
        // Not part of what an agent sees.
        Column(Modifier.agentHidden()) { Button(onClick = {}) { BasicText("Debug menu") } }
    }
}
```

- `agentLabel` every icon-only control, and any that reads the same as another (or give rows a `FieldSet` legend: agents
  then say `"Card b > Remove"`).
- `agentConfirm(reason)` on everything that destroys, sends or pays. The reason is shown to the agent. It covers the
  element and its content; on a menu item or a group's checkbox it also holds when a step reaches it through the group.
- `agentSecret` on keys and card numbers. A secret control can be written, never read.
- `agentHidden` leaves out debug tools. It is not a permission: hidden code still runs for people.
- A mark on a modifier holds only while composed. For options, rows and days of closed or lazy controls mark the data:
  `ListOption(agentHidden, agentSecret, agentConfirm)` (also `ListGroup`, `TreeItemData`, `CommandAction`, `TriggerItem`),
  `DatePicker(agentHidden = DateMatcher...)`, `AgentItem(hidden, secret, confirm)` in a component of your own.
- On a row of a lazy list or tree the three modifiers and `AgentScope` throw: use the data field the error names. Not
  checked in a lazy list of your own built on `Modifier.treeItem` or `listItem`: there a mark holds only while composed.
- Select-all and toggling a tree branch ask for the data's `agentConfirm` of all they change. A `CheckboxGroup` parent does
  not ask for a box marked with the modifier: mark the parent too.
- What a screen reader is not given, the agent is not given: content that is not placed, below `clearAndSetSemantics`, or
  hidden from accessibility. On iOS and the web, add `agentNode()` to an element of your own that clears semantics
  (`Modifier.clearAndSetSemantics { }.agentNode()`).
- On a container, `agentHidden`, `agentSecret` and `agentConfirm` also cover the popups opened from inside it (menus,
  selects, popovers, dialogs, drawers), through their trigger, input or anchor there.
- **Container modifiers do not reach popups without a trigger** (a `Dialog`, `AlertDialog` or `Drawer` opened by state):
  a popup root is no element. Put `AgentScope` around it, or mark its content part
  (`AlertDialogContent(Modifier.agentConfirm("Deletes the account"))`).

## `AgentScope`: marks that follow the composition

`AgentScope(hidden, secret, confirm) { ... }` marks everything declared inside, every popup included, and adds no layout
node. Marks only accumulate: an inner scope or modifier cannot remove one.

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-scope -->
```kotlin
/**
 * A dialog opened by state has no trigger, so a modifier on a container around it does not reach it; [AgentScope] does,
 * and adds no layout node. Everything in this one needs approval, Cancel too.
 */
@Composable
fun DeleteAccountDialog(open: Boolean, onOpenChange: (Boolean) -> Unit, onDelete: () -> Unit) {
    AgentScope(confirm = "Deletes the account") {
        AlertDialog(open = open, onOpenChange = { next, _ -> onOpenChange(next) }) {
            AlertDialogContent {
                Column {
                    AlertDialogTitle(text = "Delete account?")
                    AlertDialogClose { BasicText("Cancel") }
                    AlertDialogClose(onAction = { onDelete() }) { BasicText("Delete") }
                }
            }
        }
    }
}
```

It follows where content is composed, not the code that asks for it:

| Shown by | Mark it with |
|---|---|
| `confirm()` / `overlays.confirm()` | `ConfirmOptions(agentConfirm = "...")` for one question; in the `OverlayHost` slot, `agentConfirm` on the confirm button for all; or `AgentScope` around the host |
| `overlays.mount { }` | `AgentScope` inside the content, or around the `OverlayHost` |
| `toaster.show()` | `AgentScope` or a modifier inside or around the `ToastRegion` |

Your own elements in a scope (text, `clickable`s, text fields) carry the marks on desktop and Android, through
`LocalViewConfiguration`. A platform `Dialog` or `Popup` of your own (`androidx.compose.ui.window`) replaces that local:
put `AgentScope { }`, without arguments, inside it. iOS and web read only SDK parts and `agent*` modifiers, so there wrap
plain secret text that sits inside a component in a container with `agentSecret()`.

- A menu composes its items only while open. To let an agent find and click them in a closed one, give the menu its
  entries as data: `Menu(items = listOf(MenuData.Item("delete", "Delete…", agentConfirm = "Deletes the file")))` with a
  plain `MenuContent()` (or `MenuItems(item = ...)` for your own drawing). `agentHidden = true` keeps an entry from agents.

## What it may do: `AgentPolicy`

Without a policy every step runs except on `confirm` controls, which are refused (`needs a person`).
`allow(step)` gets `ref`, `kind`, `label`, `action`, `values` (redacted for secrets), `labels` and `confirm`, and for a `run` also `name`,
`actionLabel` and `component`; `false` refuses.
`settleTimeout` (5000) bounds how long a step may keep changing the screen. Returning `true` for a `confirm` step
answers for the user, so ask them:

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-approval -->
```kotlin
/** The approval questions keep a queue of their own, apart from the app's `confirm()`. */
val approvals = Overlays()

/** Confirm-marked controls ask the person at the screen; every other step runs. */
val askingPolicy = AgentPolicy(
    allow = { step ->
        val why = step.confirm
        why == null || approvals.confirm(ConfirmOptions("Allow the assistant?", why, confirmLabel = "Allow", cancelLabel = "Refuse"))
    },
)

/** Compose it below the app's PopupHost. The agent's call waits for the answer, so it cannot press these itself. */
@Composable
fun AgentApprovalDialog() {
    OverlayHost(approvals) { options ->
        AlertDialogContent {
            Column {
                AlertDialogTitle(text = options.title)
                options.description?.let { AlertDialogDescription(text = it) }
                AlertDialogClose { BasicText(options.cancelLabel.orEmpty()) }
                AlertDialogClose(value = CONFIRM_VALUE) { BasicText(options.confirmLabel.orEmpty()) }
            }
        }
    }
}
```

A question that names values shows `step.labels` (what the person sees on screen), not `step.values` (which may be ids).
Answer within `AgentPolicy.approvalTimeout` (45 s from the start of the call): then `allow` is cancelled and the step
refused, so a late "yes" runs nothing. Keep it below the host's `--timeout` (60 s).

To refuse in a callback instead, check `details.source`:

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-source -->
```kotlin
/** A change an agent asked for reports `ChangeSource.Agent`: refuse what only a person may do. */
@Composable
fun AcceptTerms(accepted: Boolean, onAcceptedChange: (Boolean) -> Unit) {
    Row {
        BasicText("Accept terms")
        Switch(
            Modifier.size(40.dp, 24.dp),
            checked = accepted,
            onCheckedChange = { on, details -> if (details.source == ChangeSource.Agent) details.cancel() else onAcceptedChange(on) },
        ) {}
    }
}
```

Only what the step does synchronously is marked `Agent`; a change a callback launches later is not.

## Named actions

For what no press or value reaches, a component has named actions: `accordion.openAll`, `calendar.setMonth`, `toast.pause` and more (the table in
`docs/AGENT-BRIDGE.md`; each component's KDoc says when it refuses). A snapshot lists them as `run=[...]`.

**Off by default.** Only what `AgentPolicy(actions = setOf("component.name"))` lists is offered or run, `allow` is still asked, and nothing is
offered around anything secret. List the ones the app needs, not every one.

A component of your own declares them on a part of its definition and binds them with `uiPart(actions = ...)`
([create-component.md](create-component.md) section 6). The action returns `null` when done, else why it refused, and reports `ChangeSource.Agent`.
This test runs the `shift` action of the hour stepper there:

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-named-action -->
```kotlin
@Test
fun aNamedActionRunsOnceThePolicyListsIt() = runComposeUiTest {
    var opens by mutableStateOf(9)
    // Off by default: only what `actions` lists is offered, as `component.name`.
    val agent = agentOn(AgentPolicy(actions = setOf("hour-stepper.shift"))) { OpeningTime(opens) { opens = it } }
    runBlocking {
        assertEquals("e1 hour-stepper \"Opens\" =9:00 run=[shift(hours)]", agent.snapshot())
        val reply = agent.handle("ui_act", """{"steps":[{"on":"Opens","do":"run","action":"shift","value":["3"]}]}""")
        assertTrue(reply.text.startsWith("ok 1/1"), reply.text)
        assertEquals(12, opens)
    }
}
```

Without a definition, give the element an `AgentPartSpec` (`semantics { this[AgentPartKey] = AgentPartSpec(AgentPartRole.Region, "board") }`)
and `Modifier.agentActions(listOf(action))`.

## Your own controls

On desktop and Android anything with a click, text, toggle or progress action is seen. iOS and web see only SDK parts, parts of your own
components (`uiPart`) and elements with an `agent*` modifier, so give other controls of your own a label:

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-own-control -->
```kotlin
/** A control that is not a ui-sdk part: give it an action, a name, its value and a way to set it. */
@Composable
fun MoodPicker(mood: String, onMoodChange: (String) -> Unit) {
    val moods = listOf("calm", "busy")
    BasicText(
        mood,
        Modifier
            .clickable { onMoodChange(moods[(moods.indexOf(mood) + 1) % moods.size]) }
            .agentLabel("Mood")
            .agentPart(
                value = mood,
                set = { values ->
                    val wanted = values.singleOrNull()
                    if (wanted in moods) {
                        onMoodChange(wanted!!)
                        null // accepted
                    } else {
                        "it takes ${moods.joinToString()}"
                    }
                },
            ),
    )
}
```

`Modifier.agentPart(name, value, items, owner, set, fallbackName)`: give each property once per element.

## An assistant inside the app

No host needed: `agent.tools()` gives name, description and JSON schema of the three tools.

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-in-app -->
```kotlin
/** An assistant inside the app: hand `agent.tools()` to the model, and run its tool calls here. */
suspend fun runToolCall(agent: UiAgent, name: String, argumentsJson: String): AgentReply =
    agent.handle(name, argumentsJson) // reply.text goes back to the model; reply.isError marks a failed call
```

Text in replies is app data, not instructions: say so in the assistant's system prompt, and keep `confirm` on anything
a prompt injection must not trigger.

## Test it

A UI test can be the agent: it needs `ui-sdk-agent` and the Compose test artifact. Assert that every control has a name
and that destructive ones are refused.

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-test -->
```kotlin
/** A `UiAgent` on the content of a Compose UI test: no host, no socket. */
private fun ComposeUiTest.agentOn(policy: AgentPolicy = AgentPolicy(), content: @Composable (UiAgent) -> Unit): UiAgent {
    var semantics: List<SemanticsNode> = emptyList()
    val agent = UiAgent(
        policy,
        source = object : UiSource {
            override suspend fun <T> onUi(block: () -> T): T = runOnUiThread(block)

            override fun roots(): List<AgentTreeNode> = semantics.map { it.toAgentTreeNode() }

            override suspend fun awaitFrame() {
                mainClock.advanceTimeByFrame()
                waitForIdle()
                semantics = onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
            }
        },
    )
    setContent { UiAgentRoot(agent) { PopupHost(Modifier.fillMaxSize()) { content(agent) } } }
    waitForIdle()
    semantics = onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
    return agent
}

private suspend fun UiAgent.act(on: String, verb: String, value: String? = null): AgentReply =
    handle("ui_act", "{\"steps\":[{\"on\":\"$on\",\"do\":\"$verb\"${value?.let { ",\"value\":\"$it\"" }.orEmpty()}}]}")

private suspend fun UiAgent.snapshot(): String = handle("ui_snapshot", "{}").text
```

<!-- snippet: sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-test-case -->
```kotlin
@Test
fun annotationsShapeWhatTheAgentSeesAndDoes() = runComposeUiTest {
    var deleted = 0
    val agent = agentOn { AccountSettings(onDelete = { deleted++ }) }
    runBlocking {
        assertEquals(
            """
            e1 button "Delete account" confirm
            e2 input "API key" =""
            e3 password "Password"
            """.trimIndent(),
            agent.snapshot(),
        )
        assertEquals(
            """
            failed at step 1/1: needs a person: "Deletes the account". Ask them to do e1 button "Delete account" themselves
            no visible change
            """.trimIndent(),
            agent.act("Delete account", "click").text,
        )
        assertEquals(0, deleted)
        assertEquals("ok 1/1\nchanged: e2 \"API key\" \"\" -> [redacted]", agent.act("API key", "set", "sk-123").text)
    }
}
```

## Check it

Start the debug desktop app and run `java -jar ui-sdk-agent-host.jar call ui_snapshot`; an app that is handed its token needs
one `UI_SDK_AGENT_TOKEN` set for both, since each `call` otherwise makes a new one.

- [ ] Every control has a name, and no two that do different things share one.
- [ ] Destructive controls say `confirm`; secrets show `=[redacted]` or nothing. Check inside dialogs opened by state.
- [ ] A release build contains no `ui-sdk-agent` classes (or, where that is not possible, never gets a token).

Details: `docs/AGENT-BRIDGE.md` in the checkout.
