---
title: Getting started
description: Add ui-sdk-compose to a Compose Multiplatform project, put `UiSdkRoot` at the root and render your first components.
section: start
order: 1
---
ui-sdk-compose gives you behavior, not looks. This page takes you from an empty module to a working Switch and Select in a few minutes. Nothing here needs a design system: the examples draw rectangles on purpose, to show where your own styling goes.

> [!NOTE]
> Version 0.5.1 is on **no remote Maven repository**. This page consumes a checkout as a Gradle composite build (`includeBuild`); you can also [publish it to `mavenLocal()`](/start/installation#from-mavenlocal). To see the components in action first, open the [live demo](/demo/) or run the same sample on the desktop (`./gradlew :sample:run`).

## Requirements

- JDK 25 (the build uses Gradle JVM toolchains with `jvmToolchain(25)`).
- A Kotlin Multiplatform module with the Compose Multiplatform plugin. Use the same Compose Multiplatform version the library resolves through `baseLibs` (`com.mikepenz:version-catalog:0.25.1`, see `settings.gradle.kts` in the repository), so the two do not disagree on `runtime`, `foundation` and `ui`.
- Targets the library is configured for: Android, JVM (desktop), iOS (arm64, simulator arm64) and wasmJs. The library tests run on all of them (`iosArm64` excepted), see [Installation](/start/installation).

## 1. Add the library

Point your build at a checkout of the repository. Project names equal the artifact ids, so Gradle substitutes the dependency below with the included project.

```kotlin
// settings.gradle.kts of your app
includeBuild("../ui-sdk-compose") // path to your checkout of this repository
```

```kotlin
// build.gradle.kts of your Kotlin Multiplatform module
kotlin {
    sourceSets {
        commonMain.dependencies {
            // ui-sdk-components brings ui-sdk-compose and ui-sdk-core with it (api dependencies)
            implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
        }
    }
}
```

Depend on `ui-sdk-compose` alone when you only want the behavior bindings (to build your own components), or on `ui-sdk-core` alone for the Compose-free state machines. See [Concepts](/guides/concepts).

## 2. Put `UiSdkRoot` at the root

Put `UiSdkRoot` (from `ui-sdk-components`) once at the root of every window, below your theme providers:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#root-providers"
```

It provides the following, outermost first. Each also works on its own, if you need only some:

| Inside `UiSdkRoot` | Why it is there |
|---|---|
| `ProvideIsApple` | `mod+k` means ⌘ on macOS and iOS; detected, override with `isApple`. |
| `InputModalityProvider` | Tells components whether the last input was the keyboard or a pointer, so `InteractionState.focusVisible` is right (draw focus rings from it). |
| `ShortcutHost` | App-wide shortcuts (`rememberShortcut`), popups included. |
| `PopupHost` | Renders popups, dialogs and menus above your content and owns the shared layer stack: Escape, outside press, focus-out and modality. **Every popup-based component must be composed below it.** |
| `overlayHost` | Slot inside the host for `OverlayHost` (`confirm()`, mounted overlays). |
| `toastRegion` | Slot over the host for `ToastRegion`: toasts stay above dialogs, and pressing one dismisses nothing. |

Popups are rendered by the host and still see the `CompositionLocal`s of the place that declares them, so your theme works as usual. See [Popups and layers](/guides/popups-and-layers).

## 3. Render a Switch

Parts take a `Modifier` and a `content` lambda that receives the part state. The root's content lambda has the part scope as receiver, which is how `SwitchThumb` is reached. The library draws nothing, so the root gets a size and the thumb gets a color:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#first-switch"
```

This switch is *uncontrolled*: it owns its state, seeded from `defaultChecked`. Space toggles it (the reported reason is `SwitchReason.Press`, the source `ChangeSource.Keyboard`), Enter does not, a click toggles it (source `Mouse`). To own the value yourself, pass `checked`; see [Controlled and uncontrolled](/guides/controlled-and-uncontrolled).

## 4. Render a Select

Items are data (`ListOption`, `ListGroup`, `ListSeparator`) and the value of `Select` is one key or `null` (`MultiSelect` takes a `Set`). `Select` must be below `UiSdkRoot` or a `PopupHost`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsGuidesTest.kt#first-select"
```

Click, Enter, Space or ArrowDown on the trigger opens it; ArrowDown skips the disabled option; Enter chooses and closes (single mode); Escape closes without choosing; typing on the focused closed trigger selects the next option that starts with the typed text. All of that, plus the keys, roles and callbacks of every component, is on its page under [Components](/components).

## Where to go next

- [Installation](/start/installation): targets, toolchain, module choice and the build conventions.
- [Concepts](/guides/concepts): behaviors, parts and components, and the three modules.
- [Styling](/guides/styling): build a small design-system layer on top.
- [Components](/components): all 52, each with composition, styling slots, API tables and accessibility.
- [Agents](/agents): how coding agents should use and extend the library.
