# Colorimetry

<p align="center"><img src="images/logo.jpg" alt="Colorimetry Logo" /></p>

<p align="center"><a href="https://jitpack.io/#PedroFellipeAntunes/Colorimetry-java"><img src="https://jitpack.io/v/PedroFellipeAntunes/Colorimetry-java.svg" alt="JitPack" /></a></p>

Colorimetry is a Java library that converts a color from any of its color spaces to any other, through a tree of spaces rooted at CIE XYZ E. It also turns colors gray with several grayscale methods, interpolates between colors along a chosen hue path, builds color harmonies, measures how far apart two colors are, with color-difference formulas such as CIEDE2000 or with generic distance metrics, and measures the contrast between two colors, such as the WCAG 2.1 contrast ratio.

The sRGB gamut drawn in every space of the library ([Color spaces](docs/COLOR_SPACES.md) explains how each is drawn):

<p align="center"><img src="images/gamut.jpg" alt="The sRGB gamut in each of the 62 registered color spaces" /></p>

## Installation

With JitPack, add the repository and the dependency to your `pom.xml`:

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

Or clone the repository and install it locally:

```shell
git clone https://github.com/PedroFellipeAntunes/Colorimetry-java.git
cd Colorimetry-java
./mvnw install
```

Colorimetry requires Java 11 or later.

## Quick start

```java
import colorimetry.ValidationMode;
import colorimetry.bridge.ColorAwt;
import colorimetry.bridge.ColorHex;
import colorimetry.value.ColorValue;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.perceptual.Oklab;

// Create a color in any space from its native values
ColorValue sky = ColorValue.of(Hsb.INSTANCE, 210, 80, 90);

// Convert it to any other space; the result holds that space's native values
ColorValue lab = sky.to(CieLab.INSTANCE);
double lightness = lab.get(0); // L* in [0, 100]
double greenRed = lab.get(1); // a*, nominal range [-93.5396, 93.5396]

// Or create a color from normalized values in [0, 1], without knowing the ranges
ColorValue color = ColorValue.ofNormalized(Oklab.INSTANCE, 0.7, 0.5, 0.3);

// Alpha is carried through conversions unchanged
ColorValue semi = ColorValue.of(Hsb.INSTANCE, new double[]{210, 80, 90}, 0.5);
double alpha = semi.alpha(); // 0.5

// Hex output works from any space; parsing always gives sRGB
String hex = ColorHex.toHex(sky); // "#2E8AE6"
ColorValue fromHex = ColorHex.parse("#FF6600"); // always sRGB; null for text it cannot read

// java.awt.Color bridge
java.awt.Color awt = ColorAwt.toAWT(sky);
ColorValue back = ColorAwt.fromAWT(awt);

```

## Converting colors

`to(targetSpace)` converts a color, as in the example above. All color spaces form a tree rooted at `XyzE` (CIE XYZ E, with Illuminant E). Each space declares its parent and converts between its own raw values and the parent's with `toParent()` and `fromParent()`. A conversion walks the tree from the source to the target. On the way, a color that falls outside the gamut of a bounded space is mapped into it; `to(targetSpace, HuePreserving.INSTANCE)` instead keeps its OkLCh hue and lightness and reduces its chroma. The [hierarchy tree](docs/COLOR_SPACES.md#hierarchy) shows every space and its parent. [Architecture](docs/ARCHITECTURE.md) describes the conversion pipeline and gamut mapping.

An OkLCh disc mapped into sRGB by each mapping mode:

<p align="center"><img src="images/mapping-disc.jpg" alt="An OkLCh disc mapped into sRGB by Stepwise and HuePreserving, with the hue shift of Stepwise" /></p>

### Grayscale

`toGrayscale(method)` gives the gray of a color with a grayscale method, in the color's own space. [Grayscale](docs/GRAYSCALE.md) lists every method with its native space and formula.

```java
import colorimetry.grayscale.luma.Bt709Luma;

// The gray stays in the color's own space
ColorValue gray = sky.toGrayscale(Bt709Luma.INSTANCE);
```

## Comparing colors

### Distance

A color-difference formula converts both colors into its native space, whatever their spaces; a generic metric computes in the first color's space. [Distance metrics](docs/DISTANCE_METRICS.md) lists every metric with its native space, symmetry and source.

```java
import colorimetry.metric.Ciede2000;
import colorimetry.metric.Euclidean;
import colorimetry.spaces.rgb.Bt709;

ColorValue sea = ColorValue.of(Bt709.INSTANCE.gamma(), 20, 110, 160);

// CIEDE2000 converts both colors into CIE Lab
double deltaE = sky.distance(sea, Ciede2000.INSTANCE);

// A generic metric needs both colors in one space
double euclidean = sky.to(Oklab.INSTANCE).distance(sea.to(Oklab.INSTANCE), Euclidean.INSTANCE);
```

### Contrast

A contrast method compares the luminances of two colors in any spaces. [Contrast](docs/CONTRAST.md) lists every method with its formula, range and source.

```java
import colorimetry.contrast.Wcag21;

// The WCAG 2.1 contrast ratio runs from 1 to 21
double ratio = sea.contrast(ColorHex.parse("#FFFFFF"), Wcag21.INSTANCE);
```

The contrast of seven color pairs by every method; red on a green of the same luminance gives a WCAG 2.1 ratio of 1.003:

<p align="center"><img src="images/contrast.png" alt="Seven color pairs as text on a background, with their WCAG 2.1, L* Difference, Weber and Michelson contrast" /></p>

## Building palettes

### Interpolation

`lerp` interpolates in the first color's space. A hue takes the shorter arc unless a hue mode picks another, and a gray takes the other color's hue.

```java
import colorimetry.interpolation.Longer;
import colorimetry.spaces.perceptual.Oklch;

ColorValue middle = sky.to(Oklch.INSTANCE).lerp(sea.to(Oklch.INSTANCE), 0.5);

// Longer, Increasing or Decreasing, as in CSS Color 4
ColorValue around = sky.to(Oklch.INSTANCE).lerp(sea.to(Oklch.INSTANCE), 0.5, Longer.INSTANCE);
```

Blue, sRGB (0, 60, 255), to yellow, sRGB (255, 220, 0), interpolated with `lerp` in seven spaces. In CIE LCh and OkLCh most intermediate colors lie outside sRGB (879 and 812 of 1,001 samples), so they are mapped into sRGB to be drawn: the break in CIE LCh and the bend in OkLCh are those mapped colors.

<p align="center"><img src="images/interpolation.png" alt="Blue, sRGB (0, 60, 255), to yellow, sRGB (255, 220, 0), interpolated in sRGB, BT.709 Linear, HSB, CIE Lab, CIE LCh, Oklab and OkLCh" /></p>

### Harmonies

A harmony rotates the hue in OkLCh; a member outside sRGB keeps its hue and lightness and gives up chroma. [Harmonies](docs/HARMONIES.md) lists every harmony with its members, source and mapping.

```java
import colorimetry.harmony.Triadic;
import java.util.List;

// sea first, then the hues 120 and 240 degrees away
List<ColorValue> triad = sea.harmony(Triadic.INSTANCE);
```

Every harmony of sRGB (230, 96, 40). The hue harmonies are joined by their shape on the OkLCh hue circle, and the lightness harmonies sit on a lightness line at the color's hue; the color is the square:

<p align="center"><img src="images/harmonies.png" alt="The nine harmonies of one orange color" /></p>

## Validation

`ValidationMode` sets how a color handles invalid or incompatible input, such as an out-of-range value on a bounded channel or an operation between colors in different spaces. Each color carries its own mode, chosen when it is created. The default lets such input through unchanged. `RESOLVE` corrects from the space's own bounds and midpoint (`getMidPoint()`): it drops extra values, fills a missing channel from the midpoint, moves infinity in a bounded channel to that bound, and replaces NaN, or infinity in an unbounded channel, with the midpoint's channel. It throws only when nothing can be read, as for unreadable hex text. `ERROR` throws for all of these. The mode never affects an unbounded channel, such as CIE Lab a\* or b\*. `ERROR` and `RESOLVE` also handle values inside every channel's range that are not colors, as in HCB (see [Gamut of a space](docs/ARCHITECTURE.md#gamut-of-a-space)). The factor t of `lerp` follows the mode too: `NONE` uses it as given, so a t outside [0, 1] extrapolates past either color, `RESOLVE` clamps it to [0, 1] and `ERROR` throws; a t that is not finite gives NaN under `NONE`, is read as 1, 0 or 0.5 (for positive infinity, negative infinity and NaN) under `RESOLVE`, and throws under `ERROR`.

The mode governs input, not results. `to`, `to(target, mode)`, `harmony` and `toGrayscale` map their result into the target's gamut with their mapping mode under every validation mode: a conversion has no result without gamut mapping, and applying the validation mode there would force every caller into `RESOLVE`. Programming errors throw in every mode: a null argument or an array of the wrong length throws `IllegalArgumentException`, a channel index out of range throws `IndexOutOfBoundsException`, and a space with an invalid definition, such as a channel whose maximum is not above its minimum or RGB primaries on one line, throws `IllegalArgumentException` when it is built.

```java
// Resolve issues silently (clamps values, converts spaces, etc.)
ColorValue resolved = ColorValue.of(ValidationMode.RESOLVE, Hsb.INSTANCE, 210, 120, 90); // saturation 100
// Or throw an exception on invalid input
ColorValue strict = ColorValue.of(ValidationMode.ERROR, Hsb.INSTANCE, 210, 80, 90);
// Disable (default, same as ColorValue.of(space, values))
ColorValue loose = ColorValue.of(ValidationMode.NONE, Hsb.INSTANCE, 210, 80, 90);
// Conversions, lerp, grayscale and harmonies keep the mode; withMode revalidates with another one
ColorValue checked = loose.withMode(ValidationMode.ERROR);
// Hex parsing with a mode: NONE returns null for text it cannot read, RESOLVE and ERROR throw
ColorValue parsed = ColorHex.parse(ValidationMode.ERROR, "#FF6600");
```

## Documentation

Reference:

- [Color spaces](docs/COLOR_SPACES.md): every space with its channels, ranges and sources.
- [Grayscale](docs/GRAYSCALE.md): the formula and source of every method.
- [Distance metrics](docs/DISTANCE_METRICS.md): the native space, symmetry and source of every metric.
- [Contrast](docs/CONTRAST.md): the formula, range, symmetry and source of every contrast method.
- [Harmonies](docs/HARMONIES.md): the members and source of every harmony.

Developing:

- [Extending](docs/EXTENDING.md): how to create a color space, a grayscale method, a distance metric, a contrast method, a harmony, a mapping mode or a hue interpolation mode.
- [Contributing](CONTRIBUTING.md): how to report bugs, add spaces, methods, metrics, contrast methods or harmonies, and submit pull requests.
- [Code style](docs/CODE_STYLE.md): formatting rules and comment conventions.
- [Architecture](docs/ARCHITECTURE.md): the conversion pipeline, the domain rules and gamut mapping.
- [Testing](docs/TESTING.md): the unit tests (`./mvnw test`) and the test programs, with their arguments and examples.
