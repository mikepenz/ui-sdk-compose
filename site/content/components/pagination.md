---
title: Pagination
description: Page navigation with a sliding window of pages, ellipses, first/previous/next/last steps and optional links.
section: components
group: Navigation
order: 41
react: https://ui-sdk.dev/docs/react/components/pagination
---

# Pagination

Use Pagination to move through pages of results. It owns the current page, computes the window of page numbers (with ellipses for the gaps) and gives you the parts to render them.
Pages are 1-based. You draw the links; the component supplies state, keyboard handling and semantics.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.pagination.Pagination
import com.mikepenz.uisdk.components.pagination.PaginationEntry
import com.mikepenz.uisdk.components.pagination.PaginationReason
import com.mikepenz.uisdk.components.pagination.paginationRange
import com.mikepenz.uisdk.components.pagination.rememberPaginationController
```

## Composition

```text
Pagination                        Pagination(page, onPageChange, pageCount | total, ...) { state -> }     slot pagination
├── PaginationFirst               PaginationScope.PaginationFirst { }                                      slot pagination-first
├── PaginationPrevious            PaginationScope.PaginationPrevious { }                                   slot pagination-previous
├── PaginationList                PaginationScope.PaginationList { entries -> }                            slot pagination-list
│   └── PaginationItem            PaginationScope.PaginationItem { }                                       slot pagination-item
│       ├── PaginationLink        PaginationScope.PaginationLink(page) { link -> }                         slot pagination-link
│       └── PaginationEllipsis    PaginationScope.PaginationEllipsis { }                                   slot pagination-ellipsis
├── PaginationNext                PaginationScope.PaginationNext { }                                       slot pagination-next
└── PaginationLast                PaginationScope.PaginationLast { }                                       slot pagination-last
```

`PaginationList` hands you the window entries (`PaginationEntry.Page(number)`, `EllipsisStart`, `EllipsisEnd`): map each to a `PaginationLink` or a `PaginationEllipsis`. The root is a `Box`: lay the parts out in a `Row`.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#pagination-basic"
```

The current link is `selected` with the state description `"current page"`. The first/previous steps are disabled on page 1 and next/last on the last page, but stay focusable.

### Controlled, total and links

Pass `page` to control the page (store what `onPageChange` reports; `details.cancel()` keeps it). The page count is `pageCount`, or `ceil(total / pageSize)` (`pageSize` default 10), minimum 1.
`getHref(page)` only fills `PaginationLinkState.href` (pressing never navigates: act on `onPageChange` or read `href` yourself).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#pagination-controlled"
```

### The page window

`siblings` (default 1) pages show on each side of the current page and `boundaries` (default 1) at each end; the window keeps a constant length near the ends and a gap of exactly one page shows that page instead of an ellipsis.
The window function is public and pure:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#pagination-window"
```

### Controller

`setPage` clamps to `1..pageCount`; every write returns `false` when there is nowhere to go, when the page is already current, when canceled. It pages a `disabled` pagination too: `disabled` stops the user, not the app.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#pagination-controller"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`.

## Styling

| Slot | Part | What to read |
|---|---|---|
| `pagination` | root | `PaginationState` |
| `pagination-list`, `pagination-item` | list, item | — |
| `pagination-link` | `PaginationLink` | `PaginationLinkState` (`current`, `href`, `interaction`) |
| `pagination-first/-previous/-next/-last` | steps | `PaginationStepState` (`disabled`, `target`, `interaction`) |
| `pagination-ellipsis` | `PaginationEllipsis` | — (hidden from assistive technology) |

| State class | Fields |
|---|---|
| `PaginationState` | `page: Int`, `pageCount: Int`, `items: List<PaginationEntry>`, `disabled: Boolean` |
| `PaginationLinkState` | `page`, `current`, `disabled`, `href: String?`, `interaction: InteractionState` |
| `PaginationStepState` | `target: Int` (the page it goes to; also `page`), `disabled` (at its end, or the pagination is disabled), `interaction` |

## API Reference

### Pagination

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `pagination`). |
| `page` | `Int?` | `null` | Current page (1-based); controls it. |
| `defaultPage` | `Int` | `1` | Initial page when uncontrolled. |
| `onPageChange` | `((Int, ChangeDetails<PaginationReason>) -> Unit)?` | `null` | Called first; `cancel()` keeps the page. |
| `pageCount` | `Int?` | `null` | Number of pages. |
| `total` | `Int?` | `null` | Number of items (with `pageSize`) when `pageCount` is not given. |
| `pageSize` | `Int` | `10` | Items per page. |
| `siblings` | `Int` | `1` | Pages on each side of the current one. |
| `boundaries` | `Int` | `1` | Pages always shown at each end. |
| `getHref` | `((Int) -> String)?` | `null` | Fills `PaginationLinkState.href`. |
| `disabled` | `Boolean` | `false` | Every link and step is inert and exposed as disabled. The controller still pages it. |
| `controller` | `Controller<PaginationApi>?` | `null` | From `rememberPaginationController()`. |
| `content` | `@Composable PaginationScope.(PaginationState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `PaginationList` | `modifier`, `content: @Composable PaginationScope.(items: List<PaginationEntry>) -> Unit` |
| `PaginationItem` | `modifier`, `content: @Composable () -> Unit` |
| `PaginationLink` | `page: Int`, `modifier`, `content: @Composable (PaginationLinkState) -> Unit` (button role, `selected`) |
| `PaginationPrevious`, `PaginationNext`, `PaginationFirst`, `PaginationLast` | `modifier`, `content: @Composable (PaginationStepState) -> Unit` |
| `PaginationEllipsis` | `modifier`, `content: @Composable () -> Unit` |

### PaginationApi, enums, window

| Member | Description |
|---|---|
| `page`, `pageCount` | Current page and page count. |
| `setPage(page): Boolean`, `next()`, `previous()`, `first()`, `last()` | Move (reason `Imperative` unless one is passed); `false` when refused. |
| `PaginationReason` | `ItemPress`, `PreviousPress`, `NextPress`, `FirstPress`, `LastPress`, `Imperative` |
| `PaginationEntry` | `Page(number)`, `EllipsisStart`, `EllipsisEnd` |
| `paginationRange(page, pageCount, siblings = 1, boundaries = 1): List<PaginationEntry>` | The window; out-of-range pages clamp. |

## Accessibility

Links and steps are buttons (`Role.Button`); the current page link is `selected` with the state description `"current page"`; steps at their end are exposed as disabled but remain focusable;
ellipses are hidden from assistive technology. Every link and step is a separate tab stop. There is no navigation landmark and no `aria-current`.

### Keyboard

| Key | Effect |
|---|---|
| `Tab` / `Shift+Tab` | Visit links and steps (a disabled `Pagination` takes none). |
| `Enter` (on key down), `Space` (on key up) | Go to the link's page / take the step. |

## Differences from ui-sdk React

- Links are buttons, never real links: `getHref` only exposes the href in the state, nothing navigates and there is no new-tab behavior.
- No `nav` landmark, `aria-current="page"` or `aria-disabled`; the equivalents are the state description and the disabled semantics above.
- No `debug`, no `data-*` attributes; the controller is `Controller<PaginationApi>`.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/pagination
