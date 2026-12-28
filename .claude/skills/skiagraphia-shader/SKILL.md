---
name: skiagraphia-shader
description: How to write GPU shaders and Filament materials as Kotlin classes with skiagraphia (FragmentShader, VertexShader, @Uniform, glsl(), LitMaterial, UnlitMaterial, @MaterialSettings, filamentMaterial(), Sampler2D), which a compiler plugin translates to GLSL and .mat files. Use when writing, porting, testing or debugging such a class, when setting up the com.xemantic.skiagraphia Gradle plugin, or when the compiler reports that something is not supported in a shader.
---

# Writing shaders with skiagraphia

A shader is a Kotlin class. The compiler plugin translates it to GLSL or to a Filament material during the compilation,
and the same class runs on the CPU, so it can be unit tested.

The expressions inside are written with `skiagraphia-math`, read the `skiagraphia-math` skill first:
vectors are created with `float4(…)` and are immutable, literals have to be `Float` (`2f`), and scalar functions come from `kotlin.math`.

## Setup

```kotlin
plugins {
    kotlin("multiplatform") version "2.5.0" // the plugin works only with this version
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

Apply the plugin to every module which declares shaders or calls `glsl()` or `filamentMaterial()`,
otherwise these calls throw `IllegalStateException` at runtime.

```kotlin
import com.xemantic.skiagraphia.filament.*
import com.xemantic.skiagraphia.filament.PI // without the Filament module use PI.toFloat() of kotlin.math
import com.xemantic.skiagraphia.math.*
import com.xemantic.skiagraphia.shader.*
import kotlin.math.*
```

## GLSL shaders

```kotlin
class Attributes(val position: Float3, val normal: Float3)

class Varyings(val normal: Float3)

class Projection(
    @Uniform val modelViewProjection: Float4x4
) : VertexShader<Attributes, Varyings> {

    override fun main(input: Attributes) = VertexOutput(
        position = modelViewProjection * float4(input.position, 1f),
        varyings = Varyings(input.normal)
    )

}

class Lambert(
    @Uniform val baseColor: Float3,
    @Uniform val toLight: Float3
) : FragmentShader<Varyings> {

    override fun main(input: Varyings): Float4 {
        val diffuse = max(dot(normalize(input.normal), toLight), 0f)
        return float4(toneMap(baseColor * diffuse), 1f)
    }

}

private fun toneMap(color: Float3): Float3 = color / (color + 1f)

val vertexSource: String = glsl<Projection>() // GLSL ES 3.00, for WebGL 2
val fragmentSource: String = glsl<Lambert>(GlslVersion.CORE_330) // desktop OpenGL
```

- **Uniforms** are `val`s of the primary constructor with `@Uniform`, of the type `Float`, `Int`, `Boolean`, `Float2`, `Float3`, `Float4`, `Float3x3`, `Float4x4` or `Sampler2D`.
- **Both stages share the class of varyings**, which is what keeps them consistent. Use `Unit` when a stage has no input, e.g. `FragmentShader<Unit>`.
- **Names in GLSL:** attributes get the prefix `a_` and locations in the order of declaration, a matrix taking one per column. Varyings get `v_`. Uniforms keep their names, unless reserved in GLSL.
- **Setting uniforms:** call `shader.bindUniforms(binder)`, which passes the names used in GLSL and the values. Do not repeat the names by hand.
- **`glsl<T>()` is replaced with a constant**, so `T` has to be a concrete class of the same module, not a type parameter, and the version has to be written in place.
- **Built-in inputs** are annotated properties: `@VertexId` and `@InstanceId` on an `Int` attribute, `@FragCoord` on a `Float4` and `@FrontFacing` on a `Boolean` varying, the last two with a default value.
- **`discard()`** abandons a fragment. On the CPU it throws `FragmentDiscardedException`.

```kotlin
class Screen(
    val uv: Float2,
    @FragCoord val fragCoord: Float4 = float4(0f)
)

class Cutout(
    @Uniform val image: Sampler2D
) : FragmentShader<Screen> {

    override fun main(input: Screen): Float4 {
        val color = texture(image, input.uv)
        if (color.a < 0.5f) discard()
        val stripe = step(1f, mod(input.fragCoord.y, 2f))
        return float4(color.rgb * mix(0.8f, 1f, stripe), 1f)
    }

}
```

## Filament materials

Implement the interface named after the shading model:
`LitMaterial`, `SubsurfaceMaterial`, `ClothMaterial`, `SpecularGlossinessMaterial` or `UnlitMaterial`,
and return the inputs of the same name, e.g. `LitInputs`.

```kotlin
@MaterialSettings(blending = Blending.TRANSPARENT)
class Hologram(
    @Uniform val color: Float3,
    @Uniform val normalMap: Sampler2D
) : LitMaterial {

    override fun SurfaceFragment.normal() = texture(normalMap, getUV0()).xyz * 2f - 1f

    override fun MaterialFragment.material(): LitInputs {
        val rim = 1f - getNdotV()
        return LitInputs(
            baseColor = float4(color * rim, rim), // pre-multiplied alpha
            roughness = 0.2f
        )
    }

    override fun MaterialVertex.materialVertex(inputs: MaterialVertexInputs) = inputs.copy(
        worldPosition = inputs.worldPosition + float4(0f, 0.1f * sin(getUserTime().x), 0f, 0f)
    )

}

val hologram: String = filamentMaterial<Hologram>() // the content of a .mat file
```

- **Specify only the inputs you need.** The rest is left out of the generated material, so that Filament does not enable the features behind them. Passing a default value explicitly is not the same as leaving it out.
- **There is no `prepareMaterial()`**, the plugin generates the call. A normal belongs to `normal()`, `bentNormal()` or `clearCoatNormal()`, not to `material()`, and these cannot call what depends on it, like `getNdotV()`.
- **`LitInputs(…)` and `inputs.copy(…)` have to be returned directly**, not kept in a variable. Calculate the values first.
- **`materialVertex()` is optional.**
- **The functions of the shader public API of Filament** (`getUV0()`, `getWorldPosition()`, `getUserTime()`, …) are members of the receiver. For a helper function which needs them declare the same receiver: `fun SurfaceFragment.pattern(): Float`.
- **The vertex attributes** required by the functions you call are declared automatically.
- **Everything else from the material block** is an argument of `@MaterialSettings`. Set only what differs from the default.
- **World positions are relative to the camera**, use `getUserWorldPosition()` for the ones of the scene.

The functions which Filament adds to GLSL are top-level functions of `com.xemantic.skiagraphia.filament`,
use them instead of writing your own:

- `PI HALF_PI saturate sq pow4 pow5 max3 min3 mulMat4x4Float3 mulMat3x3Float3`,
- `luminance ycbcrToRgb inverseTonemap inverseTonemapSRGB`, which cannot be called by `materialVertex()`.

They also work in GLSL shaders, in both stages, if the module depends on `skiagraphia-filament`.
The internal functions of Filament, like `D_GGX` or `F_Schlick`, are not available.

Filament loads compiled `.filamat` files, not `.mat`.
The Gradle plugin does not run `matc`, so run it on the generated file with the version matching your Filament, for example for WebGL:

```shell
matc -p mobile -a opengl -o Hologram.filamat build/generated/skiagraphia/jvm/main/com.example.Hologram.mat
```

Put what changes at runtime into uniforms, because then a single compiled material serves many material instances.

## What Kotlin can be used

Every shader class of the module is translated, whether its source is requested or not.
Anything without a counterpart is a compilation error at the place to fix.

| Works | Does not work, and what to do instead |
|---|---|
| `Float`, `Int`, `Boolean`, vectors, matrices | `Double`, `String`, `Long`: use `Float` literals |
| `if`, `when`, early `return` | `is`, `as`, `null`, `?.`, `!!` |
| `for` over `0..<n`, `a..b step 2`, `n downTo 0`, and `while` | iterating over a collection, a range kept in a variable: write the range in place |
| `break` and `continue` | leaving an inlined lambda from a loop nested in it |
| top-level, member, local and extension functions | recursion, generic and `suspend` functions, functions of other modules |
| classes holding values, with a primary constructor, also `copy()` and destructuring of a `data class` | arrays, lists, `==` between classes: compare properties |
| lambdas passed to `inline` functions, `let`, `run` | lambdas kept in a variable or a property, `return` from the middle of an inlined function |
| `val` constants of the top level or of an `object` | `var` properties, `lazy`, `lateinit` |
| interfaces with default functions, to share code | extending a class, generic shaders, anonymous `object : FragmentShader<…>` |
| `discard()` | `throw`, `require()`, `try` |

Not supported at all yet: derivatives (`dFdx`, `fwidth`), samplers other than 2D,
custom `variables` of Filament, post-process and compute materials.

Compile after each small step, the errors name what to change.
Do not work around them by generating GLSL as a string.

## Looking at the result

All the shaders are written to `build/generated/skiagraphia/<target>/<compilation>/` as `.vert`, `.frag` and `.mat` files,
named after the fully qualified class, with `.330` before the extension for desktop GLSL,
use `skiagraphia { outputDirectory = … }` to change it.
Read them when something looks wrong on the screen, but never edit them.

## Testing

Call the shader like any other class. A sampler is a lambda:

```kotlin
val white = Cutout(image = { float4(1f) }).main(Screen(uv = float2(0.5f), fragCoord = float4(1f)))
```

For a material pass an object implementing only the functions which it calls, the others throw `NotImplementedError`:

```kotlin
class Fragment(private val normal: Float3) : MaterialFragment {
    override fun getUV0() = float2(0.5f)
    override fun getWorldGeometricNormalVector() = normal
    override fun getWorldViewVector() = float3(0f, 0f, 1f)
}

fun hologramInputs(hologram: Hologram, normal: Float3): LitInputs =
    with(hologram) { Fragment(normal).material() }
```

Compare results with a tolerance, see the `skiagraphia-math` skill.
A passing test on the CPU does not prove that the GPU gives the same: precision differs,
and what is undefined in GLSL, like division by zero or `pow()` of a negative number, may give anything.
