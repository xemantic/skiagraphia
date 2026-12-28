# skiagraphia

Kotlin Multiplatform vector math that runs on the CPU and compiles to GPU shaders

[<img alt="Maven Central Version" src="https://img.shields.io/maven-central/v/com.xemantic.skiagraphia/skiagraphia-math">](https://central.sonatype.com/artifact/com.xemantic.skiagraphia/skiagraphia-math)
[<img alt="GitHub Release Date" src="https://img.shields.io/github/release-date/xemantic/skiagraphia">](https://github.com/xemantic/skiagraphia/releases)
[<img alt="license" src="https://img.shields.io/github/license/xemantic/skiagraphia?color=blue">](https://github.com/xemantic/skiagraphia/blob/main/LICENSE)

[<img alt="GitHub Actions Workflow Status" src="https://img.shields.io/github/actions/workflow/status/xemantic/skiagraphia/build-main.yml">](https://github.com/xemantic/skiagraphia/actions/workflows/build-main.yml)
[<img alt="GitHub branch check runs" src="https://img.shields.io/github/check-runs/xemantic/skiagraphia/main">](https://github.com/xemantic/skiagraphia/actions/workflows/build-main.yml)
[<img alt="GitHub commits since latest release" src="https://img.shields.io/github/commits-since/xemantic/skiagraphia/latest">](https://github.com/xemantic/skiagraphia/commits/main/)
[<img alt="GitHub last commit" src="https://img.shields.io/github/last-commit/xemantic/skiagraphia">](https://github.com/xemantic/skiagraphia/commits/main/)

[<img alt="GitHub contributors" src="https://img.shields.io/github/contributors/xemantic/skiagraphia">](https://github.com/xemantic/skiagraphia/graphs/contributors)
[<img alt="GitHub commit activity" src="https://img.shields.io/github/commit-activity/t/xemantic/skiagraphia">](https://github.com/xemantic/skiagraphia/commits/main/)
[<img alt="GitHub code size in bytes" src="https://img.shields.io/github/languages/code-size/xemantic/skiagraphia">]()
[<img alt="GitHub Created At" src="https://img.shields.io/github/created-at/xemantic/skiagraphia">](https://github.com/xemantic/skiagraphia/commits)
[<img alt="kotlin version" src="https://img.shields.io/badge/dynamic/toml?url=https%3A%2F%2Fraw.githubusercontent.com%2Fxemantic%2Fskiagraphia%2Fmain%2Fgradle%2Flibs.versions.toml&query=versions.kotlin&label=kotlin">](https://kotlinlang.org/docs/releases.html)
[<img alt="discord users online" src="https://img.shields.io/discord/811561179280965673">](https://discord.gg/vQktqqN2Vn)
[![Bluesky](https://img.shields.io/badge/Bluesky-0285FF?logo=bluesky&logoColor=fff)](https://bsky.app/profile/xemantic.com)

> [!NOTE]
> This project is at its very beginning, of the modules listed below only `skiagraphia-math` has any code so far.

## Modules

| Module | Purpose |
|---|---|
| `skiagraphia-math` | Vector arithmetic in double and single precision, the vocabulary shaders are written in |
| `skiagraphia-compiler-plugin` | Kotlin compiler plugin compiling shaders to Filament materials, GLSL, etc. |
| `skiagraphia-gradle-plugin` | Gradle plugin applying the compiler plugin to a project |
| `skiagraphia-filament` | The functions [Filament](https://github.com/google/filament) adds to GLSL, later on also its materials |

## Math

The vocabulary is the one of GLSL, in two precisions:

| GLSL | `Double` | `Float` |
|---|---|---|
| `vec2`, `vec3`, `vec4` | `Vec2`, `Vec3`, `Vec4` | `Vec2f`, `Vec3f`, `Vec4f` |
| `mat3`, `mat4` | `Mat3`, `Mat4` | `Mat3f`, `Mat4f` |

Both have the same functions, and `toVec3f()` or `toVec3()` converts between them.
Doubles need no `f` after every number, floats are what the GPU takes, and they are faster on some platforms.

```kotlin
import com.xemantic.skiagraphia.math.*
import kotlin.math.*

fun blinnPhong(
    baseColor: Vec3,
    normal: Vec3,
    toLight: Vec3,
    toEye: Vec3,
    shininess: Double
): Vec3 {
    val n = normalize(normal)
    val l = normalize(toLight)
    val h = normalize(l + normalize(toEye))
    val diffuse = max(dot(n, l), 0.0)
    val specular = pow(max(dot(n, h), 0.0), shininess)
    return baseColor * diffuse + specular
}
```

Scalar functions which Kotlin already has, like `sin()` or `max()`, come from `kotlin.math`,
this library adds their vector overloads and whatever is missing there.
Both packages can be imported with a star.
The `PI` of `kotlin.math` is a `Double`, so write `PI.toFloat()` in calculations on floats.

Values are created with `vec3()`, `mat4()`, `vec3f()`, `mat4f()` and so on, so that expressions read like the shader generated from them.
The constructors (`Vec4(…)`) do the same.

Vectors and matrices are immutable [value classes](https://kotlinlang.org/docs/whatsnew25.html),
so instead of assigning to a swizzle (`color.rgb *= color.a`) create a new vector:
`color = vec4(color.rgb * color.a, color.a)`.

Multi-field value classes are experimental in Kotlin 2.5,
so a project using this library has to enable them too, otherwise the compiler rejects it as pre-release:

```kotlin
kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xfull-value-classes")
    }
}
```

The functions are inline, so on the JVM and Android the `jvmTarget` has to be at least 17.

## Filament

`skiagraphia-filament` adds the functions of the [shader public API of Filament](https://google.github.io/filament/Materials.md.html#shaderpublicapis) which depend only on their arguments,
under the same names:

| Functions | Purpose |
|---|---|
| `PI`, `HALF_PI` | constants |
| `saturate`, `sq`, `pow4`, `pow5`, `max3`, `min3` | arithmetic |
| `mulMat4x4Float3`, `mulMat3x3Float3` | transforming a point, and a direction |
| `luminance`, `ycbcrToRgb`, `inverseTonemap`, `inverseTonemapSRGB` | colors, only for the fragment stage of a material |

```kotlin
import com.xemantic.skiagraphia.filament.*
import com.xemantic.skiagraphia.math.*

fun schlick(f0: Vec3, nDotV: Double): Vec3 = f0 + (1.0 - f0) * pow5(1.0 - saturate(nDotV))
```

When `kotlin.math` is imported with a star too, add `import com.xemantic.skiagraphia.filament.PI`, because both packages have a `PI`.

## Development

See [DEVELOPMENT.md](DEVELOPMENT.md) for the documentation conventions,
and for maintenance notes on updating the gradle wrapper and the project dependencies.
