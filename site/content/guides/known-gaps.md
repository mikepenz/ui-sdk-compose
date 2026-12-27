---
title: Known gaps
description: What is not ported from ui-sdk, what behaves differently on Compose, per-component gaps and platform caveats of version 0.5.1.
section: guides
order: 10
---
What differs from ui-sdk in version 0.5.1. The repository's [GAPS.md](github:docs/GAPS.md) is the maintained source; each component page repeats the gaps relevant to it under *Differences from ui-sdk React*. When a behavior matters, read the live ui-sdk page.

## By design

| ui-sdk feature | Status here |
|---|---|
| DOM attributes (`data-*`, `aria-*`, `className` / `style` as functions of state) | Replaced by part-state objects, `Modifier.uiSlot`, Compose semantics (`uiRole`), and `modifier` plus `content` lambdas. |
| `render` prop, `asChild` | Parts that emit an element take `render` ([your own element](/guides/build-your-own-component#draw-a-part-with-your-own-element)). Roots without an element, the loops over entries, lazy lists, `OverlayHost` and `TooltipProvider` cannot be replaced. |
| CSS variables (`--anchor-width`, `--carousel-progress`, …) | Exposed as state fields where useful (`ListPopupState.anchorWidth` / `availableHeight`, `CarouselApi.getProgress`, `Modifier.popupAvailableSize`); no CSS. |
| `@ui-sdk/core/web.css` default look | Intentionally none: no colors, dp, shapes or ripple. |
| Form integration | [Form](/guides/forms) submits, resets and restores every input. No `form` id attribute, native constraint validation or server submission. |
| Find-in-page and `hiddenUntilFound` | No equivalent outside browsers; `FindInPage` reasons exist in enums but nothing emits them. |
| SSR and hydration, `nonce`, the `<head>` script for Preferences, `container`, `inline`, `themeColor` | Not applicable. |
| Agent bridge: `createAgent`, `snapshot` / `act` / `query`, permissions, WebMCP `registerTools` | `UiAgent` (`ui_snapshot`, `ui_act`, `ui_query`, `allow`) in `:ui-sdk-agent`, driven through the MCP host `:ui-sdk-agent-host`. Add it to debug builds only. On iOS and web only ui-sdk parts and `agent*` modifiers are seen. WebMCP does not apply. |
| Testing kit (`checkPattern` from `@ui-sdk/core/testing`) | Ported as `ui-sdk-testing` ([testing kit](/guides/testing#the-testing-kit)). It reads Compose semantics, so it is not a screen reader test; run it as a desktop (JVM) test. |
| `debug` prop | Not ported. |
| `observe` and `createHistory` across every control | [`ObserveChanges`](/guides/observing-changes) hears the components and `:compose` behaviors. Resizable, toast, preferences and carousel autoplay don't report; spans and tree reorder report without a `restore`. |
| Dev-time `definePrimitive` / `createParts` extension model | Named parts and their requirements are declared with `PrimitiveBuilder`; state and part scopes are plain Kotlin. See [Build your own component](/guides/build-your-own-component). |
| The `ui-sdk` agent skill and llms.txt shipped in the package | This site publishes llms.txt files and per-page Markdown; see [Agents](/agents). |

## Compose-specific differences

- **Locale is explicit.** `Calendar`, `DatePicker` and `DateInput` read today from the platform clock (`today` and `timeZone` override it); `DateInput` and `TimeInput` take the clock of an explicit `locale` (`hourCycle` overrides it), else 24-hour. Number and date formatting take a `locale` or explicit `NumberSymbols` (the `locale` prop is `symbols: NumberSymbols` on Meter, Progress, Slider and NumberInput; Waterfall takes `format: (Double) -> String`).
- **No image decoding or eye-dropper.** `ImageCropper(imageSize, error)` (the host decodes; no `src`), `FileInput` with a `FilePlatform` (`rememberFilePlatform()`) or `onRequestFiles` and `FileInputApi.addFiles` / `drop` / `paste`, `ColorPicker(onRequestEyedropper)`.
- **`LocalIsApple` defaults to `false`.** Use `UiSdkRoot` (it detects the platform) or wrap the root in `ProvideIsApple`.
- **ARIA is approximated.** Compose has no listbox, option, tree, menuitem or combobox roles, so `uiRole` maps to the closest `Role` plus `stateDescription` and `collectionInfo`; popup ARIA lives in custom semantics keys (`PopupSemantics`, `PickerSemantics.ActiveDescendant`, `InertKey`) that no screen reader reads and accessibility bridges must read explicitly. See [screen readers](#screen-readers).
- **Popups are rendered by `PopupHost`**, not a browser top layer. Popup content sees the CompositionLocals of its call site ([Popups and layers](/guides/popups-and-layers)). Without a host the fallback is `androidx.compose.ui.window.Popup`.
- **Keyboard:** handled with `onPreviewKeyEvent` on `utf16CodePoint`. IME composition is not handled (`TokenInput` states it; text-field components rely on `BasicTextField`). `TokenInput` takes input-method text with `ime`, on by default on Android and iOS.
- **Platform resize cursors** are not in common Compose; `defaultResizeCursor` returns a hand or crosshair, pass your own cursor.
- **Preferences** has no web storage: implement `PreferenceStorage` (`InMemoryPreferenceStorage` and `KeyValuePreferenceStorage` are provided; no cookie, localStorage or sessionStorage implementations). `FollowSystemColorScheme(preference, isDark)` takes the scheme from the host.
- **Resizable** persists through `ResizableStorage` (`InMemoryResizableStorage`, `DefaultResizableStorage`); no browser storage.

## Screen readers

The SDK gives a screen reader what Compose offers on each platform, and nothing around it. That is a decision, not a gap waiting to be closed.

| Platform | What it gets beyond Compose's own roles | Limits |
|---|---|---|
| Android (TalkBack) | A class name for tab lists, listboxes, menus, trees and a combobox that is no text field | No native view wraps the content, so there is no "menu item" wording for a menu item. |
| iOS (VoiceOver) | State text for checkboxes and checkable menu items, the position of an item in its set and the level of a tree row, in the words of `LocalScreenReaderStrings` | Compose maps few roles to traits there, and the SDK adds none. |
| Desktop JVM (NVDA, VoiceOver, ...) | An AWT role for lists, menus, trees, tab lists, tool bars, menu bars, comboboxes, dialogs, alerts and spin boxes, through an experimental Compose API | **Announcements are not spoken**: Compose Desktop speaks none, and the SDK adds no native ones. State text in `stateDescription` is not read. |
| Web (wasmJs) | Nothing: only what Compose derives | The SDK does not patch the DOM, so a role Compose lacks does not reach the page. |

Announcements (`Announcer`, live regions) are what the app asks to have spoken; whether a platform speaks them is up to Compose. Of all this, only announcements, a popup trigger's expanded state, the highlighted option and a menu item's position were checked with a screen reader, TalkBack on an emulator. Nothing was checked with VoiceOver or NVDA.

## Per component

| Component | Not ported or different |
|---|---|
| **Select** | `SelectGroup` as a part (groups render as header rows of `SelectList`); `virtualFocus` (always virtual), `itemToValue`/`isItemEqualToValue` (keys are the values; equality is `==`), the `form` attribute. `presentation` defaults to `Popover`, `modal="pointer"` is `consumeOutsidePress`. As on the other sheets, a swipe does not hand off from scrolled content. |
| **Combobox** | `ComboboxGroup` as a part; `itemToValue`, `isItemEqualToValue`. |
| **Combobox (single value)** | Same as ui-sdk, intentionally not "fixed": the input holds the selected label and typing edits it in place (ui-sdk's tested behavior: "Typing inside the label keeps the caret where it is"; it does not select the text on focus or open). Appending to `Alan Turing` therefore filters on `Alan Turingmar` and shows the empty message; select-all or delete the text first (deleting all text clears a single value, Escape restores it). |
| **Autocomplete / Command** | `AutocompleteGroup`, `CommandPage` as separate parts (pages are a `pages` state of `Command`). |
| **Menu** | No `itemShortcuts` prop or string shorthand in `MenuData` (closed-menu shortcuts are attached with `shortcutBindings`); ui-sdk's `modal="pointer"` (the default) is an overlay over the window, so hover and wheel outside an open menu do not reach the page either and a long press on a context area only closes its menu; press-drag-release needs a `PopupHost`; no `aria-keyshortcuts`; item shortcuts run while their menu level has focus. |
| **Menubar / NavigationMenu** | NavigationMenu: no placement or popup per `NavigationMenuContent` (only `NavigationMenuViewport`), no directional size motion, `container`, `keepMounted`, `hiddenUntilFound`, arrow, nested menus; `close-press`, `find-in-page`, `parent-close` are never emitted. |
| **Dialog / AlertDialog / Drawer / Popover** | No `inline` (ui-sdk has no `AlertDialogViewport`); AlertDialog has no sheet presentation, no `modal`/`closeOnOutsidePress`. `keepMounted` and `DialogViewport` need a `PopupHost`. Exit transitions are not detected (`animated` waits for `completeTransition()`). Popover sheets are not modal by default (ui-sdk's are). Sheet swipes do not hand off from scrolled content. No global `toast()`; `OverlayHost` shows confirmations and what you mount, not toasts. Drawer: no outlet `keyframes`, `preventEdgeSwipe`, `themeColor`, `physics.touchSlop`/`mouseSlop` (platform slop) or `physics.dim`; `scroll-snap` is a Compose scrollable that snaps, not browser scrolling. |
| **Tooltip / HoverCard** | Tooltip's automatic `type` only sees text on the trigger (set `type` for an icon with its own `contentDescription`); touch never opens hover popups (by design). |
| **Tree** | No `keepMounted`, `hiddenUntilFound`; collapsed rows are simply not composed; `paths` input exists only as core `treeFromPaths`; `loadChildren` is cancelled through its coroutine (no abort signal). |
| **Option lists** | No `Listbox` component: a visible list is a `LazyColumn` with `rememberOptionList`. Not ported: `itemToValue`, `isItemEqualToValue`, `keepInView`, horizontal orientation, `deselectable`, form participation. |
| **Lazy lists** | `XList` and `TreeItems` are `LazyColumn`s: bound their height, and their width follows the widest composed row. Menus and groups compose every item. |
| **Accordion / Collapsible / Tabs** | `hiddenUntilFound`. Tabs: `TabsTab` is a part of `TabsListScope`. |
| **Carousel** | No wheel scrolling (reason `Scroll`), grid layout, live region or focus following the incoming slide. |
| **FileInput** | Pickers, real drag events and browser or device clipboards are not covered by tests; `capture` reaches the browser only; no iOS photo library. |
| **ImageCropper** | Host decodes the image and draws pixels; no `src`. |
| **TokenInput** | `ime` is not verified with a CJK input method or on a physical device; the trigger menu is anchored to the editor, not the caret; `history`/`inputType`/`removed` details are core fields, not props. |
| **Calendar / DatePicker / DateInput / TimeInput** | DatePicker has no `keepMounted`, `onOpenChangeComplete`, `startName`/`endName`, and rejects `CalendarMode.Multiple`. DateInput: Delete drops one digit of a partial segment (ui-sdk empties it), year page step 10 (ui-sdk 5), an empty segment announces its placeholder, a press between segments does not focus the nearest. |
| **Preferences** | See section 2 (cookie/session storage, `nonce`). |
| **Toast** | Timers/placement exist; announcements go through the nearest `Announcer`; F6 is app-wide only under a `ShortcutHost` and not from a text field (else attach `toastShortcut`). |
| **Toggle / ToggleGroup** | One implementation (`components.toggle`): generic `ToggleGroup<T : Any>`, toolbar-aware, orientation, reasons. The group's `Toggle(value, ...)` is a `ToggleGroupScope` part, not a top-level composable. |
| **OTP Input** | Part names differ from ui-sdk (`OtpInput*` instead of `OTPInput*`); no `autoComplete`, `inputMode`, `textAlign` (use `keyboardType` and the `modifier`). |
| **Label** | No `htmlFor`: name a control with a `Field` and its `FieldLabel`. |
| **Waterfall** | `aria-rowcount`/`rowindex` for virtualized traces are left to the caller; `locale` -> `format`. |

## Platform caveats

| Target | Status |
|---|---|
| JVM (desktop) | The library tests and all sample tests run here. Toolchain: JDK 25. |
| iOS (arm64, simulator arm64) | The library tests run on the simulator (2 arrow-key tests are skipped there); the device target is compile-checked only. Soft keyboard and IME are untested. |
| wasmJs | The library tests run in headless Chrome (5 mouse-wheel tests are skipped there). Keyboard and focus semantics of Compose on the web differ from native DOM, and the browser keeps some shortcuts for itself (`mod+n`). |
| Android | The library tests run on an emulator, at a 1024x768 display with density 160 that many of them assume. Touch, IME and back-gesture (`PopupReason.Back`) paths are not exercised by real gestures. |
| Input fidelity | JVM tests drive `performKeyInput` and `performMouseInput`; touch gestures are covered only where tests simulate them. Real hover and hardware-keyboard differences between platforms are unverified. |
| Accessibility | Semantics are asserted in tests and the sample's audit checks a role and an accessible name on every interactive node; see [screen readers](#screen-readers) for what was checked and what each platform is given. |
| Performance | No benchmarks. Virtualization helpers (`rememberVirtualizer`, `rememberStickToBottom`) are tested at unit level. |
| Versions | `0.5.1`, published to `mavenLocal()` only, not to a remote repository; the API may change. The build targets a pre-release Android Gradle Plugin (`9.7.0-alpha01`) and Compose Hot Reload `1.4.0-alpha01` (`settings.gradle.kts`). |

The [live demo](/demo/) is the sample app. Its layout stacks on narrow screens, but touch and soft-keyboard behavior in the browser is untested. It ships its own fallback fonts (about 15 MB, loaded after the app is on screen) for color emoji, Chinese characters, kana and Hangul; Chinese glyph shapes are the Simplified Chinese ones. Other scripts that the default font lacks (Arabic, Hebrew, Thai, Devanagari, ...) are boxes unless Compose can fetch them from `fonts.gstatic.com`.
