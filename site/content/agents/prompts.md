---
title: Prompts
description: Copy-paste prompts for common ui-sdk-compose tasks with an agent.
section: agents
order: 4
---

Each prompt names the skill, the target and the outcome. Replace the bracketed parts. Add "Report the commands you ran and their results" to any of them.

## Set up a project

```text
Use the ui-sdk-compose skill. Add the ui-sdk-compose dependency (includeBuild path: [path]) to the [module] module and put UiSdkRoot at the
root of the app. Do not add Material. Compile every target the module declares.
```

## Build a screen from components

```text
Use the ui-sdk-compose skill. Build a [settings form / profile editor] with [a switch, a select and a confirm dialog]. Use the SDK components, label every control through Field,
style nothing beyond size and plain text. Test it with real key input: Space on the switch, keyboard selection in the select, Cancel and Escape on the dialog.
```

## Confirm before a destructive action

```text
Use the ui-sdk-compose skill. Add an AlertDialog to [screen] that asks before [deleting an account]. Cancel first, the confirm button runs [action], Escape closes without running it,
focus returns to the trigger. Add a test per path.
```

## Build a component the SDK lacks

```text
Use the ui-sdk-compose skill (create-component path). Build [a rating-like score bar / an emoji picker / a segmented time chooser] from the :compose bindings.
Interaction: [one tab stop, arrows move and select, Home/End jump, click selects]. Write the spec first, bind existing behaviors instead of writing key handling, expose part state
and uiSlot, then test with real input including controlled, uncontrolled and cancel. Break one behavior on purpose to prove a test fails.
```

## Restyle with a design system

```text
Use the ui-sdk-compose skill (styling). Wrap the SDK [Switch, Select, Tabs] in our design system: tokens in [file]. Read part state in content (checked, open, interaction.focusVisible),
keep the SDK parameters unchanged, do not edit library code. Assert painted colors in at least one test.
```

## Test an existing screen

```text
Use the ui-sdk-compose skill (testing). Add JVM UI tests for [screen]: drive real key and pointer input, assert callbacks with reason and source, semantics and focus, and run the
accessibility audit helper from the skill. Show me one test that fails when you break the code.
```

## Debug a popup

```text
Use the ui-sdk-compose skill (popups-and-layers). The [menu / select] [does not open / closes immediately / loses theme values]. Check that it is below PopupHost, that locals are
provided above the host, that no clickable or focusable sits on the trigger, and that the controlled open state is echoed. Fix the cause, add a test.
```

## Port a ui-sdk component page

```text
Use the ui-sdk-compose skill. The ui-sdk React page [URL] describes [component]. Check whether ui-sdk-compose has it (docs/API-INDEX.md, docs/GAPS.md). If yes, show the Kotlin equivalent
with part names verified against the index and list differences. If no, build it from behaviors.
```

## Make the app agent-ready

```text
Use the ui-sdk-compose skill (agent-ready). Add the agent bridge to the debug builds of [targets], keep it out of release builds, give every icon-only control an agentLabel, mark
[deleting, sending, paying] with agentConfirm and ask me on screen before such a step. Verify with `call ui_snapshot` and list the controls you marked.
```

## Check a change in the running app

```text
Use the ui-sdk-compose-drive-apps skill. The app is running with the agent bridge. [Create a task called X, open it, set the priority to High], then tell me what changed and
whether anything looked wrong. Do not confirm anything destructive.
```

## Report a bug

```text
Use the ui-sdk-compose skill (report-a-bug). [Describe symptom]. Reproduce it in one test with only SDK parts. If it fails, search the tracker for duplicates, draft the issue
and show me the exact text. Do not file anything until I approve.
```
