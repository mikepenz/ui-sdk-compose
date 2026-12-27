rootProject.name = "ui-sdk"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }

    versionCatalogs {
        create("baseLibs") {
            from("com.mikepenz:version-catalog:0.25.1")
            // Platform floor and tool versions on top of the catalog.
            version("agp", "9.7.0-alpha01")
            version("composeHotReload", "1.4.0-alpha01")
            version("dokka", "2.3.1")
            version("minSdk", "37")
            version("targetSdk", "37")
        }
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// Project names double as published artifact ids (ui-sdk-core ...), so an includeBuild consumer can substitute
// `com.mikepenz.uisdk:ui-sdk-core` without extra wiring. Directories keep their short names.
include(":ui-sdk-core")
project(":ui-sdk-core").projectDir = file("core")
include(":ui-sdk-compose")
project(":ui-sdk-compose").projectDir = file("compose")
include(":ui-sdk-components")
project(":ui-sdk-components").projectDir = file("components")
include(":ui-sdk-testing")
project(":ui-sdk-testing").projectDir = file("testing")
include(":ui-sdk-agent-protocol")
project(":ui-sdk-agent-protocol").projectDir = file("agent-protocol")
include(":ui-sdk-agent")
project(":ui-sdk-agent").projectDir = file("agent")
include(":ui-sdk-agent-host")
project(":ui-sdk-agent-host").projectDir = file("agent-host")
include(":sample")
include(":sample:androidApp")

// Runtime benchmark against plain Compose foundation: `./gradlew -Pdev :benchmark:bench`. No tests, not published.
include(":benchmark")
