# ui-sdk-compose architecture

Port of https://ui-sdk.dev (Vercel Labs) to Kotlin Compose Multiplatform. ui-sdk = *behaviors* (headless logic: focus,
selection, popups, drag, a11y) + *primitives* (behaviors composed into parts) + *components* (unstyled, `data-slot` hooks).

## Modules (group `com.mikepenz.uisdk`, version 0.5.1, explicitApi, warnings = errors, ktlint, NO Material)
| Module | Contents | Rules |
|---|---|---|
| `:core` | Pure Kotlin (no Compose): state holders, matchers, math. `commonMain` only + `commonTest` | Deterministic, unit-testable, no `androidx.*` |
| `:compose` | `remember*` + `Modifier` bindings of core behaviors, interaction state, popup/layer, semantics | Uses Compose runtime/foundation/ui only |
| `:components` | ui-sdk component set (Select, Tabs, Slider, Accordion, ...) as unstyled parts | Parts take `Modifier`/slots; expose state; no colors/dp |
| `:ui-sdk-testing` (`testing/`) | `checkPattern`, `checkDirection`, `announcements` for consumers' tests | A test dependency; depends on `:components` and Compose `ui-test`. Reads semantics only |
| `:agent-protocol` | Wire protocol, tool schemas, the app side of the connection | No Compose |
| `:agent` | Reads the UI, runs agent steps (`UiAgent`) | For debug builds; depends on `:components`. Nothing else depends on it |
| `:agent-host` | JVM MCP server debug apps connect to | Depends on `:agent-protocol` only |

Packages: `com.mikepenz.uisdk.core.<area>`, `com.mikepenz.uisdk.compose.<area>`, `com.mikepenz.uisdk.components.<name>`.

## Conventions (follow exactly; reviewers check them)
- Names mirror ui-sdk: `createSelection` -> `SelectionState` + `rememberSelection(...)`; `createRovingFocus` -> `RovingFocusState`/`rememberRovingFocus`.
- A core holder is `XState`, built by `createX` (constructor internal). What a `rememberX` of `:compose` returns around it
  is `XHandle`; `Controller` is only for component APIs. A consumer can build what a component builds: a plain core holder
  is made observable with `Revision`/`rememberRevision()`.
- `disabled`, never `enabled`; `orientation: Orientation` (foundation); times are `Duration`; sizes are `UiSize`; item
  identity is `key`. Default and screen reader texts come from `LocalScreenReaderStrings`, with a nullable override.
- What only the library's modules share is `@InternalUiSdkApi` (opt-in).
- Controlled/uncontrolled: `value`+`onValueChange(value, ChangeDetails<Reason>)` or `defaultValue`. `ChangeDetails` lives in
  `core.change` (`ChangeSource`, `cancel()`); each component has its own `Reason` enum/sealed (e.g. `PopupReason.EscapeKey`).
  Order: callback first; if not canceled and uncontrolled, write state.
- Style hooks: each part exposes an immutable state object (e.g. `OptionState(selected, highlighted, disabled, ...)`) and a
  stable `slot` name (`"tabs-list"`); no colors/dp anywhere. Interaction state is exposed, never drawn.
- Core state holders are plain classes (use `androidx.compose` ONLY in `:compose`/`:components`); Compose side wraps them
  in `mutableStateOf`-backed holders where recomposition is needed.
- Semantics: map ARIA to `Modifier.semantics` (`Role`, `selected`, `stateDescription`, `collectionInfo`...), since Compose
  has no listbox/option/tree/menuitem roles use the closest + `stateDescription`/`contentDescription`.
- Keyboard: use `onPreviewKeyEvent`, consume handled keys, use `utf16CodePoint` for typeahead, never physical keys; the
  "primary modifier" is Meta on macOS/iOS, Ctrl elsewhere (expect/actual-free: pass `isPrimary` from KeyEvent via a helper).
- KDoc every public symbol; keep files small; no TODOs left in merged code.
- Tests: every behavior has `commonTest` unit tests (core) or `commonTest` compose UI tests (`runComposeUiTest`) in `:compose`/`:components`, run on every platform (TESTING.md).

## Agent bridge

[AGENT-BRIDGE.md](AGENT-BRIDGE.md) has the design. What a change elsewhere must keep in mind:

- A component that gains a `uiSlot` needs an entry in `:agent`'s `ComponentTable.kt` (a test fails otherwise). What the semantics tree cannot tell goes in `Modifier.agentPart`.
- The tool schemas live in `AgentTools`; `docs/agent-tools.json` and the driving skill are held to them by `:agent-host`'s `PublishedToolsTest`.
- Replies are paid for in model context: `SizeTest` bounds them.

## Specs
- Live spec: https://ui-sdk.dev/docs/core/behaviors (+ `/docs/core/behaviors/<kebab-name>`), llms.txt at `/docs/core/llms.txt`.
  Agents fetch the behavior page(s) they implement.

## Build commands (host; NOT npm)
`./gradlew -Pdev :ui-sdk-core:jvmTest`, `./gradlew -Pdev :ui-sdk-compose:jvmTest`, `./gradlew -Pdev ktlintCheck`; full targets: omit `-Pdev`
(`:ui-sdk-core:compileKotlinIosSimulatorArm64`, `:ui-sdk-core:compileKotlinWasmJs`).
