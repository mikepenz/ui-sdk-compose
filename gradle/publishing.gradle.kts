// Applied by every published module next to `com.mikepenz.convention.publishing`, which signs every publication.
// Without a key (publishing to mavenLocal) the signing tasks are skipped; with one configured they run. Maven Central
// rejects unsigned uploads itself, so a release cannot slip through unsigned there.
configure<SigningExtension> { isRequired = false }

// Every published archive (jars and the Android AAR) carries the license and the notice.
// Not every archive task: the Compose resource zips of the modules are unpacked into one directory, where these would clash.
tasks.withType<AbstractArchiveTask>().matching { it is org.gradle.jvm.tasks.Jar || it.name.endsWith("Aar") }.configureEach {
    into("META-INF") { from(rootProject.file("LICENSE"), rootProject.file("NOTICE")) }
}
