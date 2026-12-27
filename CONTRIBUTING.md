# Contributing

Read [AGENTS.md](AGENTS.md) for the module layout, conventions and how to add a component. Discuss changes to public API names
or shapes, new components and new dependencies in an issue first.

## Requirements

- JDK 25
- Android SDK 37.2

## Build

Use the Gradle wrapper. `-Pdev` limits the build to the JVM target:

```sh
./gradlew -Pdev :ui-sdk-components:jvmTest ktlintCheck
```

Before you open a pull request:

```sh
./gradlew jvmTest verifyNoMaterial ktlintCheck
```

Never run `check`: it includes `wasmJsTest`, which installs npm packages. Do not run npm installs on your machine for this
project; the build refuses such tasks unless `-PallowNpmInstall` is passed, which is meant for containers and CI only.

## Device checks

`scripts/apksim-tests.sh` uses `android apksim`, a Mac-only preview of the Android CLI. You can run the Android tests on an
emulator instead (`scripts/android-tests.sh <serial>`, takes hours) or rely on the JVM tests. Other platforms:
[docs/TESTING.md](docs/TESTING.md).

## License

Contributions are accepted under the [Apache License 2.0](LICENSE).
