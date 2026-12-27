// Applied by every module (`apply(from = rootProject.file("gradle/no-material.gradle.kts"))`): no Material anywhere.
// Material artifacts are excluded from every configuration and gated by `verifyNoMaterial`.
run {
    val banned = listOf(
        "org.jetbrains.compose.material",
        "org.jetbrains.compose.material3",
        "androidx.compose.material",
        "androidx.compose.material3",
    )

    configurations.configureEach { banned.forEach { exclude(group = it) } }

    val verifyNoMaterial = tasks.register("verifyNoMaterial") {
        group = "verification"
        description = "Fails if any resolved runtime classpath contains a material/material3 artifact."
        val coords = provider {
            configurations.filter { it.isCanBeResolved && it.name.endsWith("RuntimeClasspath", ignoreCase = true) }
                .flatMap { c ->
                    c.incoming.artifactView { isLenient = true }.artifacts.resolvedArtifacts.get()
                        .map { "${c.name}: ${it.id.componentIdentifier.displayName}" }
                }
        }
        inputs.property("coords", coords)
        doLast {
            val bad = coords.get().filter { line -> banned.any { line.substringAfter(": ").startsWith("$it:") } }
            check(bad.isEmpty()) { "Material artifacts on classpath:\n" + bad.joinToString("\n") }
        }
    }

    tasks.matching { it.name == "check" }.configureEach { dependsOn(verifyNoMaterial) }
}
