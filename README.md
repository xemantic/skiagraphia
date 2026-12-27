# xemantic-kotlin-shader

Shaders written in Kotlin, compiled to Filament materials, GLSL and other shading languages

[<img alt="Maven Central Version" src="https://img.shields.io/maven-central/v/com.xemantic.kotlin/xemantic-kotlin-shader-math">](https://central.sonatype.com/artifact/com.xemantic.kotlin/xemantic-kotlin-shader-math)
[<img alt="GitHub Release Date" src="https://img.shields.io/github/release-date/xemantic/xemantic-kotlin-shader">](https://github.com/xemantic/xemantic-kotlin-shader/releases)
[<img alt="license" src="https://img.shields.io/github/license/xemantic/xemantic-kotlin-shader?color=blue">](https://github.com/xemantic/xemantic-kotlin-shader/blob/main/LICENSE)

[<img alt="GitHub Actions Workflow Status" src="https://img.shields.io/github/actions/workflow/status/xemantic/xemantic-kotlin-shader/build-main.yml">](https://github.com/xemantic/xemantic-kotlin-shader/actions/workflows/build-main.yml)
[<img alt="GitHub branch check runs" src="https://img.shields.io/github/check-runs/xemantic/xemantic-kotlin-shader/main">](https://github.com/xemantic/xemantic-kotlin-shader/actions/workflows/build-main.yml)
[<img alt="GitHub commits since latest release" src="https://img.shields.io/github/commits-since/xemantic/xemantic-kotlin-shader/latest">](https://github.com/xemantic/xemantic-kotlin-shader/commits/main/)
[<img alt="GitHub last commit" src="https://img.shields.io/github/last-commit/xemantic/xemantic-kotlin-shader">](https://github.com/xemantic/xemantic-kotlin-shader/commits/main/)

[<img alt="GitHub contributors" src="https://img.shields.io/github/contributors/xemantic/xemantic-kotlin-shader">](https://github.com/xemantic/xemantic-kotlin-shader/graphs/contributors)
[<img alt="GitHub commit activity" src="https://img.shields.io/github/commit-activity/t/xemantic/xemantic-kotlin-shader">](https://github.com/xemantic/xemantic-kotlin-shader/commits/main/)
[<img alt="GitHub code size in bytes" src="https://img.shields.io/github/languages/code-size/xemantic/xemantic-kotlin-shader">]()
[<img alt="GitHub Created At" src="https://img.shields.io/github/created-at/xemantic/xemantic-kotlin-shader">](https://github.com/xemantic/xemantic-kotlin-shader/commits)
[<img alt="kotlin version" src="https://img.shields.io/badge/dynamic/toml?url=https%3A%2F%2Fraw.githubusercontent.com%2Fxemantic%2Fxemantic-kotlin-shader%2Fmain%2Fgradle%2Flibs.versions.toml&query=versions.kotlin&label=kotlin">](https://kotlinlang.org/docs/releases.html)
[<img alt="discord users online" src="https://img.shields.io/discord/811561179280965673">](https://discord.gg/vQktqqN2Vn)
[![Bluesky](https://img.shields.io/badge/Bluesky-0285FF?logo=bluesky&logoColor=fff)](https://bsky.app/profile/xemantic.com)

> [!NOTE]
> This project is at its very beginning, the modules listed below are still empty.

## Modules

| Module | Purpose |
|---|---|
| `xemantic-kotlin-shader-math` | Float based vector arithmetic, the vocabulary shaders are written in |
| `xemantic-kotlin-shader-compiler-plugin` | Kotlin compiler plugin compiling shaders to Filament materials, GLSL, etc. |
| `xemantic-kotlin-shader-gradle-plugin` | Gradle plugin applying the compiler plugin to a project |
| `xemantic-kotlin-shader-filament` | [Filament](https://github.com/google/filament) material wrapping and uniform binding |

## Development

See [DEVELOPMENT.md](DEVELOPMENT.md) for the documentation conventions,
and for maintenance notes on updating the gradle wrapper and the project dependencies.
