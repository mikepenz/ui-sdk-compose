package com.mikepenz.uisdk.components.controlsupport

/**
 * Skips a test where the test host's `BasicTextField` does not move its caret for hardware arrow and Home keys. On iOS
 * UIKit's native text input does that, and the headless test binary has none. Only platforms that skip declare an actual.
 */
@OptIn(ExperimentalMultiplatform::class)
@OptionalExpectation
@Target(AnnotationTarget.FUNCTION)
expect annotation class IgnoreWithoutCaretKeys()

/**
 * Skips a test that scrolls with the mouse wheel on wasmJs: Compose's test host there never settles after a wheel event
 * (`waitForIdle` times out for a plain `verticalScroll` too). Only platforms that skip declare an actual.
 */
@OptIn(ExperimentalMultiplatform::class)
@OptionalExpectation
@Target(AnnotationTarget.FUNCTION)
expect annotation class IgnoreWithoutWheelScroll()

/**
 * Skips a test that expects arrow or page keys a component does not use to leave focus where it is on Android, where the
 * system moves focus to the neighbor itself (d-pad navigation). Only platforms that skip declare an actual.
 */
@OptIn(ExperimentalMultiplatform::class)
@OptionalExpectation
@Target(AnnotationTarget.FUNCTION)
expect annotation class IgnoreWithArrowFocusTraversal()
