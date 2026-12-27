import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(baseLibs.plugins.kotlinMultiplatform)
    alias(baseLibs.plugins.composeMultiplatform)
    alias(baseLibs.plugins.composeCompiler)
    alias(baseLibs.plugins.androidKmpLibrary)
    alias(baseLibs.plugins.ktlint)
    id("com.mikepenz.convention.publishing")
}

// Test helpers that consumers add as a test dependency: the Compose UI test API is part of its own API.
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
        namespace = "com.mikepenz.uisdk.testing"
        compileSdk {
            val (major, minor) = baseLibs.versions.compileSdk.get().split('.').map { it.toInt() } + 0
            version = release(major) { minorApiLevel = minor }
        }
        minSdk = baseLibs.versions.minSdk.get().toInt()
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":ui-sdk-components"))
            api(project(":ui-sdk-compose"))
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            api(compose.uiTest)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
        }
    }
}

apply(from = rootProject.file("gradle/no-material.gradle.kts"))
apply(from = rootProject.file("gradle/publishing.gradle.kts"))
