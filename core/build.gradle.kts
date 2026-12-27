import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(baseLibs.plugins.kotlinMultiplatform)
    alias(baseLibs.plugins.androidKmpLibrary)
    alias(baseLibs.plugins.ktlint)
    id("com.mikepenz.convention.publishing")
}

kotlin {
    jvmToolchain(25)
    explicitApi()
    compilerOptions { allWarningsAsErrors.set(true) }

    jvm()
    // -Pdev: JVM-only inner loop; full target set otherwise.
    if (!providers.gradleProperty("dev").isPresent) {
        iosArm64()
        iosSimulatorArm64()

        @OptIn(ExperimentalWasmDsl::class)
        wasmJs { browser() }
    }

    android {
        namespace = "com.mikepenz.uisdk.core"
        compileSdk {
            val (major, minor) = baseLibs.versions.compileSdk.get().split('.').map { it.toInt() } + 0
            version = release(major) { minorApiLevel = minor }
        }
        minSdk = baseLibs.versions.minSdk.get().toInt()
        // Runs commonTest on a device or emulator (scripts/android-tests.sh).
        withDeviceTestBuilder { sourceSetTreeName = "test" }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(baseLibs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(baseLibs.kotlinx.coroutines.test)
        }
        jvmTest.dependencies {
        }
        named("androidDeviceTest").dependencies {
            implementation("androidx.test:runner:1.7.0")
        }
    }
}

apply(from = rootProject.file("gradle/no-material.gradle.kts"))
apply(from = rootProject.file("gradle/publishing.gradle.kts"))
