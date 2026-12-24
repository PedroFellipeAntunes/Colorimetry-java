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

1. Create a class in the appropriate subpackage under `colorimetry/spaces/` (e.g. `spaces/hue/`, `spaces/perceptual/`, `spaces/cam/`). [Extending](docs/EXTENDING.md#creating-a-color-space) describes the class: the base class, the constructor, the channel layout, configurable parents and the domain rules.
2. Register in `ColorSpaceRegistry` static block.
3. Run `mvn test`. The unit tests pick up the new space automatically and check its round-trip accuracy, parent chain, name, channel roles, nominal ranges, non-finite input, validation and hex output, and for cylindrical spaces the hue and radial channels, hue wrapping and the radial channel at black and white. One list is written by hand, because no metadata selects it: a hue model whose saturation or chroma is 0 at white goes in `SaturationSingularityTests.saturationModels()`. The golden snapshot fails on the new space's keys until they are added to the newest release's entries file (see [Testing](docs/TESTING.md#unit-tests)).
4. Run `ColorSpaceAtlasTest`, `ColorSpaceTreeTest`, `ColorSpaceGamutExport`, and `RoundTripTest` and check the output visually. See [Testing](docs/TESTING.md) for details on each test and its arguments.

## Adding a grayscale method

1. Create a class in the appropriate subpackage under `colorimetry/grayscale/` (e.g. `grayscale/luma/`, `grayscale/perceptual/`, `grayscale/simple/`, `grayscale/channel/`). [Extending](docs/EXTENDING.md#creating-a-grayscale-method) describes the class.
2. Register in `GrayscaleRegistry` static block.
3. Run `mvn test` to make sure nothing else broke.
4. Run `GrayscaleGradientTest` and `GrayscaleAtlasTest` to verify the result visually. See [Testing](docs/TESTING.md) for details.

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

- [Extending](docs/EXTENDING.md) - how to create a color space or a grayscale method.
- [Code style](docs/CODE_STYLE.md) - formatting rules, section headers, and comment conventions.
- [Architecture](docs/ARCHITECTURE.md) - conversion pipeline, gamut mapping, and internal design.
- [Testing](docs/TESTING.md) - all test programs, what they do, and how to run them.
