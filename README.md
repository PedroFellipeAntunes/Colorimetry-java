# Colorimetry

<p align="center">
  <img src="/images/logo.jpg" alt="Colorimetry Logo" />
</p>

<p align="center">
  <a href="https://jitpack.io/#PedroFellipeAntunes/Colorimetry-java">
    <img src="https://jitpack.io/v/PedroFellipeAntunes/Colorimetry-java.svg" alt="JitPack" />
  </a>
</p>

A Java library for color space conversion and grayscale transformation. Any color in any space can be converted to any other through a parent hierarchy rooted at CIE XYZ E, and any color can be desaturated using many different grayscale methods.

## Table of contents

- [Installation](#installation)
- [Usage](#usage)
  - [Validation](#validation)
- [Color conversion](#color-conversion)
- [Grayscale](#grayscale)
- [Reference](#reference)

## Installation

### JitPack

Add the JitPack repository and the dependency to your `pom.xml`:

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<dependency>
    <groupId>com.github.PedroFellipeAntunes</groupId>
    <artifactId>Colorimetry-java</artifactId>
    <version>LATEST</version>
</dependency>
```

### Manual

Clone the repository and install locally:

```shell
git clone https://github.com/PedroFellipeAntunes/Colorimetry-java.git
cd Colorimetry-java
mvn install
```

Requires Java 11+.

## Usage

```java
import colorimetry.ValidationMode;
import colorimetry.bridge.ColorAwt;
import colorimetry.bridge.ColorHex;
import colorimetry.value.ColorValue;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.grayscale.luma.Bt709Luma;

// Create a color in any space using its native values
ColorValue sky = ColorValue.of(Hsb.INSTANCE, 210, 80, 90);

// Convert to any other space - the result uses that space's native values
ColorValue lab = sky.to(CieLab.INSTANCE);
double lightness = lab.get(0); // L* in [0, 100]
double greenRed = lab.get(1); // a*, nominal range [-93.5396, 93.5396]

// Or create with normalized 0-1 values without knowing each space's ranges
ColorValue color = ColorValue.ofNormalized(Oklab.INSTANCE, 0.7, 0.5, 0.3);

// Alpha support - carried through conversions unchanged
ColorValue semi = ColorValue.of(Hsb.INSTANCE, new double[]{210, 80, 90}, 0.5);
double alpha = semi.alpha(); // 0.5

// Hex - from any space
String hex = ColorHex.toHex(sky); // "#2E8AE6"
ColorValue fromHex = ColorHex.parse("#FF6600"); // always sRGB

// java.awt.Color bridge
java.awt.Color awt = ColorAwt.toAWT(sky);
ColorValue back = ColorAwt.fromAWT(awt);

// Grayscale - result stays in the same space
ColorValue gray = sky.toGrayscale(Bt709Luma.INSTANCE);
```

`ColorValue` stores colors in the native units of their space. HSB stores hue in degrees (0-360), saturation and brightness in percent (0-100). sRGB stores channels on 0-255, shown rounded. CIE Lab stores L\* in 0-100 and a\*, b\* without bounds. `toString` prints the space's display name, the values and the alpha, for example `sRGB[255.0, 0.0, 0.0] alpha=1.0`.

The `normalize` / `denormalize` methods give a uniform 0-1 scale when native units aren't needed. `normalize` maps every channel's `[min, max]` onto `[0, 1]` without clamping, so a value outside the range maps outside `[0, 1]`; the hue is a fraction of a turn. `denormalize` is its exact inverse and wraps the hue into `[0, 360)`.

### Validation

`ValidationMode` controls how the library handles invalid or incompatible input, such as out-of-range values on bounded channels or operations between colors in different spaces. Each color carries its own mode, chosen when it is created. By default, issues pass through silently, but you can change that:

```java
// Resolve issues silently (clamps values, converts spaces, etc.)
ColorValue resolved = ColorValue.of(ValidationMode.RESOLVE, Hsb.INSTANCE, 210, 120, 90); // saturation 100

// Or throw an exception on invalid input
ColorValue strict = ColorValue.of(ValidationMode.ERROR, Hsb.INSTANCE, 210, 80, 90);

// Disable (default, same as ColorValue.of(space, values))
ColorValue loose = ColorValue.of(ValidationMode.NONE, Hsb.INSTANCE, 210, 80, 90);

// Conversions, lerp and grayscale keep the mode; withMode revalidates with another one
ColorValue checked = loose.withMode(ValidationMode.ERROR);
```

Unbounded channels (like CIE Lab a\*/b\*) are never affected regardless of mode.

## Color conversion

Conversions are automatic. Call `.to(targetSpace)` and the library handles the rest, walking the hierarchy tree and applying gamut mapping when needed:

```java
ColorValue sky = ColorValue.of(Hsb.INSTANCE, 210, 80, 90);
ColorValue lab = sky.to(CieLab.INSTANCE);
ColorValue ok = lab.to(Oklab.INSTANCE);
```

All color spaces form a tree rooted at `XyzE` (CIE XYZ E, with Illuminant E). Each space declares its parent and converts between its own raw values and the parent's with `toParent()` / `fromParent()`. The [hierarchy tree](docs/COLOR_SPACES.md#hierarchy) shows every space and its parent; [Architecture](docs/ARCHITECTURE.md) describes the conversion pipeline and gamut mapping.

## Grayscale

`toGrayscale(method)` gives the gray of a color with a grayscale method; the result stays in the color's space. [Grayscale methods](docs/GRAYSCALE_METHODS.md) lists every method with its native space and formula.

## Reference

- [Color spaces](docs/COLOR_SPACES.md) - full catalog with channels, ranges, and sources for all spaces.
- [Grayscale methods](docs/GRAYSCALE_METHODS.md) - formulas and sources for all methods.
- [Extending](docs/EXTENDING.md) - how to create a color space or a grayscale method.
- [Contributing](CONTRIBUTING.md) - how to add new spaces, methods, and submit PRs.
- [Code style](docs/CODE_STYLE.md) - formatting rules and comment conventions.
- [Architecture](docs/ARCHITECTURE.md) - conversion pipeline and gamut mapping internals.
- [Testing](docs/TESTING.md) - unit tests (`mvn test`), all test programs, arguments, and usage examples.
