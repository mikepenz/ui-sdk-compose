---
title: Built for agents
description: How coding agents build with ui-sdk-compose and drive apps made with it: an agent bridge with MCP tools, installable skills, machine-readable docs and compiled examples.
section: agents
order: 1
---

ui-sdk-compose is meant to be used by coding agents as much as by people. Agents tend to rebuild focus handling, arrow keys, popup dismissal and screen reader semantics
from scratch and get them subtly wrong. This library gives them tested behaviors to bind, and a way to verify the result with real key and pointer input.

## What you get

| Piece | Where | For |
|---|---|---|
| [Agent bridge](/agents/bridge) | `ui-sdk-agent`, `ui-sdk-agent-host` | An agent **operating** a running app on desktop, Android, iOS and the web: three MCP tools, controls by name |
| Skill `ui-sdk-compose-drive-apps` | `skills/ui-sdk-compose-drive-apps/` | How that agent connects, acts in few tokens, handles errors and stays safe |
| Skill `ui-sdk-compose` | `skills/ui-sdk-compose/` in the repository | An agent **building with** the library: which component for which need, how to build a missing one from behaviors, styling, testing, bug reports. [Install it](/agents/skills) |
| `AGENTS.md` | repository root | An agent **working on** the library: layout, conventions, the exact verification commands |
| Internal skill `ui-sdk-compose-write-code` | `.agents/skills/` | Contributors: find the twin, write, check, read it cold |
| [Prompts](/agents/prompts) | this site | Copy-paste starting points for common tasks |
| [Rules](/agents/rules) | this site | The hard rules in prose, with the reason for each |
| [`/llms.txt`](/agents/llms) | published site | An index of every page for models, and each page as Markdown |
| `docs/API-INDEX.md` | repository | Every public name: component parts, slots, reasons, controllers. Agents look names up here instead of guessing |

## Why it works for agents

- **Names mirror [ui-sdk](https://ui-sdk.dev).** What an agent knows about ui-sdk transfers: `createSelection` is `rememberSelection`, `data-slot` is `uiSlot`, `onValueChange(value, details)` carries `ChangeDetails<Reason>`.
- **Examples are code that ran.** Every Kotlin snippet in the skill and on this site is compiled and exercised with real input by a test in this repository.
- **The look is yours.** Parts draw nothing and expose state, so an agent restyles from part state instead of fighting defaults.
- **Verification is built in.** The skill ends every task with the same checklist: compile, tests with real input, an accessibility audit, no Material.

## Start

To drive a running app instead, set up the [agent bridge](/agents/bridge). To build with the library:

1. Copy the skill into your project: [Skills](/agents/skills).
2. Give the agent the target and the interaction: [Prompts](/agents/prompts).
3. Ask it to run the checklist at the end and to report the commands and results.

A minimal screen an agent produces with the skill (root providers once, then your content below them):

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentsTest.kt#root-providers"
```
