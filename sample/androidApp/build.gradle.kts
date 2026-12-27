// The sample as an Android app: one activity around `:sample`.
plugins {
    alias(baseLibs.plugins.androidApplication)
    alias(baseLibs.plugins.composeCompiler)
    alias(baseLibs.plugins.ktlint)
}

kotlin {
    jvmToolchain(25)
    compilerOptions { allWarningsAsErrors.set(true) }
}

android {
    namespace = "com.mikepenz.uisdk.sample.android"
    compileSdk {
        val (major, minor) = baseLibs.versions.compileSdk.get().split('.').map { it.toInt() } + 0
        version = release(major) { minorApiLevel = minor }
    }
    defaultConfig {
        applicationId = "com.mikepenz.uisdk.sample"
        minSdk = baseLibs.versions.minSdk.get().toInt()
        targetSdk = baseLibs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = version.toString()
    }
}

dependencies {
    implementation(project(":sample"))
    implementation(baseLibs.jetbrains.compose.runtime)
    implementation(baseLibs.jetbrains.compose.foundation)
    implementation(baseLibs.jetbrains.compose.ui)
    // The agent never reaches a release build: the dependency and the code that uses it are debug only.
    debugImplementation(project(":ui-sdk-agent"))
}

apply(from = rootProject.file("gradle/no-material.gradle.kts"))
