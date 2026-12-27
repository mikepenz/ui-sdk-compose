---
name: ui-sdk-compose-write-code
description: Write or edit code in the ui-sdk-compose repository itself (core behaviors, compose bindings, components, sample, tests, KDoc). Use before adding or changing a behavior, binding or component here, or when reviewing such a change. Not for building apps with the library (use the ui-sdk-compose skill).
metadata:
  internal: true
---

# Write code in ui-sdk-compose

Goal: code that reads as if the maintainers wrote it, and that a newcomer can follow top to bottom. Readability first, then performance, never cleverness.

## 1. Find the twin

Before writing, open an existing file that already does the job well and copy its structure, names and order. If two twins disagree, flag it instead of picking one.

| You write | Twin | Its test |
|---|---|---|
| Component with a value and a press | `components/src/commonMain/kotlin/com/mikepenz/uisdk/components/switch/Switch.kt` | `components/src/commonTest/.../switch/SwitchTest.kt` |
| Component with roving focus | `.../components/tabs/Tabs.kt` | `.../tabs/TabsTest.kt` |
| Popup plus lazy list | `.../components/select/Select.kt` | `.../select/SelectTest.kt` |
| Dialog or popover | `.../components/dialog/Dialog.kt`, `.../components/popover/Popover.kt` | `.../dialog/DialogTest.kt` |
| Core behavior | `core/src/commonMain/kotlin/com/mikepenz/uisdk/core/focus/RovingFocus.kt` | `core/src/commonTest/.../focus/RovingFocusTest.kt` |
| Compose binding | `compose/src/commonMain/kotlin/com/mikepenz/uisdk/compose/focus/RovingFocus.kt` | `compose/src/commonTest/.../focus/RovingFocusTest.kt` |

## 2. Load the conventions

`AGENTS.md`, `docs/ARCHITECTURE.md`, `docs/COMPONENTS.md`, `docs/AGENT-GUIDE.md` (sections 2, 4 and 6), `docs/TESTING.md`, and the ui-sdk page of the thing you port.
Look every name up in `docs/API-INDEX.md`.

## 3. Write it

- One shape across components: root + `@UiPartScope` scope + part state objects + `uiSlot` + `Reason` enum + controller. Parts draw nothing: no color, shape, ripple, decorative `dp`.
- Behavior lives in `:ui-sdk-core`; bindings in `:ui-sdk-compose`; components only assemble. Reuse a binding before writing logic; a missing one goes `internal` in your package and into your report.
- `public` and an explicit type on every public declaration; warnings are errors (`val _ = ...` for ignored results). Full-word names. No defensive code for impossible cases, no single-use helpers.
- Keys: `onPreviewKeyEvent`, return `true` for handled keys, `typedCodePoint` for typeahead. Controlled/uncontrolled through `rememberControllable`; callback first.
- Comments are rare: only where omitting one would mislead (platform quirk, APG rule, trade-off), three lines at most. Never describe what the code does.
- A test per behavior and per component, driven by real input (`runComposeUiTest`, `androidx.compose.ui.test.v2`).

## 4. Check it

Run, and judge by the exit codes:

```sh
./gradlew -Pdev :ui-sdk-components:jvmTest --tests 'com.mikepenz.uisdk.components.<name>.<Name>Test' --console=plain   # the touched module/test
./gradlew jvmTest verifyNoMaterial ktlintCheck --console=plain
./gradlew :ui-sdk-core:compileKotlinIosSimulatorArm64 :ui-sdk-core:compileKotlinIosArm64 :ui-sdk-core:compileKotlinWasmJs :ui-sdk-core:compileAndroidMain --console=plain  # per touched module
```

Never the `check` aggregate. When examples or docs change: `./gradlew -Pdev :sample:jvmTest --tests '*docs.*' ktlintCheck`.

## 5. Read it cold

Re-read the diff as a stranger: names that mislead, duplicated logic that a binding already offers, a handled key that is not consumed, a popup created above `PopupHost`, an
uncontrolled path that skips the callback, a public symbol without KDoc, a test that would still pass if you deleted the feature (break it once and see).

## 6. Docs and KDoc rules

- First KDoc sentence says what the symbol is or does in plain words. Then only what a caller cannot see from the signature: defaults that matter, key bindings, reasons, when it returns `false`.
- No hype or filler ("seamlessly", "robust", "powerful", "simply"), no emoji, no restating the parameter name, no "This function ...". Name the ui-sdk equivalent once (ui-sdk's `createSelection`) where it helps.
- Examples in docs are compiled regions in `sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/`; do not paste uncompiled Kotlin into a page or a skill.
- Everything stated is checked against source and tests: signatures, defaults, keys, slot names. If docs and code disagree, the code wins.
