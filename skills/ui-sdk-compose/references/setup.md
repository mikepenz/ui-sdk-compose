# Setup

## Dependency

Group `com.mikepenz.uisdk`, version `0.5.1`. Nothing is on a remote Maven repository yet: consume the repository with a composite build (below), or run
`./gradlew publishToMavenLocal` in the checkout (no `-Pdev`) and use the same coordinates with `mavenLocal()` in your repositories and no `includeBuild`.
Built with Kotlin 2.5.0 and Compose Multiplatform 1.13.0 (JDK 25 toolchain); use the same Compose Multiplatform version.

```kts
// consumer settings.gradle.kts
includeBuild("../ui-sdk-compose")   // path to the checkout
```

```kts
// consumer build.gradle.kts (Kotlin Multiplatform module)
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1") // brings -compose and -core (api)
            // or only the lower layers: ui-sdk-compose (bindings), ui-sdk-core (pure Kotlin, no Compose)
        }
    }
}
```

| Artifact | Use it when |
|---|---|
| `ui-sdk-components` | You use the ready-made parts (most apps) |
| `ui-sdk-compose` | You only bind behaviors (`rememberRovingFocus`, `rememberPopup`, `PopupHost`) in your own components |
| `ui-sdk-core` | You need the state machines without Compose (tests of logic, non-UI code) |

Targets: Android, JVM (desktop), iOS (arm64, simulator arm64), wasmJs. The library tests run on the JVM, the iOS simulator, an Android emulator and wasmJs; `iosArm64` is compile-checked.
Do not add Material or any styling dependency.

## Root providers

Once, at the root of every window or screen host, below the theme providers:

```kotlin
@Composable
fun UiRoot(content: @Composable () -> Unit) {
    UiSdkRoot(
        // overlayHost = { OverlayHost { options -> /* your alert dialog */ } },
        // toastRegion = { ToastRegion { item, _ -> /* your toast */ } },
    ) { content() }
}
```

`UiSdkRoot` (`ui-sdk-components`, `components.root`) composes, outermost first, `ProvideIsApple` (`isApple` is detected),
`InputModalityProvider` (`focusVisible`), `ShortcutHost`, `PopupHost` (every popup-based component must be **below** it) with
`overlayHost` inside, and `toastRegion` over the host so toasts stay above dialogs. Each also works on its own; with only
`:ui-sdk-compose`, nest the first four yourself in that order.

`PopupHost(modifier, host, contentPassesThrough = false, content)`: pass `rememberLayerHost()` as `host` only when code outside composition
needs the layer stack. Presses on empty host area reach the siblings below; presses on pointer-handling host content do not.

## Test dependencies (JVM)

```kts
kotlin {
    sourceSets {
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(compose.desktop.currentOs)
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
        }
    }
}
```

Run Gradle, never npm. Next: [build-interface.md](build-interface.md) or [create-component.md](create-component.md).
