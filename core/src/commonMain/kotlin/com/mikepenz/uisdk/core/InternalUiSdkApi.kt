package com.mikepenz.uisdk.core

/**
 * What the library's own modules share: the plumbing of the agent bridge, the state behind a popup or a toast region and
 * the math of swipes, snap points and scrollbars. It may change in any release. Opt in to build on it.
 */
@RequiresOptIn(message = "Internal to ui-sdk: it may change in any release.", level = RequiresOptIn.Level.ERROR)
@Retention(AnnotationRetention.BINARY)
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.PROPERTY_SETTER,
    AnnotationTarget.TYPEALIAS,
)
public annotation class InternalUiSdkApi
