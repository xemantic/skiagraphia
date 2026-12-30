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
> This project is at its very beginning, the API may change, and the generated shaders were validated only by `glslang` and `matc`, not by running them on GPUs.

## Modules

| Module | Purpose |
|---|---|
| `skiagraphia-math` | Vector arithmetic in double and single precision, the vocabulary shaders are written in |
| `skiagraphia-shader` | API for writing vertex and fragment shaders translated to GLSL |
| `skiagraphia-compiler-plugin` | Kotlin compiler plugin compiling shaders to Filament materials, GLSL, etc. |
| `skiagraphia-gradle-plugin` | Gradle plugin applying the compiler plugin to a project |
| `skiagraphia-filament` | API for writing [Filament](https://github.com/google/filament) materials, and the functions it adds to GLSL |

## Math

The vocabulary is the one of GLSL, in two precisions:

| GLSL | `Double` | `Float` |
|---|---|---|
| `vec2`, `vec3`, `vec4` | `Vec2`, `Vec3`, `Vec4` | `Vec2f`, `Vec3f`, `Vec4f` |
| `mat3`, `mat4` | `Mat3`, `Mat4` | `Mat3f`, `Mat4f` |

Both have the same functions, and `toVec3f()` or `toVec3()` converts between them.
Doubles need no `f` after every number, floats are what the GPU takes, and they are faster on some platforms.

A shader can use both, see [Precision](#precision).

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

## Shaders

Apply the Gradle plugin, which also enables the value classes mentioned above:

```kotlin
plugins {
    kotlin("multiplatform") version "2.5.0"
    id("com.xemantic.skiagraphia") version "…"
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                implementation("com.xemantic.skiagraphia:skiagraphia-shader:…") // GLSL
                implementation("com.xemantic.skiagraphia:skiagraphia-filament:…") // Filament materials
            }
        }
    }
}
```

A shader is a class, its uniforms are properties, and the varyings are a class shared by both stages:

```kotlin
class Attributes(val position: Vec3, val normal: Vec3)

class Varyings(val normal: Vec3)

class Projection(
    @Uniform val modelViewProjection: Mat4
) : VertexShader<Attributes, Varyings> {

    override fun main(input: Attributes) = VertexOutput(
        position = modelViewProjection * vec4(input.position, 1.0),
        varyings = Varyings(input.normal)
    )

}

class Lambert(
    @Uniform val baseColor: Vec3,
    @Uniform val toLight: Vec3
) : FragmentShader<Varyings> {

    override fun main(input: Varyings) =
        vec4(baseColor * max(dot(normalize(input.normal), toLight), 0.0), 1.0)

}

val vertexSource: String = glsl<Projection>()
val fragmentSource: String = glsl<Lambert>(GlslVersion.CORE_330) // GLSL ES 3.00 by default
```

The compiler replaces `glsl<Lambert>()` with a constant.
Call `bindUniforms()` of an instance to pass the names and values of its uniforms to the graphics API of your choice.

The same class runs on the CPU, so it can be tested like any other code:

```kotlin
val color = Lambert(baseColor, toLight).main(Varyings(normal))
```

A Filament material implements the interface named after its shading model:

```kotlin
@MaterialSettings(blending = Blending.TRANSPARENT)
class Hologram(
    @Uniform val color: Vec3,
    @Uniform val normalMap: Sampler2D
) : LitMaterial {

    override fun SurfaceFragment.normal() = texture(normalMap, getUV0()).xyz * 2.0 - 1.0

    override fun MaterialFragment.material(): LitInputs {
        val rim = 1.0 - getNdotV()
        return LitInputs(
            baseColor = vec4(color * rim, rim),
            roughness = 0.2
        )
    }

}

val source: String = filamentMaterial<Hologram>() // the content of a .mat file
```

On the CPU, `MaterialFragment` is an interface to implement, only with the functions the material calls.

All the shaders are also written as `.vert`, `.frag` and `.mat` files to `build/generated/skiagraphia`,
so that `matc` can compile them, use `skiagraphia { outputDirectory = … }` to change it.

A shader can use numbers, vectors, matrices, `if`, `when`, loops counting integers, functions and classes of the same module holding values,
inline functions with lambdas, and most of `kotlin.math`.
Anything else, like `Long`, arrays, `null`, recursion or exceptions, is a compilation error pointing at the place to fix.

### Precision

The GPU has only floats, so `Double`, `Vec3` and `Mat4` become `float`, `vec3` and `mat4` there, exactly like `Float`, `Vec3f` and `Mat4f`.
A shader can use both, uniforms, attributes and varyings included,
and conversions between them, like `toVec4()`, disappear from the generated source.
What the API passes to a shader and expects from it consists of doubles, only `bindUniforms()` passes floats.

## Speed on the CPU

Particles, procedural meshes and the like can be calculated with the same vectors.
The JVM and Wasm do not allocate local ones, but Native and JS do, unless the plugin replaces them with floats:

```kotlin
skiagraphia {
    scalarReplacement = true // experimental
}
```

It concerns variables used by operators, swizzles and functions of the math library.
A vector passed to your own function, returned, stored in a collection or compared as a whole is still an object,
so in a hot loop keep the calculation in one function, and the data in a `FloatArray`.

## Filament functions

`skiagraphia-filament` also has the functions of the [shader public API of Filament](https://google.github.io/filament/Materials.md.html#shaderpublicapis) which depend only on their arguments,
under the same names:

| Functions | Purpose |
|---|---|
| `PI`, `HALF_PI` | constants |
| `saturate`, `sq`, `pow4`, `pow5`, `max3`, `min3` | arithmetic |
| `mulMat4x4Float3`, `mulMat3x3Float3` | transforming a point, and a direction |
| `luminance`, `ycbcrToRgb`, `inverseTonemap`, `inverseTonemapSRGB` | colors, a material can use them only in its fragment stage |

```kotlin
import com.xemantic.skiagraphia.filament.*
import com.xemantic.skiagraphia.math.*

fun schlick(f0: Vec3, nDotV: Double): Vec3 = f0 + (1.0 - f0) * pow5(1.0 - saturate(nDotV))
```

When `kotlin.math` is imported with a star too, add `import com.xemantic.skiagraphia.filament.PI`, because both packages have a `PI`.

## Development

See [DEVELOPMENT.md](DEVELOPMENT.md) for the documentation conventions,
and for maintenance notes on updating the gradle wrapper and the project dependencies.
