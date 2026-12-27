import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(baseLibs.plugins.kotlinMultiplatform)
    alias(baseLibs.plugins.composeMultiplatform)
    alias(baseLibs.plugins.composeCompiler)
    alias(baseLibs.plugins.androidKmpLibrary)
    alias(baseLibs.plugins.ktlint)
    id("com.mikepenz.convention.publishing")
}

kotlin {
    jvmToolchain(25)
    explicitApi()
    compilerOptions {
        allWarningsAsErrors.set(true)
        optIn.add("com.mikepenz.uisdk.core.InternalUiSdkApi")
    }

    jvm()
    // -Pdev: JVM-only inner loop; full target set otherwise.
    if (!providers.gradleProperty("dev").isPresent) {
        iosArm64()
        iosSimulatorArm64()

        @OptIn(ExperimentalWasmDsl::class)
        wasmJs {
            browser()
            binaries.executable()
        }
    }

    android {
        namespace = "com.mikepenz.uisdk.agent"
        compileSdk {
            val (major, minor) = baseLibs.versions.compileSdk.get().split('.').map { it.toInt() } + 0
            version = release(major) { minorApiLevel = minor }
        }
        minSdk = baseLibs.versions.minSdk.get().toInt()
        // Runs commonTest on a device or emulator (scripts/android-tests.sh).
        withDeviceTestBuilder { sourceSetTreeName = "test" }.configure {
            instrumentationRunner = "com.mikepenz.uisdk.androidtest.ViewportTestRunner"
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(baseLibs.kotlinx.coroutines.core)
            api(baseLibs.jetbrains.compose.runtime)
            api(baseLibs.jetbrains.compose.foundation)
            api(baseLibs.jetbrains.compose.ui)
            api(project(":ui-sdk-core"))
            api(project(":ui-sdk-compose"))
            api(project(":ui-sdk-components"))
            api(project(":ui-sdk-agent-protocol"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(baseLibs.kotlinx.coroutines.test)
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
        }
        jvmMain.dependencies {
            // Dispatchers.Main on the desktop.
            implementation(baseLibs.kotlinx.coroutines.swing)
        }
        androidMain.dependencies {
            implementation(baseLibs.kotlinx.coroutines.android)
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
        }
        named("androidDeviceTest") {
            // The test runner the device tests share.
            kotlin.srcDir(rootProject.file("android-device-test/kotlin"))
        }
        named("androidDeviceTest").dependencies {
            implementation("androidx.test:runner:1.7.0")
            implementation(baseLibs.androidx.compose.ui.test.manifest)
        }
    }
}

// The Compose resources plugin registers this task for the device test without an output directory when the library has no
// Android resources of its own. There are no Compose resources to copy.
tasks.matching { it.name == "copyAndroidDeviceTestComposeResourcesToAndroidAssets" }.configureEach { enabled = false }

apply(from = rootProject.file("gradle/no-material.gradle.kts"))
apply(from = rootProject.file("gradle/publishing.gradle.kts"))
