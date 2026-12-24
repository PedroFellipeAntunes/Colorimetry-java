# Contributing to Colorimetry

## Table of contents

- [Reporting bugs](#reporting-bugs)
- [Suggesting features](#suggesting-features)
- [Setup](#setup)
- [Adding a color space](#adding-a-color-space)
- [Adding a grayscale method](#adding-a-grayscale-method)
- [Pull requests](#pull-requests)
- [Further reading](#further-reading)

## Reporting bugs

Open an issue with:
- Java version and OS
- Code snippet that reproduces the problem
- Expected vs actual result
- If it's a color accuracy issue, include the input values, target space, and what the correct output should be (with source/reference)

## Suggesting features

Open an issue describing the use case before writing code. For new color spaces, include a link to the reference paper or specification.

## Setup

```shell
git clone https://github.com/PedroFellipeAntunes/Colorimetry-java.git
cd Colorimetry-java
mvn compile
```

Requires Java 11+.

## Adding a color space

1. Create a class in the appropriate subpackage under `colorimetry/spaces/` (e.g. `spaces/hue/`, `spaces/perceptual/`, `spaces/cam/`). Extend `AbstractColorSpace` (see [Creating a color space](README.md#creating-a-color-space)).
2. Add a `public static final INSTANCE` singleton as the first field.
3. Pass the constructor a display name, the parent (the closest existing space in the hierarchy) and a `ChannelLayout` of one `Channel` per channel: its range, its role (`ChannelRole`: hue, radial, saturation, lightness and so on, which make the space cylindrical and drive the achromatic rule and gamut mapping), whether it is bounded, and whether its range is nominal (measured from the 8-bit sRGB cube, rounded outward to 4 decimals). Name the space as its defining source prints it, with subscripts as lowercase letters (see [Display names](docs/COLOR_SPACES.md#display-names)), and cite the source, with edition, section and page, in the class Javadoc.
4. Implement `convertToParent()` and `convertFromParent()` with the conversion math. The final `toParent()` and `fromParent()` call them after the shared rules (NaN for non-finite input, negative radial values, the achromatic rule), so the conversion sees only finite values. Use `parentToUnit()` and `unitToParent()` for a model defined on unit values of its parent.
5. Where the formulas stop holding, follow [Domain of a conversion](README.md#domain-of-a-conversion): an input with no color gives NaN in every channel, stated in the class Javadoc under "Domain of the inverse" and listed in `src/test/resources/domain/documented-nan.txt`. Do not clamp inside the formula: an out-of-gamut result is the conversion engine's to map.
6. For spaces with a configurable parent, use the constructor that takes the default parent and the accepted parent type (`RgbLike.class`, `XyzLike.class` or `LabLike.class`), and add a static `of(parent)` factory. RGB spaces that implement `RgbLike` must provide `linear()` and `gamma()` methods returning cached instances, with `INSTANCE` being the linear variant. Put the class in `colorimetry.spaces.rgb`: derive the RGB-to-XYZ matrix from the primaries and the parent's white with `RgbPrimaryMatrix.rgbToXyz(PRIMARIES, parent.referenceWhite())` and its inverse with `ColorMath.invert` (never paste matrix literals), and describe the gamma curve with a `TransferCurve` (both are package-private helpers of that package). `lumaCoefficients()` reads the Y row of the matrix through the linear variant's conversion; override it with the published weights when the standard publishes luma weights. Models defined on display values (hue spaces, CMY) take the gamma variant as their default parent. A `LabLike` space declares `chromaExtent()` and `magnitudeExtent()`.
7. Register in `ColorSpaceRegistry` static block.
8. Run `mvn test`. The unit tests pick up the new space automatically and check its round-trip accuracy, parent chain, name, channel roles, nominal ranges, non-finite input, validation and hex output, and for cylindrical spaces the hue and radial channels, hue wrapping and the radial channel at black and white. One list is written by hand, because no metadata selects it: a hue model whose saturation or chroma is 0 at white goes in `SaturationSingularityTests.saturationModels()`. The golden snapshot fails on the new space's keys until they are added to the newest release's entries file (see [Testing](docs/TESTING.md#unit-tests)).
9. Run `ColorSpaceAtlasTest`, `ColorSpaceTreeTest`, `ColorSpaceGamutExport`, and `RoundTripTest` and check the output visually. See [Testing](docs/TESTING.md) for details on each test and its arguments.

## Adding a grayscale method

1. Create a class in the appropriate subpackage under `colorimetry/grayscale/` (e.g. `grayscale/luma/`, `grayscale/perceptual/`, `grayscale/simple/`, `grayscale/channel/`). Extend `AbstractGrayscale` from `colorimetry.grayscale`, or `ChannelGrayscale` when the method keeps one channel of its native space.
2. Add a `public static final INSTANCE` singleton.
3. Pass the native space to the constructor - the color space where the method operates (e.g. `CieLab.INSTANCE`, `Oklab.INSTANCE`, `Bt709.INSTANCE.gamma()`).
4. Implement `toGrayNative()` - receives raw values in the native space, returns achromatic values in the same space (e.g. zero chromatic channels). `AbstractGrayscale.toGray` handles conversion to/from the native space.
5. For luma-weighted methods, put the class in `colorimetry.grayscale.luma` and extend the package-private `LumaGrayscale`, passing the RGB space; it weighs the channels by the space's `lumaCoefficients()`. Do not hardcode coefficients in the grayscale method: an RGB space whose standard publishes luma weights returns them from `lumaCoefficients()` (BT.601, BT.709, BT.2020, SMPTE C, SMPTE 240M), and any other returns the Y row of its RGB-to-XYZ matrix.
6. Register in `GrayscaleRegistry` static block.
7. Run `mvn test` to make sure nothing else broke.
8. Run `GrayscaleGradientTest` and `GrayscaleAtlasTest` to verify the result visually. See [Testing](docs/TESTING.md) for details.

## Pull requests

- One feature per PR.
- Branch from `main`.
- Follow the [code style](docs/CODE_STYLE.md).
- Run `mvn test`. It must pass.
- Write tests for a general property once, over the registry, and select spaces by type (`instanceof RgbLike`, `XyzLike`, `LabLike`) and metadata (`isCylindrical()`, `channelRole()`, `hueChannel()`, `radialChannel()`, `isChannelBounded()`, `isRangeNominal()`, `parentSpace()`, `acceptedParentType()`), never by display name, channel name or package. Specific tests are for published reference values and documented facts.
- Run the relevant test programs for what you changed (see [Adding a color space](#adding-a-color-space) or [Adding a grayscale method](#adding-a-grayscale-method)) and check the output before submitting.
- If the change can affect speed or allocation (conversion code, a space's math, gamut mapping), run the benchmarks before and after the change on the same machine, one case per JVM with `--per-case` (see [Reading and comparing benchmark results](docs/TESTING.md#reading-and-comparing-benchmark-results)), and put both results in the PR description. Do not commit benchmark results.
- Describe what was changed and why in the PR description.

## Further reading

- [Code style](docs/CODE_STYLE.md) - formatting rules, section headers, and comment conventions.
- [Architecture](docs/ARCHITECTURE.md) - conversion pipeline, gamut mapping, and internal design.
- [Testing](docs/TESTING.md) - all test programs, what they do, and how to run them.
