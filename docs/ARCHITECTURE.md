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

When `color.to(targetSpace)` is called, `ColorConverter` finds the **Lowest Common Ancestor (LCA)** of the two spaces in the hierarchy tree, walks up from the source via `toParent()`, then down to the target via `fromParent()`. Spaces in the same family never touch XYZ:

```
HSB → HSL (same family, LCA = sRGB)
  HSB ──toParent──▷ sRGB ──fromParent──▷ HSL

Oklab → OkLCh (parent to child)
  Oklab ──fromParent──▷ OkLCh

HSB → Oklab (cross-family, LCA = CIE XYZ D65)
  HSB ──toParent──▷ sRGB ──toParent──▷ BT.709 Linear ──toParent──▷ CIE XYZ D65 ──fromParent──▷ Oklab
```

Chain resolution (building ancestor lists, finding LCA) is cached per thread via `ThreadLocal<ChainCache>`. Repeated conversions between the same pair of spaces skip chain building entirely. The cache is direction-agnostic: converting A to B and then B to A reuses the same cached chains without rebuilding. The converter also provides `convertRaw()` for pure math without gamut checks, used internally by the gamut mapper.

Non-finite values (NaN and infinity) are never turned into a color. A step that produces one skips gamut handling. The result of the conversion then depends on where the value came from:

- **Non-finite input** (for example `ColorValue.of(srgb, Double.NaN, 0, 0)`): the result is NaN in every channel in `NONE` and `RESOLVE` mode, since there is no correct value to resolve it to, even when the target space would ignore that channel: `convert()` and `convertRaw()` never return a finite result for non-finite input. Alpha is not converted and keeps its value. `ERROR` mode rejects non-finite values in any channel when the `ColorValue` is created.
- **Finite input that a step documents as having no color** (see [Domain of a conversion](#domain-of-a-conversion)): the step returns NaN in every channel, and so does the conversion.
- **Any other finite input**: a space produced a non-finite value that no documented rule explains (an infinity, or NaN in some channels only), which is a defect. `convert()` throws an `ArithmeticException` naming the step that first produced it and the full chain, for example:

```
Non-finite value in result of sRGB -> BrokenSpace (first produced by BrokenSpace.fromParent(), chain: sRGB -> BT.709 Linear -> CIE XYZ D65 -> BrokenSpace)
```

A single step called directly follows the same rule: in a space that extends `AbstractColorSpace`, the final `toParent()` and `fromParent()` give NaN in every channel for a NaN or infinite input before the space's own conversion runs. `ColorMath.clamp()` returns NaN and infinity unchanged, so a clamp never turns them into a bound.

## Domain of a conversion

Every space answers the same way where its formulas stop holding:

- In a cylindrical space, a negative radial value is the same color as |radial| at hue + 180 degrees.
- A cylindrical color near the achromatic axis is achromatic (see [Achromatic rule](#achromatic-rule)).
- Lightness below a model's domain gives black (J < 0 in CIECAM02 and CAM16, J' < 0 in their UCS forms, |L\*| below 1e-7 in CIE Luv).
- An input with no color gives NaN in every channel, stated in the Javadoc of the space under "Domain of the inverse": J' at or past 100 + 1 / c1 in CAM02-UCS and CAM16-UCS, a PQ value past the curve's limit in ICtCp, Jzazbz, JzCzHz and ZCAM, and RGB outside [0, 255] with no RYB solution, such as (300, -255, -150).

`src/test/resources/domain/documented-nan.txt` lists the inputs with no color, from the space or towards it, and `DomainRuleTests` checks the list against the Javadocs.

## Achromatic rule

Saturation-type channels are 0/0 at black and white. `AbstractColorSpace.fromParent` applies one achromatic rule, derived from the channel roles of the layout (`ChannelRole`): a cylindrical color within 1e-9 of the channel's range of the achromatic axis is achromatic, and its radial channel goes to the nearest achromatic end and its hue to 0. Which channels count follows from their roles: a radial at 0, a saturation at a lightness end or a value minimum, a magnitude at its minimum, whiteness plus blackness at the maximum. These colors never produce non-finite values, and gray inputs give hue 0 in every cylindrical space. Radial values a model gives grays (CAM16 white chroma 1.71, ZCAM white colorfulness 0.379) are far above the tolerance and stay. The rule applies at every intermediate step of a chain, so a radial value below the tolerance in an intermediate cylindrical space becomes 0 even when the destination would have kept it.

## Gamut mapping

Gamut mapping is checked at every step during both the walk-up and walk-down. At each step, the result is tested against the target space's channel bounds by the space itself, with `isWithinBounds()` at an absolute tolerance of 1e-6 per channel. Three outcomes:

1. **In gamut** - values pass through untouched.
2. **Nearly in gamut** (overshoot within 1% of channel range) - clamped by the space's `clipToBounds()`. For cylindrical spaces, the hue channel is wrapped instead of clamped, also when the space declares it unbounded.
3. **Significantly out of gamut** and the space is fully bounded (`isBounded()` is true) - `GamutMapper` bisects in the source space (the space that produced the out-of-gamut values) between the out-of-gamut point and an anchor inside the destination's gamut, checking gamut in the destination space at each iteration. Bisection stops when the bracket is narrower than 1e-6 of each channel's range in the source space, with a cap of 64 iterations (enough for inputs up to about 1e13 ranges away). Each iteration halves the bracket, so the number of iterations is computed once from the initial width instead of measuring the bracket at every iteration. The conversion direction (ascent via `toParent` or descent via `fromParent`) is deduced from the parent-child relationship between source and destination.

The anchor is chosen in this order:

- **Achromatic projection.** When every channel of the source has a role (the hue models, the polar forms, the CAMs, MSH), the anchor is the input's projection on the achromatic axis: the hue is kept, a lightness, value, magnitude or blackness is clamped to its range, and a radial or saturation goes to 0. Every bisection point keeps the input's hue and clamped lightness, so the mapping only reduces chroma.
- **At the input's hue.** Otherwise a source with a hue channel moves the step's anchor to the input's hue (radial 0 when it has a radial channel), when that point is inside the destination's gamut.
- **The step's anchor.** The source's midpoint (`getMidPoint()`) when its image is inside the destination's gamut, otherwise the destination's midpoint expressed in the source space. A fully bounded destination is a box of channel bounds, so its midpoint is inside its gamut. If neither is inside, the mapper throws an `IllegalStateException` naming both spaces. This choice depends only on the step, so it runs the first time a thread maps that step and is remembered per thread, apart from the chain cache.

At each bisection step of a descent the mapper asks the destination `isWithinBoundsFromParent(values, 1e-6, 0)`, whether the parent values convert inside its bounds, instead of converting and checking: the answer is all the bisection needs. By default it is `isWithinBounds(fromParent(values), ...)`; RYB answers from its Newton iteration without its exact solver. The mapped point itself is computed by `fromParent`.

The mapping is step by step: it keeps lightness and hue in the step's source space. A conversion whose out-of-gamut step starts from a space without roles does not keep the original space's lightness and hue. CIE LCh, OkLCh and JzCzHz reach sRGB through CIE XYZ D65 and BT.709 Linear, so the step that maps them starts from XYZ. Measured over out-of-gamut inputs to sRGB (lightness in % of the range, max / mean): CIE LCh lightness 45.49 / 11.97 and hue up to 32.7 degrees; OkLCh 36.55 / 8.74 and 71.6 degrees; JzCzHz 22.48 / 8.14 and 64.5 degrees. For example, CIE Lab (60, 120, -100) maps to LCh (70.46, 63.83, 315.6) where chroma reduction at constant L and h would give (60, 95.49, 320.2).

For partially bounded spaces (e.g. CAM16, where J and h are bounded but C is not), only bounded channels are clamped. Full gamut mapping is not triggered because `isBounded()` returns false: a space is bounded when every channel is.

This is separate from `ValidationMode`, which catches invalid user input at construction time (e.g. `HSB hue = 400`). Gamut mapping handles colors that are mathematically valid in one space but fall outside the gamut of another.

## White points

The white points of the adapted XYZ spaces (D65, D50, D60, DCI) are derived from the chromaticity coordinates (x, y) their standards give, with Y = 1. The tabulated ASTM E308 tristimulus values (for example D65 = 0.95047, 1.0, 1.08883) are not used: they are rounded from the spectral data and disagree with the xy definition in the fifth decimal. RGB-to-XYZ matrices are computed at startup from each space's primaries and its parent's white, so every RGB white maps exactly to its XYZ white and to a* = b* = 0 in CIE Lab. Inverse matrices are derived from their forward matrices, never typed as literals.

As a consequence, reference values computed with the ASTM whites, such as Bruce Lindbloom's calculator, differ from the library by up to about 0.0075 in CIE Lab (sRGB red: 54.2905, 80.8049, 69.8910 here, 54.2917, 80.8124, 69.8851 in Lindbloom).

## Code organization

`ColorMath` holds only arithmetic shared across families (3x3 matrices and their inverse, xy to XYZ, clamping and wrapping, the polar conversion with `chroma`, `hueDegrees` and `toCartesian`, and the PQ curve); helpers of one family live in its package and are package-private: `RgbPrimaryMatrix` and `TransferCurve` in `spaces.rgb`, `BradfordAdaptation` in `spaces.xyz`, `CieLightnessConstants` in `spaces.cie`, `Hexcone` in `spaces.hue`, `OkGamutGeometry` in `spaces.perceptual`, `ViewingConditions` in `spaces.cam`. A space outside its package that needs an RGB matrix reads `RgbLike.linearMatrix()`, measured from the public conversion with `ColorMath.matrixOf` (HSLuv, Oklab's gamut geometry and Relative Luminance take BT.709's this way).
