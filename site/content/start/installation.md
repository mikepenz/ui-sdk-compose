---
title: Installation
description: Modules, targets, toolchain and the build conventions you inherit when you consume or contribute to ui-sdk-compose.
section: start
order: 2
---
## Modules

All artifacts use the group `com.mikepenz.uisdk` and version `0.5.1`.

| Artifact (Gradle project) | Directory | Depend on it when |
|---|---|---|
| `ui-sdk-components` | `components/` | You want the 52 ready-made unstyled components. It has `api` dependencies on the two modules below, so you need nothing else. |
| `ui-sdk-compose` | `compose/` | You build your own components from behaviors: `remember…` functions, `Modifier` bindings, `PopupHost`, semantics. It has an `api` dependency on `ui-sdk-core`. |
| `ui-sdk-core` | `core/` | You want the pure Kotlin state machines and math without Compose. It depends on `kotlinx-coroutines-core` only. |
| `ui-sdk-testing` | `testing/` | Your tests check widgets against accessibility patterns (new in 0.3.0; a test dependency). See [the testing kit](/guides/testing#the-testing-kit). |

Project names equal the artifact ids, so a composite build substitutes dependencies without extra wiring:

```kotlin
// settings.gradle.kts
includeBuild("../ui-sdk-compose")

// build.gradle.kts, Kotlin Multiplatform module
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
            // or only the lower layers:
            // implementation("com.mikepenz.uisdk:ui-sdk-compose:0.5.1")
            // implementation("com.mikepenz.uisdk:ui-sdk-core:0.5.1")
        }
    }
}
```

### From mavenLocal

The library is not on a remote Maven repository, but you can publish it to `mavenLocal()` from a checkout. On macOS, without `-Pdev` (which would publish only the JVM and Android variants):

```bash
./gradlew publishToMavenLocal
```

Then add `mavenLocal { content { includeGroup("com.mikepenz.uisdk") } }` to the repositories of your app and use the same coordinates **without** `includeBuild` (a composite build wins over anything published). This publishes all library modules for Android, JVM, iOS (arm64, simulator arm64) and wasmJs, with sources; `ui-sdk-agent-host` also as a self-contained jar, `com.mikepenz.uisdk:ui-sdk-agent-host-jvm:0.5.1:all`. Nothing is signed.

Your app needs JDK 25 or newer (the classes are Java 25 bytecode), and on Android `compileSdk` 37.2 or newer and `minSdk` 37.

## Targets and what is verified

| Target | Status |
|---|---|
| JVM (desktop) | The library tests (`runComposeUiTest`) and all sample tests run here. |
| Android | Kotlin Multiplatform Android library plugin; `minSdk` and `targetSdk` come from `settings.gradle.kts` (37). The library tests run on an emulator. Back-gesture and IME paths are not exercised. |
| iOS (arm64, simulator arm64) | The library tests run on the simulator; the device target is compile-checked only. |
| wasmJs | The library tests run in headless Chrome; the sample app runs in the browser as the [live demo](/demo/). |

Screen reader verification is minimal: a few cases with TalkBack on an emulator, none with VoiceOver or NVDA. See [Known gaps](/guides/known-gaps).

## Toolchain

- **JDK 25.** Every module sets `jvmToolchain(25)`.
- **Kotlin and Compose Multiplatform versions** come from the shared version catalog `com.mikepenz:version-catalog:0.25.1`, plus overrides in `settings.gradle.kts` (the Android Gradle Plugin and Compose Hot Reload are pre-release versions). Match your Compose Multiplatform version to what the library resolves.
- **Gradle wrapper, not npm.** The repository ships `gradlew`; nothing in the library or in this documentation site needs npm. The site generator is a Python 3 script with no dependencies.

## Conventions you inherit

- `explicitApi()` is on in the library modules: public declarations need `public` and explicit types. Everything not marked `public` is internal and not API.
- Warnings are errors (`allWarningsAsErrors`). A compiler warning fails the build.
- ktlint is applied to every module; `./gradlew ktlintCheck` must pass.
- **No Material.** The libraries depend on Compose `runtime`, `foundation` and `ui`. Material artifacts are excluded from every configuration and a `verifyNoMaterial` task fails the build if one reaches a runtime classpath.
- Documentation snippets are real code: every Kotlin example on the pages of this site is compiled and exercised with real input by tests in the `sample` module.

## Build and test commands

Run from the repository root. `-Pdev` restricts the build to the JVM target (the fast inner loop); omit it to configure all targets.

```bash
./gradlew -Pdev :ui-sdk-core:jvmTest          # core unit tests (commonTest, run on the JVM)
./gradlew -Pdev :ui-sdk-compose:jvmTest       # runComposeUiTest tests of the bindings
./gradlew -Pdev :ui-sdk-components:jvmTest    # runComposeUiTest tests of the 52 components
./gradlew -Pdev :sample:jvmTest               # sample app tests, including the documentation snippets
./gradlew -Pdev ktlintCheck                   # style, all modules
./gradlew :ui-sdk-components:iosSimulatorArm64Test    # the library tests on the iOS simulator
scripts/android-tests.sh emulator-5554                # ... on an Android emulator
scripts/wasm-tests.sh                                 # ... on wasmJs in headless Chrome
./gradlew :sample:run                         # the desktop sample app
```

See [Testing](/guides/testing) for how the tests are organised and how to write one for your own component.

## Next

[Getting started](/start/getting-started) renders your first component.
