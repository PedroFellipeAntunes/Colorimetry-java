# Architecture

Internal design of the Colorimetry conversion engine.

## Table of contents

- [Conversion pipeline](#conversion-pipeline)
- [Domain of a conversion](#domain-of-a-conversion)
- [Achromatic rule](#achromatic-rule)
- [Gamut mapping](#gamut-mapping)
- [White points](#white-points)
- [Code organization](#code-organization)

## Conversion pipeline

When `color.to(targetSpace)` is called, `ColorConverter` finds the Lowest Common Ancestor (LCA) of the two spaces in the hierarchy tree. It walks up from the source with `toParent()`, then down to the target with `fromParent()`. Spaces in the same family never touch XYZ:

```
HSB → HSL (same family, LCA = sRGB)
  HSB ──toParent──▷ sRGB ──fromParent──▷ HSL

Oklab → OkLCh (parent to child)
  Oklab ──fromParent──▷ OkLCh

HSB → Oklab (cross-family, LCA = CIE XYZ D65)
  HSB ──toParent──▷ sRGB ──toParent──▷ BT.709 Linear ──toParent──▷ CIE XYZ D65 ──fromParent──▷ Oklab
```

Chain resolution (building the ancestor lists and finding the LCA) is cached per thread in a `ThreadLocal<ChainCache>`. Repeated conversions between the same pair of spaces skip chain building entirely. The cache does not depend on the direction: converting A to B and then B to A reuses the same cached chains. The converter also provides `convertRaw()`, the math without gamut checks, which the gamut mapper uses.

Non-finite values (NaN and infinity) are never turned into a color. A step that produces one skips gamut handling. The result of the conversion then depends on where the value came from.

Non-finite input, such as `ColorValue.of(srgb, Double.NaN, 0, 0)`, gives NaN in every channel of the result in `NONE` and `RESOLVE` mode, since there is no correct value to resolve it to. This holds even when the target space would ignore that channel: `convert()` and `convertRaw()` never return a finite result for non-finite input. Alpha is not converted and keeps its value. `ERROR` mode rejects non-finite values in any channel when the `ColorValue` is created.

Finite input that a step documents as having no color (see [Domain of a conversion](#domain-of-a-conversion)) makes the step return NaN in every channel, and the conversion returns the same.

Any other non-finite result from finite input (an infinity, or NaN in some channels only) is a defect of a space, since no documented rule explains it. `convert()` then throws an `ArithmeticException` that names the step that first produced the value and the full chain:

```
Non-finite value in result of sRGB -> BrokenSpace (first produced by BrokenSpace.fromParent(), chain: sRGB -> BT.709 Linear -> CIE XYZ D65 -> BrokenSpace)
```

A single step called directly follows the same rule. In a space that extends `AbstractColorSpace`, the final `toParent()` and `fromParent()` give NaN in every channel for a NaN or infinite input, before the space's own conversion runs. `ColorMath.clamp()` returns NaN and infinity unchanged, so a clamp never turns them into a bound.

## Domain of a conversion

Every space answers the same way where its formulas stop holding:

- In a cylindrical space, a negative radial value is the same color as |radial| at hue + 180 degrees.
- A cylindrical color near the achromatic axis is achromatic (see [Achromatic rule](#achromatic-rule)).
- Lightness below a model's domain gives black. This covers J < 0 in CIECAM02 and CAM16, J' < 0 in their UCS forms, and |L\*| below 1e-7 in CIE Luv.
- An input with no color gives NaN in every channel. The Javadoc of the space states these inputs under "Domain of the inverse".

| Space | Input with no color |
|-------|---------------------|
| CAM02-UCS, CAM16-UCS | J' at or past 100 + 1 / c1 |
| ICtCp, Jzazbz, JzCzHz, ZCAM | a PQ value past the curve's limit |
| RYB | RGB outside [0, 255] with no RYB solution, such as (300, -255, -150) |

`src/test/resources/domain/documented-nan.txt` lists the inputs with no color, from the space or towards it, and `DomainRuleTests` checks the list against the Javadocs.

## Achromatic rule

Saturation-type channels are 0/0 at black and white. `AbstractColorSpace.fromParent` applies one achromatic rule, derived from the channel roles of the layout (`ChannelRole`). A cylindrical color within 1e-9 of the channel's range of the achromatic axis is achromatic: its radial channel goes to the nearest achromatic end and its hue to 0.

The roles decide which channels count:

| Role | Achromatic when |
|------|-----------------|
| `RADIAL` | the radial value is at 0 |
| `SATURATION` | the lightness is at an end, or the value at its minimum |
| `MAGNITUDE` | the magnitude is at its minimum |
| `WHITENESS` and `BLACKNESS` | whiteness plus blackness is at the maximum |

These colors never produce non-finite values, and gray inputs give hue 0 in every cylindrical space. Radial values a model gives grays are far above the tolerance and stay, such as CAM16 white chroma 1.71 and ZCAM white colorfulness 0.379.

The rule applies at every intermediate step of a chain. A radial value below the tolerance in an intermediate cylindrical space therefore becomes 0, even when the destination would have kept it.

## Gamut mapping

Gamut mapping is checked at every step, on the way up and on the way down. At each step the target space tests the result against its own channel bounds, with `isWithinBounds()` at an absolute tolerance of 1e-6 per channel. There are three outcomes:

| Result | Handling |
|--------|----------|
| In gamut | The values pass through untouched. |
| Nearly in gamut: overshoot within 1% of the channel's range | The space's `clipToBounds()` clamps them. In a cylindrical space the hue is wrapped instead of clamped, also when the space declares it unbounded. |
| Significantly out of gamut, in a fully bounded space (`isBounded()` is true) | `GamutMapper` bisects, as described below. |

`GamutMapper` bisects in the source space, the space that produced the out-of-gamut values. It searches between the out-of-gamut point and an anchor inside the destination's gamut, and checks the gamut in the destination space at each iteration. Bisection stops when the bracket is narrower than 1e-6 of each channel's range in the source space, with a cap of 64 iterations. The cap is enough for inputs up to about 1e13 ranges away. Each iteration halves the bracket, so the number of iterations is computed once from the initial width, instead of measuring the bracket at every iteration. The mapper deduces the direction (ascent with `toParent` or descent with `fromParent`) from the parent-child relation between source and destination.

The anchor is chosen in this order:

1. The achromatic projection. When every channel of the source has a role (the hue models, the polar forms, the CAMs, MSH), the anchor is the input's projection on the achromatic axis. The hue is kept, a lightness, value, magnitude or blackness is clamped to its range, and a radial or saturation goes to 0. Every bisection point then keeps the input's hue and clamped lightness, so the mapping only reduces chroma.
2. The input's hue. Otherwise, a source with a hue channel moves the step's anchor to the input's hue (with radial 0 when it has a radial channel), when that point is inside the destination's gamut.
3. The step's anchor. This is the source's midpoint (`getMidPoint()`) when its image is inside the destination's gamut, and otherwise the destination's midpoint expressed in the source space. A fully bounded destination is a box of channel bounds, so its midpoint is inside its gamut. If neither point is inside, the mapper throws an `IllegalStateException` that names both spaces. This choice depends only on the step. It runs the first time a thread maps that step and is remembered per thread, apart from the chain cache.

At each bisection step of a descent, the mapper asks the destination `isWithinBoundsFromParent(values, 1e-6, 0)`: whether the parent values convert inside its bounds. The answer is all the bisection needs, so the mapper does not convert and check. By default the method is `isWithinBounds(fromParent(values), ...)`. RYB answers from its Newton iteration, without its exact solver. `fromParent` computes the mapped point itself.

The mapping works step by step: it keeps lightness and hue in the step's source space. A conversion whose out-of-gamut step starts from a space without roles does not keep the original space's lightness and hue. CIE LCh, OkLCh and JzCzHz reach sRGB through CIE XYZ D65 and BT.709 Linear, so the step that maps them starts from XYZ. Measured over out-of-gamut inputs to sRGB, with lightness in % of the range:

| Source | Lightness error, max / mean | Hue error, max |
|--------|-----------------------------|----------------|
| CIE LCh | 45.49 / 11.97 | 32.7 degrees |
| OkLCh | 36.55 / 8.74 | 71.6 degrees |
| JzCzHz | 22.48 / 8.14 | 64.5 degrees |

For example, CIE Lab (60, 120, -100) maps to LCh (70.46, 63.83, 315.6), where chroma reduction at constant L and h would give (60, 95.49, 320.2).

In a partially bounded space only the bounded channels are clamped. In CAM16, for example, J and h are bounded and C is not. Full gamut mapping does not run there, because `isBounded()` returns false: a space is bounded when every channel is.

Gamut mapping is separate from `ValidationMode`, which catches invalid user input when a color is created (for example an HSB hue of 400). Gamut mapping handles colors that are valid in one space but fall outside the gamut of another.

## White points

The white points of the adapted XYZ spaces (D65, D50, D60, DCI) are derived from the chromaticity coordinates (x, y) their standards give, with Y = 1. The library does not use the tabulated ASTM E308 tristimulus values (for example D65 = 0.95047, 1.0, 1.08883). They are rounded from the spectral data and disagree with the xy definition in the fifth decimal.

RGB-to-XYZ matrices are computed at startup from each space's primaries and its parent's white. Every RGB white therefore maps exactly to its XYZ white, and to a* = b* = 0 in CIE Lab. Inverse matrices are derived from their forward matrices, never typed as literals.

Reference values computed with the ASTM whites, such as Bruce Lindbloom's calculator, differ from the library by up to about 0.0075 in CIE Lab. For sRGB red the library gives 54.2905, 80.8049, 69.8910, and Lindbloom gives 54.2917, 80.8124, 69.8851.

## Code organization

`ColorMath` holds only arithmetic shared across families: 3x3 matrices and their inverse, xy to XYZ, clamping and wrapping, the polar conversion (`chroma`, `hueDegrees` and `toCartesian`) and the PQ curve.

Helpers of one family live in its package and are package-private:

| Helper | Package |
|--------|---------|
| `RgbPrimaryMatrix`, `TransferCurve` | `spaces.rgb` |
| `BradfordAdaptation` | `spaces.xyz` |
| `CieLightnessConstants` | `spaces.cie` |
| `Hexcone` | `spaces.hue` |
| `OkGamutGeometry` | `spaces.perceptual` |
| `ViewingConditions` | `spaces.cam` |

A space outside the `spaces.rgb` package that needs an RGB matrix reads `RgbLike.linearMatrix()`, which is measured from the public conversion with `ColorMath.matrixOf`. HSLuv, Oklab's gamut geometry and Relative Luminance take BT.709's matrix this way.
