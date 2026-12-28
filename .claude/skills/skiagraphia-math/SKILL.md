---
name: skiagraphia-math
description: How to write vector, matrix and shader math in Kotlin with the skiagraphia-math library (Float2, Float3, Float4, Float3x3, Float4x4, swizzles, GLSL functions). Use when writing, porting, reviewing or testing Kotlin code which imports com.xemantic.skiagraphia.math, including shader and Filament material classes, or when translating GLSL to Kotlin.
---

# Using skiagraphia-math

Write the math as in GLSL, with the types named after what they consist of: `vec3` → `Float3`, `mat4` → `Float4x4`.
The same code runs on the CPU, on every target of the library, and is translated to GLSL and Filament when used in a shader class.

## Setup

The types are multi-field value classes, experimental in Kotlin 2.5,
so without this flag the compiler rejects the library with `was compiled by a pre-release version of Kotlin`:

```kotlin
kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xfull-value-classes")
    }
}
```

The `com.xemantic.skiagraphia` Gradle plugin sets it already.

## Names

`Float2`, `Float3`, `Float4`, `Float3x3` and `Float4x4` are types.
To create a value, call the function with the same name in lowercase, which makes the code read like a shader:

```kotlin
fun shade(baseColor: Float4, light: Float): Float4 = float4(baseColor.rgb * light, 1f)
```

The constructors do the same, but do not mix both styles.

## Imports

Start a file with these imports:

```kotlin
import com.xemantic.skiagraphia.math.*
import kotlin.math.*
```

`kotlin.math` is needed because scalar functions which Kotlin already has (`sin(Float)`, `sqrt(Float)`, `max(Float, Float)`, …) come from there,
and the library adds only their vector overloads and what Kotlin lacks.
Never define your own scalar `sin`, `max`, `clamp` or `mix`.
`PI` comes from there too, but it is a `Double`, so write `PI.toFloat()`.

## Example

```kotlin
fun blinnPhong(
    baseColor: Float3,
    normal: Float3,
    toLight: Float3,
    toEye: Float3,
    shininess: Float
): Float3 {
    val n = normalize(normal)
    val l = normalize(toLight)
    val h = normalize(l + normalize(toEye))
    val diffuse = max(dot(n, l), 0f)
    val specular = pow(max(dot(n, h), 0f), shininess)
    return baseColor * diffuse + specular
}

fun boxDistance(p: Float3, halfSize: Float3): Float {
    val q = abs(p) - halfSize
    return length(max(q, 0f)) + min(max(q.x, max(q.y, q.z)), 0f)
}

fun palette(t: Float): Float3 =
    0.5f + 0.5f * cos(2f * PI.toFloat() * (t + float3(0f, 0.33f, 0.67f)))
```

## Rules which differ from GLSL

**Everything is immutable.**
There is no assignment to a component or to a swizzle, create a new vector instead.
Compound assignment works on a `var`.
There is also no `copy()` and no destructuring.

```kotlin
fun premultiply(color: Float4): Float4 = float4(color.rgb * color.a, color.a) // color.rgb *= color.a

fun lift(position: Float3, height: Float): Float3 {
    var p = position
    p += float3(0f, height, 0f) // p.y += height
    return p
}
```

**Numbers next to a vector have to be `Float`.**
Write `v * 2f` and `float3(1f)`, because `v * 2`, `v * 2.0`, `float3(1)` and `float3(1.0)` do not compile.

**Matrices are column-major, as in GLSL.**
`m[i]` is a column, `m[i][j]` is the row `j` of the column `i`, and constructors take columns.
A matrix written down row by row, as in textbooks, has to go through `transpose()`.
`projection * view * model * v` applies `model` first.
`float4x4(1f)` is the identity.

```kotlin
fun translation(t: Float3) = float4x4(
    float4(1f, 0f, 0f, 0f),
    float4(0f, 1f, 0f, 0f),
    float4(0f, 0f, 1f, 0f),
    float4(t, 1f) // the last column, not the last row
)

fun transformPoint(m: Float4x4, p: Float3): Float3 = (m * float4(p, 1f)).xyz

fun transformDirection(m: Float4x4, d: Float3): Float3 = (m * float4(d, 0f)).xyz

fun normalMatrix(model: Float4x4): Float3x3 = transpose(inverse(float3x3(model)))
```

**`*` multiplies vectors component by component**, use `dot()` or `cross()` for the products of linear algebra.
Between matrices `*` is the matrix product, and `matrixCompMult()` the component-wise one.

**`mod(x, y)` is not `x % y`.**
The result of `mod()` has the sign of `y`, as in GLSL, so it repeats a pattern correctly for negative coordinates,
while `%` has the sign of `x`.

## Translating from GLSL

| GLSL | Kotlin |
|---|---|
| `vec2`, `vec3`, `vec4` | `Float2`, `Float3`, `Float4` as types, `float2()`, `float3()`, `float4()` to create values |
| `mat3`, `mat4` | `Float3x3`, `Float4x4` as types, `float3x3()`, `float4x4()` to create values |
| `vec3(v.xy, 1.0)` | `float3(v.xy, 1f)`, vectors compose in any order |
| `cond ? a : b` | `if (cond) a else b` |
| `log(x)` | `ln(x)` for a scalar, `log(x)` works too, `log(v)` for a vector |
| `trunc(x)` | `trunc(x)` |
| `atan(y, x)` | `atan(y, x)`, or `atan2(y, x)` for scalars |
| `pow(x, 2.0)` | `pow(x, 2f)`, or `x * x`, which also works for a negative `x` |
| `pow(v, vec3(2.2))` | `pow(v, float3(2.2f))`, there is no overload with a scalar exponent |
| `clamp(x, 0.0, 1.0)` | `clamp(x, 0f, 1f)` |
| `lessThan`, `any`, `mix` with a `bvec` | not available, compare components |
| `mat2`, `ivec`, `uvec`, `bvec` | not available, use `Float2` pairs or scalars |

## What is available

- **Components:** `xyzw`, `rgba`, `stpq`, and `v[0]`.
- **Swizzles:** every combination of `xyzw` up to 4 components (`v.zyx`, `v.xxxx`).
  For colors only the common ones, such as `rgb`, `bgr`, `rgba`, `bgra`, `rrr`, `aaa`,
  and for texture coordinates `st`, `pq`, `stp`, `stpq`.
  Use the `xyzw` form of any other.
- **Common:** `abs sign floor ceil trunc round fract mod min max clamp mix step smoothstep`.
- **Exponential:** `pow exp log exp2 log2 sqrt inversesqrt`.
- **Trigonometric:** `radians degrees sin cos tan asin acos atan sinh cosh tanh asinh acosh atanh`.
- **Geometric:** `dot cross length distance normalize faceforward reflect refract`.
- **Matrix:** `transpose inverse determinant matrixCompMult`.

A scalar can replace a vector only where GLSL allows it, and in the same position:
`max(v, 0f)`, `mod(v, 1f)`, `clamp(v, 0f, 1f)`, `mix(a, b, 0.5f)`, `step(0.5f, v)`, `smoothstep(0f, 1f, v)`,
but not `max(0f, v)`.

## Pitfalls

- `normalize()` of a zero vector gives `NaN`, and `inverse()` of a singular matrix is undefined.
- `pow(x, y)` with a negative `x` is undefined in GLSL, even when the CPU gives a number. Use `x * x` or `abs(x)`.
- `smoothstep(edge0, edge1, x)` needs `edge0 < edge1`. For a falling edge write `1f - smoothstep(…)`.
- `refract()` and `reflect()` expect the incident vector to point towards the surface, and `n` to be normalized.
- Code called from a shader class has more restrictions, for example no `Double`, arrays, `null` or recursion.
  The compiler plugin reports them as errors at the place to fix.
  See the `skiagraphia-shader` skill.

## Testing

Test shader math as any other Kotlin code, there is no GPU involved.
Compare with a tolerance whenever the result is not exactly representable:
trigonometric functions differ between platforms, and `Float` has 64 bits on JS, where even `0.1f + 0.2f` differs.
The library has no public function for this:

```kotlin
infix fun Float3.isCloseTo(other: Float3): Boolean = distance(this, other) <= 1e-5f
```

`==` compares all the components, with `0f == -0f`, and `NaN` equal to `NaN`, unlike in GLSL.
