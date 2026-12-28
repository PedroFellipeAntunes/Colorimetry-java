# Colorimetry

<p align="center"><img src="/images/logo.jpg" alt="Colorimetry Logo" /></p>

<p align="center"><a href="https://jitpack.io/#PedroFellipeAntunes/Colorimetry-java"><img src="https://jitpack.io/v/PedroFellipeAntunes/Colorimetry-java.svg" alt="JitPack" /></a></p>

Colorimetry is a Java library that converts a color from any of its color spaces to any other, through a tree of spaces rooted at CIE XYZ E. It also turns colors gray with several grayscale methods, interpolates between colors along a chosen hue path, builds color harmonies, measures how far apart two colors are, with color-difference formulas such as CIEDE2000 or with generic distance metrics, and measures the contrast between two colors, such as the WCAG 2.1 contrast ratio.

The sRGB gamut drawn in every space of the library ([Color spaces](docs/COLOR_SPACES.md) explains how each is drawn):

<p align="center"><img src="images/gamut.jpg" alt="The sRGB gamut in each of the 62 color spaces" /></p>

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
ColorValue fromHex = ColorHex.parse("#FF6600"); // always sRGB

// java.awt.Color bridge
java.awt.Color awt = ColorAwt.toAWT(sky);
ColorValue back = ColorAwt.fromAWT(awt);

// Grayscale: the result stays in the same space
ColorValue gray = sky.toGrayscale(Bt709Luma.INSTANCE);
```

## Color conversion and grayscale

`to(targetSpace)` converts a color, as in the example above. All color spaces form a tree rooted at `XyzE` (CIE XYZ E, with Illuminant E). Each space declares its parent and converts between its own raw values and the parent's with `toParent()` and `fromParent()`. A conversion walks the tree from the source to the target. On the way, a color that falls outside the gamut of a bounded space is mapped into it; `to(targetSpace, HuePreserving.INSTANCE)` instead keeps its OkLCh hue and lightness and reduces its chroma. The [hierarchy tree](docs/COLOR_SPACES.md#hierarchy) shows every space and its parent. [Architecture](docs/ARCHITECTURE.md) describes the conversion pipeline and gamut mapping.

<p align="center"><img src="images/mapping-disc.jpg" alt="An OkLCh disc mapped into sRGB by Stepwise and HuePreserving, with the hue shift of Stepwise" /></p>

`toGrayscale(method)` gives the gray of a color with a grayscale method, in the color's own space. [Grayscale methods](docs/GRAYSCALE_METHODS.md) lists every method with its native space and formula.

## Distance, contrast, interpolation and harmonies

```java
import colorimetry.contrast.Wcag21;
import colorimetry.harmony.Triadic;
import colorimetry.interpolation.Longer;
import colorimetry.metric.Ciede2000;
import colorimetry.metric.Euclidean;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt709;
import java.util.List;

ColorValue sea = ColorValue.of(Bt709.INSTANCE.gamma(), 20, 110, 160);

// A color-difference metric converts both colors into its native space (CIE Lab here), whatever their spaces
double deltaE = sky.distance(sea, Ciede2000.INSTANCE);

// A generic metric computes in the first color's space, so give both colors the same space
double euclidean = sky.to(Oklab.INSTANCE).distance(sea.to(Oklab.INSTANCE), Euclidean.INSTANCE);

// A contrast method compares the luminances of two colors in any spaces: the WCAG 2.1 ratio runs from 1 to 21
double ratio = sea.contrast(ColorValue.of(Bt709.INSTANCE.gamma(), 255, 255, 255), Wcag21.INSTANCE);

// lerp interpolates in the first color's space; a hue takes the shorter arc, and a gray takes the other color's hue
ColorValue middle = sky.to(Oklch.INSTANCE).lerp(sea.to(Oklch.INSTANCE), 0.5);

// A hue mode picks another arc: Longer, Increasing or Decreasing, as in CSS Color 4
ColorValue around = sky.to(Oklch.INSTANCE).lerp(sea.to(Oklch.INSTANCE), 0.5, Longer.INSTANCE);

// A harmony rotates the hue in OkLCh; a member outside sRGB keeps its hue and lightness, giving up chroma
List<ColorValue> triad = sea.harmony(Triadic.INSTANCE); // sea first, then the hues 120 and 240 degrees away
```

The contrast of seven color pairs by every method; red on a green of the same luminance gives a WCAG 2.1 ratio of 1.003:

<p align="center"><img src="images/contrast.png" alt="Seven color pairs as text on a background, with their WCAG 2.1, L* Difference, Weber and Michelson contrast" /></p>

The same two colors interpolated with `lerp` in seven spaces:

<p align="center"><img src="images/interpolation.png" alt="Blue to yellow interpolated in sRGB, BT.709 Linear, HSB, CIE Lab, CIE LCh, Oklab and OkLCh" /></p>

Every harmony of sRGB (230, 96, 40), with its members on the OkLCh hue circle:

<p align="center"><img src="images/harmonies.png" alt="The nine harmonies of one orange color" /></p>

[Distance metrics](docs/DISTANCE_METRICS.md) lists every metric with its native space, symmetry and source, [Contrast](docs/CONTRAST.md) every contrast method with its formula, range and source, and [Harmonies](docs/HARMONIES.md) every harmony with its members, source and mapping.

## Validation

`ValidationMode` sets how a color handles invalid or incompatible input, such as an out-of-range value on a bounded channel or an operation between colors in different spaces. Each color carries its own mode, chosen when it is created. The default lets such input through unchanged. The mode never affects an unbounded channel, such as CIE Lab a\* or b\*. `ERROR` and `RESOLVE` also handle values inside every channel's range that are not colors, as in HCB (see [Gamut of a space](docs/ARCHITECTURE.md#gamut-of-a-space)). The factor t of `lerp` follows the mode too: `NONE` uses it as given, so a t outside [0, 1] extrapolates past either color, `RESOLVE` clamps it to [0, 1] and `ERROR` throws; a t that is not finite gives NaN under `NONE` and throws under the other two.

```java
// Resolve issues silently (clamps values, converts spaces, etc.)
ColorValue resolved = ColorValue.of(ValidationMode.RESOLVE, Hsb.INSTANCE, 210, 120, 90); // saturation 100
// Or throw an exception on invalid input
ColorValue strict = ColorValue.of(ValidationMode.ERROR, Hsb.INSTANCE, 210, 80, 90);
// Disable (default, same as ColorValue.of(space, values))
ColorValue loose = ColorValue.of(ValidationMode.NONE, Hsb.INSTANCE, 210, 80, 90);
// Conversions, lerp, grayscale and harmonies keep the mode; withMode revalidates with another one
ColorValue checked = loose.withMode(ValidationMode.ERROR);
```

## Documentation

- [Color spaces](docs/COLOR_SPACES.md): every space with its channels, ranges and sources.
- [Grayscale methods](docs/GRAYSCALE_METHODS.md): the formula and source of every method.
- [Distance metrics](docs/DISTANCE_METRICS.md): the native space, symmetry and source of every metric.
- [Contrast](docs/CONTRAST.md): the formula, range, symmetry and source of every contrast method.
- [Harmonies](docs/HARMONIES.md): the members and source of every harmony.
- [Extending](docs/EXTENDING.md): how to create a color space, a grayscale method, a distance metric, a contrast method, a harmony, a mapping mode or a hue interpolation mode.
- [Contributing](CONTRIBUTING.md): how to report bugs, add spaces, methods, metrics, contrast methods or harmonies, and submit pull requests.
- [Code style](docs/CODE_STYLE.md): formatting rules and comment conventions.
- [Architecture](docs/ARCHITECTURE.md): the conversion pipeline, the domain rules and gamut mapping.
- [Testing](docs/TESTING.md): the unit tests (`./mvnw test`) and the test programs, with their arguments and examples.
