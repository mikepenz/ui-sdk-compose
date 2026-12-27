import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(baseLibs.plugins.kotlinMultiplatform)
    alias(baseLibs.plugins.composeMultiplatform)
    alias(baseLibs.plugins.composeCompiler)
    alias(baseLibs.plugins.androidKmpLibrary)
    alias(baseLibs.plugins.ktlint)
}

// Proof app: a pseudo-designed UI built ONLY on :components/:compose/:core (no Material). Desktop JVM + functional UI
// tests, the same app in the browser (wasmJs) as the live demo of the documentation site, on Android (`:sample:androidApp`)
// and on iOS (`iosApp/`). An agent can drive it on each, in developer builds only (docs/AGENT-BRIDGE.md).
val allTargets = !providers.gradleProperty("dev").isPresent // -Pdev: the libraries have no wasmJs or iOS target then.
// What can be handed out (the desktop app, the iOS framework, the public browser demo) has no agent code; a developer build
// asks for it with -PsampleAgent. Android has build types instead: `:sample:androidApp` adds the agent to its debug build.
val agentBuild = providers.gradleProperty("sampleAgent").isPresent

kotlin {
    jvmToolchain(25)
    compilerOptions { allWarningsAsErrors.set(true) }

    jvm()
    android {
        namespace = "com.mikepenz.uisdk.sample.lib"
        compileSdk {
            val (major, minor) = baseLibs.versions.compileSdk.get().split('.').map { it.toInt() } + 0
            version = release(major) { minorApiLevel = minor }
        }
        minSdk = baseLibs.versions.minSdk.get().toInt()
    }
    if (allTargets) {
        listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
            target.binaries.framework { baseName = "SampleKit" }
        }

        @OptIn(ExperimentalWasmDsl::class)
        wasmJs {
            outputModuleName.set("demo")
            browser()
            binaries.executable()
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":ui-sdk-components"))
            implementation(project(":ui-sdk-compose"))
            implementation(project(":ui-sdk-core"))
            implementation(baseLibs.jetbrains.compose.runtime)
            implementation(baseLibs.jetbrains.compose.foundation)
            implementation(baseLibs.jetbrains.compose.ui)
        }
        // `AgentSample`, the agent's side of a developer build.
        val agentSources = "src/agentShared/kotlin"
        jvmMain {
            dependencies { implementation(compose.desktop.currentOs) }
            if (agentBuild) {
                kotlin.srcDir(agentSources)
                kotlin.srcDir("src/jvmAgent/kotlin")
                dependencies { implementation(project(":ui-sdk-agent")) }
            } else {
                kotlin.srcDir("src/jvmPublic/kotlin")
            }
        }
        androidMain.dependencies { api("androidx.activity:activity-compose:1.13.0") }
        if (allTargets) {
            iosMain {
                if (agentBuild) {
                    kotlin.srcDir(agentSources)
                    kotlin.srcDir("src/iosAgent/kotlin")
                    dependencies { implementation(project(":ui-sdk-agent")) }
                } else {
                    kotlin.srcDir("src/iosPublic/kotlin")
                }
            }
            wasmJsMain {
                if (agentBuild) {
                    kotlin.srcDir(agentSources)
                    kotlin.srcDir("src/wasmJsAgent/kotlin")
                    dependencies { implementation(project(":ui-sdk-agent")) }
                } else {
                    kotlin.srcDir("src/wasmJsPublic/kotlin")
                }
            }
        }
        // AgentEndToEndTest drives the sample whether or not the build has the agent.
        if (!agentBuild) jvmTest { kotlin.srcDir(agentSources) }
        jvmTest.dependencies {
            implementation(project(":ui-sdk-agent"))
            implementation(project(":ui-sdk-testing"))
            implementation(kotlin("test"))
            implementation(compose.desktop.currentOs)
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
        }
    }
}

compose.desktop {
    application { mainClass = "com.mikepenz.uisdk.sample.MainKt" }
}

if (allTargets) {
    // The static live demo: compiled and Binaryen-optimized modules, the Skiko runtime and index.html, loaded as plain ES
    // modules. Deliberately not `wasmJsBrowserDistribution`, which bundles with webpack and needs npm.
    tasks.register<Sync>("wasmDemo") {
        group = "distribution"
        description = "Assembles the browser demo of the sample into build/wasmDemo (no npm, no bundler)."
        from(tasks.named("compileProductionExecutableKotlinWasmJsOptimize")) { exclude("**/*.map") }
        from(tasks.named("unpackSkikoRuntimeForWasmJs")) { include("**/skiko.mjs", "**/skiko.wasm") }
        from(tasks.named("wasmJsProcessResources"))
        from(rootProject.file("LICENSE"), rootProject.file("NOTICE"))
        includeEmptyDirs = false
        eachFile { path = path.substringAfterLast('/') }
        // Its own directory, so that a developer build is never picked up by the documentation site.
        into(layout.buildDirectory.dir(if (agentBuild) "wasmDemoAgent" else "wasmDemo"))
    }
}

// AgentEndToEndTest drives the app through the real agent host.
tasks.named<Test>("jvmTest") {
    val hostJar = rootProject.file("agent-host/build/libs/ui-sdk-agent-host.jar")
    dependsOn(":ui-sdk-agent-host:hostJar")
    inputs.file(hostJar).withPropertyName("agentHostJar").withPathSensitivity(PathSensitivity.NONE)
    systemProperty("uisdk.agentHostJar", hostJar.absolutePath)
}

apply(from = rootProject.file("gradle/no-material.gradle.kts"))
