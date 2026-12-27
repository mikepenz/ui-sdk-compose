package com.mikepenz.uisdk.components.preferences

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** The chosen values of the enclosing [Preferences], by [Preference.name]. */
public class PreferenceValues internal constructor(private val map: Map<String, String>) {
    /** The value of the preference [name], or `null`. */
    public operator fun get(name: String): String? = map[name]

    /** Every value. */
    public val all: Map<String, String> get() = map

    public companion object {
        /** No values. */
        public val Empty: PreferenceValues = PreferenceValues(emptyMap())
    }
}

/** The preference values of the enclosing [Preferences]; [PreferenceValues.Empty] outside one. */
public val LocalPreferenceValues: ProvidableCompositionLocal<PreferenceValues> = staticCompositionLocalOf { PreferenceValues.Empty }

/** Reads the current state of [preference] and recomposes when it changes (ui-sdk `usePreference`); works inside or outside [Preferences]. */
@Composable
public fun rememberPreference(preference: Preference): PreferenceState {
    var state by remember(preference) { mutableStateOf(preference.get()) }
    DisposableEffect(preference) {
        val stop = preference.subscribe { state = it }
        state = preference.get()
        onDispose(stop)
    }
    return state
}

/** The value of the preference [name] in effect here (`"view"`), or `null` outside any preference of that name. */
@Composable
public fun preferenceValue(name: String): String? = LocalPreferenceValues.current[name]

/** Keeps [this] color scheme's system scheme up to date from [isDark] (the platform's dark theme by default) while in the composition. */
@Composable
public fun FollowSystemColorScheme(preference: ColorSchemePreference, isDark: Boolean = isSystemInDarkTheme()) {
    DisposableEffect(preference, isDark) {
        preference.setSystem(if (isDark) SystemScheme.Dark else SystemScheme.Light)
        onDispose { }
    }
}

/**
 * ui-sdk `Preferences`: applies each of [preferences] to [content] and subscribes it (so saved values are read back and kept in
 * sync). The chosen values are read with [preferenceValue] or [LocalPreferenceValues] and styling follows them; they cascade
 * to every nested [Preferences]. It adds no layout node of its own.
 */
@Composable
public fun Preferences(preferences: List<Preference>, content: @Composable () -> Unit) {
    val parent = LocalPreferenceValues.current
    val states = preferences.map { rememberPreference(it) }
    val merged = LinkedHashMap<String, String>(parent.all)
    preferences.forEachIndexed { i, p -> merged[p.name] = states[i].value }
    val values = remember(merged.toMap()) { PreferenceValues(merged.toMap()) }
    CompositionLocalProvider(LocalPreferenceValues provides values, content = content)
}
