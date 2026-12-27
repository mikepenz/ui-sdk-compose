---
title: Forms
description: Submit, validate, reset and restore the values of named controls with Form, the Compose stand-in for the DOM form element.
section: guides
order: 4
---
Compose has no `<form>`, so `Form` (in `com.mikepenz.uisdk.components.form`) plays that part: every control inside it that has a `name`, or sits in a `Field` with one, is submitted. It draws nothing.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-form-basic"
```

```viz form
submit (Button, Enter or FormHandle.submit()) -> check required values and Field(validate) -> onInvalid and focus on the first, or onSubmit(FormData).
```

## Submitting

A form is submitted by a `Button(type = ButtonType.Submit)`, by Enter in an `Input`, `PasswordInput`, `NumberInput`, `OtpInput`, `TokenInput` that has no `onSubmit` of its own (a multiline `Input` with a `submitShortcut` uses that), by Enter in an `Autocomplete` (after its `onSubmit`, unless that calls `preventDefault()`), or by `FormHandle.submit()`. `onSubmit` receives a `FormData`: `data["email"]`, `data.getAll("toppings")`, `"news" in data`, `data.entries`.

:::: details What each control submits
| Control | Submits |
|---|---|
| `Input`, `PasswordInput`, `OtpInput` | the text (`String`), `""` when empty |
| `TokenInput` | the codec text |
| `NumberInput` | the number (`Double`), `""` when empty |
| `Switch`, `Checkbox` | only when on: its `value`, `"on"` without one |
| `CheckboxGroup` | one entry per checked value, under the group's `name` |
| `RadioGroup`, `SegmentedControl` | the value itself, nothing without one |
| `Slider`, `RangeSlider` | one `Double` per thumb |
| `Rating` | the score, nothing without one |
| `FileInput` | one `FileEntry` per file |
| `Select`, `Combobox` | one key per selection (not the text typed in a search box) |
| `Autocomplete` | the text |
| `DateInput`, `TimeInput` | ISO text, `""` while incomplete |
| `DatePicker` | ISO dates, two entries for a range |
| `ColorPicker` | CSS text in the picker's `format` |

A disabled control is left out; a read-only one is submitted.
::::

## Required values

A `required` control without a value blocks the submission: the first one (in the order the controls joined the form) takes focus, `onInvalid` receives their names, and the `Field` around each becomes invalid (so its `FieldError` shows) until it has a value. A `Field` with an explicit `invalid` keeps yours. `submit(validate = false)` skips the check.

## Validation

`Field(validate = ...)` blocks the submission while it returns an error (see [Field](/components/field)), and `onSubmit`'s `FormData` reads values by type: `text`, `texts`, `number`, `numbers`, `checked`, `date`, `dates`, `files`. `FieldRules` covers what the browser checks itself: `email`, `url`, `pattern`, `minLength`, `maxLength`, `min`, `max`, combined with `all`. As in the browser they pass an empty value, which `required` refuses.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsFormsOneTest.kt#field-validate"
```

## Reset and restore

`Button(type = ButtonType.Reset)` or `FormHandle.reset()` returns every control to its `defaultValue` / `defaultChecked` and hides the errors. Each control reports the change through its value callback with the `Reset` reason. A controlled control is told to take its default value; one that was given no default is left as it is, so handle that in `onReset`.

`FormHandle.restore(map)` writes saved values back (reason `Restore`, or `Imperative` for controls without one, such as `FileInput`), for example after process death.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-form-restore"
```

Pickers and date fields work the same way:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP6Test.kt#p6-form-pickers"
```

## Your own controls

`FormControlEffect` makes anything part of the form:

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-form-custom-control"
```

## Differences from ui-sdk React

- Values keep their Kotlin types instead of strings, and a range slider submits one entry per thumb (ui-sdk: `start/end`).
- There is no `form` id attribute, `formAction`, native constraint validation or server submission: `pattern`, `type="email"` and the like are [`FieldRules`](/components/field) passed to `Field(validate = ...)`, not properties of the control.

ui-sdk React reference: https://ui-sdk.dev/docs/react/forms
