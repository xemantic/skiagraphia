---
name: skiagraphia-math
description: How to write vector, matrix and shader math in Kotlin with the skiagraphia-math library (Vec2, Vec3, Vec4, Mat3, Mat4 of doubles, Vec2f, Vec3f, Vec4f, Mat3f, Mat4f of floats, swizzles, GLSL functions). Use when writing, porting, reviewing or testing Kotlin code which imports com.xemantic.skiagraphia.math, including shader and Filament material classes, or when translating GLSL to Kotlin.
---

# Using skiagraphia-math

Write the math as in GLSL, either in doubles (`vec3` → `Vec3`, `mat4` → `Mat4`), or in floats (`Vec3f`, `Mat4f`).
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

The functions are inline, so on the JVM and Android the `jvmTarget` has to be at least 17.

The `com.xemantic.skiagraphia` Gradle plugin sets it already.

## Names

`Vec2`, `Vec3`, `Vec4`, `Mat3` and `Mat4` are types.
To create a value, call the function with the same name in lowercase, which makes the code read like a shader:

```kotlin
fun shade(baseColor: Vec4, light: Double): Vec4 = vec4(baseColor.rgb * light, 1.0)
```

The constructors do the same, but do not mix both styles.

## Precision

`Vec2`, `Vec3`, `Vec4`, `Mat3` and `Mat4` consist of `Double`.
`Vec2f`, `Vec3f`, `Vec4f`, `Mat3f` and `Mat4f` consist of `Float`, and are created with `vec3f(…)`, `mat4f(…)`, and so on.
They have exactly the same functions, only the numbers need the `f` suffix:

```kotlin
fun shade(baseColor: Vec4f, light: Float): Vec4f = vec4f(baseColor.rgb * light, 1f)
```

- Use doubles by default, and floats when `Float` data dominates, or when the speed matters.
- Do not mix both in one expression, it does not compile. Convert with `toVec3f()`, `toVec3()`, `toMat4f()`, and so on.
- Keep bulk data, like positions of particles, in a `FloatArray` in both cases, because the GPU needs floats.
- Code called from a shader class can use both, see the `skiagraphia-shader` skill.

## Imports

Start a file with these imports:

```kotlin
import com.xemantic.skiagraphia.math.*
import kotlin.math.*
```

`kotlin.math` is needed because scalar functions which Kotlin already has (`sin()`, `sqrt()`, `max()`, …) come from there,
and the library adds only their vector overloads and what Kotlin lacks.
Never define your own scalar `sin`, `max`, `clamp` or `mix`.
`PI` comes from there too, but it is a `Double`, so with floats write `PI.toFloat()`.

## Example

```kotlin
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

fun boxDistance(p: Vec3, halfSize: Vec3): Double {
    val q = abs(p) - halfSize
    return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0)
}

fun palette(t: Double): Vec3 =
    0.5 + 0.5 * cos(2.0 * PI * (t + vec3(0.0, 0.33, 0.67)))
```

## Rules which differ from GLSL

**Everything is immutable.**
There is no assignment to a component or to a swizzle, create a new vector instead.
Compound assignment works on a `var`.
There is also no `copy()` and no destructuring.

```kotlin
fun premultiply(color: Vec4): Vec4 = vec4(color.rgb * color.a, color.a) // color.rgb *= color.a

fun lift(position: Vec3, height: Double): Vec3 {
    var p = position
    p += vec3(0.0, height, 0.0) // p.y += height
    return p
}
```

**Numbers next to a vector have to be of its precision.**
Write `v * 2.0` and `vec3(1.0)`, because `v * 2`, `v * 2f`, `vec3(1)` and `vec3(1f)` do not compile.

**Matrices are column-major, as in GLSL.**
`m[i]` is a column, `m[i][j]` is the row `j` of the column `i`, and constructors take columns.
A matrix written down row by row, as in textbooks, has to go through `transpose()`.
`projection * view * model * v` applies `model` first.
`mat4(1.0)` is the identity.

```kotlin
fun translation(t: Vec3) = mat4(
    vec4(1.0, 0.0, 0.0, 0.0),
    vec4(0.0, 1.0, 0.0, 0.0),
    vec4(0.0, 0.0, 1.0, 0.0),
    vec4(t, 1.0) // the last column, not the last row
)

fun transformPoint(m: Mat4, p: Vec3): Vec3 = (m * vec4(p, 1.0)).xyz

fun transformDirection(m: Mat4, d: Vec3): Vec3 = (m * vec4(d, 0.0)).xyz

fun normalMatrix(model: Mat4): Mat3 = transpose(inverse(mat3(model)))
```

**`*` multiplies vectors component by component**, use `dot()` or `cross()` for the products of linear algebra.
Between matrices `*` is the matrix product, and `matrixCompMult()` the component-wise one.

**`mod(x, y)` is not `x % y`.**
The result of `mod()` has the sign of `y`, as in GLSL, so it repeats a pattern correctly for negative coordinates,
while `%` has the sign of `x`.

## Translating from GLSL

| GLSL | Kotlin |
|---|---|
| `vec2`, `vec3`, `vec4` | `Vec2`, `Vec3`, `Vec4` as types, `vec2()`, `vec3()`, `vec4()` to create values |
| `mat3`, `mat4` | `Mat3`, `Mat4` as types, `mat3()`, `mat4()` to create values |
| `vec3(v.xy, 1.0)` | `vec3(v.xy, 1.0)`, vectors compose in any order |
| `cond ? a : b` | `if (cond) a else b` |
| `log(x)` | `ln(x)` for a scalar, `log(x)` works too, `log(v)` for a vector |
| `trunc(x)` | `trunc(x)` |
| `atan(y, x)` | `atan(y, x)`, or `atan2(y, x)` for scalars |
| `pow(x, 2.0)` | `pow(x, 2.0)`, or `x * x`, which also works for a negative `x` |
| `pow(v, vec3(2.2))` | `pow(v, vec3(2.2))`, there is no overload with a scalar exponent |
| `clamp(x, 0.0, 1.0)` | `clamp(x, 0.0, 1.0)` |
| `lessThan`, `any`, `mix` with a `bvec` | not available, compare components |
| `mat2`, `ivec`, `uvec`, `bvec` | not available, use `Vec2` pairs or scalars |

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
`max(v, 0.0)`, `mod(v, 1.0)`, `clamp(v, 0.0, 1.0)`, `mix(a, b, 0.5)`, `step(0.5, v)`, `smoothstep(0.0, 1.0, v)`,
but not `max(0.0, v)`.

## Pitfalls

- `normalize()` of a zero vector gives `NaN`, and `inverse()` of a singular matrix is undefined.
- `pow(x, y)` with a negative `x` is undefined in GLSL, even when the CPU gives a number. Use `x * x` or `abs(x)`.
- `smoothstep(edge0, edge1, x)` needs `edge0 < edge1`. For a falling edge write `1.0 - smoothstep(…)`.
- `refract()` and `reflect()` expect the incident vector to point towards the surface, and `n` to be normalized.
- Code called from a shader class has more restrictions, for example no `Long`, arrays, `null` or recursion.
  The compiler plugin reports them as errors at the place to fix.
  See the `skiagraphia-shader` skill.

## Testing

Test shader math as any other Kotlin code, there is no GPU involved.
Compare with a tolerance whenever the result is not exactly representable:
`0.1 + 0.2` is not `0.3`, trigonometric functions differ between platforms, and `Float` has 64 bits on JS.
The library has no public function for this:

```kotlin
infix fun Vec3.isCloseTo(other: Vec3): Boolean = distance(this, other) <= 1e-5
```

`==` compares all the components, with `0.0 == -0.0`, and `NaN` equal to `NaN`, unlike in GLSL.
