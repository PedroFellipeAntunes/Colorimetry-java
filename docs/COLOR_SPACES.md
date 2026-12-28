# Color Spaces

Full catalog of the color spaces in Colorimetry. The first sections cover the hierarchy tree, display names, configurable parents and nominal ranges; the rest list the spaces by family.

In the tables:

- The Channels column shows each channel's short name, as the library returns it (`componentName(i, false)`). Where the source uses another symbol, the note under the table gives it.
- Ranges are the raw ranges of each channel. A range marked with \* is nominal (see [Nominal ranges](#nominal-ranges)).
- A hue is in degrees, in [0, 360).
- "Bounded" means the space has a gamut that conversions map into: every channel is limited to its range.

A `ColorValue` stores a color in the native units of its space. HSB stores the hue in degrees (0 to 360) and saturation and brightness in percent (0 to 100). sRGB stores channels in 0 to 255. CIE Lab stores L\* in 0 to 100 and a\* and b\* without bounds. `get()` and `get(i)` return each value formatted by the space: the RGB spaces on 0 to 255 (sRGB and the other display RGB spaces, linear and encoded, and RYB) round it to an integer, and every other space returns it as stored. `toString` prints the space's display name, the stored values and the alpha, for example `sRGB[255.0, 0.0, 0.0] alpha=1.0`, and `equals` compares the stored values.

Every 8-bit sRGB color, 16,777,216 of them, converted to each space without gamut mapping and drawn on its normalized channels, with a hue space in polar form. Each space is seen along the axis that shows its shape best. HPLuv's saturation exceeds 100 for most sRGB colors, so it is scaled by its 99.9th percentile over sRGB instead. CMYK has four channels, so K is drawn along the gray diagonal of C, M and Y.

The image shows the 62 registered spaces, those in `ColorSpaceRegistry`. The root, CIE XYZ E, is not registered, so it is neither counted nor drawn.

<p align="center"><img src="../images/gamut.jpg" alt="The sRGB gamut in each of the 62 registered color spaces" /></p>

Usage:

```java
import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

// A color in any space, from its native values
ColorValue orange = ColorValue.of(Bt709.INSTANCE.gamma(), 230, 96, 40);

// Converted to any other space: OkLCh[0.6514435116762761, 0.17949678951699086, 40.74401831572686]
ColorValue lch = orange.to(Oklch.INSTANCE);

// A space found in the registry by its display name, among the 62 registered spaces
ColorSpace lab = ColorSpaceRegistry.INSTANCE.getEntries().stream()
    .filter(space -> space.displayName().equals("CIE Lab"))
    .findFirst()
    .get();
```

## Table of contents

- [Hierarchy](#hierarchy)
- [Display names](#display-names)
- [Configurable parents](#configurable-parents)
- [Nominal ranges](#nominal-ranges)
- [XYZ](#xyz)
- [RGB](#rgb)
- [Subtractive and artistic](#subtractive-and-artistic)
- [Hue-based (cylindrical from RGB)](#hue-based-cylindrical-from-rgb)
- [CIE perceptual](#cie-perceptual)
- [LMS and derivatives](#lms-and-derivatives)
- [Modern perceptual](#modern-perceptual)
- [Color Appearance Models](#color-appearance-models)
- [Library-defined models](#library-defined-models)
- [Errata and divergences from the sources](#errata-and-divergences-from-the-sources)
- [Choices of the library](#choices-of-the-library)

## Hierarchy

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

## Display names

A space's display name is the form its defining source prints. Lookups by name and `toString` use it. A subscript in the source is written as a lowercase letter, as in ICtCp, IgPgTg and Jzazbz.

| Display name follows | Spaces |
|----------------------|--------|
| the form the source prints | Oklab, OkLCh, Okhsl, Okhsv, Jzazbz, CIECAM02, CAM16-UCS, Adobe RGB (1998), ROMM RGB, EBU Tech. 3213, HWB |
| the name the source gives, in the library's spelling | CIE Lab and CIE Luv (CIE 015:2018 names them the CIELAB and CIELUV colour spaces) |
| the library, because no checked source names the space | CIE LCh and CIE LCHuv (CIE 015:2018), MSH (Moreland 2009), HSB (Smith 1978 calls it HSV), HSL (Joblove and Greenberg 1978), CAM02-UCS (Luo et al. 2006), Display P3 (Apple) |
| the library, because the source gives no name | JzCzHz (Safdar 2017 gives no name to the polar form), DCI-P3 (RP 431-2 does not use the name) |
| the library, which defines the model | the [library-defined models](#library-defined-models) |

A name says what the space holds. "sRGB" is the BT.709 primaries with the sRGB curve (`Bt709.INSTANCE.gamma()`). "CIE XYZ E" is the root. "LMS HPE D65" is the Hunt-Pointer-Estevez cone space normalized to D65.

Class names do not follow the display names: `Oklab`, `OkHsl`, `JzAzBz`, `Cam02`, `AdobeRgb`, `ProPhotoRgb` and `Hwb` keep their form.

## Configurable parents

Many spaces accept different parents through a static `of()` factory. The same model can then sit on other RGB primaries, XYZ illuminants or Lab definitions. This section covers using them; [Configurable parents](EXTENDING.md#configurable-parents) in Extending covers creating one:

```java
import colorimetry.ColorSpace;
import colorimetry.spaces.cie.CieLch;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.rgb.Bt2020;
import colorimetry.value.ColorValue;

// HSB using BT.2020 primaries instead of the default BT.709
ColorSpace hsb2020 = Hsb.of(Bt2020.INSTANCE.gamma());
ColorValue color = ColorValue.of(hsb2020, 120, 80, 90);

// The CIE LCh polar form computed from Oklab instead of CIE Lab
ColorSpace lchOfOklab = CieLch.of(Oklab.INSTANCE);
```

Marker interfaces enforce the accepted parent type at compile time:

| Parent type | Implemented by | Factories |
|-------------|----------------|-----------|
| `RgbLike` | the linear and gamma variants of BT.709 (sRGB), BT.601, BT.2020, Display P3, DCI-P3, Adobe RGB (1998), EBU Tech. 3213, SMPTE C and ROMM RGB; SMPTE 240M; ACES 2065-1, ACEScg and DaVinci Wide Gamut | `Hsb`, `Hsl`, `Hsi`, `Hcb`, `Hcl`, `Hcy`, `Hsp`, `Hwb`, `Cmy` |
| `XyzLike` | the adapted XYZ spaces (CIE XYZ D65, D50, D60 and DCI) | `CieLab`, `CieLuv`, `Xyy` |
| `LabLike` | CIE Lab, CIE Luv, Oklab, Jzazbz | `CieLch`, `CieLchuv`, `Oklch`, `JzCzHz`, `Msh` |

Each interface gives the methods a child space reads:

| Interface | Methods |
|-----------|---------|
| `RgbLike` | `linear()` and `gamma()`, the two variants of the space. A scene-linear space returns itself from both, and SMPTE 240M's `linear()` is SMPTE C Linear. |
| `RgbLike` | `linearMatrix()`, the matrix from linear RGB to the parent XYZ. |
| `RgbLike` | `lumaCoefficients()`, the luma weights a standard publishes (BT.601, BT.709, BT.2020, SMPTE C, SMPTE 240M), and otherwise the Y row of `linearMatrix()`. |
| `XyzLike` | `referenceWhite()`, and `whiteChromaticity()`: the white's x and y, the standard's literal values for the adapted spaces. |
| `LabLike` | `chromaExtent()` and `magnitudeExtent()`, the largest chroma and magnitude of the 8-bit sRGB cube in the space. They set the chroma range of its polar forms and the magnitude range of MSH. |

A space built on its default parent has the plain display name. On any other parent the parent's name follows in parentheses, as `ColorSpace.nameWithParent` gives it: `Hsb.of(Bt2020.INSTANCE.gamma())` is "HSB (BT.2020 Gamma)" and `CieLch.of(Oklab.INSTANCE)` is "CIE LCh (Oklab)". Every factory throws `IllegalArgumentException` for a null parent.

The same HSB disc at brightness 100 on four parents, `Hsb.of(parent)`. Colors outside sRGB are shown mapped into sRGB at the same OkLCh hue and lightness.

<p align="center"><img src="../images/parents.jpg" alt="HSB at brightness 100 on sRGB, BT.709 Linear, Display P3 Gamma and Adobe RGB (1998) Gamma" /></p>

## Nominal ranges

Some ranges are not defined by the model. The opponent and chroma channels of the perceptual spaces span the extent of the 8-bit sRGB cube in that space, rounded outward to 4 decimals. An opponent channel's range is symmetric, at its largest magnitude. This covers CIE Lab a\*, b\* and C and CIE Luv u\*, v\* and C on every white (see [Choices of the library](#choices-of-the-library)), Oklab, Jzazbz, ICtCp, IPT, IgPgTg, XYB, the CAMs and their UCS forms, and MSH's magnitude.

The tables mark these ranges with \*. `isRangeNominal(i)` is true for these channels, and they are never bounded. A wider-gamut color can lie outside a nominal range: the range sets `normalize`, not a limit.

`normalize` and `denormalize` give a uniform scale from 0 to 1 when native units are not needed. `normalize` maps each channel's `[min, max]` onto `[0, 1]` without clamping, so a value outside the range maps outside `[0, 1]`. The hue becomes a fraction of a turn. `denormalize` is the exact inverse and wraps the hue into `[0, 360)`.

## XYZ

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| CIE XYZ E | X, Y, Z | No | CIE 015:2018; Illuminant E (X = Y = Z = 1), the root of the tree |
| CIE XYZ D65 | X, Y, Z | No | CIE 015:2018, D65 x = 0.3127, y = 0.3290 |
| CIE XYZ D50 | X, Y, Z | No | CIE 015:2018, D50 x = 0.3457, y = 0.3585 |
| CIE XYZ D60 | X, Y, Z | No | SMPTE ST 2065-1:2021, Table 2, p. 7: x = 0.32168, y = 0.33767 |
| CIE XYZ DCI | X, Y, Z | No | SMPTE RP 431-2:2011, Table A.1, p. 7: x = 0.314, y = 0.351 |
| xyY | x [0, 1], y [0, 1], Y [0, 1] | No | CIE 1931 chromaticity |

</div>

XYZ is relative, with Y = 1 at the white. The adapted spaces convert to the root through the Bradford transform. Their white points are derived from each standard's xy chromaticity (see [White points](ARCHITECTURE.md#white-points)). xyY gives black, and any XYZ with sum 0, the white's chromaticity.

## RGB

Each RGB space provides a linear-light variant (`INSTANCE`) and a gamma-encoded variant (`.gamma()`). The linear variant lives in the conversion tree, and the gamma variant is its child. Every one is `RgbLike` (see [Configurable parents](#configurable-parents)).

<div align="center">

| Name (linear / gamma) | Channels | Transfer curve | Luma weights | Source |
|------|----------|-------|-------|--------|
| BT.709 Linear / sRGB | R, G, B [0, 255] | sRGB curve (IEC 61966-2-1; CSS Color 4, section 10.2) | 0.2126, 0.7152, 0.0722 (BT.709-6 item 3.2) | ITU-R BT.709-6 (2015), item 1.3, p. 5 |
| BT.601 Linear / Gamma | R, G, B [0, 255] | BT.709 OETF (BT.601-7 item 2.6.4) | 0.299, 0.587, 0.114 | ITU-R BT.601-7 (2011), 525-line primaries, p. 8 |
| BT.2020 Linear / Gamma | R, G, B [0, 255] | BT.709 OETF, exact constants (BT.2020-2 Table 4) | 0.2627, 0.6780, 0.0593 (BT.2020-2 Table 4) | ITU-R BT.2020-2 (2015), Table 3, p. 5 |
| Display P3 Linear / Gamma | R, G, B [0, 255] | sRGB curve | Y row | CSS Color 4, section 10.4 (P3 primaries, D65) |
| Adobe RGB (1998) Linear / Gamma | R, G, B [0, 255] | Power 563/256 | Y row | Adobe RGB (1998) Color Image Encoding, version 2005-05, section 4.3.1, p. 10 |
| ROMM RGB Linear / Gamma | R, G, B [0, 255] | Power 1/1.8, linear (x16) below 1/512 | Y row | ICC ROMM RGB characterization data sheet, p. 1 |
| DCI-P3 Linear / Gamma | R, G, B [0, 255] | Power 1/2.6 | Y row | SMPTE RP 431-2:2011, Table A.1, p. 7 |
| EBU Tech. 3213 Linear / Gamma | R, G, B [0, 255] | Power 1/2.8 (ITU-R BT.470-6, Table 1 item 5, p. 2, and Table 2 item 2.3, p. 9) | Y row | EBU Tech 3213-E (1975), p. 6 |
| SMPTE C Linear / Gamma | R, G, B [0, 255] | BT.709 OETF (SMPTE 170M-2004 section 5.1) | 0.299, 0.587, 0.114 (SMPTE 170M-2004 section 6.1) | SMPTE 170M-2004, section 4.1, p. 3 |
| SMPTE 240M | R, G, B [0, 255] | SMPTE 240M OETF (section 4.3) | 0.212, 0.701, 0.087 (section 5) | SMPTE 240M-1999, section 4.2, p. 2 (parent SMPTE C Linear) |
| ACES 2065-1 | R, G, B [0, 1], unbounded | None (scene-linear) | Y row | SMPTE ST 2065-1:2021, Table 1, p. 7 |
| ACEScg | R, G, B [0, 1], unbounded | None (scene-linear) | Y row | ACEScg specification (S-2014-004) |
| DaVinci Wide Gamut | R, G, B [0, 1], unbounded | None (scene-linear) | Y row | Blackmagic Design, DaVinci Resolve 17 Wide Gamut Intermediate, v1.1 (2021), p. 3 |

</div>

BT.601 Linear and Gamma give the same results as SMPTE C Linear and Gamma, with the same primaries, white, curve and luma. "sRGB" is the BT.709 primaries with the sRGB curve, and it is the space of `ColorHex` and `ColorAwt`. `ColorHex.parse` reads #RGB, #RGBA, #RRGGBB and #RRGGBBAA into it; `ColorHex.parse(mode, hex)` gives the color that mode, and for text it cannot read returns null in NONE and throws in RESOLVE and ERROR. The BT.709 OETF is the curve of BT.601, BT.2020 and SMPTE C Gamma.

## Subtractive and artistic

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| CMY | C, M, Y [0, 100] | Yes | Library-defined: C = 100 (1 - R), M = 100 (1 - G), Y = 100 (1 - B) on unit RGB |
| CMYK | C, M, Y, K [0, 100] | Yes | Library-defined, with C, M, Y and K normalized to [0, 1]: K = min(C, M, Y), each of C, M, Y becomes (X - K) / (1 - K) |
| RYB | R, Y, B [0, 255] | Yes | Gossett and Chen, Paint Inspired Color Mixing and Compositing for Visualization, IEEE InfoVis 2004, p. 2 |

</div>

RYB is the trilinear interpolation of the paper's eight corner colors. The library reproduces the paper's worked example exactly: RYB (1, 0.5, 0.25) gives RGB (0.8375, 0.19925, 0.0625).

Its gamut, the colors the RYB cube reaches, is smaller than sRGB's: 11,401,637 of the 16,777,216 8-bit sRGB colors (67.96%) are outside it, where `ColorConverter.convertIfInGamut` from sRGB to RYB returns null. The corners do not reach sRGB's black or its saturated greens, cyans, blues and magentas. By HSB hue, 6% to 15% of the colors between 0 and 60 degrees are outside, and 74% to 94% of those between 90 and 330 degrees; 37% of the colors with HSB saturation below 20 are outside, and 82% of those above 80. A color outside is gamut mapped when converted to RYB and does not round-trip: sRGB black (0, 0, 0) converts to RYB (173.3, 168.6, 255.0) and back to sRGB (56.8, 56.8, 56.8). Of the outside colors, 64,101 still come back within 0.5 of each channel. A color inside comes back within 7.7e-7.

The inverse returns the solution of the trilinear system nearest the RYB cube, the one with the smallest largest distance outside [0, 1]. Inside the cube the solution is unique, and Newton iteration finds it. Outside, the library solves the system exactly through a polynomial of degree 6, and the engine maps the solution. Every 8-bit sRGB color has a real solution, which converts back to the color without mapping (`ColorConverter.convertRaw`), and 5,375,578 of the 16,777,216 lie inside the RYB cube.

Outside the cube the nearest solution is not continuous. 25,494 adjacent pairs of 8-bit colors differ by more than 0.05 of the range, the largest by 407, between (0, 0, 255) and (0, 1, 255). An RGB value outside [0, 255] can have no real solution, such as (300, -255, -150), and it gives NaN.

## Hue-based (cylindrical from RGB)

All are defined on gamma-encoded RGB and accept any `RgbLike` parent. The default parent is sRGB, except for HCY, whose default is BT.601 Gamma.

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| HSB | H, S [0, 100], B [0, 100] | Yes | Smith, Color gamut transform pairs, SIGGRAPH 1978 (which calls it HSV) |
| HSL | H, S [0, 100], L [0, 100] | Yes | Joblove and Greenberg, SIGGRAPH 1978; CSS Color 4, section 7.1 |
| HSI | H, S [0, 100], I [0, 100] | Yes | Gonzalez and Woods, Digital Image Processing, 2nd edition, 2002, as reproduced by Mac Namee (lecture slides, 2014) |
| HCB | H, C [0, 100], B [0, 100] | Yes | Library-defined: HSB with raw chroma |
| HCL | H, C [0, 100], L [0, 100] | Yes | Library-defined: HSL with raw chroma |
| HCY | H, C [0, 100], L [0, 100] | Yes | Shapran, Colour space viewer (code, 2011-2013, GPL-3), mainwindow.cpp, `rgb_to_hcy` and `hcy_to_rgba` |
| HWB | H, W [0, 100], B [0, 100] | Yes | Smith, 1996; CSS Color 4, section 8.1 |
| HSP | H, S [0, 100], PB [0, 100] | Yes | Finley, HSP Color Model, P = sqrt(0.299 R² + 0.587 G² + 0.114 B²) |

</div>

HSP keeps Finley's weights whatever its parent, since they are the model's definition. HSP was checked against the C code on Finley's page. Out-of-range values are handled differently by design: a saturation above 100 is not limited, and the converter's gamut mapping brings the result into the parent's gamut, while Finley's code uses the saturation 1 formulas; the hue is wrapped into [0, 360). HSI was checked against the equations as Mac Namee (2014) reproduces them, citing Gonzalez and Woods (2002); the book itself was not checked. The library's inverse uses the reduced form cos(H') / cos(60 - H'), with H' the hue less 0, 120 or 240 degrees, in all three sectors; the slides print the hue not reduced in two sectors, which does not agree with the first. HCY reads its parent's `lumaCoefficients()`: Shapran fixes BT.601's 0.299, 0.587 and 0.114, the luma of the default parent, and another parent uses its own. Shapran's code is HCY's only source; no paper on it was found. HCY's third channel, L (full name Luma), is the luma, the Y of the model's name. HSP's third channel, PB (full name Perceived Brightness), is Finley's P.

HCY's chroma is max - min divided by its largest value at the hue and luma: Y / Y_peak below Y_peak, the luma of the color of largest chroma at that hue, and (1 - Y) / (1 - Y_peak) above it. Chroma 100 is the boundary of the RGB cube at every hue and luma, so HCY's box is the gamut. RGB (0.6, 0.4, 0.4) has Y = 45.98 and chroma 25.95, where max - min is 20.

The box of HCB, HCL, HSI and HSP is larger than their parent's gamut: a value inside every channel's range can be no color. HCB needs C <= B, HCL needs C <= 2 min(L, 100 - L), and HSI's and HSP's saturation is not relative to the largest one at that hue and intensity or brightness. On a 21-point grid over each box, the share outside the gamut is:

| Space | Share of the box outside the gamut |
|-------|------------------------------------|
| HSI | 32.19% |
| HCB | 47.62% |
| HCL | 49.89% |
| HSP | 22.36% |

`ERROR` rejects such a value and `RESOLVE` brings it into the gamut at the same hue; [Gamut of a space](ARCHITECTURE.md#gamut-of-a-space) works through an HCB example. HSB, HSL, HCY and HWB declare their box within the parent's box, so their validation is the box check.

## CIE perceptual

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| CIE Lab | L [0, 100], A [-93.5396, 93.5396]\*, B [-112.0298, 112.0298]\* | No | CIE 015:2018 (CIE 1976 L\*a\*b\*), on CIE XYZ D50 |
| CIE LCh | L [0, 100], C [0, 131.2015]\*, H | No | CIE 015:2018, polar CIE Lab |
| CIE Luv | L [0, 100], U [-175.0099, 175.0099]\*, V [-134.1099, 134.1099]\* | No | CIE 015:2018 (CIE 1976 L\*u\*v\*), on CIE XYZ D65 |
| CIE LCHuv | L [0, 100], C [0, 179.0381]\*, H | No | CIE 015:2018, polar CIE Luv |
| HSLuv | H, S [0, 100], L [0, 100] | Yes | Boronine, hsluv.org: CIE LCHuv with chroma relative to the sRGB gamut |
| HPLuv | H, S [0, 100] unbounded, L [0, 100] | No | Boronine, hsluv.org: pastel variant, chroma relative to the largest circle inside the gamut |

</div>

The CIE symbols are L\*, a\*, b\*, C\*ab and hab for CIE Lab and CIE LCh, and L\*, u\*, v\*, C\*uv and huv for CIE Luv and CIE LCHuv. CIE Luv takes L\* from CIE Lab's lightness function. HSLuv's saturation 100 is the sRGB gamut boundary, so the space is bounded and conversions map colors beyond it. HPLuv's saturation exceeds 100 inside the gamut, so HPLuv is not bounded.

## LMS and derivatives

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| LMS HPE D65 | L, M, S [0, 1] | No | Hunt-Pointer-Estevez cone fundamentals normalized to D65 (Hunt, The Reproduction of Colour, 6th ed., 2004) |
| IPT | I [0, 1.0001]\*, P [-0.6624, 0.6624]\*, T [-0.7486, 0.7486]\* | No | Ebner, MSc thesis, RIT 1998, Equation 10, PDF p. 160; on CIE XYZ D65 |
| IgPgTg | Ig [0, 0.9742]\*, Pg [-0.394, 0.394]\*, Tg [-0.4368, 0.4368]\* | No | Hellwig and Fairchild, Journal of Perceptual Imaging 3(2), 2020, equations (1)-(5), PDF p. 4; on CIE XYZ D65 |

</div>

## Modern perceptual

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| Oklab | L [0, 1], GR [-0.2763, 0.2763]\*, BY [-0.3116, 0.3116]\* | No | Ottosson, A perceptual color space for image processing, 2020; matrices of CSS Color 4, section 19 |
| OkLCh | L [0, 1], C [0, 0.3225]\*, H | No | CSS Color 4, section 9.2: polar Oklab |
| Okhsl | H, S [0, 1] unbounded, L [0, 1] | No | Ottosson, Okhsv and Okhsl, 2021; ok_color.h |
| Okhsv | H, S [0, 1] unbounded, V [0, 1] unbounded | No | Ottosson, Okhsv and Okhsl, 2021; ok_color.h |
| Jzazbz | J [0, 0.2221]\*, A [-0.1297, 0.1297]\*, B [-0.1859, 0.1859]\* | No | Safdar et al., Optics Express 25(13), 2017, equations (8)-(12), PDF p. 12 |
| JzCzHz | J [0, 0.2221]\*, C [0, 0.1903]\*, H | No | Safdar et al., 2017: polar Jzazbz |
| ICtCp | I [0, 1], T [-0.2813, 0.2813]\*, P [-0.2788, 0.2788]\* | No | ITU-R BT.2100-3 (2025), Tables 4 and 7; on BT.2020 Linear |
| XYB | X [-0.0282, 0.0282]\*, Y [0, 0.8454]\*, B [0, 0.8454]\* | No | JPEG XL (ISO/IEC 18181-1) as defined by libjxl, opsin_params.h; on BT.709 Linear |
| MSH | M [0, 143.3741]\*, S [0, 90] unbounded, H | No | Moreland, Diverging color maps for scientific visualization, ISVC 2009; on CIE Lab |

</div>

The sources use other symbols for several channels: a and b in Oklab, h in OkLCh, h, s, l and h, s, v in Okhsl and Okhsv, Jz, az, bz, Cz and hz in Jzazbz and JzCzHz, Ct and Cp in ICtCp, and s and h in MSH.

Okhsl and Okhsv approximate the sRGB gamut boundary. The 8-bit sRGB cube reaches saturation 1.01234 in Okhsl and 1.01198 in Okhsv, so saturation is not bounded.

On the blue axis of sRGB, (0, 0, b), Ottosson notes that the derivative of saturation with hue is nearly infinite. There the library's saturation differs from a double-precision port of ok_color.h by up to 0.0309 in Okhsl, at (0, 0, 164), and 0.0874 in Okhsv, at (0, 0, 244). Hue stays within 1.9e-3 degrees and lightness within 7.6e-9. The library follows the CSS Color 4 matrices, which define Oklab here, while ok_color.h prints 10-digit matrices.

## Color Appearance Models

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| CAM16 | L [0, 100], C [0, 113.5317]\*, H | No | Li et al., Comprehensive color solutions: CAM16, CAT16, and CAM16-UCS, Color Res. Appl. 42(6), 2017 |
| CAM16-UCS | L [0, 100], GR [-50.0159, 50.0159]\*, BY [-43.9527, 43.9527]\* | No | Li et al., 2017 (CAM16-UCS) |
| CIECAM02 | L [0, 100], C [0, 112.2524]\*, H | No | CIE 159:2004; Moroney et al., CIC 10, 2002 |
| CAM02-UCS | L [0, 100], GR [-48.1261, 48.1261]\*, BY [-45.5359, 45.5359]\* | No | Luo, Cui, Li, Color Res. Appl., 2006 |
| HCT | H, C [0, 113.3579]\*, T [0, 100] | No | material-color-utilities (Google), hct/Hct.java |
| ZCAM | L [0, 100], C [0, 61.9119]\*, H | No | Safdar, Hardeberg, Luo, Optics Express 29(4), 2021, section 4 |

</div>

The sources use other symbols: J, C and h in CIECAM02 and CAM16, J', a' and b' in their UCS forms, and J, M (colorfulness) and h in ZCAM. The UCS forms compress colorfulness logarithmically, as their sources define. HCT is the hue and chroma of CAM16 under material-color-utilities' viewing conditions, with tone = L\* of Y.

## Library-defined models

These models have no verified source. Their formulas, as implemented, are the definition.

| Model | Channels and formulas | Notes |
|-------|-----------------------|-------|
| HCB (hue, chroma, brightness; also called HCV) | Hue of the hexcone, C = max - min, B = max, on unit RGB | Derived from HSB by exposing the raw chroma. |
| HCL (hue, chroma, lightness) | Hue of the hexcone, C = max - min, L = (max + min) / 2 | Derived from HSL by exposing the raw chroma. It is not the HCL of Sarifuddin and Missaoui (2005), nor the polar CIE Luv that some tools call HCL. |
| CMY | The complement of unit RGB | |
| CMYK | K = min(C, M, Y), and C, M and Y rescaled by 1 - K, from CMY | It is not a printing model or an ICC profile. |

## Errata and divergences from the sources

ZCAM equation (4) (Safdar 2021, p. 6041) is printed X' = bX - (b - 1)X and Y' = gY - (g - 1)Y, which leaves b and g without effect. The library implements Jzazbz equation (8) (Safdar 2017, PDF p. 12), with -(b - 1)Z and -(g - 1)X. ZCAM p. 6042 refers to that equation, and colour-science implements it.

EBU Tech. 3213 prints the white as x = 0.313, y = 0.329, which is D65 rounded to 3 decimals; BT.470-6 Table 2 item 2.2 prints the same. The library uses D65, 0.3127, 0.3290.

The ROMM RGB data sheet prints the threshold as 0.001953. The library uses 1/512 = 0.001953125, of which the printed value is the rounding.

In SMPTE 240M, the published alpha 1.1115 does not make the two segments meet at 0.0228; continuity gives 1.111572. The library keeps the published constants.

BT.709-6 item 1.2 and SMPTE 170M print the BT.709 OETF constants as 1.099 and 0.018. The library uses the exact values those round, alpha = 1.09929682680944 and beta = 0.018053968510807, which BT.2020-2 publishes (Table 4, p. 6), for BT.601, BT.2020 and SMPTE C Gamma.

## Choices of the library

CIECAM02 and CAM16 use an average surround, D65 adopted white, La = 64 cd/m², Yb = 20 and Yw = 100, on relative XYZ. The value of La is the library's choice, because no checked source fixes it. ZCAM uses Lw = 203 cd/m² (BT.2408 reference white) and La = Lw Yb / 100 = 40.6 (Safdar 2021, p. 6040), on absolute XYZ. HCT uses material-color-utilities' default: La = 200 / pi times Y at L\* 50 / 100, with background L\* 50.

CIE Lab and CIE Luv measure their nominal ranges per white. On the whites of the registered XYZ spaces (D50, D65, D60 and DCI) the ranges of the opponent channels and the chroma and magnitude extents are constants, measured by the same rule as the default white's. On any other white, `CieLab.of` and `CieLuv.of` measure them when the space is built, on the surface of the 8-bit sRGB cube, where the extremes lie, and cache them per parent space, since they depend on how that space adapts XYZ to its white and not only on the white:

| Space | White | Opponent ranges | Chroma | Magnitude |
|-------|-------|-----------------|--------|-----------|
| CIE Lab | D50 (default) | a\* ±93.5396, b\* ±112.0298 | 131.2015 | 143.3741 |
| CIE Lab | D65 | a\* ±98.2375, b\* ±107.8555 | 133.8085 | 148.4750 |
| CIE Lab | D60 | a\* ±97.0172, b\* ±109.0961 | 133.0859 | 147.0631 |
| CIE Lab | DCI | a\* ±102.5365, b\* ±109.9048 | 135.4717 | 149.7884 |
| CIE Luv | D65 (default) | u\* ±175.0099, v\* ±134.1099 | 179.0381 | 186.7856 |
| CIE Luv | D50 | u\* ±175.0359, v\* ±125.8787 | 176.9496 | 185.0909 |
| CIE Luv | D60 | u\* ±175.1739, v\* ±132.0638 | 178.5031 | 186.3560 |
| CIE Luv | DCI | u\* ±175.7765, v\* ±131.0272 | 178.4198 | 186.0498 |
