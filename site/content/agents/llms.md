---
title: llms.txt and Markdown pages
description: What /llms.txt and the per-page Markdown of this site offer to models and agents.
section: agents
order: 6
---

The site is written in Markdown, so a model can read the same pages a person reads.

- **`/llms.txt`** is the index of the site: a short description of the library, the sections, and every page with its description and a link to its Markdown. Point an agent at it when it needs to find the right page; it then reads only the pages the task needs.
- **`/<section>/llms.txt`** (`/components/llms.txt`, `/guides/llms.txt`, `/agents/llms.txt`, `/start/llms.txt`) is the same index limited to one section.
- **`/llms-full.txt`** is every page in one file, for agents that can take the whole documentation as context.
- **Each page as Markdown**: append `.md` to a page path (for example `/components/switch.md`) to get the page without navigation. Kotlin examples are already expanded: they are the
  compiled snippets from `sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/`, so what a model copies is code that ran.

- **[`/agent-tools.json`](/agent-tools.json)** is the schema of the [agent bridge](/agents/bridge) tools, as the MCP host lists them. A test keeps it equal to the host's answer.
- **Skills** are served as they are in the repository: [`ui-sdk-compose`](/skills/ui-sdk-compose/SKILL.md) for building and
  [`ui-sdk-compose-drive-apps`](/skills/ui-sdk-compose-drive-apps/SKILL.md) for driving a running app. `llms.txt` lists them and `llms-full.txt` includes them with their references.

For names, parts, slots and reasons of every component, the repository's `docs/API-INDEX.md` is the complete reference; the component pages add composition, styling, keyboard behavior
and differences from the React version of [ui-sdk](https://ui-sdk.dev).

## Give an agent the docs

1. Install the [skill](/agents/skills); it names the files to read for each task.
2. For a task outside the skill, give the agent `/llms.txt` and the component page it needs.
3. Keep the docs on the version you build against: use the checkout your `includeBuild` points at, or the site built from it.
