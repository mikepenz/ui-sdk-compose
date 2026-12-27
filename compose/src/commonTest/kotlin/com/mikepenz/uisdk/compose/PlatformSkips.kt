package com.mikepenz.uisdk.compose

/**
 * Skips a test that scrolls with the mouse wheel on wasmJs: Compose's test host there never settles after a wheel event
 * (`waitForIdle` times out for a plain `verticalScroll` too). Only platforms that skip declare an actual.
 */
@OptIn(ExperimentalMultiplatform::class)
@OptionalExpectation
@Target(AnnotationTarget.FUNCTION)
expect annotation class IgnoreWithoutWheelScroll()

/**
 * Skips a test where the test host's `BasicTextField` does not move its caret for hardware arrow keys, so they pass it
 * unused. On iOS UIKit's native text input does that, and the headless test binary has none.
 */
@OptIn(ExperimentalMultiplatform::class)
@OptionalExpectation
@Target(AnnotationTarget.FUNCTION)
expect annotation class IgnoreWithoutCaretKeys()

/**
 * Skips a test of Alt on a host whose Alt composes nothing: Android's left Alt composes, and its key map names the keys.
 */
@OptIn(ExperimentalMultiplatform::class)
@OptionalExpectation
@Target(AnnotationTarget.FUNCTION)
expect annotation class IgnoreWhereLeftAltComposes()
