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
        namespace = "com.mikepenz.uisdk.agent.protocol"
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

    // Desktop and Android share the java.net.Socket transport.
    applyDefaultHierarchyTemplate()

    sourceSets {
        val jvmAndroidMain = create("jvmAndroidMain") { dependsOn(commonMain.get()) }
        jvmMain.get().dependsOn(jvmAndroidMain)
        androidMain.get().dependsOn(jvmAndroidMain)

        commonMain.dependencies {
            api(baseLibs.kotlinx.coroutines.core)
            api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(baseLibs.kotlinx.coroutines.test)
        }
        named("androidDeviceTest").dependencies {
            implementation("androidx.test:runner:1.7.0")
        }
    }
}

apply(from = rootProject.file("gradle/no-material.gradle.kts"))
apply(from = rootProject.file("gradle/publishing.gradle.kts"))
