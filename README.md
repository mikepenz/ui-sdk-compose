# ui-sdk-compose

**Headless behaviors and unstyled components for Compose Multiplatform.** A Kotlin port of [ui-sdk](https://ui-sdk.dev) (Vercel Labs).

This is an unofficial port. It is not affiliated with or endorsed by Vercel.

You get focus management, keyboard navigation, selection, typeahead, popups and layers, drag and resize, and accessibility
semantics for 52 components. You decide every color, size, shape and animation.

![The sample app's task list, a pseudo design system built on the library](site/assets/screens/tasks-light.png)

- **No Material.** Only Compose `runtime`, `foundation` and `ui`. The library draws nothing: parts take a `Modifier` and hand
  your content an immutable state object to style from.
- **Behaviors first.** Tested state machines in pure Kotlin, bound to Compose with `remember*` and `Modifier`, then assembled into components.
- **Yours to extend.** Draw a part with your own element, or [build a component of your own](site/content/guides/build-your-own-component.md) from the same public pieces and check it with `ui-sdk-testing`.
- **Predictable if you know ui-sdk.** Same part names, same change reasons, same controlled/uncontrolled contract. See [differences from ui-sdk](#differences-from-ui-sdk).
- **Made for coding agents too.** Agents can [drive the running app](#agent-bridge), and it ships [agent skills](skills/), [`AGENTS.md`](AGENTS.md) and `llms.txt` files.

> **Status:** version `0.5.1`, not published to a remote Maven repository (you can [publish it to `mavenLocal()`](#from-mavenlocal)). The library tests run on the JVM, the iOS simulator, Android
> (`apksim`, a Mac-only preview of the Android CLI) and wasmJs in headless Chrome ([how](docs/TESTING.md)). The sample app also runs in the browser, as the documentation site's live demo under `/demo/`. Read
> [known gaps](docs/GAPS.md) before you depend on it.

## Install

There are two ways: a composite build, which compiles this checkout as part of your build, or artifacts you publish to `mavenLocal()`.
Use one of them: while `includeBuild` is in your settings, Gradle substitutes the checkout for the coordinates and ignores what you published.

### As a composite build

```kotlin
// settings.gradle.kts of your app
includeBuild("../ui-sdk-compose")   // path to this repository
```

```kotlin
// build.gradle.kts of your Kotlin Multiplatform module
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings -compose and -core
        }
    }
}
```

### From mavenLocal

Publish all library modules for all targets (on macOS, because of the iOS targets; without `-Pdev`, which would publish only the
JVM and Android variants). Nothing is signed and no credentials are needed:

```sh
./gradlew publishToMavenLocal
```

Then depend on the same coordinates, without `includeBuild`:

```kotlin
// settings.gradle.kts of your app
dependencyResolutionManagement {
    repositories {
        mavenLocal { content { includeGroup("com.mikepenz.uisdk") } } // only this library comes from mavenLocal
        google()
        mavenCentral()
    }
}
```

```kotlin
// build.gradle.kts of your Kotlin Multiplatform module
commonMain.dependencies {
    implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
    // implementation("com.mikepenz.uisdk:ui-sdk-agent:0.5.1") // the agent bridge, for debug builds only
}
```

The agent host is published too, as a self-contained jar you can point your agent client at (use the absolute path):
`~/.m2/repository/com/mikepenz/uisdk/ui-sdk-agent-host-jvm/0.5.1/ui-sdk-agent-host-jvm-0.5.1-all.jar`.
A Gradle build can resolve it as `com.mikepenz.uisdk:ui-sdk-agent-host-jvm:0.5.1:all`; a composite build does not provide that file
(build it with `./gradlew :ui-sdk-agent-host:hostJar`). Give each publish of changed code a new version (`version` in `gradle.properties`): Gradle may keep serving
cached artifacts for one it has already seen.

### Requirements of your app

- **JDK 25 or newer.** The JVM and Android classes are compiled to Java 25 bytecode.
- **Kotlin 2.5.0 and Compose Multiplatform 1.13.0**, from the `com.mikepenz:version-catalog:0.25.1` catalog this build uses.
- **Android:** `compileSdk` 37.2 or newer (the artifacts require it) and `minSdk` 37.

## Quick start

Put `UiSdkRoot` (from `ui-sdk-components`) once at the root of your UI. It brings, in order, `ProvideIsApple` (`mod+k` is ⌘ on macOS and iOS), `InputModalityProvider` (focus rings show at the right time), `ShortcutHost` and `PopupHost` (**every popup-based component must be below it**); pass `overlayHost` and `toastRegion` for `confirm()` and toasts.

<!-- The Kotlin examples below are compiled and driven with real input by sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/DocSnippetsTest.kt. -->
```kotlin
@Composable
fun App() {
    UiSdkRoot {
        Screen()   // your app
    }
}
```

Then use a component. Give each part a size and draw it from its state:

```kotlin
// Uncontrolled: the component owns the state, seeded from defaultChecked.
Switch(
    Modifier.size(40.dp, 24.dp),
    defaultChecked = true,
    onCheckedChange = { checked, details -> println("$checked via ${details.reason} (${details.source})") },
) {
    SwitchThumb { state -> Box(Modifier.size(20.dp).background(if (state.checked) Color.Green else Color.Gray)) }
}

// Controlled: you store the value; call details.cancel() to refuse a change.
var on by remember { mutableStateOf(false) }
Switch(checked = on, onCheckedChange = { c, _ -> on = c }) { Box(Modifier.size(24.dp)) }
```

## Components

| Group | Components |
|---|---|
| Forms | Button, Input, Field, Password Input, Number Input, OTP Input, Token Input, File Input, Switch, Checkbox, Toggle, Radio, Segmented Control, Slider, Rating |
| Selection and menus | Select, Combobox, Autocomplete, Command, Menu, Menubar, Trigger Menu |
| Overlays | Popover, Dialog, Alert Dialog, Drawer, Tooltip, Hover Card, Toast |
| Navigation | Tabs, Toolbar, Stepper, Pagination, Navigation Menu |
| Data display | Tree, Carousel, Waterfall, Resizable, Timeline, Progress, Meter, Avatar, Separator |
| Date and color | Calendar, Date Picker, Date Input, Time Input, Color Picker |
| Layout and utilities | Accordion, Collapsible, Image Cropper, Preferences |

One documentation page each, with compiled examples, API tables and keyboard behavior, is in [`site/content/components/`](site/content/components/).

## Your own components

- A part that emits an element takes `render`: your design system's element becomes the part, with its behavior and semantics.
- A component ui-sdk does not have is behaviors plus a definition (`PrimitiveBuilder`, `Modifier.uiPart`): named parts that
  screen readers, agents and `checkPattern(root, definition)` read.

The guide is [build your own component](site/content/guides/build-your-own-component.md).

## Modules

| Artifact (`com.mikepenz.uisdk`) | Directory | Contents |
|---|---|---|
| `ui-sdk-core` | `core/` | Pure Kotlin state machines and math; depends on `kotlinx-coroutines-core` only |
| `ui-sdk-compose` | `compose/` | `remember*` and `Modifier` bindings, `PopupHost`, interaction state, semantics |
| `ui-sdk-components` | `components/` | The 52 components as unstyled parts |
| `ui-sdk-testing` | `testing/` | Accessibility pattern checks for your tests ([testing guide](site/content/guides/testing.md#the-testing-kit)) |
| `ui-sdk-agent` | `agent/` | The [agent bridge](#agent-bridge) in the app, for debug builds |
| `ui-sdk-agent-protocol` | `agent-protocol/` | Its wire protocol and tool schemas |
| `ui-sdk-agent-host` | `agent-host/` | The MCP server on your computer (a jar, not an app dependency) |
| `sample` (not published) | `sample/` | A desktop and browser app with a small design system on top, plus functional UI tests |

## Documentation

| | |
|---|---|
| Website | Sources in [`site/`](site/README.md); build it locally with the commands below |
| Guides | [`site/content/start/`](site/content/start/) and [`site/content/guides/`](site/content/guides/) |
| Public API index | [`docs/API-INDEX.md`](docs/API-INDEX.md) |
| Architecture and conventions | [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), [`docs/COMPONENTS.md`](docs/COMPONENTS.md) |
| Testing | [`docs/TESTING.md`](docs/TESTING.md) |
| Known gaps | [`docs/GAPS.md`](docs/GAPS.md) |

```sh
python3 scripts/build-site.py --check      # validate includes, links and page sections
python3 scripts/build-site.py              # build into site/dist (Python 3 standard library only)
python3 -m http.server 8000 --bind 127.0.0.1 --directory site/dist
```

The GitHub Pages workflow is in [`.github/workflows/pages.yml`](.github/workflows/pages.yml) and deploys on a push to `main`.

## Agent bridge

A coding agent can operate your running app on desktop, Android, iOS and the web through its components, with three MCP tools and replies of a few
hundred characters instead of screenshots:

```text
ui_act {"steps":[{"on":"Priority","do":"set","value":"High"},{"on":"Urgent","do":"set","value":true},{"on":"Notes","do":"set","value":"Created by an agent"}]}
ok 3/3
changed: e25 "Notes" "" -> "Created by an agent"
changed: e26 "Priority" Medium -> High
changed: e29 "Urgent" off -> on
```

1. In debug builds, depend on `com.mikepenz.uisdk:ui-sdk-agent` and connect with the host's token, new on every run of the host ([setup per platform](site/content/agents/bridge.md)).
2. `./gradlew -Pdev :ui-sdk-agent-host:hostJar`, then add the host to `.mcp.json` ([example](agent-host/mcp.example.json)).
3. Give the agent the [driving skill](skills/ui-sdk-compose-drive-apps/SKILL.md).

Components also offer named actions (`accordion.openAll`, or your own), which run only when the app lists them in `AgentPolicy(actions = ...)`.

It is a development tool: whoever holds the token can operate the app, so do not ship it. Controls marked `agentConfirm` are refused unless your
policy approves them. Design and limits: [`docs/AGENT-BRIDGE.md`](docs/AGENT-BRIDGE.md).

## For coding agents

- **In your app:** copy [`skills/ui-sdk-compose/`](skills/ui-sdk-compose/) into your project's `.claude/skills/` (or `~/.claude/skills/`).
  It routes an agent to setup, component recipes, styling, testing, popup rules and making the app agent-ready.
  [`skills/ui-sdk-compose-drive-apps/`](skills/ui-sdk-compose-drive-apps/) teaches it to operate the running app.
- **In this repository:** agents read [`AGENTS.md`](AGENTS.md) and the contributor skill in
  [`.agents/skills/`](.agents/skills/).
- **From the website:** `/llms.txt`, `/llms-full.txt`, a `.md` version of every page, both skills and [`/agent-tools.json`](docs/agent-tools.json).

## Differences from ui-sdk

The 56 React components of ui-sdk map to 52 components here: Scroll Area is not ported, and Label, Textarea and Listbox are
`FieldLabel`, `Input(multiline = true)` and `rememberOptionList`. Most other differences are individual options or parts, listed in
[`docs/GAPS.md`](docs/GAPS.md). ui-sdk's agent bridge (`createAgent`, `snapshot`, `act`) has its counterpart in
[`docs/AGENT-BRIDGE.md`](docs/AGENT-BRIDGE.md).

## Build and test

Run from the repository root. `-Pdev` restricts the build to the JVM target; omit it to compile all targets.

```sh
./gradlew publishToMavenLocal   # all library modules into ~/.m2 (see Install)
./gradlew -Pdev jvmTest ktlintCheck verifyNoMaterial
./gradlew compileKotlinIosSimulatorArm64 compileKotlinIosArm64 compileKotlinWasmJs compileAndroidMain
./gradlew :ui-sdk-components:iosSimulatorArm64Test   # library tests on the iOS simulator
scripts/apksim-tests.sh                              # ... on Android (apksim, Mac-only preview; emulator: docs/TESTING.md)
scripts/wasm-tests.sh                                # ... on wasmJs in headless Chrome
./gradlew :sample:run        # the desktop sample
./gradlew :sample:wasmDemo   # the browser demo, into sample/build/wasmDemo (no npm; emoji and CJK fonts included)
./gradlew :sample:androidApp:assembleDebug   # the sample on Android
scripts/ios-sample.sh        # the sample for the iOS simulator
```

Do not use the `check` task: it also pulls in `wasmJsTest`, which installs npm packages.

## License

[Apache-2.0](LICENSE). A port of [ui-sdk](https://ui-sdk.dev) by Vercel Labs; portions derived from it are Copyright 2026 Vercel, Inc.
See [NOTICE](NOTICE). Unofficial: not affiliated with or endorsed by Vercel.

Contributions: [CONTRIBUTING.md](CONTRIBUTING.md). Security reports: [SECURITY.md](SECURITY.md).
