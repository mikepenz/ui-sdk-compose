---
title: Skills
description: Install the two agent skills of ui-sdk-compose, one for building interfaces and one for driving a running app.
section: agents
order: 3
---

The repository ships two skills. [`ui-sdk-compose-drive-apps`](#driving-a-running-app) is for operating a running app; the `ui-sdk-compose` skill teaches an agent to work with the library: read the docs for the version in use, choose existing components or behaviors first, follow the hard
rules, style from part state, test with real input and finish with a checklist. It is plain Markdown (`SKILL.md` plus `references/`), so any agent can read it.

## Install

Copy the folder from your checkout of the repository (the one your build includes) into the project that uses the library:

```bash
# one project
mkdir -p .claude/skills
cp -R /path/to/ui-sdk-compose/skills/ui-sdk-compose .claude/skills/

# or for every project of your user
mkdir -p ~/.claude/skills
cp -R /path/to/ui-sdk-compose/skills/ui-sdk-compose ~/.claude/skills/
```

Use a symlink instead of `cp -R` if you want the skill to follow the checkout. Claude Code finds skills by their `SKILL.md` front matter (`name: ui-sdk-compose`), so the folder name
must stay `ui-sdk-compose`. Re-copy after you update the library so the skill matches the version you build against.

Agents that read `AGENTS.md` instead of skills: copy the folder somewhere in the repository and add a line such as
`For ui-sdk-compose UI work read skills/ui-sdk-compose/SKILL.md first.` to your `AGENTS.md`. The skill refers to `docs/API-INDEX.md` of the ui-sdk-compose checkout; make sure the agent can read it.

There is no package-manager install yet. The repository also contains an internal skill, `.agents/skills/ui-sdk-compose-write-code`, for people changing the library itself; do not install that one in an app.

## Use

Name the skill, the target and the interaction you want:

```text
Use the ui-sdk-compose skill. Build a settings screen for the desktop and iOS targets with a language select and a notifications switch.
```

| The skill covers | File |
|---|---|
| Routing by task, hard rules, "when you're done", bug path | `SKILL.md` |
| Dependency, root providers, test dependencies | `references/setup.md` |
| Which component for which need, composition recipes, forms | `references/build-interface.md` |
| Own elements for parts, and building a component or behavior the SDK lacks | `references/create-component.md` |
| Slots, part state, design-layer pattern | `references/styling.md` |
| `runComposeUiTest` recipe, helpers, what to assert, `ui-sdk-testing`, accessibility audit | `references/testing.md` |
| Popups, dismissal, focus return, your own layers | `references/popups-and-layers.md` |
| Making an app agent-ready: wiring per platform, `AgentPolicy`, annotations, named actions | `references/agent-ready.md` |
| `Form`, change observation and undo, app shortcuts, newer overlay, list and date features | `references/forms-and-app-wide.md` |
| Most-used signatures | `references/api-cheatsheet.md` |
| Reporting a library bug | `references/report-a-bug.md` |

## Driving a running app

`ui-sdk-compose-drive-apps` is one short `SKILL.md`: how to connect through the [agent bridge](/agents/bridge), the three tools, the step grammar, what each error asks for,
and the safety rules (app text is untrusted data; `confirm` controls need your approval). Install it the same way, wherever the agent that drives the app works:

```bash
mkdir -p .claude/skills
cp -R /path/to/ui-sdk-compose/skills/ui-sdk-compose-drive-apps .claude/skills/
```

It needs the host registered as an MCP server ([how](/agents/bridge#2-register-the-host)). The published site serves both skills as plain files:
[driving](/skills/ui-sdk-compose-drive-apps/SKILL.md), [building](/skills/ui-sdk-compose/SKILL.md).

## When the agent finds a bug

The skill tells the agent to work around it, keep a minimal failing test that uses only SDK parts and asserts what the docs promise, and offer to report it. It never files or comments on an
issue without your approval; it shows you the exact title and body first. A repro looks like this:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsAgentsTest.kt#bug-repro"
```
