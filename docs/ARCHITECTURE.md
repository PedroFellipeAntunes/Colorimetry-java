# Architecture

Internal design of the Colorimetry conversion engine.

## Table of contents

- [Conversion pipeline](#conversion-pipeline)
- [Gamut mapping](#gamut-mapping)
- [White points](#white-points)

## Conversion pipeline

When `color.to(targetSpace)` is called, `ColorConverter` finds the **Lowest Common Ancestor (LCA)** of the two spaces in the hierarchy tree, walks up from the source via `toParent()`, then down to the target via `fromParent()`. Spaces in the same family never touch XYZ:

```
HSB → HSL (same family, LCA = BT.709 Gamma)
  HSB ──toParent──▷ BT.709 Gamma ──fromParent──▷ HSL

OK Lab → OK LCh (parent to child)
  OK Lab ──fromParent──▷ OK LCh

HSB → OK Lab (cross-family, LCA = CIE XYZ D65)
  HSB ──toParent──▷ BT.709 Gamma ──toParent──▷ BT.709 Linear ──toParent──▷ XYZ D65 ──fromParent──▷ OK Lab
```

Chain resolution (building ancestor lists, finding LCA) is cached per thread via `ThreadLocal<ChainCache>`. Repeated conversions between the same pair of spaces skip chain building entirely. The cache is direction-agnostic: converting A to B and then B to A reuses the same cached chains without rebuilding. The converter also provides `convertRaw()` for pure math without gamut checks, used internally by the gamut mapper.

Non-finite values (NaN and infinity) are never turned into a color. A step that produces one skips gamut handling, so the value propagates to the result. What happens then depends on where it came from:

- **Non-finite input** (for example `ColorValue.of(srgb, Double.NaN, 0, 0)`): the result carries NaN or infinity in `NONE` and `RESOLVE` mode, since there is no correct value to resolve it to. A space may drop the value on the way, because the channel does not count at that point (hue at saturation 0, any channel of black in some models) or a branch turns it into a number. The converter then makes every channel of the result NaN, even when the target space would ignore that channel: `convert()` and `convertRaw()` never return a finite result for non-finite input. Alpha is not converted and keeps its value. `ERROR` mode rejects non-finite values in any channel when the `ColorValue` is created.
- **Finite input**: a space produced the value, which is a defect. `convert()` throws an `ArithmeticException` naming the step that first produced it and the full chain, for example:

```
Non-finite value in result of BT.709 Gamma -> BrokenSpace (first produced by BrokenSpace.fromParent(), chain: BT.709 Gamma -> BT.709 Linear -> CIE XYZ D65 -> BrokenSpace)
```

A single step called directly follows the same rule for non-finite input: `toParent()` and `fromParent()` never turn a non-finite value in a channel that counts into an all-finite result. Shortcuts for black, white or a zero denominator apply only to finite values, and `ColorSpace.clamp()` returns NaN and infinity unchanged, so a clamp never turns them into a bound.

Saturation-type channels are 0/0 at black and white. The hue models define them as 0 there (`SaturationSingularity` in `spaces.hue`), so these colors never produce non-finite values.

## Gamut mapping

Gamut mapping is checked at every step during both the walk-up and walk-down. At each step, the result is tested against the target space's channel bounds by the space itself, with `isWithinBounds()` (`ColorConverter.inGamut()` delegates to it). Three outcomes:

1. **In gamut** - values pass through untouched.
2. **Nearly in gamut** (overshoot within 1% of channel range) - clamped by the space's `clipToBounds()` (`ColorConverter.clip()` delegates to it). For cylindrical spaces, the hue channel is wrapped instead of clamped, also when the space declares it unbounded.
3. **Significantly out of gamut** and the space is fully bounded (`isBounded()` is true) - `GamutMapper` bisects in the source space (the space that produced the out-of-gamut values) between the out-of-gamut point and the source's `getMidPoint()` anchor, checking gamut in the destination space at each iteration. Bisection stops when the bracket is narrower than 1e-6 of each channel's range in the source space, with a cap of 64 iterations (enough for inputs up to about 1e13 ranges away). Each iteration halves the bracket, so the number of iterations is computed once from the initial width instead of measuring the bracket at every iteration. If the anchor itself is outside the destination's gamut there is no bracket, and the mapper throws an `IllegalStateException` naming both spaces. This check depends only on the step, so it runs the first time a thread maps that step and is remembered per thread, apart from the chain cache: converting another pair through the same step does not repeat it. The conversion direction (ascent via `toParent` or descent via `fromParent`) is deduced from the parent-child relationship between source and destination.

For partially bounded spaces (e.g. CAM16 where J and h are bounded but C is not), only bounded channels are clamped. Full gamut mapping is not triggered because `isBounded()` returns false.

This is separate from `ValidationMode`, which catches invalid user input at construction time (e.g. `HSB hue = 400`). Gamut mapping handles colors that are mathematically valid in one space but fall outside the gamut of another.

## White points

The white points of the adapted XYZ spaces (D65, D50, D60, DCI) are derived from the chromaticity coordinates (x, y) their standards give, with Y = 1. The tabulated ASTM E308 tristimulus values (for example D65 = 0.95047, 1.0, 1.08883) are not used: they are rounded from the spectral data and disagree with the xy definition in the fifth decimal. RGB-to-XYZ matrices are computed at startup from each space's primaries and its parent's white, so every RGB white maps exactly to its XYZ white and to a* = b* = 0 in CIE Lab. `ColorMath` holds only arithmetic shared across families (3x3 matrices, xy to XYZ, clamping, the polar conversion with `chroma`, `hueDegrees` and `toCartesian`, and the PQ curve); helpers of one family live in its package and are package-private: `RgbPrimaryMatrix` and `TransferCurve` in `spaces.rgb`, `BradfordAdaptation` in `spaces.xyz`, `CieLightnessConstants` in `spaces.cie`, `SaturationSingularity` in `spaces.hue`. A space outside its package that needs a matrix reads it from the public conversion with `ColorMath.matrixOf` (HSLuv and Oklab take the sRGB matrix from BT.709 Linear this way).

As a consequence, reference values computed with the ASTM whites, such as Bruce Lindbloom's calculator, differ from the library by up to about 0.0075 in CIE Lab (sRGB red: 54.2905, 80.8049, 69.8910 here, 54.2917, 80.8124, 69.8851 in Lindbloom).
