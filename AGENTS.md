# AGENTS.md

ui-sdk-compose is a Kotlin Compose Multiplatform port of [ui-sdk](https://ui-sdk.dev) (Vercel Labs): headless, unstyled UI behaviors (focus, keyboard
navigation, selection, popups and layers, drag, typeahead, accessibility semantics) and 52 components built from them. It is the layer beneath a design
system, not a design system. Everything visual is the consumer's job.

## How it fits together

| Module (Gradle project, directory) | What it is |
|---|---|
| `:ui-sdk-core` (`core/`) | **Behaviors**: pure Kotlin state machines and math (`createRovingFocus`, `createOptionList`, `createPopup`, ...). No Compose |
| `:ui-sdk-compose` (`compose/`) | **Bindings**: `rememberX` + `Modifier.xItem(...)` for each behavior, interaction state, `PopupHost`, semantics (`uiRole`) |
| `:ui-sdk-components` (`components/`) | **Components**: behaviors assembled into unstyled parts (`Select`, `SelectTrigger`, ...). Parts expose an immutable state object and a `uiSlot`; they draw nothing |
| `:ui-sdk-testing` (`testing/`) | **Checks** for tests: `checkPattern` (a pattern, or a component's `PrimitiveDefinition`), `checkDirection`, `announcements`, `onSlot` |
| `:ui-sdk-agent`, `-protocol`, `-host` (`agent*/`) | **Agent bridge** for debug builds: `UiAgent`, the wire protocol, the MCP server (`docs/AGENT-BRIDGE.md`) |
| `:sample` (`sample/`) | Proof app (desktop and wasmJs live demo) with a pseudo design system layered on the SDK, plus UI tests and the compiled documentation snippets |

Packages: `com.mikepenz.uisdk.core|compose|components.<area>`, `com.mikepenz.uisdk.testing`, `com.mikepenz.uisdk.agent`. Group `com.mikepenz.uisdk`, version `0.5.1`. Targets: Android, JVM, iOS (arm64, simulator arm64), wasmJs.
Names mirror ui-sdk (`createSelection` -> `SelectionState` + `rememberSelection`, `data-slot` -> `uiSlot`, `onValueChange(value, details)` -> `ChangeDetails<Reason>`).

## Principles

- **No Material, no looks.** No color, shape, ripple or `dp` that is only decoration. Expose state, never draw it.
  Containers are the one layout exception: `Field`, `TabsList` (a row when horizontal) and popup contents (`DialogContent`, `MenuContent`, ...) stack their children in a `Column`/`Row`; `render`, or your own single layout inside, replaces it.
- **Behaviors first.** Reuse a core state machine or a compose binding before writing interaction logic; if a binding is missing, add it `internal` in your package and say so.
- **Value ownership as in ui-sdk.** `null` is uncontrolled (`Controlled(null)` is controlled and empty, for nullable values); the callback runs first and may `cancel()`; every component has its own `Reason` enum.
- **Verified by real input.** Every behavior and component has tests that press keys and pointers and assert semantics, callbacks, reasons, controlled/uncontrolled, disabled.
- **Small, predictable APIs** with one shape across components (root + part scope + state objects + slots + controller).

## Read first

1. `docs/ARCHITECTURE.md`: modules and the conventions reviewers check.
2. `docs/COMPONENTS.md`: the binding conventions for everything in `:components`.
3. `docs/AGENT-GUIDE.md`: which behavior for which need, how to build a component, styling, controlled state, gotchas (section 6), rules for changes (section 8).
4. `docs/API-INDEX.md`: every public name, per component parts, slots, reasons, controller. Look names up here; do not guess.
5. `docs/GAPS.md`: what is not ported. `docs/TESTING.md`: test layout, helpers, commands.
6. The ui-sdk page of what you port: `https://ui-sdk.dev/docs/core/behaviors/<kebab-name>`, `https://ui-sdk.dev/docs/react/components/<slug>`.

## Rules

- **Gradle only, never npm.** Web test and bundling tasks would run a yarn install, so the build refuses them unless `-PallowNpmInstall` is passed (containers and CI only). `-Pdev` limits the build to the JVM target (fast loop); omit it for all targets. Do not run two Gradle builds on one checkout at once.
- **Verify before a pull request:**
  - `./gradlew jvmTest verifyNoMaterial ktlintCheck`
  - Compile the other targets without `-Pdev`, per module (`:ui-sdk-core`, `:ui-sdk-compose`, `:ui-sdk-components`):
    `./gradlew :ui-sdk-core:compileKotlinIosSimulatorArm64 :ui-sdk-core:compileKotlinIosArm64 :ui-sdk-core:compileKotlinWasmJs :ui-sdk-core:compileAndroidMain` (same for the other library modules).
  - **Never the `check` aggregate** (it pulls `wasmJsTest`, which installs npm packages). The library and agent tests also run on the iOS simulator
    (`iosSimulatorArm64Test`), Android (`scripts/apksim-tests.sh`) and wasmJs in headless Chrome (`scripts/wasm-tests.sh`);
    run them when behavior can depend on the platform (`docs/TESTING.md`). Run the full Android emulator suite (`scripts/android-tests.sh <serial>`, hours) only when a maintainer asks for it. `iosArm64` and `:sample` outside the JVM are compile-checked only.
    Say in the pull request which platforms ran.
  - Fast loop: `./gradlew -Pdev :ui-sdk-components:jvmTest --tests 'com.mikepenz.uisdk.components.switch.SwitchTest' ktlintCheck`.
- **Conventions (enforced):** `explicitApi()` (every public declaration has `public` and an explicit type); warnings are errors (discard ignored results with `val _ = ...`);
  ktlint with the curated `.editorconfig`; no Material (`verifyNoMaterial` fails on any Material artifact); KDoc on every public symbol; no TODOs in merged code.
- **Keys:** `onPreviewKeyEvent`, consume handled keys, `typedCodePoint` for typeahead, never physical keys. Primary modifier from `LocalIsApple` (`mod+k`).
- **Docs are compiled.** Kotlin examples in `README.md`, `docs/` and the site live in `sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/Snippets*Test.kt` inside
  `// region name` blocks with a test each; pages include them with `kotlin src="<path>#<region>"` (`site/content/`, generated by `scripts/build-site.py`). Change the snippet there first.
- Discuss before changing public API names or shapes, adding a component or a dependency.

## Add a component

1. Find the twin: `switch/Switch.kt` (value + press), `tabs/Tabs.kt` (roving), `select/Select.kt` (popup + listbox). Copy its structure and names.
2. Follow `docs/COMPONENTS.md`: package `components.<name>`, root `Name`, parts `NamePart` in a `@UiPartScope` scope, state `NamePartState`, `NameReason`, `rememberNameController()`, slots `"name"`/`"name-part"`.
3. Own the value with `rememberControllable`; bind behaviors from `:ui-sdk-compose`; semantics with `uiRole`; `rememberInteractionState` in every part.
   Element parts take `render`, part scopes expose `api`, and what an agent cannot press or set is a named action (`docs/COMPONENTS.md`, points 9 and 10).
4. Tests: `components/src/commonTest/kotlin/com/mikepenz/uisdk/components/<name>/<Name>Test.kt` driven by real input (see `docs/TESTING.md`).
5. Add the component to `docs/API-INDEX.md`, `docs/GAPS.md` if it deviates, and a site page; run the verification above.

## Skills

- `.agents/skills/ui-sdk-compose-write-code/` (internal): for agents changing this repository. Find the twin, load conventions, write, check, read it cold.
- `skills/ui-sdk-compose/` (shipped): for agents building UI **with** the library. Copy the folder into a consumer project's `.claude/skills/`; see `site/content/agents/skills.md`.
- Claude Code discovers both through the symlinks in `.claude/skills/`.

## Working rules

- Read the docs above before editing; look up names in `docs/API-INDEX.md`; if docs and code disagree the code wins, fix or report the doc.
- Never widen the public API unilaterally to get unblocked: implement the gap `internal` in your package and report it.
- Suspected library or ui-sdk bug: work around it, say so, add a minimal reproducing test (no app code), and let the person you work for decide whether to report it. Never file an issue without approval.
- Make every claim in docs true: check signatures, defaults, keys and slot names against source and tests. Do not commit unless asked.
