# Testing

There are two kinds of tests:

- Unit tests (JUnit) check values automatically and run with `./mvnw test`. A failure fails the build.
- Test programs generate images, CSVs and reports that need a person to look at them. Compile them with `./mvnw test-compile`, then run them one at a time with `./mvnw exec:java`, which uses the test classpath. Every program outputs to `color_tests/` (gitignored). Their name filters ignore case and every character other than letters and digits, and select each name that contains the text.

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
- [MappingModeBenchmarkTest](#mappingmodebenchmarktest)
- [Reading and comparing benchmark results](#reading-and-comparing-benchmark-results)
- [NaNTest](#nantest)
- [DistanceTest](#distancetest)
- [Utilities](#utilities)

## Unit tests

```shell
./mvnw test
```

JUnit 5 tests in `src/test/java/colorimetry_test/unit/`. Most of them iterate over the registries, so a newly registered color space or distance metric is tested automatically without writing any test code. Each class's Javadoc describes what it checks in detail.

| Class | What it checks |
|-------|----------------|
| `RoundTripTests` | Every registered space converts the sRGB cube there and back without a FAIL result. |
| `HierarchyTests` | The tree of spaces, the RGB variants and the hue and radial channels are consistent. |
| `MetricTests` | Every registered metric is zero from a vector to itself and never negative. A metric that declares itself symmetric gives the same distance both ways; one that does not has a pair whose two orders differ. |
| `ColorDifferenceTests` | CIEDE2000 reproduces the 34 pairs of Sharma, Wu and Dalal (2005) to 4 decimals; CIE94, CMC(2:1), CIEDE2000, HyAB and ΔEITP reproduce colour-science's doctest values; ΔEz separates chroma from hue, and ΔEOK is the Euclidean distance in Oklab. Each color-difference metric extends `AbstractDistanceMetric` and converts both colors, from different spaces, into its native space with the raw conversion: two ACEScg colors above white keep their true CIE Lab and Oklab values. The interface's default `distance` compares colors of one space and rejects two spaces. |
| `NaNDetectionTests` | NaN from finite input throws with the failing step; non-finite input never gives a finite result. |
| `GamutMappingTests` | Every step into a bounded space maps far-out colors to the nearest in-gamut color at the same hue, and maps an overshoot of at most 1% at the input's hue instead of clipping it (`smallOvershootKeepsTheInputHue`, and HSP (306, 10, 95) in `smallOvershootOfHspIsMappedAtItsHue`). |
| `SaturationSingularityTests` | Black, white and grays give finite values in every cylindrical space, and radial 0 at white where the channel is declared 0 on the achromatic axis. |
| `WhitePointTests` | RGB white maps to the parent's white with exact inverse matrices, and white is neutral in CIE Lab and Oklab. |
| `TransferCurveTests` | Every encoded RGB curve round-trips values outside [0, 1]. |
| `ValidationTests` | `RESOLVE` clips into the gamut and wraps the hue, and `ERROR` rejects channels out of range. |
| `GamutValidationTests` | Validation of HCB, HCL, HSI and HSP follows their gamut, not only their box: on the golden samples and a 21-point grid, `ERROR` rejects every value of the box outside the gamut, `RESOLVE` brings it into the gamut at its hue, and a value in the gamut is kept. `isBoxWithinParentGamut` is derived from the parent, so a space on top of HCB is checked as HCB is. |
| `BoxDeclarationTests` | Every space and parent variant that declares its box within its parent's gamut converts an 11-point grid over its box, corners and edges included, into that gamut. The same grid finds points outside the gamut for HCB, HCL, HSI and HSP, which do not declare it. |
| `HarmonyTests` | Every registered harmony, from the golden OkLCh samples: the members in the native space match the hue offsets and lightness mixes exactly, their count is right, and the first is the input. `ColorValue.harmony` returns an unmodifiable list in the color's space with its alpha and mode. With `HuePreserving`, from the golden samples of every fully bounded registered space, each member after the first is finite and inside that space's gamut, and a member of OkLCh chroma above 1% of the range whose lightness has its gray inside the gamut keeps its OkLCh hue within 1e-4 degrees and its lightness within 1e-11. A test harmony in HSB finds its channels by role; Oklab (no hue) and HWB (no lightness or value) are rejected as native spaces, and so are bad members. Non-finite input gives NaN members, and no input array is written. |
| `ConvertIfInGamutTests` | `ColorConverter.convertIfInGamut`, from the golden samples of every registered space into every registered space, against a walk written in the test from the documented rules (the two-sided checked rule, the snap in fully bounded spaces, the clip in partially bounded ones): null exactly where that walk maps or clips, otherwise its result and the result of `convert`, bit for bit. Non-finite input gives NaN, not null. No input array is written. |
| `MappingModeTests` | The stepwise mode is `ColorConverter.convert`. The hue-preserving mode, from the golden samples of every registered space and an OkLCh grid into every registered space: no input array is written, finite input with a finite stepwise result gives a finite result inside the target's gamut, a color that `convertIfInGamut` converts (on a path that only goes down from the source, inside the target's gamut as well) converts bit for bit as stepwise, and in a fully bounded target a mapped color keeps its OkLCh hue within 1e-4 degrees and its lightness within 1e-11. A lightness beyond sRGB's white or black moves to it. |
| `SharedPrimaryTests` | For every pair of registered RGB spaces that share a primary, the primaries and secondaries made only of shared primaries that lie inside the other space (236 colors) round-trip within `GAMUT_TOLERANCE`, and XYB black reaches EBU Tech. 3213 Gamma as (0, 0, 0): float noise near a bound is set onto it. |
| `BoundedPathTests` | Only the steps on a path's bounded start or bounded end apply their bound, for every ordered pair of registered spaces. Round trips through XYB and ICtCp from Display P3 Gamma, BT.2020 Gamma and ACEScg are exact. |
| `LumaTests` | `lumaCoefficients()` sums to 1 and is the published or derived weights. |
| `ColorMathTests` | The `ColorMath` helpers give fixed values, special values included. |
| `DisplayNameTests` | `ColorSpace.nameWithParent` gives the name alone on the default parent and the parent in parentheses on another, and rejects null arguments; `ColorValue.toString` names the space by its display name and ends with the alpha. |
| `CieLightnessTests` | `CieLab.lightnessOf` and `relativeYOf` give fixed values bit for bit. |
| `DefaultParentTests` | Every space built on an RGB space defaults to the documented gamma-encoded parent. |
| `BridgeTests` | Hex and AWT input and output are valid, and non-finite values throw. `ColorHex.parse` accepts 3, 4, 6 and 8 hex digits, in either case, with or without `#`, with surrounding whitespace; the 3- and 4-digit shorthands double each digit, the alpha digit included; anything else returns null. |
| `ColorValueEqualityTests` | `ColorValue.equals` and `hashCode`: equal for the same space instance, stored values and alpha, unequal when the space, any value or the alpha differs; the validation mode does not take part; the stored values are compared, not the rounded ones `get()` returns; NaN equals NaN and 0.0 differs from -0.0; a color works as a `HashSet` element and a `HashMap` key. |
| `LerpFactorTests` | The factor t of `lerp` follows the first color's mode: inside [0, 1] every mode gives the same values and alpha; `NONE` extrapolates outside it, alpha included, and gives NaN for a t that is not finite; `RESOLVE` clamps t and rejects a t that is not finite; `ERROR` throws for both, naming t. |
| `ParentConversionContractTests` | `toParent` and `fromParent` never change their input and return new arrays. |
| `ParentScaleTests` | The RGB-derived models read their parent by each parent channel's own range. |
| `ReflectiveAccessTests` | Every public method of every space can be invoked by reflection. |
| `ReferenceTests` | Published reference values match. |
| `AbstractColorSpaceTests` | `AbstractColorSpace` built from data alone gets its behavior from the layout. |
| `ChannelLayoutTests` | `Channel` and `ChannelLayout` behave as immutable values with checked roles. |
| `PolarLabSpaceTests` | `PolarLabSpace` and the `of(LabLike)` factories accept any Lab-like parent. |
| `OfNullParentTests` | Every parent factory rejects a null parent. |
| `AchromaticRuleTests` | Achromatic colors get the radial channel's achromatic end and hue 0, and a model without the zero declaration keeps its chroma at white. |
| `ChannelRoleTests` | Channel roles follow their rules, variants keep them, and the hue and radial queries derive from them; the golden snapshot locks each model's roles. |
| `DomainRuleTests` | Inputs outside a space's domain give a color or NaN and never throw. |
| `CamDomainTests` | CIECAM02, CAM16 and HCT give defined values, not NaN, outside the model's domain. |
| `NominalRangeTests` | Every nominal range is the rounded extent of the 8-bit sRGB cube, including CIE Lab and CIE Luv on a white the library does not register. The two tests over the registered spaces are [slow](#slow-tests). |
| `DerivedInverseTests` | ICtCp and ZCAM return to their parent through their derived inverse matrices. |
| `HsiHueTests` | HSI hue follows Gonzalez and Woods and round-trips near the primary axes. |
| `RybTests` | RYB matches the paper's corners and example and inverts on the 8-bit grid. |
| `RegistryConcurrencyTests` | Registrations from many threads are all kept, each once. |
| `ViewingConditionsTests` (package `colorimetry.spaces.cam`) | CIECAM02 and CAM16 built with the default conditions match the public instances. |
| `CamReferenceTests` (package `colorimetry.spaces.cam`) | CIECAM02, CAM16 and ZCAM match published worked examples. |
| `HctReferenceTests` (package `colorimetry.spaces.cam`) | HCT matches the tests of material-color-utilities. |
| `TransferCurveContinuityTests` (package `colorimetry.spaces.rgb`) | The BT.709 curve's segments meet in value and slope. |
| `GoldenConversionTests` | Every snapshot space gives the bits of the golden snapshot and its later entries, conversions, metadata and channel roles included. |
| `CodeStyleTests` | In `src/main` and `src/test`: no braced body shares the line of its declaration or condition, except an empty body (array initializers may stay on one line); no line aligns columns with two or more spaces, outside the leading indentation and literals; no comment uses `--` between spaces or a `TERM - description` entry as a connector, text in double quotes left out. Each rule is also run on planted cases. Reads the sources as text through `JavaSource` and names each file and line. |
| `PackageCycleTests` | The packages of `src/main` have no dependency cycle, read from imports, static imports and qualified names in the code; comments and Javadoc links do not count. Names the file and line of each dependency that closes a cycle. |
| `PublicApiTests` | The public API equals the baseline in `src/test/resources/api/public-api.txt` (below): no public type and no public or protected member is added, removed or changed. Names the baseline line of each removed or changed element and the source line of each new one. |

Unit test classes end in `Tests`. Test programs have no JUnit tests, so `./mvnw test` does not run them; their names end in `Test`, except `ColorSpaceGamutExport`.

### Slow tests

Tests tagged `slow` are left out of `./mvnw test`. There are two, both in `NominalRangeTests`:

- `nominalRangesAreTheRoundedSrgbExtent` converts all 16,777,216 colors of the 8-bit sRGB cube into every registered space and factory variant with a nominal range, about 60 s.
- `labLikeExtentsAreTheRoundedSrgbExtent` does the same for the chroma and magnitude extents of the 10 Lab-like spaces with nominal opponent channels, about 12 s.

They are excluded by default because the golden snapshot already locks the ranges of every registered space bit for bit, so between changes to ranges or spaces they repeat what `GoldenConversionTests` checks; they are what shows that a new or changed range is the rounded extent of the cube. `userSuppliedWhiteIsMeasuredWhenBuilt`, the range measured for a white the library does not register, is not tagged and runs by default.

Run every test, the slow ones included, by setting the excluded tags to nothing:

```shell
./mvnw test -DexcludedTestGroups=
```

Run them after adding a color space or changing a range, and before every release tag.

The golden snapshot holds one SHA-256 per operation, source and target, over the bits of every result (NaN in canonical form, so 0.0 and -0.0 differ), or over the metadata text. A change that is meant to keep every result identical must leave it passing. A newly registered space, or a change that is meant to alter results, needs new entries in the newest release's file (below). The v3.0.1 snapshot was written from v3.0.1 with:

```shell
./mvnw test-compile
./mvnw exec:java -Dexec.mainClass=colorimetry_test.utils.GoldenConversionSnapshot -Dexec.args="write src/test/resources/golden/conversions-3.0.1.txt"
```

The v3.0.1 snapshot, `conversions-3.0.1.txt`, is never rewritten. Each later release that changes results has its own entries file (`entries-3.1.0.txt` to `entries-3.6.1.txt`; 3.6.0 changed none), listed in `GoldenConversionSnapshot.ENTRY_RELEASES` and applied in that order, each relative to the state before it (the snapshot and the earlier releases), in three sections:

- `CHANGED`: a line whose key is in that state with another hash, with a one-line reason after the hash (in 3.1.0 only the metadata of CIE LCHuv: accepted parent type LabLike, needed by `CieLchuv.of`).
- `ADDED`: a line whose key is not in that state, such as the variants built by the `of(LabLike)` factories in 3.1.0, with an optional reason after the hash (a key renamed with the space keeps the reason of its old key).
- `REMOVED`: a key of that state the code no longer produces, with a one-line reason, such as `fromParent` and `toParent` of a space whose parent changes, or every key of a space whose display name changes.

The test starts from the v3.0.1 hashes and applies each release's `CHANGED`, `ADDED` and `REMOVED` lines in order; a generated key missing from the result fails. Per release, no `ADDED` key may be in the state before it, every `CHANGED` key must be in that state with a different hash, and every `REMOVED` key must be in that state.

`ADDED` lines are generated by the code of their release and lock its behavior against regressions; they do not prove that behavior correct by themselves.

A change goes into the entries file of the release it will ship in. That is the last of `ENTRY_RELEASES` while its release is being prepared; after a release, the first change of results starts the file of the next version and adds the version to `ENTRY_RELEASES`. To regenerate a release's entries, add the key and a reason for every intended change to its `CHANGED` (any hash) and for every key that goes away to its `REMOVED` first, then run the command with that file. For the newest file, 3.6.1's:

```shell
./mvnw test-compile
./mvnw exec:java -Dexec.mainClass=colorimetry_test.utils.GoldenConversionSnapshot -Dexec.args="entries src/test/resources/golden/entries-3.6.1.txt"
```

The command writes `CHANGED` with the new hashes and `ADDED` from the code, and stops if a line differs from the state before the release without a reason.

When the test fails, it names every line that differs. To see the values of one line, run the same command with `-Dexec.args="dump OPERATION SOURCE TARGET"` (names with spaces in single quotes, as in `dump convert 'CIE XYZ D65' HSB`; target `-` for `samples`, `metadata`, `channelRoles`, `normalize`, `denormalize`, `denormalizeOfNormalize` and `formatRaw`) on both versions and compare the output.

The public API baseline, `src/test/resources/api/public-api.txt`, has one line per public type, with its supertypes, then one line per public or protected constructor, method and field the type declares, indented by two spaces and sorted. Each line is the element's reflective generic string. A change to the API is made on purpose: the commit that makes it regenerates the baseline, as golden entries are, and each release regenerates it with its version in the header. The version is the release the change ships in, the one `pom.xml` will carry; for the newest release, 3.6.0:

```shell
./mvnw test-compile
./mvnw exec:java -Dexec.mainClass=colorimetry_test.utils.PublicApi -Dexec.args="src/test/resources/api/public-api.txt 3.6.0"
```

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
./mvnw exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceAtlasTest

# Only HSB, channel 1 across grid
./mvnw exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceAtlasTest -Dexec.args="HSB 1"
```

## ColorSpaceTreeTest

Prints the full parent hierarchy tree of all registered color spaces to the console. Each space shows metadata flags: `bounded`, `cylindrical`. Also prints totals at the end.

It prints to the console and writes no files.

It takes no arguments.

```shell
./mvnw exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceTreeTest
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

Iterates the sRGB cube, converts each sample from sRGB to a target color space, and writes a CSV with the normalized coordinates. This is the opposite direction of `ColorSpaceAtlasTest` (which goes from the target space to sRGB). The CSV has a metadata header line and columns `x;y;z;r;g;b` where x/y/z are the normalized [0,1] target space coordinates and r/g/b are the original sRGB values. For a cylindrical space the header also gives the hue channel and the channel plotted as the radius: the radial channel, or the channel after the hue in a space that has none, as in HWB.

This test is used to verify that `normalize`/`denormalize` and `componentMin`/`componentMax` are correct. If any x/y/z value of a bounded or nominal channel falls outside [0, 1], the bounds or normalization of that space are wrong. An unbounded channel can leave [0, 1]: HPLuv's saturation exceeds 100 for most sRGB colors.

It writes `color_tests/gamut/gamut_{spaceName}.csv`.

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
./mvnw exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceGamutExport

# Only Oklab, step 4, full volume
./mvnw exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceGamutExport -Dexec.args="Oklab 4 true"

# Only CAM16, step 2, surface only
./mvnw exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceGamutExport -Dexec.args="CAM16 2 false"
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
./mvnw exec:java -Dexec.mainClass=colorimetry_test.ParentAtlasTest

# HSB with all valid parents, channel 1
./mvnw exec:java -Dexec.mainClass=colorimetry_test.ParentAtlasTest -Dexec.args="HSB 1"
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
./mvnw exec:java -Dexec.mainClass=colorimetry_test.GrayscaleGradientTest

# HSB gradient, channel 0, only BT.709
./mvnw exec:java -Dexec.mainClass=colorimetry_test.GrayscaleGradientTest -Dexec.args="HSB 0 BT.709"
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
./mvnw exec:java -Dexec.mainClass=colorimetry_test.GrayscaleAtlasTest

# Only sRGB atlas, only BT.709 method
./mvnw exec:java -Dexec.mainClass=colorimetry_test.GrayscaleAtlasTest -Dexec.args='"sRGB" "BT.709"'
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

Samples the source space cube, converts each sample to the target space and back, then measures per-channel error in 0-255 scale. A sample is counted as gamut mapped when `convertRaw` takes it outside the bounds of a space in the target's ancestor chain, by `isWithinBounds` at `ColorConverter.GAMUT_TOLERANCE`; its error is then expected.

It prints to the console and writes no files.

Categories:

| Tag | Meaning |
|-----|---------|
| PASS | Max error below 2, no exceptions |
| CLIP | All errors explained by gamut mapping |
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
./mvnw exec:java -Dexec.mainClass=colorimetry_test.RoundTripTest

# BT.2020 Linear to sRGB, detailed
./mvnw exec:java -Dexec.mainClass=colorimetry_test.RoundTripTest -Dexec.args='"BT.2020 Linear" "sRGB"'
```

## ConversionBenchmarkTest

Times common conversions: ns/op and B/op for each case, over the 1024 fixed sample colors of `BenchmarkSamples`.

| Case | What it measures |
|------|------------------|
| diameter round trip | `convert` there and back between the two most distant spaces in the tree (the name shows the pair and the number of steps) |
| CMYK <-> ROMM RGB Gamma round trip | `convert` there and back between a fixed pair |
| convertRaw sRGB -> Oklab | `convertRaw`, without gamut handling |
| OkLch -> sRGB, out of gamut | gamut mapping by bisection |
| Display P3 -> sRGB, slightly out | transfer curves and the gamut mapping of a small overshoot: Display P3 colors on the sRGB boundary pushed 0.1% further from their gray, so most fall just outside sRGB (1020 of the 1024, at most 0.56% of the range) and are mapped at their hue |
| BT.2020 green -> sRGB, strongly out | gamut mapping far from the boundary |
| same pair repeated, alternating pairs | the chain cache with one pair on every call, and with two pairs called in turn |
| cycling 4 pairs, cycling 17 pairs | the chain cache with 4 pairs called in turn (sRGB to Oklab, CIE Lab, Display P3 Gamma and HSB), and with 17 (sRGB to the first 17 registered spaces), one more than the cache holds, so every call misses |
| fromHex (ColorHex.parse), toHex | the hex bridge |
| sRGB -> X, X -> sRGB | `to()` both ways for every registered space other than sRGB, in registry order, so a newly registered space gets its two cases without writing any benchmark code |
| ColorValue.of HSB, HSLuv, OkLCh, RESOLVE, hue below 0 | `RESOLVE` validation that wraps the hue; the mode is set and restored around each call |

Before the cases it prints, for the three gamut mapping cases, how many samples fall outside sRGB and the largest overshoot.

It prints to the console and writes no files.

Arguments, in order:

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | iterations | `2000000` | Timed iterations per repetition |
| 1 | filter | `""` (all) | Runs the cases whose name contains this text (case ignored). `=` followed by a full name runs only that case. |
| 2 | repetitions | `5` | Timed repetitions per case, after the warmup |

A run whose filter matches no case exits with code 1. `--list` as the only argument prints the case names, one per line. `--per-case [iterations] [repetitions] [filter...]` runs every case in its own JVM (see [One JVM per case](#one-jvm-per-case)); each filter after the repetitions adds the cases it matches, with the same rule as above, the selected cases are listed before the run, and a filter that matches no case exits with code 1 before anything is measured.

Examples:

```shell
# Every case, defaults
./mvnw -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest

# Cases with "hsluv" in the name, 500000 iterations
./mvnw -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='500000 hsluv'

# Only the case named "sRGB -> Oklab", 10 repetitions
./mvnw -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='2000000 "=sRGB -> Oklab" 10'

# Every case in its own JVM, 2000000 iterations, 5 repetitions
./mvnw -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='--per-case 2000000 5'

# Only the cases with "CAM16" in the name and the case named "toHex", each in its own JVM
./mvnw -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='--per-case 2000000 5 CAM16 =toHex'
```

## ColorOperationBenchmarkTest

Times color operations on the same sample colors: grayscale (BT.709 Luma, Oklab Lightness and CIE Lightness, from sRGB colors), distance between Oklab colors (Euclidean, Correlation), and the midpoint of two colors (lerp in Oklab, and in OkLch along the shortest hue arc).

It prints to the console and writes no files.

It takes the same arguments as [ConversionBenchmarkTest](#conversionbenchmarktest), including `--list` and `--per-case`.

## MappingModeBenchmarkTest

Times `ColorValue.to(space)`, the stepwise mode, against `ColorValue.to(space, HuePreserving.INSTANCE)`, from OkLCh colors into sRGB and CMYK: the sRGB samples as OkLCh colors, inside both targets, and OkLCh colors of chroma beyond sRGB at every hue, outside both. It also times `ColorValue.harmony(Triadic.INSTANCE)` from the sRGB samples, with `HuePreserving` and with `Stepwise`.

It prints to the console and writes no files. It takes the same arguments as [ConversionBenchmarkTest](#conversionbenchmarktest), including `--list` and `--per-case`. It uses the mapping modes, so unlike the other two benchmarks it does not run against earlier versions.

## Reading and comparing benchmark results

Each case runs a warmup (a tenth of the iterations, at least 2000000), then the timed loop as many times as the repetitions. The JIT's optimizing compiler compiles `ColorConverter.convert` after about 0.7 s of calls; with a shorter warmup the timed loop runs the profiling tier, and a change in the size of `convert` or of a method it calls moved results by up to 60%. Each line shows:

- `ns/op`: the median over the repetitions, with the minimum and maximum. A wide spread between them means the run was noisy; repeat it before drawing conclusions.
- `B/op`: bytes the thread allocated per operation in the median repetition, read from `com.sun.management.ThreadMXBean`. It can be lower than the arrays the code creates, down to 0, when the JIT proves an array never leaves the compiled code and removes the allocation (escape analysis). On a JVM without that counter the line says "not measured".

The values returned by the cases are summed into an accumulator printed at the end, so the JIT cannot discard the work.

### One JVM per case

When every case runs in the same JVM, the call site that invokes the case body sees a different lambda for each case. The JIT then compiles that site for several targets, and later cases can run slower because of their position in the list, not their code. To compare versions, run each case in its own JVM with `--per-case`. The program (`BenchmarkLauncher`) starts one child JVM per case with the running JVM's `java` executable (`java.exe` on Windows) and a classpath made of the locations the program and the library were loaded from, joined with the platform's path separator, so it needs no shell and works under `./mvnw exec:java`. It prints the result line of each case; a case that prints none is reported as `FAILED <case> (exit N)` and the run goes on, with the number of failed cases at the end.

```shell
./mvnw -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='--per-case 2000000 5'
./mvnw -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ColorOperationBenchmarkTest -Dexec.args='--per-case 2000000 5'
```

### Comparing with another version

The benchmark files run against an earlier tag in a worktree. Copy them into it: `ConversionBenchmarkTest.java` and `ColorOperationBenchmarkTest.java` into `src/test/java/colorimetry_test/`, and `BenchmarkRunner.java`, `BenchmarkSamples.java`, `BenchmarkLauncher.java` and `BenchmarkCaseResult.java` into `src/test/java/colorimetry_test/utils/`. Run both versions on the same machine, one after the other; numbers from different machines are not comparable. Alternate the versions for three runs each, and count a case as slower only when it is slower in all three: the same build varies by up to 8% from one JVM to the next.

```shell
git worktree add ../colorimetry-v3.5.0 v3.5.0
cp src/test/java/colorimetry_test/ConversionBenchmarkTest.java src/test/java/colorimetry_test/ColorOperationBenchmarkTest.java ../colorimetry-v3.5.0/src/test/java/colorimetry_test/
cp src/test/java/colorimetry_test/utils/BenchmarkRunner.java src/test/java/colorimetry_test/utils/BenchmarkSamples.java src/test/java/colorimetry_test/utils/BenchmarkLauncher.java src/test/java/colorimetry_test/utils/BenchmarkCaseResult.java ../colorimetry-v3.5.0/src/test/java/colorimetry_test/utils/
cd ../colorimetry-v3.5.0
./mvnw -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ConversionBenchmarkTest -Dexec.args='--per-case 2000000 5'
./mvnw -q test-compile exec:java -Dexec.mainClass=colorimetry_test.ColorOperationBenchmarkTest -Dexec.args='--per-case 2000000 5'
cd -
git worktree remove --force ../colorimetry-v3.5.0
```

The files compile as they are against v3.5.0 and later. Against v3.2.0 to v3.4.0 they compile once `ColorConverter.GAMUT_TOLERANCE`, added in 3.5.0, is replaced by its value, `1e-8`, in the copy of `ConversionBenchmarkTest.java`; the constant only counts the out-of-gamut samples printed before the cases. v3.2.0 has no Maven Wrapper, so copy `mvnw` and `.mvn/` into its worktree as well. Before 3.2.0 the packages had other names, and the files do not compile.

The diameter round trip measures whichever pair is farthest apart in that version, so two versions can measure different pairs. The case name shows the pair and the number of steps.

## NaNTest

Forces a NaN through the conversion pipeline via `BrokenSpace` (a fake unbounded color space) and prints the resulting exception message, including the step that produced the NaN and the full conversion chain. Diagnostic test. `NaNDetectionTests` checks the same behavior automatically.

It prints to the console and writes no files.

It takes no arguments.

## DistanceTest

Prints the distance between two colors in every registered space with every registered distance metric: one block per space, one line per metric. Both colors are converted to the space before the distance is computed, so a generic metric gives a different value in each space. A color-difference metric converts both colors into its native space, so it gives the same value in every space that holds both colors, and another value where the conversion into the row's space maps a color into that space's gamut: for the default red and blue, BT.601, SMPTE C, EBU Tech. 3213, HCY and RYB, and Adobe RGB (1998) Gamma by 2e-4.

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

Parallel task execution with memory-aware batching. Computes batch size from available heap. Each task is a `TaskAction`, which may throw checked exceptions.

### ErrorLog

Thread-safe error accumulator with deduplication and capped output.

### RoundTrip

Round-trip measurement shared by `RoundTripTest` and `RoundTripTests`. `run()` returns a `RoundTripResult` with max/mean error, clip and exception counts, whose `tag()` categorizes it as a `RoundTripTag`: PASS, CLIP, WARN or FAIL. Holds the thresholds, so both use the same criteria.

### BoxGrid

Points of a space's channel box: a regular grid over every channel's range, corners and edges included. `GamutValidationTests` and `BoxDeclarationTests` sample boxes with it.

### TestSpaces

The color spaces of the parameterized unit tests, each named by its display name: the registered spaces or the golden snapshot spaces (registered spaces and parent variants), filtered by type or by public metadata (cylindrical, has a parent, linear or encoded RGB, built on any RGB space), or given space instances where no public metadata expresses the selection. No space is selected by name.

### BenchmarkRunner

Warmup, timed repetitions, median/minimum/maximum ns/op, B/op and the case name filter, shared by the benchmarks. See [Reading and comparing benchmark results](#reading-and-comparing-benchmark-results).

### BenchmarkLauncher

The command-line options shared by the benchmarks, and the `--per-case` mode (see [One JVM per case](#one-jvm-per-case)). Each child JVM's result line and exit code come back as a `BenchmarkCaseResult`.

### BenchmarkSamples

The 1024 fixed sRGB sample colors the benchmarks cycle through, and the same colors converted to another space.

### HarmonyFixture

A harmony with any native space and members, built on `AbstractHarmony`. Used by `HarmonyTests` for the harmony in HSB and for the native spaces and members the constructor rejects.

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

### TestWhiteXyz

Unregistered CIE XYZ spaces adapted to D55, a white the library does not register, in two instances with the same white and different adaptations: `D55` scales each tristimulus value, `D55_BRADFORD` scales in Bradford's cone space. Used by `NominalRangeTests` to check what CIE Lab and CIE Luv measure on a user-supplied white.

### JavaSource

The sources read as text for `CodeStyleTests` and `PackageCycleTests`. Its code view blanks comments, string literals and character literals, keeping every line and column, so a position in it is a position in the file. It also gives the offsets of every comment and a view with literals masked, which the comment and spacing rules of `CodeStyleTests` read.

### GoldenConversionSnapshot

Builds the golden snapshot, applies the entries files of `ENTRY_RELEASES` and writes them, with the commands `write`, `entries` and `dump` (see [Unit tests](#unit-tests)). `GoldenConversionTests` reads it.

### PublicApi

Writes the public API as text, one line per public type and member, for the baseline that `PublicApiTests` compares (see [Unit tests](#unit-tests)).

### Test spaces of the unit tests

Unregistered spaces in the test packages, each used by the tests of one class: `SampleLayoutSpace` (a minimal `AbstractColorSpace`, for `AbstractColorSpaceTests`), `SamplePolarSpace` and `SampleLabSpace` (a minimal `PolarLabSpace`, and a Lab-like parent whose opponent ranges are not nominal, for `PolarLabSpaceTests`), `ScaledHcbSpace` (HCB with chroma and brightness scaled to [0, 1], for `GamutValidationTests`), and, in package `colorimetry.spaces.cam`, `FixedWhiteXyz` and `ConditionsUcs` (a white given as tristimulus values, and a UCS under other viewing conditions, for `CamReferenceTests`).
