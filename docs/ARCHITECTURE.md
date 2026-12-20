# Architecture

Internal design of the Colorimetry conversion engine.

## Table of contents

- [Conversion pipeline](#conversion-pipeline)
- [Gamut mapping](#gamut-mapping)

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

A step that produces NaN is tolerated while gamut mapping can still recover from it (NaN counts as out of gamut). If NaN reaches the final result, `convert()` throws an `ArithmeticException` naming the step that first produced it and the full chain, for example:

```
NaN in result of BT.709 Gamma -> BrokenSpace (first produced by BrokenSpace.fromParent(), chain: BT.709 Gamma -> BT.709 Linear -> CIE XYZ D65 -> BrokenSpace)
```

## Gamut mapping

Gamut mapping is checked at every step during both the walk-up and walk-down. At each step, the result is tested against the target space's channel bounds via `inGamut()`. Three outcomes:

1. **In gamut** - values pass through untouched.
2. **Nearly in gamut** (overshoot within 1% of channel range) - clamped via `clip()`. For cylindrical spaces, hue channels are wrapped instead of clamped.
3. **Significantly out of gamut** and the space is fully bounded (`isBounded()` is true) - `GamutMapper` bisects in the source space (the space that produced the out-of-gamut values) between the out-of-gamut point and the source's `getMidPoint()` anchor, checking gamut in the destination space at each iteration. The conversion direction (ascent via `toParent` or descent via `fromParent`) is deduced from the parent-child relationship between source and destination.

For partially bounded spaces (e.g. CAM16 where J and h are bounded but C is not), only bounded channels are clamped. Full gamut mapping is not triggered because `isBounded()` returns false.

This is separate from `ValidationMode`, which catches invalid user input at construction time (e.g. `HSB hue = 400`). Gamut mapping handles colors that are mathematically valid in one space but fall outside the gamut of another.
