plugins {
    alias(baseLibs.plugins.kotlinMultiplatform)
    alias(baseLibs.plugins.ktlint)
    id("com.mikepenz.convention.publishing")
}

// The MCP server an agent client starts. It speaks MCP over stdio and waits for debug apps to dial in.
kotlin {
    jvmToolchain(25)
    explicitApi()
    compilerOptions { allWarningsAsErrors.set(true) }

    jvm()

    sourceSets {
        jvmMain.dependencies {
            implementation(project(":ui-sdk-agent-protocol"))
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(baseLibs.kotlinx.coroutines.test)
        }
    }
}

// One self-contained jar: `java -jar agent-host/build/libs/ui-sdk-agent-host.jar`.
val hostJar = tasks.register<Jar>("hostJar") {
    group = "distribution"
    description = "Builds the agent host as a self-contained jar."
    archiveFileName.set("ui-sdk-agent-host.jar")
    manifest {
        attributes("Main-Class" to "com.mikepenz.uisdk.agent.host.MainKt", "Implementation-Version" to project.version)
    }
    val own = kotlin.jvm().compilations.getByName("main").output.allOutputs
    val dependencies = configurations.named("jvmRuntimeClasspath")
    from(own)
    from(dependencies.map { classpath -> classpath.map { if (it.isDirectory) it else zipTree(it) } })
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    exclude("module-info.class", "META-INF/versions/*/module-info.class", "META-INF/*.SF", "META-INF/*.RSA")
}

// The jvm publication also carries that jar (classifier `all`), so a consumer can run the host without this checkout.
publishing.publications.withType<MavenPublication>().configureEach {
    if (name == "jvm") artifact(hostJar) { classifier = "all" }
}

// PublishedToolsTest holds the published schemas and the driving skill against what the host serves.
tasks.named<Test>("jvmTest") {
    val repository = rootProject.layout.projectDirectory
    inputs.file(repository.file("docs/agent-tools.json")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(repository.file("skills/ui-sdk-compose-drive-apps/SKILL.md")).withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("uisdk.repository", repository.asFile.absolutePath)
}

apply(from = rootProject.file("gradle/no-material.gradle.kts"))
apply(from = rootProject.file("gradle/publishing.gradle.kts"))
