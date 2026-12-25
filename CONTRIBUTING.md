# Contributing to Colorimetry

## Table of contents

- [Reporting bugs](#reporting-bugs)
- [Suggesting features](#suggesting-features)
- [Setup](#setup)
- [Adding a color space](#adding-a-color-space)
- [Adding a grayscale method](#adding-a-grayscale-method)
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
3. Run `mvn test`. The unit tests pick up the new space automatically. They check its round-trip accuracy, parent chain, name, channel roles, nominal ranges, non-finite input, validation and hex output. For a cylindrical space they also check the hue and radial channels, hue wrapping and the radial channel at black and white.
   - A radial channel that the model's source defines as 0 for every neutral color is declared with `Channel.withZeroOnAchromaticAxis()` (see [Extending](docs/EXTENDING.md#channel-layout)), and the tests then check it is 0 at white.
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

## Releasing

1. Set the version in `pom.xml`.
2. Check that the release's golden entries file, `src/test/resources/golden/entries-X.Y.Z.txt`, holds every changed, added and removed line with its reason, and that the release is the last of `GoldenConversionSnapshot.ENTRY_RELEASES` (the golden snapshot is described under [Unit tests](docs/TESTING.md#unit-tests)).
3. Regenerate the public API baseline with the release's version: `./mvnw test-compile exec:java -Dexec.mainClass=colorimetry_test.utils.PublicApi -Dexec.args="src/test/resources/api/public-api.txt X.Y.Z"`. Between releases `PublicApiTests` fails on any change to a public type or to a public or protected member, so a commit that changes the API on purpose updates the baseline itself, as it adds golden entries (described under [Unit tests](docs/TESTING.md#unit-tests)).
4. Run `./mvnw clean install` on JDK 11. It runs the tests and builds the Javadoc. JitPack builds with `-DskipTests` (see `jitpack.yml`), so this is the only run of the tests before the release is published.
5. Tag the commit `vX.Y.Z` and push the tag: `git tag vX.Y.Z`, then `git push origin vX.Y.Z`.
6. Check the JitPack build log at `https://jitpack.io/com/github/PedroFellipeAntunes/Colorimetry-java/vX.Y.Z/build.log`.

## Further reading

- [Extending](docs/EXTENDING.md): how to create a color space or a grayscale method.
- [Code style](docs/CODE_STYLE.md): formatting rules, section headers and comment conventions.
- [Architecture](docs/ARCHITECTURE.md): the conversion pipeline, gamut mapping and the internal design.
- [Testing](docs/TESTING.md): every test program, what it does and how to run it.
