# Development

Notes for working on this project itself:
the conventions its documentation follows,
and the tooling and dependency updates worth doing from time to time.

## Update gradlew wrapper

```shell
./gradlew wrapper --gradle-version latest --distribution-type bin
```

## Update all the dependencies to the latest versions

All the gradle dependencies are managed by the
[libs.versions.toml](gradle/libs.versions.toml) file in the `gradle` dir.

To resolve the latest versions,
and apply them automatically to [libs.versions.toml](gradle/libs.versions.toml),
run the [version-catalog-update](https://github.com/littlerobots/version-catalog-update-plugin) plugin:

```shell
./gradlew versionCatalogUpdate
```

To review and pick the updates one by one instead of applying them all,
use the interactive mode:

```shell
./gradlew versionCatalogUpdate --interactive
```

then apply the staged changes with:

```shell
./gradlew versionCatalogApplyUpdates
```

> [!NOTE]
> The plugin is configured in [build.gradle.kts](build.gradle.kts)
> to preserve the manual ordering of `libs.versions.toml` (`sortByKey = false`),
> and to keep the `kotlinTarget`, `javaTarget`, and `asm` version constants,
> which have no `version.ref` and would otherwise be removed as unused.

## Validate the generated shaders

The tests of `skiagraphia-compiler-plugin` compare the generated shaders with the expected text.
When the following environment variables are set, they also compile every shader with the tool it is meant for,
otherwise the tests checking the validation itself are reported as skipped:

```shell
SKIAGRAPHIA_GLSLANG=/path/to/glslang SKIAGRAPHIA_MATC=/path/to/matc ./gradlew :skiagraphia-compiler-plugin:test
```

The tools come from the releases of [glslang](https://github.com/KhronosGroup/glslang/releases) and [Filament](https://github.com/google/filament/releases).

## Documentation conventions

All the Markdown files in this project are authored with
[semantic line breaks](https://sembr.org/).
Each sentence starts on its own line,
and long sentences may be split further at clause boundaries.
This keeps `git diff` and code review focused on the sentence that actually changed,
instead of on a whole reflowed paragraph.

There is no maximum line length,
and paragraphs are never hard-wrapped to a fixed column.
Line length is a rendering concern,
so it is left to the editor.

### Markdown soft wrapping in the IDE

**IntelliJ IDEA**:
`Settings` → `Editor` → `General` → `Soft Wraps`,
enable `Soft-wrap these files` and make sure the mask contains `*.md`
(the default mask already does).
To toggle it for the file at hand only,
use `View` → `Active Editor` → `Soft-Wrap`.

**VS Code**:
add the following to your `settings.json`:

```json
{
  "[markdown]": {
    "editor.wordWrap": "on"
  }
}
```

Alternatively toggle it for the current file with `Alt`+`Z` (`Option`+`Z` on macOS).

## Benchmarks

The `skiagraphia-benchmarks` module compares the vector functions with the same calculations on scalars.
It is not published.

```shell
./gradlew :skiagraphia-benchmarks:jvmBenchmark
./gradlew :skiagraphia-benchmarks:linuxX64Benchmark
./gradlew :skiagraphia-benchmarks:jsBenchmark
./gradlew :skiagraphia-benchmarks:wasmJsBenchmark
```

Run them one at a time on an idle machine, otherwise they distort each other's results.
Add `-PscalarReplacement=true` to measure the replacement of local vectors with floats by the compiler plugin.
