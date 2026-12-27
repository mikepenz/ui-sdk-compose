plugins {
    alias(baseLibs.plugins.kotlinMultiplatform)
    alias(baseLibs.plugins.composeMultiplatform)
    alias(baseLibs.plugins.composeCompiler)
    alias(baseLibs.plugins.ktlint)
}

kotlin {
    jvmToolchain(25)
    compilerOptions { allWarningsAsErrors.set(true) }
    jvm()
    sourceSets {
        jvmMain.dependencies {
            implementation(project(":ui-sdk-components"))
            implementation(project(":ui-sdk-compose"))
            implementation(project(":ui-sdk-core"))
            implementation(compose.desktop.currentOs)
        }
    }
}

// -Pbench.forks=N -Pbench.only=regex (scenario/variant) -Pbench.out=dir -Pbench.jfr (one JFR file per fork)
tasks.register<JavaExec>("bench") {
    group = "benchmark"
    val main = kotlin.jvm().compilations.getByName("main")
    classpath(main.output.allOutputs, main.runtimeDependencyFiles)
    mainClass.set("com.mikepenz.uisdk.bench.MainKt")
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) })
    val out = providers.gradleProperty("bench.out").orElse(layout.buildDirectory.dir("bench").map { it.asFile.path })
    args(
        providers.gradleProperty("bench.forks").getOrElse("3"),
        providers.gradleProperty("bench.only").getOrElse(".*"),
        out.get(),
        providers.gradleProperty("bench.jfr").isPresent.toString(),
    )
}

apply(from = rootProject.file("gradle/no-material.gradle.kts"))
