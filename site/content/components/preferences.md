---
title: Preferences
description: Persisted user choices (view, density, color scheme) read by name in a subtree, with pluggable storage.
section: components
group: Utilities
react: https://ui-sdk.dev/docs/react/components/preferences
---

# Preferences

Use Preferences for choices the user makes once and expects to keep: list or grid view, compact or comfortable density, light or dark. A `Preference` is a plain object with a fixed set of values, a default, a storage and a name. The `Preferences` composable provides the chosen values to its content and keeps them in sync; your styling reads them with `preferenceValue("view")`.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.preferences.ColorSchemePreference
import com.mikepenz.uisdk.components.preferences.FollowSystemColorScheme
import com.mikepenz.uisdk.components.preferences.InMemoryPreferenceStorage
import com.mikepenz.uisdk.components.preferences.KeyValuePreferenceStorage
import com.mikepenz.uisdk.components.preferences.LocalPreferenceValues
import com.mikepenz.uisdk.components.preferences.Preference
import com.mikepenz.uisdk.components.preferences.PreferenceReason
import com.mikepenz.uisdk.components.preferences.PreferenceStorage
import com.mikepenz.uisdk.components.preferences.Preferences
import com.mikepenz.uisdk.components.preferences.SystemScheme
import com.mikepenz.uisdk.components.preferences.preferenceValue
import com.mikepenz.uisdk.components.preferences.rememberPreference
```

## Composition

```text
Preferences                      Preferences(preferences: List<Preference>) { }       (no layout node, no slot)
├── Preference                   Preference(values, defaultValue, name, storage, onValueChange)
│   └── ColorSchemePreference    ColorSchemePreference(defaultValue, initial, storage, ...)  ("system" | "light" | "dark")
└── content                      reads preferenceValue(name), LocalPreferenceValues, rememberPreference(p)
```

`Preferences` adds no layout node (like `display: contents`) and has no `uiSlot`. Create each `Preference` once (`remember { Preference(...) }` or a top-level value) and share the instance: every `Preferences` showing it stays in sync.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#preferences-basic"
```

`Preference.set(value, reason = Imperative)` accepts only listed values, writes the storage and returns `true` only when the value changed. Nested `Preferences` inherit the outer values (the example lists both names). `defaultValue` must be one of `values`: creating a `Preference` throws otherwise.

### Reading back, sync and cancel

A saved value shows immediately (also before anything subscribes). The first subscriber (`Preferences`, `rememberPreference` or `subscribe`) then reads it back: if it differs from the default, `onValueChange` hears it with reason `Restore`, and canceling keeps the default. A saved value outside `values` is ignored. When the storage changes elsewhere (another process or instance), subscribers get the new value with reason `StorageSync`. `onValueChange` runs before a change and may `details.cancel()` it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#preferences-restore"
```

### Color scheme and your own storage

`ColorSchemePreference` has the fixed values `system`, `light`, `dark` under the name `color-scheme`, and its state also carries the `system` scheme and what it `resolved` to. Common Compose cannot read the OS setting: feed it with `FollowSystemColorScheme(preference, isDark)` (default: `isSystemInDarkTheme()`) or `setSystem`. Storage is an interface (`read`, `write`, optionally `subscribe`): implement it with your settings library, use `KeyValuePreferenceStorage(key, get, set)` over any key-value store, or `InMemoryPreferenceStorage`. There are no cookie, localStorage or sessionStorage implementations.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#preferences-color-scheme"
```

## Styling

`Preferences` has no parts and no slots. Style from the values:

| Read | Gives |
|---|---|
| `preferenceValue("view")` | The value in effect here, or `null` outside a `Preferences` with that name. |
| `LocalPreferenceValues.current` | `PreferenceValues`: `get(name)`, `all`. |
| `rememberPreference(preference)` | `PreferenceState` of one preference; works inside or outside `Preferences`. |

| State class | Fields |
|---|---|
| `PreferenceState` | `value: String`; for a color scheme also `system: SystemScheme?` and `resolved: SystemScheme?` |
| `SystemScheme` | `Light`, `Dark`, `Unknown` (`id`: `light`, `dark`, `unknown`) |

## API Reference

### Preferences and helpers

| Member | Description |
|---|---|
| `Preferences(preferences: List<Preference>, content)` | Applies each preference, subscribes it (read back saved values, track storage) and provides the merged values. |
| `FollowSystemColorScheme(preference: ColorSchemePreference, isDark: Boolean = isSystemInDarkTheme())` | Keeps the preference's system scheme up to date while in the composition. |
| `rememberPreference(preference): PreferenceState` | Current state; recomposes on change. |
| `preferenceValue(name): String?` | The value in effect. |
| `LocalPreferenceValues` | `ProvidableCompositionLocal<PreferenceValues>` (`PreferenceValues.Empty` outside). |

### Preference

| Parameter / member | Type | Default | Description |
|---|---|---|---|
| `values` | `List<String>` | required | Allowed values (not empty). |
| `defaultValue` | `String` | required | One of `values`. |
| `name` | `String` | required | What `preferenceValue` reads it by. |
| `storage` | `PreferenceStorage?` | `null` | Persistence. |
| `onValueChange` | `((String, ChangeDetails<PreferenceReason>) -> Unit)?` | `null` | Before a change; `cancel()` refuses. |
| `get()`, `value` | `PreferenceState`, `String` | | Current state / value. |
| `set(next, reason = Imperative, source = Programmatic)` | `Boolean` | | `true` only when the value changed. |
| `subscribe(listener)` | `() -> Unit` | | Returns the unsubscribe function. |
| `initialState` | `PreferenceState` | | The default value's state, ignoring storage. |

`ColorSchemePreference(defaultValue = "system", initial = SystemScheme.Unknown, storage = null, onValueChange = null, onSystemValueChange = null)` adds `systemScheme` and `setSystem(scheme)` (`false` when unchanged).

### Storage and reasons

| Member | Description |
|---|---|
| `PreferenceStorage.read()`, `write(value)`, `subscribe(listener)` | The persistence interface (`subscribe` defaults to a no-op). |
| `InMemoryPreferenceStorage(initial = null)` | In memory; `writes` counts writes, `external(value)` simulates a change elsewhere. |
| `KeyValuePreferenceStorage(key, get, set)` | Over any key-value store. |
| `PreferenceReason` | `Imperative`, `Press`, `TogglePress`, `ItemPress`, `ListNavigation`, `Restore`, `StorageSync` |

## Accessibility

`Preferences` is not an interactive component: it has no keys, semantics or focus behaviour. The controls that change a preference (a button, a radio group, a select) carry their own semantics; pass the matching `PreferenceReason` (`Press`, `TogglePress`, `ItemPress`, `ListNavigation`) when you call `set`.

## Differences from ui-sdk React

- No DOM attributes and no `global` option: values are read by name (`preferenceValue`, `LocalPreferenceValues`). No `nonce`, no `<head>` script that applies the saved value before the first paint. (`docs/GAPS.md`)
- No cookie, `localStorage` or `sessionStorage` storage: implement `PreferenceStorage` (or use `KeyValuePreferenceStorage`/`InMemoryPreferenceStorage`).
- `FollowSystemColorScheme(preference, isDark)` takes the scheme from the host instead of `prefers-color-scheme`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/preferences
