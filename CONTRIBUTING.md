# Contributing to Colorimetry

## Table of contents

- [Reporting bugs](#reporting-bugs)
- [Suggesting features](#suggesting-features)
- [Setup](#setup)
- [Adding a color space](#adding-a-color-space)
- [Adding a grayscale method](#adding-a-grayscale-method)
- [Adding a distance metric](#adding-a-distance-metric)
- [Adding a contrast method](#adding-a-contrast-method)
- [Adding a harmony](#adding-a-harmony)
- [Adding a mapping mode](#adding-a-mapping-mode)
- [Adding a hue interpolation mode](#adding-a-hue-interpolation-mode)
- [Pull requests](#pull-requests)
- [Releasing](#releasing)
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
./mvnw compile
```

The build requires Java 11 or later. The Maven Wrapper (`mvnw`, `mvnw.cmd`) downloads the Maven version the project pins, 3.9.16, so local builds and JitPack use the same one.

## Adding a color space

1. Create a class in the subpackage of its family under `colorimetry/spaces/`, such as `spaces/hue/`, `spaces/perceptual/` or `spaces/cam/`. [Extending](docs/EXTENDING.md#creating-a-color-space) describes the class: the base class, the constructor, the channel layout, configurable parents and the domain rules.
2. Register the space in the static block of `ColorSpaceRegistry`.
3. Run `./mvnw test`. The unit tests pick up the new space automatically. They check its round-trip accuracy, parent chain, name, channel roles, non-finite input, validation and hex output. Its nominal ranges are checked by the [slow tests](docs/TESTING.md#slow-tests): run `./mvnw test -DexcludedTestGroups=` as well. For a cylindrical space they also check the hue and radial channels, hue wrapping and the radial channel at black and white.
   - A radial channel that the model's source defines as 0 for every neutral color is declared with `Channel.withZeroOnAchromaticAxis()` (see [Extending](docs/EXTENDING.md#channel-layout)), and the tests then check it is 0 at white.
   - The golden snapshot fails on the new space's keys until it is rewritten in the same commit (see [Testing](docs/TESTING.md#unit-tests)).
4. Run `ColorSpaceAtlasTest` and `ColorSpaceGamutExport`, and check the output visually. [Testing](docs/TESTING.md) describes each program and its arguments.

## Adding a grayscale method

1. Create a class in the subpackage of its kind under `colorimetry/grayscale/`: `grayscale/luma/`, `grayscale/perceptual/`, `grayscale/simple/` or `grayscale/channel/`. [Extending](docs/EXTENDING.md#creating-a-grayscale-method) describes the class.
2. Register the method in the static block of `GrayscaleRegistry`.
3. Run `./mvnw test` to check that nothing else broke.
4. Run `GrayscaleGradientTest` and check the result visually. [Testing](docs/TESTING.md#grayscalegradienttest) describes the program.

## Adding a distance metric

1. Create a class in `colorimetry/metric/` that extends `AbstractDistanceMetric`. A color-difference formula passes its native space to the constructor; a generic metric passes null. [Extending](docs/EXTENDING.md#creating-a-distance-metric) describes the class.
2. Register the metric in the static block of `MetricRegistry`.
3. Run `./mvnw test`. `MetricTests` picks up the new metric automatically: it checks that the distance from a color to itself is 0, that no distance is negative, and the symmetry the metric declares.
4. Add a test of the formula against values its source publishes, as `ColorDifferenceTests` does for CIEDE2000 with the test data of Sharma, Wu and Dalal.

## Adding a contrast method

1. Create a class in `colorimetry/contrast/` that extends `AbstractContrastMethod`, with its display name and symmetry, and write `fromLuminance`. A method that does not read only the luminance implements `ContrastMethod` directly. [Extending](docs/EXTENDING.md#creating-a-contrast-method) describes the class.
2. Give its source in the class Javadoc, and add it to [Contrast](docs/CONTRAST.md) with its formula and range.
3. Register the method in the static block of `ContrastRegistry`.
4. Run `./mvnw test`. `ContrastTests` picks up the new method automatically: it checks symmetry and finite results on sRGB colors, the contrast of a color with itself, the clamp of a negative Y and NaN. A method whose contrast of a color with itself is not 0 needs its value added to `aColorAgainstItselfHasNoContrast`.

## Adding a harmony

1. Create a class in `colorimetry/harmony/` that extends `AbstractHarmony`, with its native space, its display name and its members, the first with hue offset 0 and lightness mix 0. [Extending](docs/EXTENDING.md#creating-a-harmony) describes the class.
2. Give its source in the class Javadoc, or say that it is a convention, and add it to [Harmonies](docs/HARMONIES.md).
3. Register the harmony in the static block of `HarmonyRegistry`.
4. Run `./mvnw test`. `HarmonyTests` picks up the new harmony automatically: it checks the members against the offsets and mixes, the first member, and the hue and lightness of members mapped with `HuePreserving`. Add the name to the list in `theRegistryHoldsTheNineHarmonies`.

## Adding a mapping mode

1. Create a class in `colorimetry/mapping/` that implements `MappingMode`. [Extending](docs/EXTENDING.md#creating-a-mapping-mode) describes the class and the rules `map()` follows.
2. Register the mode in the static block of `MappingModeRegistry`.
3. Add a test class like `MappingModeTests`: from the golden samples of every registered space into every registered space, no input array is written, every finite result is inside the target's gamut, and finite input gives a finite result.
4. Time it against `Stepwise` with `MappingModeBenchmarkTest` (see [Testing](docs/TESTING.md#mappingmodebenchmarktest)).

## Adding a hue interpolation mode

1. Create a class in `colorimetry/interpolation/` that implements `HueInterpolation`, with a singleton instance, and write `arc()`. [Extending](docs/EXTENDING.md#creating-a-hue-interpolation-mode) describes the class and its rules.
2. Register the mode in the static block of `HueInterpolationRegistry`.
3. Add it to `MODES` in `HueInterpolationTests`, which must list the registry, with a row of `ARCS` for the differences of 0, 90, 179, 180, 181, -90, -180 and 270 degrees, and its range in `arcsStayInTheRangeOfTheirRule`. The test of an achromatic color, which keeps the other color's hue, covers every mode in `MODES`.

## Pull requests

- One feature per PR.
- Branch from `main`.
- Follow the [code style](docs/CODE_STYLE.md). A file holds at most 400 lines of code, comments and blank lines left out; split a file that would grow past it.
- Run `./mvnw test`. It must pass.
- Write a test for a general property once, over the registry. Select spaces by type (`instanceof RgbLike`, `XyzLike`, `LabLike`) and by metadata (`isCylindrical()`, `channelRole()`, `hueChannel()`, `radialChannel()`, `isChannelBounded()`, `isRangeNominal()`, `parentSpace()`, `acceptedParentType()`), never by display name, channel name or package.
- Keep specific tests for published reference values and documented facts.
- Run the test programs that cover what you changed, and check their output before submitting (see [Adding a color space](#adding-a-color-space), [Adding a grayscale method](#adding-a-grayscale-method) or [Adding a distance metric](#adding-a-distance-metric)).
- If the change can affect speed or allocation (conversion code, a space's math, gamut mapping), run the benchmarks before and after the change on the same machine, one case per JVM with `--per-case` (see [Reading and comparing benchmark results](docs/TESTING.md#reading-and-comparing-benchmark-results)). Put both results in the PR description, and do not commit them.
- Describe what was changed and why in the PR description.

## Releasing

1. Set the version in `pom.xml`.
2. Regenerate the public API baseline with the release's version: `./mvnw test-compile exec:java -Dexec.mainClass=colorimetry_test.utils.PublicApi -Dexec.args="src/test/resources/api/public-api.txt X.Y.Z"`. Between releases `PublicApiTests` fails on any change to a public type or to a public or protected member, so a commit that changes the API on purpose updates the baseline itself, as one that alters results rewrites the golden snapshot (described under [Unit tests](docs/TESTING.md#unit-tests)).
3. Commit the changes as "release: X.Y.Z". Run `./mvnw clean install -DexcludedTestGroups=` on JDK 11 in a clean clone of that commit, so that no ignored or untracked file takes part. It runs every test, the [slow tests](docs/TESTING.md#slow-tests) included, and builds the Javadoc; it must pass before the tag. JitPack builds with `-DskipTests` (see `jitpack.yml`), so this is the only run of the tests before the release is published.
4. Tag the commit with an annotated tag and push both: `git tag -a vX.Y.Z -m "release: X.Y.Z"`, then `git push origin main` and `git push origin vX.Y.Z`.
5. Check the JitPack build log at `https://jitpack.io/com/github/PedroFellipeAntunes/Colorimetry-java/vX.Y.Z/build.log`: Maven 3.9.16, Java 11, BUILD SUCCESS, and the jar, sources jar, javadoc jar and pom among the build artifacts.

## Further reading

- [Extending](docs/EXTENDING.md): how to create a color space, a grayscale method, a distance metric, a contrast method, a harmony, a mapping mode or a hue interpolation mode, one section each.
- [Code style](docs/CODE_STYLE.md): formatting rules, section headers and comment conventions.
- [Architecture](docs/ARCHITECTURE.md): the conversion pipeline, gamut mapping and the internal design.
- [Testing](docs/TESTING.md): every test program, what it does and how to run it.
