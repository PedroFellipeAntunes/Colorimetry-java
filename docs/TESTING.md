# Testing

There are two kinds of tests:

- **Unit tests (JUnit)** check values automatically and run with `mvn test`. A failure fails the build.
- **Test programs** generate images, CSVs and reports that need a person to look at them. Run them one at a time with `mvn exec:java`. Every program outputs to `color_tests/` (gitignored).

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
- [NaNTest](#nantest)
- [DistanceTest](#distancetest)
- [Utilities](#utilities)

## Unit tests

```bash
mvn test
```

JUnit 5 tests in `src/test/java/colorimetry_test/unit/`. Most of them iterate over the registries, so a newly registered color space or distance metric is tested automatically without writing any test code.

| Class | What it checks |
|-------|----------------|
| `RoundTripTests` | Every registered space: BT.709 Gamma cube (step 17) converted to the space and back throws no exceptions and does not get a FAIL result. Same measurement and thresholds as [RoundTripTest](#roundtriptest). |
| `HierarchyTests` | Every registered space reaches the `Xyz` root without loops, has a registered parent, and has a unique display name. Every `RgbLike` space has consistent, registered `linear()` and `gamma()` variants. |
| `MetricTests` | Every registered metric: distance from a vector to itself is 0, distances are never negative, and `d(a, b) = d(b, a)`. |
| `NaNDetectionTests` | A conversion whose result is NaN from finite input throws `ArithmeticException`, and the message names the failing step and the conversion chain. NaN or infinity in each channel of every registered space, converted to every registered space by `to()` and `convertRaw` in `NONE` and `RESOLVE` mode, never gives a finite result, alpha is kept, and an HSL or HCL NaN hue is not gray; `ERROR` rejects non-finite input in any channel. |
| `GamutMappingTests` | Colors far outside the gamut map to the nearest in-gamut color (bright XYZ to white, huge Lab a* stays red), and an anchor outside the destination's gamut throws `IllegalStateException` on every call (the cached anchor check never hides it). |
| `SaturationSingularityTests` | Every cylindrical space: black, white and the 254 sRGB grays, through `to()` and `convertRaw`, never give non-finite values, and the hue models give saturation 0 at black and white. |
| `WhitePointTests` | Every registered RGB space: white maps to the parent's `referenceWhite()`, the inverse matrix is exact, white is neutral in CIE Lab, and BT.601 and SMPTE C share one matrix. |
| `TransferCurveTests` | Every encoded RGB space: negative and over-range values round-trip exactly and `convertRaw` never returns NaN. |
| `ValidationTests` | Every registered space: `RESOLVE` gives the same result as `ColorConverter.clip` (hue wrapped); `ERROR` throws. |
| `LumaTests` | Luma coefficients sum to 1 for every RGB space; BT.601, SMPTE 240M, HCY and HSP use the documented weights. |
| `ColorMathTests` | Matrix inverse times matrix is the identity, a singular matrix throws, `matrixOf` reproduces a matrix exactly, and `xyToXyz` gives the D65 white, scales with Y and is black at y = 0. |
| `DefaultParentTests` | Hue spaces and CMY default to the gamma-encoded RGB parent (HSB/HSL hue, CMY, Lightness reference values). |
| `BridgeTests` | Hex parsing accepts only `#RRGGBB`/`#RRGGBBAA` (with or without `#`), and hex/AWT output is valid for any alpha; NaN or infinity in any channel or the alpha throws in every validation mode. |
| `ReferenceTests` | Published reference values (Lindbloom, Ottosson, hsluv.org), neutral white and grays, and CIE Lab continuity. |

Unit test classes end in `Tests`. Test programs end in `Test` and are not run by `mvn test`.

## ColorSpaceAtlasTest

Generates a 4096x4096 atlas PNG for each registered color space. The atlas is a 16x16 grid of 256x256 tiles. One channel varies across the grid (tile 0 = 0.0, tile 255 = 1.0), another varies across X within each tile, and the remaining channel varies across Y. All values are generated via `ofNormalized` (0-1 range) in the target space and converted to BT.709 Gamma for display.

**Output:** `color_tests/color_spaces/atlas_{spaceName}.png`

**Arguments:**

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | spaceName | `""` (all) | Filter by space display name. Empty runs all registered spaces. |
| 1 | gridChannel | `0` | Which channel (0, 1, or 2) varies across the tile grid. |

**Examples:**

```bash
# All spaces, channel 0 across grid
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceAtlasTest

# Only HSB, channel 1 across grid
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceAtlasTest -Dexec.args="HSB 1"
```

## ColorSpaceTreeTest

Prints the full parent hierarchy tree of all registered color spaces to the console. Each space shows metadata flags: `bounded`, `cylindrical`, `palette`. Also prints totals at the end.

**Output:** console only (no files).

**Arguments:** none.

```bash
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceTreeTest
```

**Example output:**

```
Color Space Tree
CIE XYZ
├── CIE XYZ D65
│   ├── xyY
│   ├── BT.709 Linear  [bounded]
│   │   ├── BT.709 Gamma  [bounded]
│   │   ├── HSB  [bounded, cylindrical, palette]
...
Total: 63 spaces (+1 root)
  Bounded: 30 | Cylindrical: 21 | Palette: 21
```

## ColorSpaceGamutExport

Iterates the BT.709 Gamma cube, converts each sample from BT.709 Gamma to a target color space, and writes a CSV with the normalized coordinates. This is the opposite direction of `ColorSpaceAtlasTest` (which goes from the target space to BT.709 Gamma). The CSV has a metadata header line and columns `x;y;z;r;g;b` where x/y/z are the normalized [0,1] target space coordinates and r/g/b are the original BT.709 Gamma values.

This test is used to verify that `normalize`/`denormalize` and `componentMin`/`componentMax` are correct. If any x/y/z value falls outside [0, 1], the bounds or normalization of that space are wrong.

**Output:** `color_tests/gamut_export/gamut_{spaceName}.csv`

**Arguments:**

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | spaceName | `""` (all) | Filter by space display name. Empty runs all registered spaces. |
| 1 | step | `1` | Sampling step for the RGB cube. `1` samples every value (256^3 = 16M samples), `4` samples every 4th value (64^3 = 262K samples). Higher values run faster but produce coarser data. |
| 2 | volume | `true` | Sampling mode. `true` processes the entire BT.709 Gamma cube (all interior + surface points). `false` processes only the 6 faces of the cube (surface only). |

The `volume` argument controls how much of the BT.709 Gamma cube is sampled:
- **`true` (volume):** samples every point inside and on the surface of the cube. Slower, but captures the complete internal structure of the gamut. Useful for spaces with non-linear internal mappings (CAM models, perceptual spaces) where the interior shape matters.
- **`false` (surface):** samples only the 6 boundary faces of the cube, skipping any point where all three RGB channels are strictly between 0 and 255. Much faster and produces smaller CSVs. Sufficient for most spaces, since gamut boundary issues show up on the surface.

**Examples:**

```bash
# All spaces, step 1, full volume
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceGamutExport

# Only OKLab, step 4, full volume
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceGamutExport -Dexec.args="OKLab 4 true"

# Only CAM16, step 2, surface only
mvn exec:java -Dexec.mainClass=colorimetry_test.ColorSpaceGamutExport -Dexec.args="CAM16 2 false"
```

**Python visualization:** the exported CSVs can be visualized as 3D point clouds using the `main.py` script in the `python/` directory. It reads the CSV metadata header to determine axis labels and renders the gamut shape interactively.

## ParentAtlasTest

Generates atlas PNGs for a color space with every valid parent. Uses `acceptedParentType()` to discover which parents from the registry are compatible, then calls the space's `of(parent)` factory via reflection to create each variant. Each variant gets its own atlas in the same format as `ColorSpaceAtlasTest`.

Only useful for spaces that have a configurable parent (e.g. HSB, HSL, HCY, CIE Lab).

**Output:** `color_tests/parent_atlas/atlas_{SpaceName}_{ParentName}.png`

**Arguments:**

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | spaceName | `"HCY"` | Which space to test. Must have `acceptedParentType() != null`. |
| 1 | gridChannel | `0` | Which channel varies across the tile grid. |

**Examples:**

```bash
# HCY with all valid parents, channel 0
mvn exec:java -Dexec.mainClass=colorimetry_test.ParentAtlasTest

# HSB with all valid parents, channel 1
mvn exec:java -Dexec.mainClass=colorimetry_test.ParentAtlasTest -Dexec.args="HSB 1"
```

## GrayscaleGradientTest

Generates a reference color gradient from a color space, then applies each registered grayscale method and saves a separate image for each. The gradient varies one channel across X while keeping the others at their default values.

**Output:** `color_tests/grayscale/gradient/reference_{spaceName}.png` and `color_tests/grayscale/gradient/gray_{methodName}.png`

**Arguments:**

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | spaceName | `"HSL"` | Color space for the reference gradient. |
| 1 | gradientChannel | `0` | Which channel varies across X. |
| 2 | methodName | `""` (all) | Filter by grayscale method display name. Empty runs all methods. |

**Examples:**

```bash
# HSL gradient, channel 0, all methods
mvn exec:java -Dexec.mainClass=colorimetry_test.GrayscaleGradientTest

# HSB gradient, channel 0, only BT.709
mvn exec:java -Dexec.mainClass=colorimetry_test.GrayscaleGradientTest -Dexec.args="HSB 0 BT.709"
```

## GrayscaleAtlasTest

Applies all registered grayscale methods to each atlas PNG previously generated by `ColorSpaceAtlasTest`. For each atlas, creates a folder with one grayscale image per method. Requires `ColorSpaceAtlasTest` to have been run first.

**Output:** `color_tests/grayscale/{atlas_name}/gray_{methodName}.png`

**Arguments:**

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | atlasName | `""` (all) | Filter by atlas filename. Empty processes all atlases found. |
| 1 | methodName | `""` (all) | Filter by grayscale method display name. Empty runs all methods. |

**Examples:**

```bash
# All atlases, all methods
mvn exec:java -Dexec.mainClass=colorimetry_test.GrayscaleAtlasTest

# Only BT.709 Gamma atlas, only BT.709 method
mvn exec:java -Dexec.mainClass=colorimetry_test.GrayscaleAtlasTest -Dexec.args='"BT.709 Gamma" "BT.709"'
```

**Note:** this test can be slow and memory-intensive when processing all atlases with all methods. Filter by atlas and method name when possible.

## LerpGradientTest

Generates a gradient PNG for each color space by interpolating between two colors (default red to blue). Useful for comparing how different spaces handle interpolation (hue paths, lightness curves).

**Output:** `color_tests/lerp/lerp_{spaceName}.png`

**Arguments:**

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | spaceName | `""` (all) | Filter by space display name. |

## RoundTripTest

Samples the source space cube, converts each sample to the target space and back, then measures per-channel error in 0-255 scale. Detects gamut clipping by checking `convertRaw` + `inGamut` at every space in the target's ancestor chain.

**Output:** console only.

**Categories:**

| Tag | Meaning |
|-----|---------|
| PASS | Max error below 2, no exceptions |
| CLIP | All errors explained by gamut clipping |
| WARN | Max error between 2 and 4, unexplained |
| FAIL | Max error above 4 or exceptions occurred |

**Arguments:**

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | source | `"bt709gamma"` | Source space name |
| 1 | target | `""` (all) | Target space filter. Non-empty enables detailed mode. |
| 2 | step | `17` | RGB sampling step (17 = 4096 samples) |

**Examples:**

```bash
# BT.709 Gamma to all, step 17
mvn exec:java -Dexec.mainClass=colorimetry_test.RoundTripTest

# BT.2020 Linear to BT.709 Gamma, detailed
mvn exec:java -Dexec.mainClass=colorimetry_test.RoundTripTest -Dexec.args='"BT.2020 Linear" "BT.709 Gamma"'
```

## ConversionBenchmarkTest

Finds the most distant pair of color spaces by computing the tree diameter via two BFS traversals, then benchmarks back-and-forth conversion (A to B to A) per iteration.

**Output:** console only.

**Arguments:**

| # | Name | Default | Description |
|---|------|---------|-------------|
| 0 | iterations | `100000` | Number of timed round-trip conversions |

## NaNTest

Forces a NaN through the conversion pipeline via `BrokenSpace` (a fake unbounded color space) and prints the resulting exception message, including the step that produced the NaN and the full conversion chain. Diagnostic test. `NaNDetectionTests` checks the same behavior automatically.

**Output:** console only.

**Arguments:** none.

## DistanceTest

Computes color distances between sample pairs using all registered distance metrics.

**Output:** console only.

## Utilities

### CubeSampler

Encapsulates RGB cube sampling for `GamutExport` and `RoundTripTest`. Converts flat indices to RGB values or normalized [0,1] values.

### TreeUtil

Tree building and graph algorithms for `TreeTest` and `Benchmark`. Provides `buildTree()` (directed), `buildAdjacency()` (undirected), `findDiameter()`, and `bfsDistance()`.

### ColorTestUtil

Name matching (relevance-sorted `filterSpaces`, `filterMethods`, `filterMetrics`), single-space resolution (`resolveSpace`), safe pixel conversion (`toPixel`, `toGrayscalePixel`), and reporting (`printResult`).

### BatchRunner

Parallel task execution with memory-aware batching. Computes batch size from available heap.

### ErrorLog

Thread-safe error accumulator with deduplication and capped output.

### RoundTrip

Round-trip measurement shared by `RoundTripTest` and `RoundTripTests`. `run()` returns max/mean error, clip and exception counts, and `tag()` categorizes the result as PASS, CLIP, WARN or FAIL. Holds the thresholds, so both use the same criteria.

### BrokenSpace

Unregistered fake color space whose `fromParent()` always produces NaN. Used by `NaNTest` and `NaNDetectionTests`.
