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
  - [Hierarchy](#hierarchy)
  - [Display names](#display-names)
  - [Configurable parents](#configurable-parents)
  - [Domain of a conversion](#domain-of-a-conversion)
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

Some ranges are not defined by the model: the opponent and chroma channels of the perceptual spaces (CIE Lab a\*, b\* and C, Oklab, Jzazbz, ICtCp, IPT, IgPgTg, XYB, the CAMs and their UCS forms, MSH's magnitude) span the extent of the 8-bit sRGB cube in that space, rounded outward to 4 decimals. `isRangeNominal(i)` is true for these channels; they are never bounded. The [color space catalog](docs/COLOR_SPACES.md) lists every range.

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

Unbounded channels (like CIE Lab a\*/b\*) are never affected regardless of mode. A NaN or infinite value is rejected by `ERROR` when the color is created; in `NONE` and `RESOLVE` it gives NaN in every channel of a conversion.

## Color conversion

Conversions are automatic. Call `.to(targetSpace)` and the library handles the rest, walking the hierarchy tree and applying gamut mapping when needed:

```java
ColorValue sky = ColorValue.of(Hsb.INSTANCE, 210, 80, 90);
ColorValue lab = sky.to(CieLab.INSTANCE);
ColorValue ok = lab.to(Oklab.INSTANCE);
```

### Hierarchy

All color spaces form a tree rooted at `XyzE` (CIE XYZ E, with Illuminant E). Each space declares its parent and converts between its own raw values and the parent's with `toParent()` / `fromParent()`. Adding a new space requires only these two conversions. It automatically works with every other space in the library.

```
CIE XYZ E
├── CIE XYZ D65
│   ├── xyY
│   ├── BT.709 Linear  [bounded]
│   │   ├── sRGB  [bounded]
│   │   │   ├── CMY  [bounded]
│   │   │   │   └── CMYK  [bounded]
│   │   │   ├── RYB  [bounded]
│   │   │   ├── HSB  [bounded, cylindrical]
│   │   │   ├── HSL  [bounded, cylindrical]
│   │   │   ├── HSI  [bounded, cylindrical]
│   │   │   ├── HCB  [bounded, cylindrical]
│   │   │   ├── HCL  [bounded, cylindrical]
│   │   │   ├── HWB  [bounded, cylindrical]
│   │   │   └── HSP  [bounded, cylindrical]
│   │   └── XYB
│   ├── BT.601 Linear  [bounded]
│   │   └── BT.601 Gamma  [bounded]
│   │       └── HCY  [bounded, cylindrical]
│   ├── BT.2020 Linear  [bounded]
│   │   ├── BT.2020 Gamma  [bounded]
│   │   └── ICtCp
│   ├── Display P3 Linear  [bounded]
│   │   └── Display P3 Gamma  [bounded]
│   ├── Adobe RGB (1998) Linear  [bounded]
│   │   └── Adobe RGB (1998) Gamma  [bounded]
│   ├── EBU Tech. 3213 Linear  [bounded]
│   │   └── EBU Tech. 3213 Gamma  [bounded]
│   ├── SMPTE C Linear  [bounded]
│   │   ├── SMPTE C Gamma  [bounded]
│   │   └── SMPTE 240M  [bounded]
│   ├── DaVinci Wide Gamut
│   ├── CIE Luv
│   │   └── CIE LCHuv  [cylindrical]
│   │       ├── HSLuv  [bounded, cylindrical]
│   │       └── HPLuv  [cylindrical]
│   ├── LMS HPE D65
│   ├── IPT
│   ├── IgPgTg
│   ├── Oklab
│   │   ├── Okhsl  [cylindrical]
│   │   ├── Okhsv  [cylindrical]
│   │   └── OkLCh  [cylindrical]
│   ├── Jzazbz
│   │   └── JzCzHz  [cylindrical]
│   ├── CAM16  [cylindrical]
│   │   └── CAM16-UCS
│   ├── CIECAM02  [cylindrical]
│   │   └── CAM02-UCS
│   ├── HCT  [cylindrical]
│   └── ZCAM  [cylindrical]
├── CIE XYZ D50
│   ├── ROMM RGB Linear  [bounded]
│   │   └── ROMM RGB Gamma  [bounded]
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

### Display names

A space's display name is the form its defining source prints, so lookups by name and `toString` use it: Oklab, OkLCh, Okhsl, Okhsv, Jzazbz, CIECAM02, CAM02-UCS, CAM16-UCS, Adobe RGB (1998), ROMM RGB, EBU Tech. 3213, HWB. A subscript in the source is written as a lowercase letter (ICtCp, IgPgTg, Jzazbz). Names whose source does not name the space (JzCzHz, DCI-P3) or that the library defines keep the library's name. A name says what the space holds: "sRGB" is the BT.709 primaries with the sRGB curve (`Bt709.INSTANCE.gamma()`), "CIE XYZ E" the root, "LMS HPE D65" the Hunt-Pointer-Estevez cone space normalized to D65. Class names do not follow the display names (`Oklab`, `OkHsl`, `JzAzBz`, `Cam02`, `AdobeRgb`, `ProPhotoRgb`, `Hwb`).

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

// The CIE LCh polar form computed from Oklab instead of CIE Lab
ColorSpace lchOfOklab = CieLch.of(Oklab.INSTANCE);
```

The accepted parent type is enforced at compile time via marker interfaces:

| Parent type | Implemented by | Factories |
|-------------|----------------|-----------|
| `RgbLike` | the linear and gamma variants of BT.709 (sRGB), BT.601, BT.2020, Display P3, DCI-P3, Adobe RGB (1998), EBU Tech. 3213, SMPTE C and ROMM RGB; SMPTE 240M; ACES 2065-1, ACEScg and DaVinci Wide Gamut | `Hsb`, `Hsl`, `Hsi`, `Hcb`, `Hcl`, `Hcy`, `Hsp`, `Hwb`, `Cmy` |
| `XyzLike` | the adapted XYZ spaces (CIE XYZ D65, D50, D60 and DCI) | `CieLab`, `CieLuv`, `Xyy` |
| `LabLike` | CIE Lab, CIE Luv, Oklab, Jzazbz | `CieLch`, `CieLchuv`, `Oklch`, `JzCzHz`, `Msh` |

`RgbLike` gives `linear()`, `gamma()`, `linearMatrix()` (linear RGB to the parent XYZ) and `lumaCoefficients()`: the luma weights a standard publishes (BT.601, BT.709, BT.2020, SMPTE C, SMPTE 240M), otherwise the Y row of `linearMatrix()`. A scene-linear space returns itself from both `linear()` and `gamma()`; SMPTE 240M's `linear()` is SMPTE C Linear. `XyzLike` gives `referenceWhite()` and `whiteChromaticity()`, the white's x and y (the literal values of the standard for the adapted spaces). `LabLike` gives `chromaExtent()` and `magnitudeExtent()`, the largest chroma and magnitude of the 8-bit sRGB cube in the space, which set the chroma range of its polar forms and the magnitude range of MSH.

A space built on its default parent has the plain display name; on any other parent the parent's name follows in parentheses, as `ColorSpace.nameWithParent` gives it: `Hsb.of(Bt2020.INSTANCE.gamma())` is "HSB (BT.2020 Gamma)", `CieLch.of(Oklab.INSTANCE)` is "CIE LCh (Oklab)". Every factory throws `IllegalArgumentException` for a null parent.

CIE Lab and CIE Luv on a white other than their default keep the default white's ranges, which are not measured for that white and are not flagged nominal. The 8-bit sRGB cube exceeds them on a\* by 5.02% (D65), 3.72% (D60) and 9.62% (DCI) in CIE Lab, and on u\* by 0.015% (D50), 0.094% (D60) and 0.44% (DCI) in CIE Luv; b\* and v\* stay inside.

### Domain of a conversion

Every space answers the same way where its formulas stop holding:

- A NaN or infinite channel gives NaN in every channel, in `toParent`, `fromParent` and the converter.
- In a cylindrical space, a negative radial value is the same color as |radial| at hue + 180 degrees.
- A cylindrical color within 1e-9 of the channel's range of the achromatic axis is achromatic: its radial channel goes to the nearest achromatic end and its hue to 0. Which channels count follows from their roles (`ChannelRole`): a radial at 0, a saturation at a lightness end or a value minimum, a magnitude at its minimum, whiteness plus blackness at the maximum. Radial values a model gives grays (CAM16 white chroma 1.71, ZCAM white colorfulness 0.379) are far above that and stay.
- Lightness below a model's domain gives black (J < 0 in CIECAM02 and CAM16, J' < 0 in their UCS forms, |L\*| below 1e-7 in CIE Luv).
- An input with no color gives NaN in every channel, stated in the Javadoc of the space under "Domain of the inverse": J' at or past 100 + 1 / c1 in CAM02-UCS and CAM16-UCS, a PQ value past the curve's limit in ICtCp, Jzazbz, JzCzHz and ZCAM, and RGB outside [0, 255] with no RYB solution, such as (300, -255, -150).

### Creating a color space

Extend `AbstractColorSpace`, describe the channels with a `ChannelLayout`, write the conversion to and from the parent, and register the space:

```java
import colorimetry.ChannelRole;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

public final class MySpace extends AbstractColorSpace {
    public static final MySpace INSTANCE = new MySpace();

    private MySpace() {
        super("My Space", Bt709.INSTANCE.gamma(), ChannelLayout.of(
            Channel.of("Hue", 0, 360).withRole(ChannelRole.HUE).withBound(),
            Channel.of("Chroma", 0, 100).withRole(ChannelRole.RADIAL).withBound(),
            Channel.of("Value", 0, 100).withRole(ChannelRole.VALUE).withBound()));
    }

    @Override
    protected double[] convertToParent(double[] raw) {
        // Convert this space's raw values to the parent's raw values
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        // Convert the parent's raw values to this space's raw values
    }
}

ColorSpaceRegistry.INSTANCE.register(MySpace.INSTANCE);
```

`toParent` and `fromParent` are final: they apply the rules of [Domain of a conversion](#domain-of-a-conversion) (non-finite input, negative radial values, the achromatic rule) and call `convertToParent` and `convertFromParent`, which receive only finite values. Both return new arrays and never modify their argument.

Everything else comes from the name, the parent and the layout, and those methods are final: channel names and ranges, bounds, channel roles and the hue and radial channels, `normalize` and `denormalize`, `formatRaw`, and the bound checks `isWithinBounds` and `clipToBounds` that gamut handling and `RESOLVE` use.

A `ChannelLayout` is one `Channel` per channel. Each `with` method of `Channel` returns a new channel:

- `withRole(role)` places the channel: `HUE` (in degrees, starts at 0 and wraps) and one radial role (`RADIAL`, `SATURATION` or `INCLINATION`) make the space cylindrical; `LIGHTNESS`, `VALUE`, `WHITENESS`, `BLACKNESS` and `MAGNITUDE` tell the achromatic rule and gamut mapping where the achromatic axis is. `ChannelLayout.of` rejects inconsistent roles (a role twice, a radial channel without a hue, a saturation without exactly one lightness or value, whiteness without blackness).
- `withBound()` limits the channel to its range; the space is bounded, with a gamut that conversions map into, when every channel is.
- `withNominalRange()` marks a range measured rather than defined by the model; such a channel is never bounded.
- `withRounding()` shows raw values rounded (every channel of a layout must agree), and `withShortName(...)` replaces the short name derived from the full one.

For a configurable parent, use the constructor that also takes the default parent and the accepted parent type: it names the space with `ColorSpace.nameWithParent`, rejects a null parent or one of the wrong type with `IllegalArgumentException`, and leaves the `of(parent)` factory a one-liner. `parentToUnit(parentRaw)` and `unitToParent(unit)` map the parent's values to `[0, 1]` by each parent channel's range and back, for models defined on unit values.

A polar form of a Lab-like space (lightness, chroma, hue) extends `PolarLabSpace`, which fixes the conversion and the channel layout; the subclass gives only its name, parent, default parent and channel names, as `CieLch`, `CieLchuv`, `Oklch` and `JzCzHz` do. The chroma range is the parent's `chromaExtent()`.

A space whose inverse is costly outside its gamut can override `isWithinBoundsFromParent(parentRaw, absoluteTolerance, rangeTolerance)`, which gamut mapping asks at every bisection step. By default it is `isWithinBounds(fromParent(parentRaw), ...)`; RYB answers with its Newton iteration alone.

Implementing `ColorSpace` directly also works: the metadata methods are then written by hand, and the interface's defaults cover the rest (bounds inherited from the parent, channel roles from `isCylindrical`, `hueChannel` and `radialChannel`, `isWithinBounds`, `clipToBounds`, the midpoint). The domain rules are then the implementation's own.

## Grayscale

Each grayscale method declares a native color space and a core operation that zeroes chromatic channels. The interface handles conversion to/from the native space automatically. The result stays in the original color space:

```
ColorValue ──toGray(space, raw)──▷ Gray ColorValue (same space)
```

Each method uses the color space that natively represents its concept. BT.709 Luma uses sRGB (weighted average of gamma-encoded channels), Relative Luminance uses BT.709 Linear (the Y of linear light), CIE L\* Lightness uses CIE Lab (extracts L\*), HSP Perceived Brightness uses HSP (extracts P).

### Creating a grayscale method

Extend `AbstractGrayscale` (package `colorimetry.grayscale`), which converts to and from the native space, and register it. A method that keeps one channel of its native space extends `ChannelGrayscale` instead:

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
