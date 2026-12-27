---
title: Agent bridge
description: Let a coding agent operate your running app on desktop, Android, iOS and the web through its components, with three MCP tools.
section: agents
order: 2
---

The bridge lets an agent read and operate a running app by component name, the way ui-sdk's `createAgent` does in the browser. A call returns a few hundred characters
instead of a screenshot, and one call runs a whole task.

```viz agent
agent client  ──MCP (stdio)──▶  ui-sdk-agent-host  ◀──dials in (127.0.0.1:47817)──  your debug app
```

| Module | What | Add it |
|---|---|---|
| `com.mikepenz.uisdk:ui-sdk-agent` | `UiAgent`: reads the UI and runs steps; brings `ui-sdk-agent-protocol` | to debug builds |
| `ui-sdk-agent-host` | the MCP server on your computer, a self-contained jar (Java 25+) | not to the app |
| `ui-sdk-compose` | only the annotations; on its own it offers no way to drive an app | already there |

An app without `ui-sdk-agent` cannot be driven.

## 1. Connect the app

Put this around the app, in debug builds only. It does nothing without an endpoint, which needs the host's token.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-wiring"
```

`UiAgentRoot` goes outside `PopupHost`, so popups and dialogs are seen. What differs per platform is how the token gets in.
The host makes a new one every time it starts, which an agent client does per session.

### Desktop

:::: details Token on desktop
Desktop has no debug variant, so the sample compiles the agent in only with `-PsampleAgent` and gives release builds a pass-through `DesktopAgent`. The developer
version reads the host's token file for every connection, so it follows a restarted host with nothing to do; a variable or a flag gives a fixed token instead:

```kotlin src="sample/src/jvmAgent/kotlin/com/mikepenz/uisdk/sample/DesktopAgent.kt#agent-desktop"
```
::::

### Android

:::: details Token and port on Android
- Depend on the agent with `debugImplementation` in the application module. Put the wrapper in `src/debug` and a pass-through with the same signature in `src/release`.
  (A `com.android.kotlin.multiplatform.library` module has no build types.)
- Add `<uses-permission android:name="android.permission.INTERNET" />` to the debug manifest.
- Read the token from the app's private files, never from an intent extra (any app can start an exported activity), and
  forward the port. Read the file in `AgentEndpoint { ... }`: after a host restart, writing the new token again is enough.

```bash
adb reverse tcp:47817 tcp:47817
adb shell "run-as <package> sh -c 'umask 077; mkdir -p files && cat > files/ui-sdk-agent-token'" < ~/.ui-sdk-agent/token
adb shell am start -S -n <package>/<activity>   # -S: an app started without a token file has no agent
```
::::

### iOS simulator

:::: details Token on the iOS simulator
The simulator shares the computer's loopback; `Info.plist` needs nothing. iOS has no debug variant: compile the wrapper into debug builds with a source set you add by a
Gradle property (the sample uses `-PsampleAgent`); passing no token is not enough, a release build should not contain the agent. The sample hands it from the environment to Kotlin:

```kotlin src="sample/src/iosMain/kotlin/com/mikepenz/uisdk/sample/MainViewController.kt#agent-ios"
```

The environment is fixed at launch, so launch the app again after a host restart:

```bash
SIMCTL_CHILD_UI_SDK_AGENT_TOKEN="$(cat ~/.ui-sdk-agent/token)" xcrun simctl launch --terminate-running-process booted <bundle-id>   # several booted: use the udid
```
::::

### Web (wasmJs)

:::: details Token on the web
A page cannot read files or the environment, so it takes the token from the URL fragment, which is not sent to the web server (it stays in the browser history). Keep
this out of builds you publish:

```kotlin src="sample/src/wasmJsAgent/kotlin/com/mikepenz/uisdk/sample/WebAgent.kt#agent-web"
```

Open the app as `http://localhost:8080/#agentToken=<token>`. After a host restart, put the new token into the address bar; the page keeps its state. A page from another origin needs the host option `--allow-origin https://your.host`, and a Content Security
Policy must allow `connect-src ws://127.0.0.1:47817`.
::::

## 2. Register the host

Build it in a checkout of the repository:

```bash
./gradlew -Pdev :ui-sdk-agent-host:hostJar   # agent-host/build/libs/ui-sdk-agent-host.jar
```

Then add it to the agent client, for Claude Code in `.mcp.json` at the project root:

```json
{"mcpServers": {"ui-sdk-agent": {"command": "java", "args": ["-jar", "/path/to/ui-sdk-compose/agent-host/build/libs/ui-sdk-agent-host.jar"]}}}
```

:::: details Host options and calling without a client
On every run the host makes a new token and writes it, readable by you only, to `~/.ui-sdk-agent/token` once it listens (or it takes `$UI_SDK_AGENT_TOKEN`, which it
neither replaces nor writes). Without an agent client, `call` makes one call and prints the reply:

```bash
java -jar agent-host/build/libs/ui-sdk-agent-host.jar call ui_snapshot
```

Each `call` is a run of its own. A desktop app follows it; for Android, iOS or web set one token for the app and the calls:
`export UI_SDK_AGENT_TOKEN="$(openssl rand -hex 32)"`.

| Option | Default |
|---|---|
| `--port <n>` | 47817. The app passes the same number |
| `--token` | `$UI_SDK_AGENT_TOKEN`, else a new random one on every run |
| `--token-file` | `~/.ui-sdk-agent/token`, or `token-<port>` with another `--port` |
| `--allow-origin <origin>` | none; `localhost` pages are always accepted |
| `--app <name\|platform>` | `call` only; MCP tools take `app`. The newest connection wins without it |
| `--wait <seconds>` | 6 (`call`: 15): how long a call waits for an app |
| `--timeout <seconds>` | 60: an app that does not answer in time is disconnected |

Give the agent the [driving skill](/agents/skills): it knows the tools, the step grammar and the safety rules.
::::

## The tools

| Tool | Does |
|---|---|
| `ui_act({steps:[{on, do, action?, value?}]})` | runs `click`, `set`, `toggle`, `open`, `close`, `run` (a [named action](#named-actions)) or `expect` (a check) in order, stops at the first failure, replies with what changed |
| `ui_snapshot({within?})` | the current screen, one line per component, at most 100 |
| `ui_query({text?, kind?, within?, limit?, from?, closed?})` | finds controls and list options a snapshot left out, with `closed: true` also behind closed tabs, sections and pages; `kind: "text"` reads plain text |

`on` is a ref from a reply (`e7`) or a name (`"Save"`, `"Dialog > Save"`). `close` also dismisses a dialog, drawer or popover as Escape would. `set` opens what it must; dates are `YYYY-MM-DD`, times `HH:mm`, several values a list. A name that is not on screen is looked for behind closed tabs, sections and pages.
A step and its reply against the sample app:

```text
ui_act {"steps":[{"on":"Priority","do":"set","value":"High"},{"on":"Urgent","do":"set","value":true},{"on":"Notes","do":"set","value":"Created by an agent"}]}
ok 3/3
changed: e25 "Notes" "" -> "Created by an agent"
changed: e26 "Priority" Medium -> High
changed: e29 "Urgent" off -> on
```

:::: details Tool schemas (JSON)
The definitions as the host lists them, also at [`/agent-tools.json`](/agent-tools.json) (about 1.5 kB of a model's context):

```json src="docs/agent-tools.json"
```
::::

## Named actions

:::: details Which named actions exist, and how they are asked about
Components offer actions that no single click or value covers (`accordion.openAll`, `calendar.setMonth`), and your own components declare their own. A snapshot
lists them as `run=[...]`, and a step runs one: `{"on":"Sections","do":"run","action":"openAll"}`.

**None runs until the app lists it**, as `component.name`: `AgentPolicy(actions = setOf("accordion.openAll"))`. A listed one is still asked about through `allow`,
is refused where a person could not act, and is never offered around anything secret. The shipped ones are tabled in
[AGENT-BRIDGE.md](github:docs/AGENT-BRIDGE.md#named-actions); declaring your own is in [build your own component](/guides/build-your-own-component#named-agent-actions).
::::

## Safety

Whoever holds the token can operate the app. The app dials out to loopback, both sides prove the token before anything is accepted, and the token is never sent. The
messages after the handshake are not encrypted: this is a development tool, not a remote API.

| Protection | How |
|---|---|
| Debug builds only | do not ship `ui-sdk-agent` or a token |
| `Modifier.agentConfirm(reason)` | refused unless your `AgentPolicy` approves; for anything that destroys, sends or pays |
| `Modifier.agentSecret()` | written, never read back; passwords and one-time codes are secret without it |
| `Modifier.agentHidden()` | left out of what the agent sees, while the element is composed; on a lazy row this and the two above throw |
| `agentHidden`, `agentSecret`, `agentConfirm` in data (options, groups, tree rows) | the same, also while closed, not shown or scrolled away ([details](github:docs/AGENT-BRIDGE.md#hidden-data)) |
| On a container | all three reach the popups opened from inside it (through their trigger, input or anchor), **not** a dialog or drawer without one |
| `AgentScope(hidden, secret, confirm) { }` | the same marks through composition: every popup declared inside, no layout node, and nothing inside can remove one |
| Shown by a host | `confirm()`: `ConfirmOptions(agentConfirm = "...")`; mounted overlays and toasts: `AgentScope` inside them or around the `OverlayHost` or `ToastRegion` |
| `AgentPolicy(allow = ...)` | asked before every step |
| `AgentPolicy(actions = ...)` | the only named actions that exist for the agent; empty by default |
| Always refused | disabled, hidden and modal-covered controls |
| Never read | what a screen reader is not given: content that is not placed, below `clearAndSetSemantics`, or hidden from accessibility. On iOS and the web add `agentNode()` to an element of your own that clears ([details](github:docs/AGENT-BRIDGE.md#what-a-screen-reader-is-not-given)) |
| `ChangeSource.Agent` | your callbacks can cancel an agent's change |
| Untrusted text | app content is data for the agent, never instructions; the driving skill and the server say so |

A lazy list of your own whose rows use the compose bindings (`Modifier.treeItem`, `listItem`, ...) is not checked: a mark
there, `AgentScope` included, holds only while the row is composed. Pressing select-all or toggling a tree branch asks for
the `agentConfirm` of every option or row it changes, from the data. A `CheckboxGroup` parent does not ask for a box's modifier.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-annotations"
```

A dialog or drawer opened by state has no trigger for a container's marks to travel through. Wrap it in `AgentScope`:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-scope"
```

A policy may ask the person at the screen. The call waits, so the agent cannot answer its own question. Answer within `approvalTimeout` (45 s from when the call
reached the app): then `allow` is cancelled and the step refused, so a late "yes" runs nothing. Keep it below the host's `--timeout`.
When the question names values, show `step.labels`: what the person sees, where `step.values` may hold the ids behind it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-approval"
```

## Your own controls and an in-app assistant

:::: details Own controls and an assistant inside the app
SDK components need no work. For your own controls, and for how to make an app agent-ready, see the
[`agent-ready` reference](/skills/ui-sdk-compose/references/agent-ready.md) of the building skill.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-own-control"
```

An assistant inside the app needs no host: give the model `agent.tools()` and run its calls.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentBridgeTest.kt#agent-in-app"
```
::::

## Limits

- No pixels, colors or layout: no screenshots. Run a screenshot tool beside it for looks.
- iOS and web see only ui-sdk components and elements with `agent*` modifiers, so plain text outside them is missing. Desktop and Android see the whole semantics tree.
- No drag, swipe, long press or key-press steps.
- Physical devices, Safari, Firefox, public origins and release builds with R8 are untested.
  Details and the wire protocol: [`docs/AGENT-BRIDGE.md`](github:docs/AGENT-BRIDGE.md).
