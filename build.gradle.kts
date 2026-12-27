plugins {
    alias(baseLibs.plugins.conventionPlugin)

    // Declared once here so each subproject does not load them into its own classloader.
    alias(baseLibs.plugins.kotlinMultiplatform) apply false
    alias(baseLibs.plugins.composeMultiplatform) apply false
    alias(baseLibs.plugins.composeCompiler) apply false
    alias(baseLibs.plugins.androidKmpLibrary) apply false
    alias(baseLibs.plugins.androidApplication) apply false
    alias(baseLibs.plugins.ktlint) apply false
    // `com.mikepenz.convention.publishing` (applied by the library modules) needs both on this classpath.
    alias(baseLibs.plugins.mavenPublish) apply false
    alias(baseLibs.plugins.dokka) apply false
}

// Kotlin's web test and bundling tasks install npm packages through yarn. That stays off unless asked for, so a build never
// runs a package install on a developer machine by accident. In a container or a CI job, pass -PallowNpmInstall.
if (!providers.gradleProperty("allowNpmInstall").isPresent) {
    gradle.taskGraph.whenReady {
        val install = allTasks.firstOrNull { it.name.endsWith("NpmInstall") }
        if (install != null) {
            throw GradleException("${install.path} would run a package install. Run it in a container with -PallowNpmInstall.")
        }
    }
}
