# Architecture

Internal design of the Colorimetry conversion engine.

## Table of contents

- [Conversion pipeline](#conversion-pipeline)
- [Domain of a conversion](#domain-of-a-conversion)
- [Achromatic rule](#achromatic-rule)
- [Gamut mapping](#gamut-mapping)
- [Gamut of a space](#gamut-of-a-space)
- [Input checks](#input-checks)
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

Chain resolution (building the ancestor lists and finding the LCA) is cached per thread, for up to 16 pairs of spaces. A conversion first checks the pair of the thread's last conversion, then the thread's map of cached pairs, kept in access order. A pair found in either skips chain building, including the work of finding which steps are checked and what each snaps to, and becomes the most recently used. A new pair is built and added to the map, and past 16 pairs the least recently used one is evicted. The pairs are not fixed, since spaces are created at runtime (`Hsb.of(parent)`, user whites), so an unbounded map would grow without end and keep every space it holds alive. Each cached pair holds 917 bytes, its key and map entry included, so a full cache holds about 14.7 KB per thread. One pair converted over and over measured within the benchmark's noise. A caller cycling through more than 16 pairs misses on every call: it is 5% to 8% slower and allocates 64 B more per conversion. The cache does not depend on the direction: converting A to B and then B to A reuses the same cached chains. The converter also provides `convertRaw()`, the math without gamut checks, which the gamut mapper uses.

Non-finite values (NaN and infinity) are never turned into a color. A step that produces one skips gamut handling. The result of the conversion then depends on where the value came from.

Non-finite input, such as `ColorValue.of(srgb, Double.NaN, 0, 0)`, gives NaN in every channel of the result in `NONE` mode. This holds even when the target space would ignore that channel: `convert()` and `convertRaw()` never return a finite result for non-finite input. Alpha is not converted and keeps its value. When the `ColorValue` is created, `ERROR` rejects a non-finite value in any channel or in the alpha, and `RESOLVE` replaces it from the space's bounds and midpoint (see [Input checks](#input-checks)).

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

Saturation-type channels are 0/0 at black and white. `AbstractColorSpace.fromParent` applies one achromatic rule, derived from the channel roles of the layout (`ChannelRole`). A cylindrical color within 1e-9 of the channel's range of the achromatic axis is achromatic: its radial channel goes to 0 and its hue to 0. The test is `ColorSpace.isAchromatic`, a default method that `fromParent` calls and that returns false for a space without a hue.

The roles decide which channels count:

| Role | Achromatic when |
|------|-----------------|
| `RADIAL` | the radial value is at 0 |
| `SATURATION` | the lightness is at an end, or the value at its minimum |
| `MAGNITUDE` | the magnitude is at its minimum |
| `WHITENESS` and `BLACKNESS` | whiteness plus blackness is at the maximum |

These colors never produce non-finite values, and gray inputs give hue 0 in every cylindrical space. Radial values a model gives grays are far above the tolerance and stay, such as CAM16 white chroma 1.71 and ZCAM white colorfulness 0.379.

The rule applies at every intermediate step of a chain. A radial value below the tolerance in an intermediate cylindrical space therefore becomes 0, even when the destination would have kept it.

`ColorValue.lerp` uses the same test. When one of the two colors is achromatic, the result keeps the hue of the other at every t in every hue mode, so white to blue stays blue in hue; when both are, the hue is 0. Between two chromatic colors the hue travels the arc of a `HueInterpolation` mode from `colorimetry.interpolation`, after the CSS Color 4 methods: `Shorter` (the default), `Longer`, `Increasing` and `Decreasing`.

## Gamut mapping

Gamut mapping is checked at every step whose bound applies, on the way up and on the way down. At each such step the target space tests the result against its own channel bounds, with `isWithinBounds()` at a tolerance of `ColorConverter.GAMUT_TOLERANCE`, 1e-8 of each channel's range, so the same overshoot counts the same in every space whatever its units. Validation in `ColorValue` uses the same tolerance. In a fully bounded space, every bounded channel other than the hue that the check leaves within the tolerance of a bound, on either side, is then set to the bound, and so is a mapped result. Float noise around a bound would otherwise pass the check and be amplified by a later step: sRGB red is -3.4e-15 off the green bound of Adobe RGB (1998) Linear, on 0 to 255, and the power curve of the gamma variant turned that into 0.47, which was then gamut mapped, so the color came back as (254.9999, 0.0031, 0.0031). Set onto the bound, it comes back as (255, 0, 0). The snap moves a value by at most the tolerance. Partially bounded spaces are not snapped: their bounded channels are lightness-like, and a lightness just above 0 is a real color, which a snap would turn black. There are three outcomes:

| Result | Handling |
|--------|----------|
| In gamut | The values pass through untouched. |
| Out of gamut in a fully bounded space (`isBounded()` is true), by any amount beyond the tolerance | `GamutMapper` bisects, as described below. A small overshoot is mapped too, not clamped, since a clamp in RGB turns the hue. |
| Out of range in a partially bounded space | The space's `clipToBounds()` clamps the bounded channels. In a cylindrical space the hue is wrapped instead of clamped, also when the space declares it unbounded. |

The step up and the step down go through one mapping path each, with the anchor and the achromatic check verified the first time the step is mapped; `ColorConverter.mapToParent` uses the step-up path.

The bound of a step into a bounded space applies when every space after it on the path, up to the target, is bounded, or every space before it, back to the source and the source included, is bounded. A step into a space that is not bounded always applies its bounded channels. Otherwise the step lies between two unbounded spaces of the path, and its values pass unchecked. XYB and ICtCp are the only unbounded spaces with a bounded parent (BT.709 Linear and BT.2020 Linear), so the rule matters on the paths into and out of them:

```
Oklab → XYB
  Oklab ──▷ CIE XYZ D65 ──▷ BT.709 Linear (not checked) ──▷ XYB

Display P3 Gamma → XYB
  Display P3 Gamma ──▷ Display P3 Linear ──▷ CIE XYZ D65 ──▷ BT.709 Linear (not checked) ──▷ XYB

sRGB → XYB
  sRGB ──▷ BT.709 Linear (checked: every space before it is bounded) ──▷ XYB
```

A color of Display P3 outside the BT.709 gamut keeps its XYB values instead of being cut on the way, so the round trip through XYB or ICtCp is exact. Every other path checks every step, as when every space on it is bounded. The rule reads only `isBounded()` along the path, and is computed once per cached chain, for both directions.

`GamutMapper` bisects in the source space, the space that produced the out-of-gamut values. It searches between the out-of-gamut point and an anchor inside the destination's gamut, and checks the gamut in the destination space at each iteration. Bisection stops when the bracket is narrower than 1e-6 of each channel's range in the source space, with a cap of 64 iterations. The cap is enough for inputs up to about 1e13 ranges away. Each iteration halves the bracket, so the number of iterations is computed once from the initial width, instead of measuring the bracket at every iteration. The mapper deduces the direction (ascent with `toParent` or descent with `fromParent`) from the parent-child relation between source and destination.

The anchor is chosen in this order:

1. The achromatic projection. When every channel of the source has a role (the hue models, the polar forms, the CAMs, MSH), the anchor is the input's projection on the achromatic axis. The hue is kept, a lightness, value, magnitude or blackness is clamped to its range, and a radial or saturation goes to 0. Every bisection point then keeps the input's hue and clamped lightness, so the mapping only reduces chroma.
2. The input's hue. Otherwise, a source with a hue channel moves the step's anchor to the input's hue (with radial 0 when it has a radial channel), when that point is inside the destination's gamut.
3. The step's anchor. This is the source's midpoint (`getMidPoint()`) when its image is inside the destination's gamut, and otherwise the destination's midpoint expressed in the source space. A fully bounded destination is a box of channel bounds, so its midpoint is inside its gamut. If neither point is inside, the mapper throws an `IllegalStateException` that names both spaces. This choice depends only on the step. It runs the first time a thread maps that step and is remembered per thread, apart from the chain cache.

At each bisection step of a descent, the mapper asks the destination `isWithinBoundsFromParent(values, 0, GAMUT_TOLERANCE)`: whether the parent values convert inside its bounds. The answer is all the bisection needs, so the mapper does not convert and check. By default the method is `isWithinBounds(fromParent(values), ...)`. RYB answers from its Newton iteration, without its exact solver. `fromParent` computes the mapped point itself.

The mapping keeps the hue of the space the mapping step starts from. When a source with a hue (CIE LCh, OkLCh, JzCzHz, the CAMs) reaches a bounded target through a space without one, such as CIE XYZ D65 on the way to sRGB, the source's hue can change.

This stepwise mapping is one of two mapping modes, the implementations of `MappingMode` in `colorimetry.mapping`. `Stepwise` is `ColorConverter.convert` itself, and `ColorValue.to(space)` uses it. `HuePreserving`, through `ColorValue.to(space, mode)`, keeps the OkLCh hue and lightness that was asked for. Both of its tests run `ColorConverter.convertIfInGamut`, the walk of `convert` that returns null where `convert` would map or clip a step, and otherwise the result of `convert`. A color it converts converts as in `Stepwise`, bit for bit; on a path that only goes down from the source, where the source's values are not checked, the result must also be inside the target's gamut. Any other color is converted to OkLCh, and its chroma is bisected at constant lightness and hue until the interval is narrower than 1e-7. Each candidate is converted with `convertRaw`, without mapping or snap, and tested with `isWithinGamut`; the result of the largest chroma inside is returned. A candidate's result is not snapped, so the lightness and hue stay exact. A lightness whose gray is outside the target's gamut, beyond its white or black, first moves to the nearest in-gamut gray. On OkLCh harmonies of sRGB colors mapped into sRGB, the hue-preserving mode kept every hue within 1e-4 degrees, where the stepwise mode moved 24% of them by more than 1 degree and up to 45.4 degrees. Keeping the hue has a cost: the hue-preserving mode gives up chroma instead, so its mean CIEDE2000 to the requested color is higher, 3.63 against 3.33 for the stepwise mode.

An OkLCh disc at lightness 0.7, chroma 0 at the center to 0.32 at the edge, mapped into sRGB by each mode. The white line is the edge of sRGB, and the heat map gives the hue shift of `Stepwise`, up to 21.3 degrees.

<p align="center"><img src="../images/mapping-disc.jpg" alt="An OkLCh disc mapped into sRGB by Stepwise and HuePreserving, with the hue shift of Stepwise" /></p>

OkLCh at lightness 0.7 and chroma 0.25, at every hue: `Stepwise` moves the hue by up to 11.6 degrees, `HuePreserving` by less than 1e-9 degrees.

<p align="center"><img src="../images/mapping.png" alt="The hue error of Stepwise and HuePreserving along every OkLCh hue" /></p>

Next to a corner of the target's gamut, the largest in-gamut chroma at a fixed lightness and hue changes steeply with the hue. OkLCh blue, sRGB (0, 0, 255), is OkLCh (0.4520, 0.3132, 264.052). With its hue lowered by 0.04 degrees at the same lightness, the largest in-gamut chroma is 0.2629, and the color maps to sRGB (0.0, 50.0, 227.9). A gradient in OkLCh that passes through a primary shows this as a jump. It follows from keeping hue and lightness exact. The gamut mapping of CSS Color Module Level 4 (section 14.2, CSS Gamut Mapping to an RGB Destination) avoids it with a clip step: a candidate whose clipped color is within a just noticeable difference of it returns the clipped color, so the hue and lightness may move slightly. That is why it was not chosen. The bisection also assumes that the in-gamut chromas at a lightness and hue form one interval from the gray, and next to a corner they may not. With the hue of blue raised by 0.04 degrees, chromas up to 0.2687 are inside, 0.2687 to 0.3098 outside and 0.3098 to 0.3131 inside again; the bisection returns 0.2687, sRGB (0.0, 47.0, 231.0), and the outer interval is missed. This happens only just above the hue of sRGB blue: within 0.145 degrees above it, at OkLCh lightness up to 0.46, and at no other corner of sRGB or Display P3, nor on an OkLCh grid with a hue step of 0.5 degrees. Mapped into sRGB, it affected 13 of the 58,658 mapped harmony members (0.022%), which gave up 13% of the chroma on average, with a CIEDE2000 of 3.1 on average (4.4 at most) to the color of the largest in-gamut chroma; a scan every 0.001 degrees near the corner found a CIEDE2000 of 5.6 at most. The result is still inside the gamut, with the hue and lightness exact.

In a partially bounded space only the bounded channels are clamped. In CAM16, for example, J and h are bounded and C is not. Full gamut mapping does not run there, because `isBounded()` returns false: a space is bounded when every channel is.

Gamut mapping is separate from `ValidationMode`, which catches invalid user input when a color is created (for example an HSB hue of 400). Gamut mapping handles colors that are valid in one space but fall outside the gamut of another. Validation checks the gamut of the space itself, as the next section describes.

## Gamut of a space

The gamut of a bounded space is not always its box of channel bounds. HCB's chroma can exceed its brightness, for example, so HCB (127.25, 7.47, 6.08), inside every channel's range, is sRGB (-3.54, 15.50, -1.24): not a color. `ColorSpace.isWithinGamut(raw, absoluteTolerance, rangeTolerance)` is the definition:

1. The values are within the space's bounds (`isWithinBounds`).
2. `isWithinParentGamut` holds. It is true when the space or its parent is not bounded, or when `isBoxWithinParentGamut()` is true; otherwise `toParent` of the values must be in the parent's gamut, by the same definition, up the bounded ancestors.

`isBoxWithinParentGamut()` says that every value within the box converts into the parent's gamut, so the check stops there. `AbstractColorSpace` derives it once: the layout declares its box within the parent's box (`ChannelLayout.withBoxWithinParentBounds()`), and the parent's box is the parent's gamut (the parent is not bounded, its own parent is absent or not bounded, or its `isBoxWithinParentGamut()` is true). The layout states a fact of the model, true for any parent; the derivation adds the parent, so a factory variant on another parent gets the right answer. The display RGB spaces, CMY, CMYK, RYB, HSB, HSL, HCY and HWB declare it. HCB, HCL, HSI and HSP do not, since their box is larger than the RGB gamut (see [Hue-based](COLOR_SPACES.md#hue-based-cylindrical-from-rgb)).

`ValidationMode` uses the definition. Validation checks the box first and then asks only `isWithinParentGamut`:

| Mode | Value within the box but outside the gamut |
|------|--------------------------------------------|
| `ERROR` | Throws `IllegalArgumentException`: "HCB: [127.25, 7.47, 6.08] is within the channel ranges but not a color of sRGB". |
| `RESOLVE` | After `clipToBounds`, the step to the parent is gamut mapped with `ColorConverter.mapToParent`, the parent's values are resolved into the parent's gamut the same way, and the result is converted back. HCB (127.25, 7.47, 6.08) resolves to (127.25, 6.08, 6.08). |

`mapToParent` is the step to the parent as a conversion maps it, with the same verified anchor and achromatic check, bisecting in the space so that its hue is kept. A value whose clipped form is in the gamut resolves to that clipped form, as before. Conversions do not read the definition: each step checks its own bounds, and the step to a bounded parent already maps.

## Input checks

`ValidationMode` governs input: the values and alpha given to `ColorValue.of` and `ofNormalized`, the factor t of `lerp`, and the other color of an operation between two spaces. `NONE` keeps what it is given, including a number of values other than the space's channel count. `ERROR` throws `IllegalArgumentException` for a wrong number of values, NaN, infinity, and any value out of range or outside the gamut. `RESOLVE` corrects with the space's own data: its channel bounds and its midpoint, `getMidPoint()`, which gamut mapping already uses as its anchor. One shared correction handles each value:

- Extra values are dropped, and a missing channel takes the midpoint's channel.
- Infinity in a bounded channel becomes the bound it points to, as any value out of range is clamped.
- NaN, and infinity in an unbounded channel such as CIE Lab a\*, which has no bound to move to, become the midpoint's channel.
- An alpha that is NaN or positive infinity becomes 1, and negative infinity 0.
- The factor t of `lerp` is clamped to [0, 1]; positive infinity becomes 1, negative infinity 0 and NaN 0.5.

`ofNormalized` makes the same corrections in [0, 1] units before it denormalizes. `RESOLVE` throws only when the input carries nothing to read, as unreadable text given to `ColorHex.parse` does. `ofNormalized` needs one value per channel to denormalize, so a wrong number throws there under `NONE` too.

Results are mapped, not validated. `to`, `to(target, mode)`, `harmony` and `toGrayscale` map their result into the target's gamut with their mapping mode under every validation mode. A conversion has no result without gamut mapping, and applying the validation mode there would force every caller into `RESOLVE`.

Programming errors throw in every mode, through the checks of `Preconditions`, so each kind of error has one message:

- A null argument throws `IllegalArgumentException` naming the parameter.
- A channel index out of range throws `IndexOutOfBoundsException` naming the index and the count.
- In a method on raw arrays, which has no mode, an array whose length does not match its space or the other array throws `IllegalArgumentException`. The shared bases check it: the entry points of `ColorConverter` and `GamutMapper`, `isWithinGamut`, `isAchromatic`, `normalize` and `denormalize`, the distance metric and contrast method bases, and the grayscale, harmony and hue-preserving mapping bases. NaN in still gives NaN out.
- Each check runs once per call. A public method that the library also calls inside its own loops has an unchecked twin beside it: `isAchromaticUnchecked`, `isWithinGamutUnchecked`, `ColorConverter.convertRawUnchecked` and a measure's `computeUnchecked`. The public method checks its input and calls the twin. Library code that has already checked its input calls the twin directly: `fromParent`, `lerp`, `distance`, `contrast`, the harmonies and the gamut mapping's bisection.
- Every accessor that takes a channel index, such as `componentMin` or `get`, calls `Preconditions.checkIndex`, even where an array read would throw by itself. Once compiled code throws the JVM's own `ArrayIndexOutOfBoundsException` often, HotSpot may replace it with a preallocated one without a message (`OmitStackTraceInFastThrow`). The explicit check builds its exception each time, so the message always names the index and the count.

An invalid space definition throws `IllegalArgumentException` when the space is built, in every mode, since a space has no mode: a channel whose maximum is not above its minimum, and RGB primaries that give a singular matrix. The arithmetic that reads these definitions, `ColorMath` and `HueInterpolation.arc`, then runs without checks on every call; its Javadoc states the preconditions for a direct caller.

## White points

The white points of the adapted XYZ spaces (D65, D50, D60, DCI) are derived from the chromaticity coordinates (x, y) their standards give, with Y = 1. The library does not use the tabulated ASTM E308 tristimulus values (for example D65 = 0.95047, 1.0, 1.08883). They are rounded from the spectral data and disagree with the xy definition in the fifth decimal.

RGB-to-XYZ matrices are computed at startup from each space's primaries and its parent's white. Every RGB white therefore maps exactly to its XYZ white, and to a* = b* = 0 in CIE Lab. Inverse matrices are derived from their forward matrices, never typed as literals.

Reference values computed with the ASTM whites, such as Bruce Lindbloom's calculator, differ from the library by up to about 0.0075 in CIE Lab. For sRGB red the library gives 54.2905, 80.8049, 69.8910, and Lindbloom gives 54.2917, 80.8124, 69.8851.

## Code organization

| Package | Holds |
|---------|-------|
| `colorimetry` | The interfaces `ColorSpace`, `Grayscale`, `DistanceMetric`, `MappingMode`, `HueInterpolation` and `Harmony`, the enums `ChannelRole` and `ValidationMode`, and `Preconditions`, the argument checks shared by the library. |
| `colorimetry.types` | The base `AbstractColorSpace`, `Channel` and `ChannelLayout`, `PolarLabSpace`, and the parent types `RgbLike`, `XyzLike` and `LabLike`. |
| `colorimetry.engine` | `ColorConverter` and `GamutMapper`. |
| `colorimetry.value` | `ColorValue`. |
| `colorimetry.spaces.*` | The color spaces, one subpackage per family: `xyz`, `rgb`, `hue`, `cie`, `perceptual` and `cam`. |
| `colorimetry.grayscale` | `AbstractGrayscale` and `ChannelGrayscale`, with the methods in the subpackages `channel`, `simple`, `luma` and `perceptual`. |
| `colorimetry.measure` | `AbstractColorPairMeasure`, the base of the distance metrics and the contrast methods: the native space, the display name, the symmetry and the conversion of both colors into the native space. |
| `colorimetry.metric` | `AbstractDistanceMetric` and every distance metric, generic and color-difference. |
| `colorimetry.contrast` | `ContrastMethod`, `AbstractContrastMethod` and every contrast method: `Wcag21`, `Lstar`, `Weber` and `Michelson`. |
| `colorimetry.mapping` | The gamut mapping modes `Stepwise` and `HuePreserving`. |
| `colorimetry.harmony` | `AbstractHarmony` and every color harmony. |
| `colorimetry.interpolation` | The hue interpolation modes `Shorter`, `Longer`, `Increasing` and `Decreasing`. |
| `colorimetry.registry` | `Registry` and the seven registries of spaces, grayscale methods, metrics, contrast methods, mapping modes, harmonies and hue interpolation modes. |
| `colorimetry.bridge` | `ColorHex` and `ColorAwt`. |
| `colorimetry.math` | `ColorMath`. |

`colorimetry` depends only on `colorimetry.math`, while `engine` and `value` depend on `colorimetry`, and `PackageCycleTests` checks that no package depends on itself through others. `DistanceMetric` therefore cannot convert colors: the conversion of a color-difference metric lives in `AbstractColorPairMeasure`, which `AbstractDistanceMetric` and `AbstractContrastMethod` extend, so the code that converts two colors into a native space exists once, as the grayscale methods' conversion lives in `AbstractGrayscale` and the harmonies' in `AbstractHarmony`.

`ColorMath` holds only arithmetic shared across families: 3x3 matrices and their inverse, xy to XYZ, clamping and wrapping, the polar conversion (`chroma`, `hueDegrees` and `toCartesian`) and the PQ curve.

Helpers of one package live in it and are package-private:

| Helper | Package | Role |
|--------|---------|------|
| `ChainCache` | `engine` | The resolved chain of a pair of spaces, kept per thread for both directions, with the steps whose bound applies and the snap limits of each. |
| `ChainCacheKey` | `engine` | The key of a `ChainCache`: a pair of spaces compared by reference in either direction, with a symmetric hash. |
| `ChainCacheMap` | `engine` | The cached pairs of one thread in access order, at most 16, evicting the least recently used. |
| `ChainCacheState` | `engine` | The map of one thread and the key it reuses for each lookup; the last used pair is kept apart in its own thread-local. |
| `SnapLimits` | `engine` | The bounds of a fully bounded space, widened and narrowed by `GAMUT_TOLERANCE`, read once into one array, so one pass over the channels both checks a step's values and sets those near a bound onto it, in place: a step's result is a new array, never the caller's. |
| `VerifiedAnchors` | `engine` | The gamut mapping anchor of each step, verified once and kept per thread. |
| `ColorBytes` | `bridge` | The 8-bit quantization shared by `ColorHex` and `ColorAwt`. |
| `LabDifference` | `metric` | The lightness, chroma and hue differences that CIE94 and CMC weight. |
| `LumaGrayscale` | `grayscale.luma` | Base of the luma methods: weighs an RGB space's encoded channels by its `lumaCoefficients()`. |
| `SimpleGrayscale` | `grayscale.simple` | Base of the methods computed from the three sRGB channels. |
| `AdaptedXyzSpace`, `BradfordAdaptation` | `spaces.xyz` | Base of the adapted XYZ spaces, and the Bradford transform to and from the root. |
| `RgbConversionSpace`, `RgbConversion`, `PrimariesConversion`, `TransferCurveConversion` | `spaces.rgb` | Base of the RGB spaces, and their conversion to the parent: through the primaries matrix (linear variant) or a transfer curve (encoded variant). |
| `DisplayRgb`, `SceneLinearRgbSpace` | `spaces.rgb` | What the display RGB spaces share (range [0, 255], bounded, both conversions), and the base of the scene-linear spaces (ACES 2065-1, ACEScg, DaVinci Wide Gamut). |
| `RgbPrimaryMatrix`, `TransferCurve` | `spaces.rgb` | The RGB-to-XYZ matrix from primaries and white (SMPTE RP 177), and the transfer curves. |
| `RybCube`, `RybPolynomial` | `spaces.rgb` | The RYB cube of Gossett and Chen on the unit scale, its trilinear map to RGB and the inverse `Ryb` uses; and the polynomials in one variable of that inverse, with their real roots. |
| `RgbHueModel`, `HueModelLayout`, `Hexcone` | `spaces.hue` | Base and layouts of the hue models on RGB, and the hexcone geometry. |
| `LuvChromaBoundSpace` | `spaces.hue` | Base of HSLuv and HPLuv: chroma as a percentage of a bound from the sRGB gamut. |
| `CieLightnessConstants` | `spaces.cie` | The exact constants of the L\* function. |
| `SrgbCubeExtent`, `CachedExtent` | `spaces.cie` | The nominal extents of CIE Lab and CIE Luv on a white the library does not register, measured on the sRGB cube, and their cache entry, which holds the parent weakly. |
| `LmsOpponentSpace` | `spaces.perceptual` | Base of the spaces built from cone signals: LMS, a compression, an opponent matrix. |
| `OkGamutGeometry` | `spaces.perceptual` | Ottosson's geometry of the sRGB gamut in Oklab, for Okhsl and Okhsv. |
| `CieCamSpace`, `CamUcsSpace`, `ViewingConditions` | `spaces.cam` | The math shared by CIECAM02 and CAM16, the base of their UCS forms, and their viewing conditions. |

A space outside the `spaces.rgb` package that needs an RGB matrix reads `RgbLike.linearMatrix()`, which is measured from the public conversion with `ColorMath.matrixOf`. Three take BT.709's matrix this way: HSLuv and HPLuv, for the sRGB bound of their chroma; Oklab, for the linear sRGB matrix that gives Okhsl and Okhsv their gamut geometry; and the Relative Luminance grayscale method, for its weights.
