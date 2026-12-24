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

- the Java version and operating system;
- a code snippet that reproduces the problem;
- the expected and the actual result;
- for a color accuracy issue, the input values, the target space and the correct output, with its source.

## Suggesting features

Open an issue that describes the use case before writing code. For a new color space, include a link to the paper or specification that defines it.

## Setup

```shell
git clone https://github.com/PedroFellipeAntunes/Colorimetry-java.git
cd Colorimetry-java
mvn compile
```

The build requires Java 11 or later.

## Adding a color space

1. Create a class in the subpackage of its family under `colorimetry/spaces/`, such as `spaces/hue/`, `spaces/perceptual/` or `spaces/cam/`. [Extending](docs/EXTENDING.md#creating-a-color-space) describes the class: the base class, the constructor, the channel layout, configurable parents and the domain rules.
2. Register the space in the static block of `ColorSpaceRegistry`.
3. Run `mvn test`. The unit tests pick up the new space automatically. They check its round-trip accuracy, parent chain, name, channel roles, nominal ranges, non-finite input, validation and hex output. For a cylindrical space they also check the hue and radial channels, hue wrapping and the radial channel at black and white.
   - One list is written by hand, because no metadata selects it: a hue model whose saturation or chroma is 0 at white goes in `SaturationSingularityTests.saturationModels()`.
   - The golden snapshot fails on the new space's keys until they are added to the newest release's entries file (see [Testing](docs/TESTING.md#unit-tests)).
4. Run `ColorSpaceAtlasTest`, `ColorSpaceTreeTest`, `ColorSpaceGamutExport` and `RoundTripTest`, and check the output visually. [Testing](docs/TESTING.md) describes each program and its arguments.

## Adding a grayscale method

1. Create a class in the subpackage of its kind under `colorimetry/grayscale/`: `grayscale/luma/`, `grayscale/perceptual/`, `grayscale/simple/` or `grayscale/channel/`. [Extending](docs/EXTENDING.md#creating-a-grayscale-method) describes the class.
2. Register the method in the static block of `GrayscaleRegistry`.
3. Run `mvn test` to check that nothing else broke.
4. Run `GrayscaleGradientTest` and `GrayscaleAtlasTest`, and check the result visually. [Testing](docs/TESTING.md) describes both programs.

## Pull requests

- One feature per PR.
- Branch from `main`.
- Follow the [code style](docs/CODE_STYLE.md).
- Run `mvn test`. It must pass.
- Write a test for a general property once, over the registry. Select spaces by type (`instanceof RgbLike`, `XyzLike`, `LabLike`) and by metadata (`isCylindrical()`, `channelRole()`, `hueChannel()`, `radialChannel()`, `isChannelBounded()`, `isRangeNominal()`, `parentSpace()`, `acceptedParentType()`), never by display name, channel name or package.
- Keep specific tests for published reference values and documented facts.
- Run the test programs that cover what you changed, and check their output before submitting (see [Adding a color space](#adding-a-color-space) or [Adding a grayscale method](#adding-a-grayscale-method)).
- If the change can affect speed or allocation (conversion code, a space's math, gamut mapping), run the benchmarks before and after the change on the same machine, one case per JVM with `--per-case` (see [Reading and comparing benchmark results](docs/TESTING.md#reading-and-comparing-benchmark-results)). Put both results in the PR description, and do not commit them.
- Describe what was changed and why in the PR description.

## Further reading

- [Extending](docs/EXTENDING.md): how to create a color space or a grayscale method.
- [Code style](docs/CODE_STYLE.md): formatting rules, section headers and comment conventions.
- [Architecture](docs/ARCHITECTURE.md): the conversion pipeline, gamut mapping and the internal design.
- [Testing](docs/TESTING.md): every test program, what it does and how to run it.
