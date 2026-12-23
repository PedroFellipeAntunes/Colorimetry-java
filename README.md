# Colorimetry

<p align="center">
  <img src="/images/logo.jpg" alt="Colorimetry Logo" />
</p>

<p align="center">
  <a href="https://jitpack.io/#PedroFellipeAntunes/Colorimetry-java">
    <img src="https://jitpack.io/v/PedroFellipeAntunes/Colorimetry-java.svg" alt="JitPack" />
  </a>
</p>

A Java library for color space conversion and grayscale transformation. Any color in any space can be converted to any other through a parent hierarchy rooted at CIE XYZ, and any color can be desaturated using many different grayscale methods.

## Table of contents

- [Installation](#installation)
- [Usage](#usage)
  - [Validation](#validation)
- [Color conversion](#color-conversion)
  - [Hierarchy](#hierarchy)
  - [Configurable parents](#configurable-parents)
  - [Creating a color space](#creating-a-color-space)
- [Grayscale](#grayscale)
  - [Creating a grayscale method](#creating-a-grayscale-method)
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
double greenRed = lab.get(1); // a* in [-128, 127]

// Or create with normalized 0-1 values without knowing each space's ranges
ColorValue color = ColorValue.ofNormalized(Oklab.INSTANCE, 0.7, 0.5, 0.3);

// Alpha support - carried through conversions unchanged
ColorValue semi = ColorValue.of(Hsb.INSTANCE, new double[]{210, 80, 90}, 0.5);
double alpha = semi.alpha(); // 0.5

// Hex - from any space
String hex = ColorHex.toHex(sky); // "#2E8AE6"
ColorValue fromHex = ColorHex.parse("#FF6600"); // always BT.709 Gamma

// java.awt.Color bridge
java.awt.Color awt = ColorAwt.toAWT(sky);
ColorValue back = ColorAwt.fromAWT(awt);

// Grayscale - result stays in the same space
ColorValue gray = sky.toGrayscale(Bt709Luma.INSTANCE);
```

`ColorValue` stores colors in the native units of their space. HSB stores hue in degrees (0-360), saturation and brightness in percent (0-100). BT.709 Gamma stores channels as integers (0-255). CIE Lab stores L\* in 0-100 and a\*, b\* in -128 to 127. The `normalize` / `denormalize` methods provide a uniform 0-1 range when native units aren't needed.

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

### Hierarchy

All color spaces form a tree rooted at `Xyz` (CIE XYZ with Illuminant E). Each space declares its parent and implements `toParent()` / `fromParent()` to convert between its own raw values and the parent's raw values. Adding a new space requires only these two methods. It automatically works with every other space in the library.

```
CIE XYZ
├── CIE XYZ D65
│   ├── xyY
│   ├── BT.709 Linear  [bounded]
│   │   └── BT.709 Gamma  [bounded]
│   │       ├── CMY  [bounded]
│   │       │   └── CMYK  [bounded]
│   │       ├── RYB  [bounded]
│   │       ├── HSB  [bounded, cylindrical]
│   │       ├── HSL  [bounded, cylindrical]
│   │       ├── HSI  [bounded, cylindrical]
│   │       ├── HCB  [bounded, cylindrical]
│   │       ├── HCL  [bounded, cylindrical]
│   │       ├── HwB  [bounded, cylindrical]
│   │       └── HSP  [bounded, cylindrical]
│   ├── BT.601 Linear  [bounded]
│   │   └── BT.601 Gamma  [bounded]
│   │       └── HCY  [bounded, cylindrical]
│   ├── BT.2020 Linear  [bounded]
│   │   ├── BT.2020 Gamma  [bounded]
│   │   └── ICtCp
│   ├── Display P3 Linear  [bounded]
│   │   └── Display P3 Gamma  [bounded]
│   ├── Adobe RGB Linear  [bounded]
│   │   └── Adobe RGB Gamma  [bounded]
│   ├── EBU Tech 3213 Linear  [bounded]
│   │   └── EBU Tech 3213 Gamma  [bounded]
│   ├── SMPTE C Linear  [bounded]
│   │   ├── SMPTE C Gamma  [bounded]
│   │   └── SMPTE 240M  [bounded]
│   ├── DaVinci Wide Gamut
│   ├── CIE Luv
│   │   └── CIE LCHuv  [cylindrical]
│   │       ├── HSLuv  [cylindrical]
│   │       └── HPLuv  [cylindrical]
│   ├── LMS (HPE)
│   │   ├── IPT
│   │   └── IgPgTg
│   ├── OK Lab
│   │   ├── Ok HSL  [cylindrical]
│   │   ├── Ok HSV  [cylindrical]
│   │   └── OK LCh  [cylindrical]
│   ├── JzAzBz
│   │   └── JzCzHz  [cylindrical]
│   ├── XYB
│   ├── CAM16  [cylindrical]
│   │   └── CAM16 UCS
│   ├── CAM02  [cylindrical]
│   │   └── CAM02 UCS
│   ├── HCT  [cylindrical]
│   └── ZCAM  [cylindrical]
├── CIE XYZ D50
│   ├── ProPhoto RGB Linear  [bounded]
│   │   └── ProPhoto RGB Gamma  [bounded]
│   └── CIE Lab
│       ├── CIE LCh  [cylindrical]
│       └── MSH  [cylindrical]
├── CIE XYZ D60
│   ├── ACES 2065-1
│   └── ACEScg
└── CIE XYZ DCI
    └── DCI-P3 Linear  [bounded]
        └── DCI-P3 Gamma  [bounded]
```

### Configurable parents

Many spaces accept different parents via a static `of()` factory. This lets you attach the same model to different RGB primaries, XYZ illuminants, or Lab definitions:

```java
import colorimetry.spaces.cie.CieLch;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.rgb.Bt2020;

// HSB using BT.2020 primaries instead of the default BT.709
ColorSpace hsb2020 = Hsb.of(Bt2020.INSTANCE.gamma());
ColorValue color = ColorValue.of(hsb2020, 120, 80, 90);

// The CIE LCh polar form computed from OK Lab instead of CIE Lab
ColorSpace lchOfOklab = CieLch.of(Oklab.INSTANCE);
```

The accepted parent type is enforced at compile time via marker interfaces:

| Parent type | Implemented by | Factories |
|-------------|----------------|-----------|
| `RgbLike` | the linear and gamma variants of BT.709, BT.601, BT.2020, Display P3, DCI-P3, Adobe RGB, EBU Tech 3213, SMPTE C and ProPhoto RGB | `Hsb`, `Hsl`, `Hsi`, `Hcb`, `Hcl`, `Hcy`, `Hsp`, `Hwb`, `Cmy` |
| `XyzLike` | the adapted XYZ spaces (CIE XYZ D65, D50, D60 and DCI) | `CieLab`, `CieLuv`, `Xyy` |
| `LabLike` | CIE Lab, CIE Luv, OK Lab, JzAzBz | `CieLch`, `CieLchuv`, `Oklch`, `JzCzHz`, `Msh` |

A space built on its default parent has the plain display name; on any other parent the parent's name follows in parentheses, as `ColorSpace.nameWithParent` gives it: `Hsb.of(Bt2020.INSTANCE.gamma())` is "HSB (BT.2020 Gamma)". Every factory throws `IllegalArgumentException` for a null parent.

### Creating a color space

Extend `AbstractColorSpace`, describe the channels with a `ChannelLayout`, write the conversion to and from the parent, and register the space:

```java
import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.ChannelLayout;

public final class MySpace extends AbstractColorSpace {
    public static final MySpace INSTANCE = new MySpace();

    private MySpace() {
        super("My Space", Bt709.INSTANCE.gamma(),
            ChannelLayout.of(new String[] {"Hue", "Chroma", "Value"}, new double[] {0, 0, 0}, new double[] {360, 100, 100})
                .withHue(0, 1)
                .withBounded(true));
    }

    @Override
    public double[] toParent(double[] raw) {
        // Convert this space's raw values to the parent's raw values
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Convert the parent's raw values to this space's raw values
    }
}

ColorSpaceRegistry.INSTANCE.register(MySpace.INSTANCE);
```

Everything else comes from the name, the parent and the layout, and those methods are final: channel names and ranges, bounds, the hue and radial channels, `normalize` and `denormalize`, `formatRaw`, and the bound checks `isWithinBounds` and `clipToBounds` that gamut handling and `RESOLVE` use. `toParent` and `fromParent` return new arrays and never modify their argument.

The `ChannelLayout` methods each return a new layout:

- `withHue(hue, radial)` makes the space cylindrical; the hue channel is in degrees, starts at 0 and wraps.
- `withBounded(true)` gives the space a finite gamut to map into; without it the space is bounded when its parent is.
- `withBoundedChannels(...)` bounds only some channels (CAM16 bounds J and h but not C); without it every channel follows the space.
- `withClamped(...)` keeps channels inside [0, 1] when normalized, `withRounding()` shows raw values rounded, and `withShortNames(...)` replaces the short names derived from the full ones.

For a configurable parent, use the constructor that also takes the default parent and the accepted parent type: it names the space with `ColorSpace.nameWithParent`, rejects a null parent or one of the wrong type with `IllegalArgumentException`, and leaves the `of(parent)` factory a one-liner. `parentScale()` gives the parent's channel maximum, for conversions that read the parent's raw range.

A polar form of a Lab-like space (lightness, chroma, hue) extends `PolarLabSpace`, which fixes the conversion and the channel layout; the subclass gives only its name, parent, default parent, channel names and chroma maximum, as `CieLch`, `CieLchuv`, `Oklch` and `JzCzHz` do.

Implementing `ColorSpace` directly also works: the metadata methods are then written by hand, and the interface's defaults cover the rest (bounds inherited from the parent, `isWithinBounds`, `clipToBounds`, the midpoint).

## Grayscale

Each grayscale method declares a native color space and a core operation that zeroes chromatic channels. The interface handles conversion to/from the native space automatically. The result stays in the original color space:

```
ColorValue ──toGray(space, raw)──▷ Gray ColorValue (same space)
```

Each method uses the color space that natively represents its concept. BT.709 Luma uses BT.709 Gamma (weighted average of gamma-encoded channels), Relative Luminance uses linear RGB (linearized channels), CIE L\* Lightness uses CIE Lab (extracts L\*), HSP Perceived Brightness uses HSP (extracts P).

### Creating a grayscale method

Extend `AbstractGrayscale` (package `colorimetry.grayscale`), which converts to and from the native space, and register it:

```java
public final class MyGrayscale extends AbstractGrayscale {
    public static final MyGrayscale INSTANCE = new MyGrayscale();

    private MyGrayscale() {
        super(Oklab.INSTANCE, "My Method");  // space where the operation is defined
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        return new double[] {raw[0], 0.0, 0.0};  // zero chromatic channels
    }
}

GrayscaleRegistry.INSTANCE.register(MyGrayscale.INSTANCE);
```

## Reference

- [Color spaces](docs/COLOR_SPACES.md) - full catalog with channels, ranges, and sources for all spaces.
- [Grayscale methods](docs/GRAYSCALE_METHODS.md) - formulas and sources for all methods.
- [Contributing](CONTRIBUTING.md) - how to add new spaces, methods, and submit PRs.
- [Code style](docs/CODE_STYLE.md) - formatting rules and comment conventions.
- [Architecture](docs/ARCHITECTURE.md) - conversion pipeline and gamut mapping internals.
- [Testing](docs/TESTING.md) - unit tests (`mvn test`), all test programs, arguments, and usage examples.
