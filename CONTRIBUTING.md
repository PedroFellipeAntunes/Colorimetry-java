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

1. Create a class in the appropriate subpackage under `colorimetry/spaces/` (e.g. `spaces/hue/`, `spaces/perceptual/`, `spaces/cam/`). Implement `ColorSpace`.
2. Add a `public static final INSTANCE` singleton as the first field.
3. Implement metadata: `displayName`, `componentCount`, `componentName`, `componentMin`, `componentMax`.
4. Declare `parentSpace()` - pick the closest existing space in the hierarchy.
5. Implement `toParent()` and `fromParent()` with the conversion math.
6. Implement `normalize()` and `denormalize()` for the 0-1 range mapping.
7. Override `isBounded()` only when the space's bounded status differs from its parent's. `isBounded()` is inherited naturally through `parentSpace()`, so most child spaces never need to override it.
8. For cylindrical spaces, override `isCylindrical()` (return `true`), `hueChannel()`, and `radialChannel()`.
9. For spaces where only some channels are bounded, override `isChannelBounded(int i)`.
10. For spaces with a configurable parent, implement a static `of(parent)` factory and override `acceptedParentType()` returning the appropriate marker interface (`RgbLike.class`, `XyzLike.class`, or `LabLike.class`). RGB spaces that implement `RgbLike` must provide `linear()` and `gamma()` methods returning cached instances, with `INSTANCE` being the linear variant. Put the class in `colorimetry.spaces.rgb`: derive the RGB-to-XYZ matrix from the primaries and the parent's white with `RgbPrimaryMatrix.rgbToXyz(PRIMARIES, parent.referenceWhite())` and its inverse with `ColorMath.invert` (never paste matrix literals), and describe the gamma curve with a `TransferCurve` (both are package-private helpers of that package). `lumaCoefficients()` reads the Y row of the matrix through the linear variant's conversion, so it needs no override unless the standard defines its own constants. Models defined on display values (hue spaces, CMY) take the gamma variant as their default parent.
11. Register in `ColorSpaceRegistry` static block.
12. Run `mvn test`. The unit tests pick up the new space automatically and check its round-trip accuracy, parent chain, name, non-finite input, validation and hex output, and for cylindrical spaces the hue and radial channels, hue wrapping and the radial channel at black and white. Two lists are written by hand, because no metadata selects them: a hue model whose saturation or chroma is 0 at white goes in `SaturationSingularityTests.saturationModels()`, and an RGB space over XYZ that does not implement `RgbLike` goes in `WhitePointTests.linearRgb()`.
13. Run `ColorSpaceAtlasTest`, `ColorSpaceTreeTest`, `ColorSpaceGamutExport`, and `RoundTripTest` and check the output visually. See [Testing](docs/TESTING.md) for details on each test and its arguments.

## Adding a grayscale method

1. Create a class in the appropriate subpackage under `colorimetry/grayscale/` (e.g. `grayscale/luma/`, `grayscale/perceptual/`, `grayscale/simple/`, `grayscale/channel/`). Extend `AbstractGrayscale` from `colorimetry.grayscale`, or `ChannelGrayscale` when the method keeps one channel of its native space.
2. Add a `public static final INSTANCE` singleton.
3. Pass the native space to the constructor - the color space where the method operates (e.g. `CieLab.INSTANCE`, `Oklab.INSTANCE`, `Bt709.INSTANCE.gamma()`).
4. Implement `toGrayNative()` - receives raw values in the native space, returns achromatic values in the same space (e.g. zero chromatic channels). `AbstractGrayscale.toGray` handles conversion to/from the native space.
5. For luma-weighted methods, extend `LumaGrayscale` in `colorimetry.grayscale.luma`, passing coefficients from the RGB space's `lumaCoefficients()`. Do not hardcode coefficients in the grayscale method: the default is the Y-row of the space's RGB-to-XYZ matrix, and an RGB space whose standard defines its own luma constants overrides `lumaCoefficients()` (as BT.601 does).
6. Register in `GrayscaleRegistry` static block.
7. Run `mvn test` to make sure nothing else broke.
8. Run `GrayscaleGradientTest` and `GrayscaleAtlasTest` to verify the result visually. See [Testing](docs/TESTING.md) for details.

## Pull requests

- One feature per PR.
- Branch from `main`.
- Follow the [code style](docs/CODE_STYLE.md).
- Run `mvn test`. It must pass.
- Write tests for a general property once, over the registry, and select spaces by type (`instanceof RgbLike`, `XyzLike`, `LabLike`) and metadata (`isCylindrical()`, `hueChannel()`, `radialChannel()`, `isChannelBounded()`, `parentSpace()`, `acceptedParentType()`), never by display name, channel name or package. Specific tests are for published reference values and documented facts.
- Run the relevant test programs for what you changed (see [Adding a color space](#adding-a-color-space) or [Adding a grayscale method](#adding-a-grayscale-method)) and check the output before submitting.
- If the change can affect speed or allocation (conversion code, a space's math, gamut mapping), run the benchmarks before and after the change on the same machine, one case per JVM with `--per-case` (see [Reading and comparing benchmark results](docs/TESTING.md#reading-and-comparing-benchmark-results)), and put both results in the PR description. Do not commit benchmark results.
- Describe what was changed and why in the PR description.

## Further reading

- [Code style](docs/CODE_STYLE.md) - formatting rules, section headers, and comment conventions.
- [Architecture](docs/ARCHITECTURE.md) - conversion pipeline, gamut mapping, and internal design.
- [Testing](docs/TESTING.md) - all test programs, what they do, and how to run them.
