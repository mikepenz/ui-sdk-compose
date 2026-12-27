---
title: Color Picker
description: One color edited in HSV, HSL, sRGB or OKLCH through an area, sliders, text and channel inputs, swatches and an eye dropper hook.
section: components
group: Date and color
react: https://ui-sdk.dev/docs/react/components/color-picker
---

# Color Picker

Use Color Picker to choose a color. A root holds one color in a working space (`Hsv`, `Hsl`, `Srgb` or `Oklch`) and you compose the controls: a two-channel area, sliders for any channel (and alpha), a swatch showing the result, a CSS text input, per-channel number inputs, a list of preset swatches and an eye dropper. The value is CSS color text (`#336699`, `oklch(0.7 0.1 150)`), written the way the working space is (see [Value format](#value-format)) or in the `format` you choose.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.colorpicker.rememberColorPickerController
import com.mikepenz.uisdk.core.color.ColorChannel
import com.mikepenz.uisdk.core.color.ColorFormat
import com.mikepenz.uisdk.core.color.ColorPickerReason
import com.mikepenz.uisdk.core.color.ColorSpace
import com.mikepenz.uisdk.core.color.Gamut
import com.mikepenz.uisdk.core.color.convertColor
import com.mikepenz.uisdk.core.color.parseColor
```

## Composition

```text
ColorPicker                       ColorPicker(value, onValueChange, space, format, gamut, ...) { info -> }   slot color-picker
├── ColorPickerArea               ColorPickerScope.ColorPickerArea(modifier, x, y) { area -> }                      slot color-picker-area
│   ├── ColorPickerAreaCanvas     ColorPickerAreaScope.ColorPickerAreaCanvas { area -> }                     slot color-picker-area-canvas
│   └── ColorPickerAreaThumb      ColorPickerAreaScope.ColorPickerAreaThumb { thumb -> }                     slot color-picker-area-thumb
├── ColorPickerSlider             ColorPickerScope.ColorPickerSlider(modifier, channel, orientation) { slider -> }slot color-picker-slider
│   └── ColorPickerSliderThumb    ColorPickerSliderScope.ColorPickerSliderThumb { thumb -> }                 slot color-picker-slider-thumb
├── ColorPickerSwatch             ColorPickerScope.ColorPickerSwatch { swatch -> }                           slot color-picker-swatch
├── ColorPickerSwatches           ColorPickerScope.ColorPickerSwatches(label) { }                            slot color-picker-swatches
│   └── ColorPickerSwatchItem     ColorPickerSwatchesScope.ColorPickerSwatchItem(value) { item -> }          slot color-picker-swatch-item
├── ColorPickerInput              ColorPickerScope.ColorPickerInput(label, textStyle) { input -> }           slot color-picker-input
├── ColorPickerChannelInput       ColorPickerScope.ColorPickerChannelInput(modifier, channel, label) { input -> }slot color-picker-channel-input
└── ColorPickerEyeDropper         ColorPickerScope.ColorPickerEyeDropper(label) { dropper -> }               slot color-picker-eye-dropper
```

The root is a `Box`: arrange the parts in a `Column`/`Row`. `ColorPickerArea` and `ColorPickerSlider` lay their children out on top of each other; the thumb is positioned from the color. They take their `x`/`y` or `channel` as the *first* parameters, so pass `modifier =` by name. Give the area and the sliders a size.
The picker's own color type (`com.mikepenz.uisdk.core.color.Color`) is not a Compose `Color`: this helper converts it for painting (`ColorPickerAreaState.colorAt(fx, fy)` and `ColorPickerSliderState.colorAt(fraction)` sample the color under a place of the area or the slider for gradients):

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#color-picker-paint"
```

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#color-picker-basic"
```

A press in the area jumps the thumb (reason `TrackPress`), a drag follows (`Drag`, captured outside the area) and focuses the thumb. A finger or pen changes nothing as it goes down: it drags once it moves past the touch slop (along the axis of a `ColorPickerSlider`, either way in the area), and a tap jumps the thumb as it lifts. So a scroll that starts on a color slider changes nothing; one that starts on the area moves the color, because both directions set a channel there. The arrow keys on a thumb step (`StepKey`, Shift x10) and **commit** every press. `onValueChange` fires on every step; `onValueCommit` fires once when an interaction ends. The text input reads any CSS color on Enter or when it loses focus (`InputCommit`); text that is not a color is put back, Escape restores the current text. The alpha slider edits transparency (`#66339980` style hex).

### Controlled value, swatches, eye dropper and controller

`value` (CSS text) makes the picker controlled: store what `onValueChange` reports. `ColorPickerSwatches` is a list of preset colors (one tab stop, arrows move, Enter/Space/press pick with `ItemPress`); an item is `selected` when it equals the current color in any notation. There is no screen sampler in common Compose: `onRequestEyedropper` asks *your host* for a color (`EyeDropperPick`) and enables the part. The controller sets any CSS color (`Imperative`).

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#color-picker-controlled"
```

### Value format

Without a `format` the value is written the way the space is:

| `space` | Value written as |
|---|---|
| `Hsv` | hex, like `#0ea5e9` |
| `Hsl` | `hsl(198.63 88.66% 48.43%)` |
| `Srgb` | `rgb(14 165 233)` |
| `Oklch` | `oklch(0.6847 0.1479 237.32)` |

`format = ColorFormat.Hex` (or any other) writes that notation in every space.

### OKLCH and gamut

`space = ColorSpace.Oklch` edits chroma and lightness in the area and hue in the slider and writes `oklch(...)`. `gamut = Gamut.Srgb` (the default) limits the color; `info.outOfGamut` is `true` while it exceeds the gamut (during a drag), `gamut = null` allows any color, `Gamut.P3` the wide gamut.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsDataTest.kt#color-picker-oklch"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. `ColorPickerInput` and `ColorPickerChannelInput` take a `TextPartRender`, which gets the `modifier` for the text field and a `UiTextBinding` with everything else it needs. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot | Part | What to read in `content` |
|---|---|---|
| `color-picker` | root | `ColorPickerState` |
| `color-picker-area`, `color-picker-area-canvas` | area, canvas | `ColorPickerAreaState` |
| `color-picker-area-thumb`, `color-picker-slider-thumb` | thumbs | `ColorPickerThumbState` |
| `color-picker-slider` | `ColorPickerSlider` | `ColorPickerSliderState` |
| `color-picker-swatch` | `ColorPickerSwatch` | `ColorPickerSwatchState` |
| `color-picker-swatches`, `color-picker-swatch-item` | presets | `ColorPickerSwatchItemState` |
| `color-picker-input`, `color-picker-channel-input` | text fields | `ColorPickerInputState` |
| `color-picker-eye-dropper` | eye dropper | `ColorPickerEyeDropperState` |

| State class | Fields |
|---|---|
| `ColorPickerState` | `value` (CSS text), `color`, `space`, `disabled`, `readOnly`, `required`, `outOfGamut` |
| `ColorPickerAreaState` | `info`, `x`, `y` (`ColorChannel`), `xFraction`, `yFraction` (0..1, y from the bottom), `dragging`, `colorAt(fx, fy)` |
| `ColorPickerSliderState` | `info`, `channel`, `channelValue` (human units), `min`, `max`, `fraction`, `orientation`, `dragging`, `colorAt(fraction)` |
| `ColorPickerThumbState` | `info`, `channels`, `xFraction`, `yFraction`, `dragging`, `interaction` |
| `ColorPickerSwatchState` | `info`, `value` |
| `ColorPickerSwatchItemState` | `value`, `color` (`null` when unreadable), `selected`, `disabled`, `interaction` |
| `ColorPickerInputState` | `info`, `channel` (`null` for the text input), `interaction` |
| `ColorPickerEyeDropperState` | `info`, `supported`, `interaction` |

## API Reference

### ColorPicker

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Root (slot `color-picker`). |
| `value` | `String?` | `null` | CSS color; non-null controls the picker. |
| `defaultValue` | `String` | `"#000000"` | Initial color. |
| `onValueChange` | `((String, ColorChangeDetails) -> Unit)?` | `null` | Every step, value in `format`; `details.color` is the new color, `cancel()` refuses. |
| `onValueCommit` | `((String, ColorChangeDetails) -> Unit)?` | `null` | Once when an interaction ends. |
| `space` | `ColorSpace` | `Hsv` | Working space: `Hsv`, `Hsl`, `Srgb` or `Oklch` (others throw). |
| `format` | `ColorFormat?` | `null` | Written notation; `null` follows `space` (see Value format). |
| `gamut` | `Gamut?` | `Gamut.Srgb` | Limit; `null` allows any color. |
| `disabled` | `Boolean` | `false` | Parts inert and not focusable. |
| `readOnly` | `Boolean` | `false` | Focus works, edits do not. |
| `required` | `Boolean` | `false` | In `ColorPickerState`; a color picker always has a value, so it never blocks a form. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `label` | `String?` | `null` | Accessible name of the root. |
| `onRequestEyedropper` | `(suspend () -> Color?)?` | `null` | Host hook that returns a sampled color (core `Color`) or `null`. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `controller` | `Controller<ColorPickerApi>?` | `null` | From `rememberColorPickerController()`. |
| `content` | `@Composable ColorPickerScope.(ColorPickerState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `ColorPickerArea` | `x: ColorChannel? = null`, `y: ColorChannel? = null`, `modifier`, `content: @Composable ColorPickerAreaScope.(ColorPickerAreaState) -> Unit` (default channels: HSV saturation/brightness, HSL saturation/lightness, sRGB red/green, OKLCH chroma/lightness) |
| `ColorPickerAreaCanvas` | `modifier`, `content: @Composable (ColorPickerAreaState) -> Unit` |
| `ColorPickerAreaThumb`, `ColorPickerSliderThumb` | `modifier`, `content: @Composable (ColorPickerThumbState) -> Unit = {}` |
| `ColorPickerSlider` | `channel: ColorChannel? = null` (hue; blue for sRGB; `ColorChannel.Alpha`), `orientation: Orientation = Horizontal`, `modifier`, `content: @Composable ColorPickerSliderScope.(ColorPickerSliderState) -> Unit` |
| `ColorPickerSwatch` | `modifier`, `content: @Composable (ColorPickerSwatchState) -> Unit` |
| `ColorPickerSwatches` | `modifier`, `label: String? = null`, `content: @Composable ColorPickerSwatchesScope.() -> Unit` |
| `ColorPickerSwatchItem` | `value: String` (any CSS color), `modifier`, `content: @Composable (ColorPickerSwatchItemState) -> Unit` |
| `ColorPickerInput` | `modifier`, `label: String? = null`, `textStyle: TextStyle = TextStyle.Default`, `content: @Composable (ColorPickerInputState) -> Unit = {}` |
| `ColorPickerChannelInput` | `channel: ColorChannel? = null` (the first channel of the space), `modifier`, `label`, `textStyle`, `content` as above; numbers in human units (degrees, percent, 0-255) |
| `ColorPickerEyeDropper` | `modifier`, `label: String = "Pick color from screen"`, `content: @Composable (ColorPickerEyeDropperState) -> Unit` |

### ColorPickerApi, channels and reasons

| Member | Description |
|---|---|
| `value` | The current value as CSS text in the picker's format. |
| `setValue(String)` | Set from any CSS color (reason `Imperative` unless one is passed, callbacks run); `false` when not a color, canceled, disabled/read-only or unchanged. |
| `focus()` | Focus the area thumb, or the first slider thumb. |
| `ColorChannel.of(space)`, `ColorChannel.Alpha` | The channels of a space (`id`, `min`, `max`, `step`, `isHue`, `isAlpha`). |
| `ColorSpace` | the picker accepts `Hsv`, `Hsl`, `Srgb`, `Oklch` |
| `ColorFormat` | `Hex`, `Srgb`, `SrgbLinear`, `DisplayP3`, `Hsl`, `Hwb`, `Hsv`, `Lab`, `Lch`, `Oklab`, `Oklch`, `XyzD65`, `XyzD50` (HSV has no CSS syntax and writes `hsl()`) |
| `Gamut` | `Srgb`, `P3` |
| `parseColor(text)`, `formatColor(color, format)`, `convertColor(color, space)` | Pure color helpers. |
| `ColorPickerReason` | `TrackPress`, `Drag`, `StepKey`, `InputCommit`, `ItemPress`, `EyeDropperPick`, `Reset`, `Restore`, `Imperative` (`Reset`/`Restore` come from a form) |

## Accessibility

### Keyboard

| Key | Effect |
|---|---|
| `Tab` | Visits the area thumb, slider thumbs, inputs and the swatch list (one stop). |
| Arrows on a thumb | Step the channel(s): across/up in the area, along the slider; `Shift` x10; swapped in RTL for horizontal sliders. |
| `PageUp` / `PageDown` | A tenth of the channel (of the vertical channel in the area). |
| `Home` / `End` | Channel bounds. |
| `Enter` in an input | Read the color or number. |
| `Escape` in an input | Put the current text back. |
| Arrows / `Home` / `End` on swatches | Move between presets (one tab stop). |
| `Enter` / `Space` on a swatch | Pick it. |

Semantics: thumbs are sliders with value, range and a state description (`Saturation 50, Brightness 75`; the slider thumb's value in human units); inputs are named by their `label` (the channel name for channel inputs) and flag `Out of gamut`; the root description is `label`; thumbs expose a set-progress action for assistive technology. Swatches are an option list named by `label`. The channel names come from `ScreenReaderStrings.colorChannel` and `colorChannelPair` ([words a screen reader hears](/guides/concepts#words-a-screen-reader-hears)).

## Differences from ui-sdk React

- The color helpers live in `:ui-sdk-core` (`parseColor`, `formatColor`, `convertColor`) with the core `Color` type; painting uses `colorAt` and your own conversion to a Compose color.
- No `form` attribute; a [Form](/guides/forms) receives the value as CSS text, resets and restores it.
- `onRequestEyedropper` replaces the browser `EyeDropper`: the host supplies the color.
- No CSS variables (`--color-area-background`, ...): sample colors with `colorAt` and use the thumb fractions (`xFraction`, `yFraction`, `fraction`).
- `gamut` takes `Gamut.Srgb`, `Gamut.P3` or `null` (ui-sdk: `"p3"`, `false`, default sRGB).

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/color-picker
