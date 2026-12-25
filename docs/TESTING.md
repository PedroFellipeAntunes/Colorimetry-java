# Testing

There are two kinds of tests:

- Unit tests (JUnit) check values automatically and run with `mvn test`. A failure fails the build.
- Test programs generate images, CSVs and reports that need a person to look at them. Run them one at a time with `mvn exec:java`. Every program outputs to `color_tests/` (gitignored). Their name filters ignore case and every character other than letters and digits, and select each name that contains the text.

## Table of contents

- [Unit tests](#unit-tests)
- [ColorSpaceAtlasTest](#colorspaceatlastest)
- [ColorSpaceTreeTest](#colorspacetreetest)
- [ColorSpaceGamutExport](#colorspacegamutexport)
- [ParentAtlasTest](#parentatlastest)
- [GrayscaleGradientTest](#grayscalegradienttest)
- [GrayscaleAtlasTest](#grayscaleatlastest)
- [LerpGradientTest](#lerpgradienttest)
- [RoundTripTest](#roundtriptest)
- [ConversionBenchmarkTest](#conversionbenchmarktest)
- [ColorOperationBenchmarkTest](#coloroperationbenchmarktest)
- [Reading and comparing benchmark results](#reading-and-comparing-benchmark-results)
- [NaNTest](#nantest)
- [DistanceTest](#distancetest)
- [Utilities](#utilities)

## Unit tests

```shell
mvn test
```

JUnit 5 tests in `src/test/java/colorimetry_test/unit/`. Most of them iterate over the registries, so a newly registered color space or distance metric is tested automatically without writing any test code.

| Class | What it checks |
|-------|----------------|
| `RoundTripTests` | Every registered space: sRGB cube (step 17) converted to the space and back throws no exceptions and does not get a FAIL result. Same measurement and thresholds as [RoundTripTest](#roundtriptest). |
| `HierarchyTests` | Every registered space reaches the `XyzE` root without loops through registered parents, and has a unique display name. The `linear()` and `gamma()` variants of every `RgbLike` space and the hue and radial channels of every cylindrical space are consistent. |
| `MetricTests` | Every registered metric: distance from a vector to itself is 0, distances are never negative, and `d(a, b) = d(b, a)`. |
| `NaNDetectionTests` | A NaN result from finite input throws `ArithmeticException`, with a message that names the failing step and the conversion chain. Non-finite input never gives a finite result in `NONE` and `RESOLVE` mode, from every space to every space, and `ERROR` rejects it. |
| `GamutMappingTests` | Every step into a bounded space maps a color far outside the gamut to the nearest in-gamut color, and keeps the hue, and the lightness when the source has channel roles. An anchor outside the destination's gamut throws `IllegalStateException` on every call. |
| `SaturationSingularityTests` | Black, white and the 254 sRGB grays, from four sources, never give non-finite values in any cylindrical space, and the radial channel is 0 at black and has one value at white. The saturation models (HSB, HSL, HSI, HCB, HCL, HCY, HSP, HSLuv, HPLuv, Okhsl, Okhsv, listed) give saturation 0 at white. |
| `WhitePointTests` | The linear variant of every `RgbLike` space maps white to the parent's `referenceWhite()`, with an exact inverse matrix. White is neutral in CIE Lab in those spaces and in every bounded space built on them. |
| `TransferCurveTests` | Every encoded RGB space: negative and over-range values round-trip exactly and `convertRaw` never returns NaN. |
| `ValidationTests` | In every registered space, `RESOLVE` gives the same result as `ColorSpace.clipToBounds` when the clipped values are in the space's gamut, and a result in the gamut otherwise, and in every cylindrical space it wraps a hue below 0 or above a full turn, also on an unbounded hue channel. `ERROR` rejects every bounded channel out of range, and an alpha out of [0, 1]. |
| `GamutValidationTests` | `ERROR` rejects HCB (127.25, 7.47, 6.08) with a message that names sRGB. In HCB, HCL, HCY, HSI and HSP, on the golden samples and a 21-point grid over the box, every `RESOLVE` result is in the gamut, `ERROR` rejects every value of the box outside it, a value in the gamut comes back unchanged, and `RESOLVE` keeps the hue of a chromatic result; fixed `RESOLVE` results of each space. `isBoxWithinParentGamut` is derived from the layout and the parent, and a test space on top of HCB (`ScaledHcbSpace`) is checked through HCB to sRGB, declared or not. |
| `BoxDeclarationTests` | Every registered space and parent variant whose `isBoxWithinParentGamut()` is true converts every point of an 11-point grid over its box into its parent's gamut. HCB, HCL, HCY, HSI and HSP do not declare it, and the grid finds points of their box outside the gamut. |
| `BoundedPathTests` | Which steps of a path apply their bound: round trips from Display P3 Gamma, BT.2020 Gamma and ACEScg through XYB and ICtCp are exact, and for every ordered pair of registered spaces, converting in one go gives the same bits as converting in two parts split at the ends of the path's bounded start and bounded end. |
| `LumaTests` | `lumaCoefficients()` sums to 1 for every `RgbLike` space, and is the published weights where the standard publishes them, otherwise the Y row of `linearMatrix()`. The luma grayscales and HCY read it, and HSP keeps Finley's weights whatever its parent. |
| `ColorMathTests` | The helpers of `ColorMath` at fixed values, NaN, infinity and -0.0 included: matrix inversion and `matrixOf`, `xyToXyz`, the polar functions, the PQ curve with both values of m2, and `clamp`. |
| `NameWithParentTests` | `ColorSpace.nameWithParent` gives the name alone with the default parent (compared by identity), adds the parent's display name in parentheses with another parent, and throws `IllegalArgumentException` for a null name, parent or default parent. |
| `CieLightnessTests` | `CieLab.lightnessOf` and `CieLab.relativeYOf` give fixed values bit for bit, at zero, both sides of the segment boundary, the white, above the white and non-finite input. The L* channel of CIE Lab is `lightnessOf(Y / Yn)`, and its Y is `relativeYOf(L*) * Yn`. |
| `DefaultParentTests` | Every space built on any RGB space (`acceptedParentType()` is `RgbLike`) defaults to a gamma-encoded parent; the documented defaults are BT.601 Gamma for HCY and sRGB for the others (HSB/HSL hue, CMY, HSL Lightness reference values). |
| `BridgeTests` | Hex parsing accepts only `#RRGGBB` and `#RRGGBBAA`, with or without `#`, and hex and AWT output is valid for any alpha. `toHex` matches the v3.0.1 format under several locales, and NaN or infinity in any channel or the alpha throws in every validation mode. |
| `ParentConversionContractTests` | `toParent` and `fromParent` of every space the golden snapshot covers never change their input, return a new array and keep earlier results, on the midpoint, values outside the range and special values. This is the contract the gamut mapper relies on, and each check fails on a space that breaks its rule. |
| `ParentScaleTests` | HSB, HSL, HSI, HCB, HCL, HCY, HSP, HWB and CMY read their parent's raw values by each parent channel's own range. On a [0, 255], a [0, 1] and a [16, 235] parent, the same colors give the same result and convert back. |
| `ReflectiveAccessTests` | Every public instance method of every registered space and parent variant can be invoked by reflection, as scripting languages and bean tools call it. |
| `ReferenceTests` | Published reference values (Lindbloom, Ottosson, hsluv.org), neutral white and grays, and CIE Lab continuity. |
| `AbstractColorSpaceTests` | `AbstractColorSpace` built from data alone, through a minimal subclass (`SampleLayoutSpace`): metadata, scaling, bounds and the achromatic rule come from the layout. Both constructors validate their arguments, and every public method is final. |
| `ChannelLayoutTests` | `Channel` and `ChannelLayout` as values: what `Channel.of()` derives, what each `with` method changes and rejects, and the role checks of `ChannelLayout.of()`. Inputs are copied, values never change, and equality is by content. |
| `PolarLabSpaceTests` | `PolarLabSpace`, through a minimal subclass (`SamplePolarSpace`): argument checks, the layout built from the parent, and the display name. The `of(LabLike)` factories of CIE LCh, CIE LCHuv, OkLCh and JzCzHz accept any `LabLike` parent, CIE Luv included. |
| `OfNullParentTests` | Every parent factory, found by reflection with no exception list, rejects a null parent with `IllegalArgumentException`. |
| `AchromaticRuleTests` | The achromatic rule of `AbstractColorSpace.fromParent`, derived from the channel roles: an achromatic color gets the radial channel's achromatic end and hue 0, and every other hue is in [0, 360). Radial values a model gives grays stay. |
| `ChannelRoleTests` | The role of every channel of every registered space and factory variant, as each model declares it, with variants keeping their model's roles. The hue and radial queries derive from the roles. |
| `DomainRuleTests` | Every space, given non-finite channels and channels below and above its range, gives a color or NaN in every channel and never throws. The inputs in `src/test/resources/domain/documented-nan.txt` give NaN in every channel, and the list matches the Javadocs that state a domain with no color. |
| `CamDomainTests` | CIECAM02, CAM16 and HCT outside the model's domain: a regression set of inputs whose achromatic response or chroma base is negative gives J = 0 or C = 0 and hue 0, not NaN; NaN input stays NaN. |
| `NominalRangeTests` | Every nominal channel of every registered space and factory variant is the extent of the 8-bit sRGB cube in the space, rounded outward to 4 decimals, and is never bounded. Lab-like spaces declare their chroma and magnitude extents by the same rule. |
| `DerivedInverseTests` | ICtCp and ZCAM, whose inverse matrices are derived from their forward matrices, return to their parent within 1e-12 relative. |
| `OklabWhiteTests` | D65 white and sRGB white map to Oklab (1, 0, 0) within rounding, with CSS Color 4's XYZ to LMS matrix. |
| `HsiHueTests` | HSI hue is Gonzalez and Woods' angle where arccos is well conditioned, and round-trips near a primary axis, where it is taken by atan2. |
| `RybTests` | RYB's corners and the paper's worked example, in both directions, and the inverse on the 8-bit grid with step 15 and on colors that were hard to invert. `isWithinBoundsFromParent` agrees with converting and checking, and (300, -255, -150) gives NaN. |
| `ColorValueStringTests` | `ColorValue.toString` names the space by its display name and ends with the alpha. |
| `RegistryConcurrencyTests` | Registrations from many threads are all kept while other threads read, and one entry registered by many threads at once is added once. |
| `ViewingConditionsTests` (package `colorimetry.spaces.cam`) | CIECAM02 and CAM16 built with D65 and the default viewing conditions give the public instances' results bit for bit. |
| `CamReferenceTests` (package `colorimetry.spaces.cam`) | Worked examples of CIECAM02, CAM16 and ZCAM in both directions (colour-science doctests, under their viewing conditions). |
| `HctReferenceTests` (package `colorimetry.spaces.cam`) | HCT against the tests of material-color-utilities, which defines it. |
| `TransferCurveContinuityTests` (package `colorimetry.spaces.rgb`) | The BT.709 OETF constants of BT.2020-2 make the linear and power segments meet in value and slope. |
| `GoldenConversionTests` | Every registered space, and every variant on a non-default registered parent, gives the same bits as the snapshot in `src/test/resources/golden/` on fixed samples, or as a later release's entry. The check covers conversions, the space's own steps, scaling, `formatRaw` and the public metadata, and compares exceptions by class and message. |

Unit test classes end in `Tests`. Test programs end in `Test` and are not run by `mvn test`.

The golden snapshot holds one SHA-256 per operation, source and target, over the bits of every result (NaN in canonical form, so 0.0 and -0.0 differ), or over the metadata text. A change that is meant to keep every result identical must leave it passing. A newly registered space, or a change that is meant to alter results, needs new entries in the newest release's file (below). The v3.0.1 snapshot was written from v3.0.1 with:

```shell
mvn test-compile
mvn exec:java -Dexec.mainClass=colorimetry_test.utils.GoldenConversionSnapshot -Dexec.args="write src/test/resources/golden/conversions-3.0.1.txt"
```

The v3.0.1 snapshot, `conversions-3.0.1.txt`, is never rewritten. Each later release has its own entries file (`entries-3.1.0.txt`, `entries-3.2.0.txt`), applied in that order, each relative to the state before it (the snapshot and the earlier releases), in two sections:

- `CHANGED`: a line whose key is in that state with another hash, with a one-line reason after the hash (in 3.1.0 only the metadata of CIE LCHuv: accepted parent type LabLike, needed by `CieLchuv.of`).
- `ADDED`: a line whose key is not in that state, such as the variants built by the `of(LabLike)` factories in 3.1.0, with an optional reason after the hash (a key renamed with the space keeps the reason of its old key).
- `REMOVED`: a key of that state the code no longer produces, with a one-line reason, such as `fromParent` and `toParent` of a space whose parent changes, or every key of a space whose display name changes.

The test starts from the v3.0.1 hashes and applies each release's `CHANGED`, `ADDED` and `REMOVED` lines in order; a generated key missing from the result fails. Per release, no `ADDED` key may be in the state before it, every `CHANGED` key must be in that state with a different hash, and every `REMOVED` key must be in that state.

`ADDED` lines are generated by the code of their release and lock its behavior against regressions; they do not prove that behavior correct by themselves.

To regenerate the entries of the newest release, add the key and a reason for every intended change to its `CHANGED` (any hash) and for every key that goes away to its `REMOVED` first, then run:

```shell
mvn test-compile
mvn exec:java -Dexec.mainClass=colorimetry_test.utils.GoldenConversionSnapshot -Dexec.args="entries src/test/resources/golden/entries-3.2.0.txt"
```

The command writes `CHANGED` with the new hashes and `ADDED` from the code, and stops if a line differs from the state before the release without a reason.

When the test fails, it names every line that differs. To see the values of one line, run the same command with `-Dexec.args="dump OPERATION SOURCE TARGET"` (names with spaces in single quotes, as in `dump convert 'CIE XYZ D65' HSB`; target `-` for `samples`, `metadata`, `normalize`, `denormalize`, `denormalizeOfNormalize` and `formatRaw`) on both versions and compare the output.

## ColorSpaceAtlasTest

Generates a 4096x4096 atlas PNG for each registered color space. The atlas is a 16x16 grid of 256x256 tiles. One channel varies across the grid (tile 0 = 0.0, tile 255 = 1.0), another varies across X within each tile, and the remaining channel varies across Y. All values are generated via `ofNormalized` (0-1 range) in the target space and converted to sRGB for display.

It writes `color_tests/color_spaces/atlas_{spaceName}.png`.

Arguments, in order:

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | spaceName | `""` (all) | Filter by space display name. Empty runs all registered spaces. |
| 1 | gridChannel | `0` | Which channel (0, 1, or 2) varies across the tile grid. |

Examples:

```shell
# All spaces, channel 0 across grid
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceAtlasTest

# Only HSB, channel 1 across grid
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceAtlasTest -Dexec.args="HSB 1"
```

## ColorSpaceTreeTest

Prints the full parent hierarchy tree of all registered color spaces to the console. Each space shows metadata flags: `bounded`, `cylindrical`. Also prints totals at the end.

It prints to the console and writes no files.

It takes no arguments.

```shell
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceTreeTest
```

Example output:

```
Color Space Tree

CIE XYZ E
├── CIE XYZ D65
│   ├── xyY
│   ├── BT.709 Linear  [bounded]
│   │   ├── sRGB  [bounded]
│   │   │   ├── CMY  [bounded]
...
Total: 63 spaces (+1 root)
  Bounded: 31 | Cylindrical: 21
```

## ColorSpaceGamutExport

Iterates the sRGB cube, converts each sample from sRGB to a target color space, and writes a CSV with the normalized coordinates. This is the opposite direction of `ColorSpaceAtlasTest` (which goes from the target space to sRGB). The CSV has a metadata header line and columns `x;y;z;r;g;b` where x/y/z are the normalized [0,1] target space coordinates and r/g/b are the original sRGB values.

This test is used to verify that `normalize`/`denormalize` and `componentMin`/`componentMax` are correct. If any x/y/z value falls outside [0, 1], the bounds or normalization of that space are wrong.

It writes `color_tests/gamut_export/gamut_{spaceName}.csv`.

Arguments, in order:

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | spaceName | `""` (all) | Filter by space display name. Empty runs all registered spaces. |
| 1 | step | `1` | Sampling step for the RGB cube. `1` samples every value (256^3 = 16M samples), `4` samples every 4th value (64^3 = 262K samples). Higher values run faster but produce coarser data. |
| 2 | volume | `true` | Sampling mode. `true` processes the entire sRGB cube (all interior + surface points). `false` processes only the 6 faces of the cube (surface only). |

The `volume` argument controls how much of the sRGB cube is sampled:
- `true` (volume): samples every point inside and on the surface of the cube. Slower, but captures the complete internal structure of the gamut. Useful for spaces with non-linear internal mappings (CAM models, perceptual spaces) where the interior shape matters.
- `false` (surface): samples only the 6 boundary faces of the cube, skipping any point where all three RGB channels are strictly between 0 and 255. Much faster and produces smaller CSVs. Sufficient for most spaces, since gamut boundary issues show up on the surface.

Examples:

```shell
# All spaces, step 1, full volume
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceGamutExport

# Only Oklab, step 4, full volume
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceGamutExport -Dexec.args="Oklab 4 true"

# Only CAM16, step 2, surface only
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceGamutExport -Dexec.args="CAM16 2 false"
```

The exported CSVs can be visualized as 3D point clouds using the `main.py` script in the `python/` directory. It reads the CSV metadata header to determine axis labels and renders the gamut shape interactively.

## ParentAtlasTest

Generates atlas PNGs for a color space with every valid parent. Uses `acceptedParentType()` to discover which parents from the registry are compatible, then calls the space's `of(parent)` factory via reflection to create each variant. Each variant gets its own atlas in the same format as `ColorSpaceAtlasTest`.

Only useful for spaces that have a configurable parent (e.g. HSB, HSL, HCY, CIE Lab).

It writes `color_tests/parent_atlas/atlas_{SpaceName}_{ParentName}.png`.

Arguments, in order:

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | spaceName | `"HCY"` | Which space to test. Must have `acceptedParentType() != null`. |
| 1 | gridChannel | `0` | Which channel varies across the tile grid. |

Examples:

```shell
# HCY with all valid parents, channel 0
mvn exec:java -Dexec.mainClass=colorimetry_test.ParentAtlasTest

# HSB with all valid parents, channel 1
mvn exec:java -Dexec.mainClass=colorimetry_test.ParentAtlasTest -Dexec.args="HSB 1"
```

## GrayscaleGradientTest

Generates a reference color gradient from a color space, then applies each registered grayscale method and saves a separate image for each. The gradient varies one channel across X while the second varies across Y and the third stays at its maximum.

It writes `color_tests/grayscale/gradient/reference_{spaceName}.png` and `color_tests/grayscale/gradient/gray_{methodName}.png`.

Arguments, in order:

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | spaceName | `"HSL"` | Color space for the reference gradient. |
| 1 | gradientChannel | `0` | Which channel varies across X. |
| 2 | methodName | `""` (all) | Filter by grayscale method display name. Empty runs all methods. |

Examples:

```shell
# HSL gradient, channel 0, all methods
mvn exec:java -Dexec.mainClass=colorimetry_test.GrayscaleGradientTest

# HSB gradient, channel 0, only BT.709
mvn exec:java -Dexec.mainClass=colorimetry_test.GrayscaleGradientTest -Dexec.args="HSB 0 BT.709"
```

## GrayscaleAtlasTest

Applies all registered grayscale methods to each atlas PNG previously generated by `ColorSpaceAtlasTest`. For each atlas, creates a folder with one grayscale image per method. Requires `ColorSpaceAtlasTest` to have been run first.

It writes `color_tests/grayscale/{atlas_name}/gray_{methodName}.png`.

Arguments, in order:

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | atlasName | `""` (all) | Filter by atlas filename. Empty processes all atlases found. |
| 1 | methodName | `""` (all) | Filter by grayscale method display name. Empty runs all methods. |

Examples:

```shell
# All atlases, all methods
mvn exec:java -Dexec.mainClass=colorimetry_test.GrayscaleAtlasTest

# Only sRGB atlas, only BT.709 method
mvn exec:java -Dexec.mainClass=colorimetry_test.GrayscaleAtlasTest -Dexec.args='"sRGB" "BT.709"'
```

This test can be slow and memory-intensive when processing all atlases with all methods. Filter by atlas and method name when possible.

## LerpGradientTest

Generates a gradient PNG for each color space by interpolating between two colors (default red to blue). Useful for comparing how different spaces handle interpolation (hue paths, lightness curves).

It writes `color_tests/lerp/lerp_{spaceName}.png`.

Arguments, in order:

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | color1 | `#FF0000` | First color, as hex. |
| 1 | color2 | `#0000FF` | Second color, as hex. |
| 2 | spaceName | `""` (all) | Filter by space display name. |
| 3 | steps | `512` | Interpolation steps, the image width in pixels. |

## RoundTripTest

Samples the source space cube, converts each sample to the target space and back, then measures per-channel error in 0-255 scale. Detects gamut clipping by checking `convertRaw` + `isWithinBounds` at every space in the target's ancestor chain.

It prints to the console and writes no files.

Categories:

| Tag | Meaning |
|-----|---------|
| PASS | Max error below 2, no exceptions |
| CLIP | All errors explained by gamut clipping |
| WARN | Max error between 2 and 4, unexplained |
| FAIL | Max error above 4 or exceptions occurred |

Arguments, in order:

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | source | `"sRGB"` | Source space name |
| 1 | target | `""` (all) | Target space filter. Non-empty enables detailed mode. |
| 2 | step | `17` | RGB sampling step (17 = 4096 samples) |

Examples:

```shell
# sRGB to all, step 17
mvn exec:java -Dexec.mainClass=colorimetry_test.RoundTripTest

# BT.2020 Linear to sRGB, detailed
mvn exec:java -Dexec.mainClass=colorimetry_test.RoundTripTest -Dexec.args='"BT.2020 Linear" "sRGB"'
```

## ConversionBenchmarkTest

Times common conversions: ns/op and B/op for each case, over the 1024 fixed sample colors of `BenchmarkSamples`.

| Case | What it measures |
|------|------------------|
| diameter round trip | `convert` there and back between the two most distant spaces in the tree (the name shows the pair and the number of steps) |
| CMYK <-> ROMM RGB Gamma round trip | `convert` there and back between a fixed pair |
| convertRaw sRGB -> Oklab | `convertRaw`, without gamut handling |
| OkLch -> sRGB, out of gamut | gamut mapping by bisection |
| Display P3 -> sRGB, slightly out | transfer curves and the clip (every sample within the 1% clip threshold) |
| BT.2020 green -> sRGB, strongly out | gamut mapping far from the boundary |
| same pair repeated, alternating pairs | the chain cache hit on every call, and missed on every call |
| fromHex (ColorHex.parse), toHex | the hex bridge |
| sRGB -> X, X -> sRGB | `to()` both ways for every registered space other than sRGB, in registry order, so a newly registered space gets its two cases without writing any benchmark code |
| ColorValue.of HSB, HSLuv, OkLCh, RESOLVE, hue below 0 | `RESOLVE` validation that wraps the hue; the mode is set and restored around each call |

Before the cases it prints, for the three gamut mapping cases, how many samples fall outside sRGB and the largest overshoot.

It prints to the console and writes no files.

Arguments, in order:

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | iterations | `1000000` | Timed iterations per repetition |
| 1 | filter | `""` (all) | Runs the cases whose name contains this text (case ignored). `=` followed by a full name runs only that case. |
| 2 | repetitions | `5` | Timed repetitions per case, after the warmup |

A run whose filter matches no case exits with code 1. `--list` as the only argument prints the case names, one per line. `--per-case [iterations] [repetitions] [filter...]` runs every case in its own JVM (see [One JVM per case](#one-jvm-per-case)); each filter after the repetitions adds the cases it matches, with the same rule as above, the selected cases are listed before the run, and a filter that matches no case exits with code 1 before anything is measured.

Examples:

```shell
# Every case, defaults
mvn -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest

# Cases with "hsluv" in the name, 500000 iterations
mvn -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='500000 hsluv'

# Only the case named "sRGB -> Oklab", 10 repetitions
mvn -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='1000000 "=sRGB -> Oklab" 10'

# Every case in its own JVM, 1000000 iterations, 5 repetitions
mvn -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='--per-case 1000000 5'

# Only the cases with "CAM16" in the name and the case named "toHex", each in its own JVM
mvn -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='--per-case 1000000 5 CAM16 =toHex'
```

## ColorOperationBenchmarkTest

Times color operations on the same sample colors: grayscale (BT.709 Luma, Oklab Lightness and CIE Lightness, from sRGB colors), distance between Oklab colors (Euclidean, Correlation), and the midpoint of two colors (lerp in Oklab, and in OkLch along the shortest hue arc).

It prints to the console and writes no files.

It takes the same arguments as [ConversionBenchmarkTest](#conversionbenchmarktest), including `--list` and `--per-case`.

## Reading and comparing benchmark results

Each case runs a warmup (a tenth of the iterations, at least 20000), then the timed loop as many times as the repetitions. Each line shows:

- `ns/op`: the median over the repetitions, with the minimum and maximum. A wide spread between them means the run was noisy; repeat it before drawing conclusions.
- `B/op`: bytes the thread allocated per operation in the median repetition, read from `com.sun.management.ThreadMXBean`. It can be lower than the arrays the code creates, down to 0, when the JIT proves an array never leaves the compiled code and removes the allocation (escape analysis). On a JVM without that counter the line says "not measured".

The values returned by the cases are summed into an accumulator printed at the end, so the JIT cannot discard the work.

### One JVM per case

When every case runs in the same JVM, the call site that invokes the case body sees a different lambda for each case. The JIT then compiles that site for several targets, and later cases can run slower because of their position in the list, not their code. To compare versions, run each case in its own JVM with `--per-case`. The program (`BenchmarkLauncher`) starts one child JVM per case with the running JVM's `java` executable (`java.exe` on Windows) and a classpath made of the locations the program and the library were loaded from, joined with the platform's path separator, so it needs no shell and works under `mvn exec:java`. It prints the result line of each case; a case that prints none is reported as `FAILED <case> (exit N)` and the run goes on, with the number of failed cases at the end.

```shell
mvn -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='--per-case 1000000 5'
mvn -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ColorOperationBenchmarkTest -Dexec.args='--per-case 1000000 5'
```

### Comparing with another version

The benchmarks use only API that exists in v3.0.0, so the same files run against the tag in a worktree. Copy the benchmark files into it: `ConversionBenchmarkTest.java` and `ColorOperationBenchmarkTest.java` into `src/test/java/colorimetry_test/`, and `BenchmarkRunner.java`, `BenchmarkSamples.java`, `BenchmarkLauncher.java` and `BenchmarkCaseResult.java` into `src/test/java/colorimetry_test/utils/`. Run both versions on the same machine, one after the other; numbers from different machines are not comparable.

```shell
git worktree add ../colorimetry-v3.0.0 v3.0.0
cp src/test/java/colorimetry_test/ConversionBenchmarkTest.java src/test/java/colorimetry_test/ColorOperationBenchmarkTest.java ../colorimetry-v3.0.0/src/test/java/colorimetry_test/
cp src/test/java/colorimetry_test/utils/BenchmarkRunner.java src/test/java/colorimetry_test/utils/BenchmarkSamples.java src/test/java/colorimetry_test/utils/BenchmarkLauncher.java src/test/java/colorimetry_test/utils/BenchmarkCaseResult.java ../colorimetry-v3.0.0/src/test/java/colorimetry_test/utils/
cd ../colorimetry-v3.0.0
mvn -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='--per-case 1000000 5'
mvn -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ColorOperationBenchmarkTest -Dexec.args='--per-case 1000000 5'
cd -
git worktree remove --force ../colorimetry-v3.0.0
```

Two cases depend on the version's hierarchy:

- The diameter round trip measures whichever pair is farthest apart in that version, so it can compare different pairs. Between 3.0.0 and 3.0.1 the pair changed (RYB <-> ROMM RGB Gamma, 7 steps, against CMYK <-> ROMM RGB Gamma, 8 steps; ROMM RGB was named ProPhoto RGB before 3.2.0).
- The CMYK <-> ROMM RGB Gamma round trip has the same endpoints in both versions, but the path between them changed: CMY is parented to sRGB (named BT.709 Gamma before 3.2.0) since 3.0.1, to BT.709 Linear before. It compares the same operation from the user's point of view, not the same path.

## NaNTest

Forces a NaN through the conversion pipeline via `BrokenSpace` (a fake unbounded color space) and prints the resulting exception message, including the step that produced the NaN and the full conversion chain. Diagnostic test. `NaNDetectionTests` checks the same behavior automatically.

It prints to the console and writes no files.

It takes no arguments.

## DistanceTest

Prints the distance between two colors in every registered space with every registered distance metric: one row per space, one column per metric. Both colors are converted to the space before the distance is computed.

It prints to the console and writes no files.

Arguments, in order:

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | color1 | `#FF0000` | First color, as hex. |
| 1 | color2 | `#0000FF` | Second color, as hex. |
| 2 | spaceName | `""` (all) | Filter by space display name. |
| 3 | metricName | `""` (all) | Filter by metric name. |

## Utilities

### CubeSampler

Encapsulates RGB cube sampling for `ColorSpaceGamutExport` and `RoundTripTest`. Converts flat indices to RGB values or normalized [0,1] values.

### TreeUtil

Tree building and graph algorithms for `ColorSpaceTreeTest` and `ConversionBenchmarkTest`. Provides `buildTree()` (directed), `buildAdjacency()` (undirected), `findDiameter()`, and `bfsDistance()`.

### ColorTestUtil

Name matching (relevance-sorted `filterSpaces`, `filterMethods`, `filterMetrics`), single-space resolution (`resolveSpace`), safe pixel conversion (`toPixel`, `toGrayscalePixel`), value checks (`allFinite`), and reporting (`printResult`).

### BatchRunner

Parallel task execution with memory-aware batching. Computes batch size from available heap.

### ErrorLog

Thread-safe error accumulator with deduplication and capped output.

### RoundTrip

Round-trip measurement shared by `RoundTripTest` and `RoundTripTests`. `run()` returns a `RoundTripResult` with max/mean error, clip and exception counts, whose `tag()` categorizes it as a `RoundTripTag`: PASS, CLIP, WARN or FAIL. Holds the thresholds, so both use the same criteria.

### BoxGrid

Points of a space's channel box: a regular grid over every channel's range, corners and edges included. `GamutValidationTests` and `BoxDeclarationTests` sample boxes with it.

### TestSpaces

The color spaces of the parameterized unit tests, each named by its display name: the registered spaces or the golden snapshot spaces (registered spaces and parent variants), filtered by type or by public metadata (cylindrical, has a parent, linear or encoded RGB, built on any RGB space), or given space instances where no public metadata expresses the selection. No space is selected by name.

### BenchmarkRunner

Warmup, timed repetitions, median/minimum/maximum ns/op, B/op and the case name filter, shared by the two benchmarks. See [Reading and comparing benchmark results](#reading-and-comparing-benchmark-results).

### BenchmarkSamples

The 1024 fixed sRGB sample colors the benchmarks cycle through, and the same colors converted to another space.

### BrokenSpace

Unregistered fake color space whose `fromParent()` always produces NaN. Used by `NaNTest` and `NaNDetectionTests`.

### OffsetSpace

Unregistered fake bounded color space whose values are XYZ D65 shifted by 10, so the gamut mapping anchor (the midpoint of XYZ D65) lies outside its gamut. Used by `GamutMappingTests`.

### ParentConversionContract

The checks of `ParentConversionContractTests` on one space: the inputs of each direction and one message per breach, starting with the name of the check.

### ContractBreakingSpace

Unregistered fake color space whose `toParent` and `fromParent` copy the values but break one rule of their contract, chosen by `ContractViolation`: they write into the input, return it, write every result into one array, or keep the last input and return the last result again for the same array. Used by `ParentConversionContractTests`.

### RescaledRgb

Unregistered RGB spaces: BT.709 Linear with its [0, 255] range mapped onto [0, 1] (unbounded) and onto [16, 235] (bounded, the 8-bit video range), standing in for user-defined RGB spaces with other ranges. Used by `ParentScaleTests`.
