# Color Spaces

Full catalog of all color spaces in Colorimetry, grouped by family. See the [hierarchy tree](../README.md#hierarchy) for how they connect.

Ranges are the raw ranges of each channel. A range marked with \* is nominal: it is the extent of the 8-bit sRGB cube in that space, symmetric at its largest magnitude for opponent channels and rounded outward to 4 decimals, not a range the model defines, and the channel is not bounded (`isRangeNominal(i)` is true). A hue is in degrees, in [0, 360). "Bounded" means the space has a gamut that conversions map into: every channel is limited to its range.

## Table of contents

- [XYZ](#xyz)
- [RGB](#rgb)
- [Subtractive and artistic](#subtractive-and-artistic)
- [Hue-based (cylindrical from RGB)](#hue-based-cylindrical-from-rgb)
- [CIE perceptual](#cie-perceptual)
- [LMS and derivatives](#lms-and-derivatives)
- [Modern perceptual](#modern-perceptual)
- [Color Appearance Models](#color-appearance-models)
- [Display names](#display-names)
- [Library-defined models](#library-defined-models)
- [Errata and divergences from the sources](#errata-and-divergences-from-the-sources)
- [Choices of the library](#choices-of-the-library)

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

XYZ is relative, with Y = 1 at the white. The adapted spaces convert to the root through the Bradford transform. Their white points are derived from each standard's xy chromaticity, not the tabulated ASTM tristimulus values, so CIE Lab results differ from ASTM-based references such as Lindbloom by up to about 0.0075. See [White points](ARCHITECTURE.md#white-points). `XyzLike.whiteChromaticity()` returns each white's literal x and y; xyY gives black (and any XYZ with sum 0) the white's chromaticity.

## RGB

Each RGB space provides a linear-light variant (`INSTANCE`) and a gamma-encoded variant (`.gamma()`). The linear variant lives in the conversion tree; the gamma variant is its child. Every one is `RgbLike`, and `lumaCoefficients()` returns the published luma weights of the standards that publish them, otherwise the Y row of the RGB-to-XYZ matrix.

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

BT.601 Linear and Gamma give the same results as SMPTE C Linear and Gamma: same primaries, white, curve and luma. "sRGB" is the BT.709 primaries with the sRGB curve, the space of `ColorHex` and `ColorAwt`; the BT.709 OETF is the curve of BT.601, BT.2020 and SMPTE C Gamma. The scene-linear spaces return themselves from `linear()` and `gamma()`.

## Subtractive and artistic

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| CMY | C, M, Y [0, 100] | Yes | Library-defined: C = 100 (1 - R), M = 100 (1 - G), Y = 100 (1 - B) on unit RGB |
| CMYK | C, M, Y, K [0, 100] | Yes | Library-defined: K = min(C, M, Y), each of C, M, Y becomes (X - K) / (1 - K) |
| RYB | R, Y, B [0, 255] | Yes | Gossett and Chen, Paint Inspired Color Mixing and Compositing for Visualization, IEEE InfoVis 2004, p. 2 |

</div>

RYB is the trilinear interpolation of the paper's eight corner colors; the paper's worked example, RYB (1, 0.5, 0.25) to RGB (0.8375, 0.19925, 0.0625), is reproduced exactly. The inverse returns the solution of the trilinear system nearest the RYB cube (the smallest largest distance outside [0, 1]): inside the cube it is unique and found by Newton iteration; outside, the system is solved exactly through a polynomial of degree 6, and the engine maps the solution. Every 8-bit sRGB color has a real solution and converts back to itself; 5,375,578 of the 16,777,216 lie inside the RYB cube. Outside the cube the nearest solution is not continuous: 25,494 adjacent pairs of 8-bit colors differ by more than 0.05 of the range, the largest by 407 between (0, 0, 255) and (0, 1, 255). An RGB value outside [0, 255] can have no real solution, such as (300, -255, -150), and gives NaN.

## Hue-based (cylindrical from RGB)

All are defined on gamma-encoded RGB and accept any `RgbLike` parent. The default parent is sRGB, except HCY, whose default is BT.601 Gamma.

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| HSB | H, S [0, 100], B [0, 100] | Yes | A. R. Smith, Color gamut transform pairs, SIGGRAPH 1978 (which calls it HSV) |
| HSL | H, S [0, 100], L [0, 100] | Yes | Joblove and Greenberg, SIGGRAPH 1978; CSS Color 4, section 7.1 |
| HSI | H, S [0, 100], I [0, 100] | Yes | Library-defined after Gonzalez and Woods, Digital Image Processing, 1992 |
| HCB | H, C [0, 100], B [0, 100] | Yes | Library-defined: HSB with raw chroma |
| HCL | H, C [0, 100], L [0, 100] | Yes | Library-defined: HSL with raw chroma |
| HCY | H, C [0, 100], Luma [0, 100] | Yes | Library-defined: raw chroma and the parent's luma |
| HWB | H, W [0, 100], B [0, 100] | Yes | A. R. Smith, 1996; CSS Color 4, section 8.1 |
| HSP | H, S [0, 100], P [0, 100] | Yes | D. R. Finley, HSP Color Model, P = sqrt(0.299 R² + 0.587 G² + 0.114 B²) |

</div>

HSP keeps Finley's weights whatever its parent: they are the model's definition. HCY reads its parent's `lumaCoefficients()`.

## CIE perceptual

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| CIE Lab | L [0, 100], a [-93.5396, 93.5396]\*, b [-112.0298, 112.0298]\* | No | CIE 015:2018 (CIE 1976 L\*a\*b\*), on CIE XYZ D50 |
| CIE LCh | L [0, 100], C [0, 131.2015]\*, H | No | CIE 015:2018, polar CIE Lab |
| CIE Luv | L [0, 100], U [-175.0099, 175.0099]\*, V [-134.1099, 134.1099]\* | No | CIE 015:2018 (CIE 1976 L\*u\*v\*), on CIE XYZ D65 |
| CIE LCHuv | L [0, 100], C [0, 179.0381]\*, H | No | CIE 015:2018, polar CIE Luv |
| HSLuv | H, S [0, 100], L [0, 100] | Yes | A. Boronine, hsluv.org: CIE LCHuv with chroma relative to the sRGB gamut |
| HPLuv | H, S [0, 100] unbounded, L [0, 100] | No | A. Boronine, hsluv.org: pastel variant, chroma relative to the largest circle inside the gamut |

</div>

CIE Luv takes L\* from CIE Lab's lightness function. HSLuv's saturation 100 is the sRGB gamut boundary, so the space is bounded and conversions map colors beyond it; HPLuv's saturation exceeds 100 inside the gamut and is not bounded.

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
| Oklab | L [0, 1], a [-0.2763, 0.2763]\*, b [-0.3116, 0.3116]\* | No | B. Ottosson, A perceptual color space for image processing, 2020; matrices of CSS Color 4, section 19 |
| OkLCh | L [0, 1], C [0, 0.3225]\*, H | No | CSS Color 4, section 9.2: polar Oklab |
| Okhsl | H, S [0, 1] unbounded, L [0, 1] | No | B. Ottosson, Okhsv and Okhsl, 2021; ok_color.h |
| Okhsv | H, S [0, 1] unbounded, V [0, 1] unbounded | No | B. Ottosson, Okhsv and Okhsl, 2021; ok_color.h |
| Jzazbz | Jz [0, 0.2221]\*, az [-0.1297, 0.1297]\*, bz [-0.1859, 0.1859]\* | No | Safdar, Cui, Kim, Luo, Optics Express 25(13), 2017, equations (8)-(12), PDF p. 12 |
| JzCzHz | Jz [0, 0.2221]\*, Cz [0, 0.1903]\*, Hz | No | Safdar et al., 2017: polar Jzazbz |
| ICtCp | I [0, 1], Ct [-0.2813, 0.2813]\*, Cp [-0.2788, 0.2788]\* | No | ITU-R BT.2100-3 (2025), Tables 4 and 7; on BT.2020 Linear |
| XYB | X [-0.0282, 0.0282]\*, Y [0, 0.8454]\*, B [0, 0.8454]\* | No | JPEG XL (ISO/IEC 18181-1) as defined by libjxl, opsin_params.h; on BT.709 Linear |
| MSH | M [0, 143.3741]\*, S [0, 180] unbounded, H | No | Moreland, Diverging color maps for scientific visualization, ISVC 2009; on CIE Lab |

</div>

Okhsl and Okhsv approximate the sRGB gamut boundary: the 8-bit sRGB cube reaches saturation 1.01234 (Okhsl) and 1.01198 (Okhsv), so saturation is not bounded. On the blue axis of sRGB, (0, 0, b), where Ottosson notes that the derivative of saturation with hue is nearly infinite, the library's saturation differs from a double-precision port of ok_color.h by up to 0.0309 (Okhsl, at (0, 0, 164)) and 0.0874 (Okhsv, at (0, 0, 244)), with hue within 1.9e-3 degrees and lightness within 7.6e-9. The library follows the CSS Color 4 matrices, which define Oklab here; ok_color.h prints 10-digit matrices.

## Color Appearance Models

<div align="center">

| Name | Channels | Bounded | Source |
|------|----------|---------|--------|
| CAM16 | J [0, 100], C [0, 113.5317]\*, h | No | Li et al., Comprehensive color solutions: CAM16, CAT16, and CAM16-UCS, Color Res. Appl. 42(6), 2017 |
| CAM16-UCS | J' [0, 100], a' [-50.0159, 50.0159]\*, b' [-43.9527, 43.9527]\* | No | Li et al., 2017 (CAM16-UCS) |
| CIECAM02 | J [0, 100], C [0, 112.2524]\*, h | No | CIE 159:2004; Moroney et al., CIC 10, 2002 |
| CAM02-UCS | J' [0, 100], a' [-48.1261, 48.1261]\*, b' [-45.5359, 45.5359]\* | No | Luo, Cui, Li, Color Res. Appl., 2006 |
| HCT | H, C [0, 113.3579]\*, T [0, 100] | No | material-color-utilities (Google), hct/Hct.java |
| ZCAM | J [0, 100], M [0, 61.9119]\*, h | No | Safdar, Hardeberg, Luo, Optics Express 29(4), 2021, section 4 |

</div>

The UCS forms compress colorfulness logarithmically, as their sources define. HCT is hue and chroma of CAM16 under material-color-utilities' viewing conditions and tone = L\* of Y.

## Display names

A display name is the form the defining source prints. A subscript in the source is written as a lowercase letter (ICtCp, IgPgTg, Jzazbz). Names keep the library's form where no saved source names the space: CIE Lab, CIE Luv, CIE LCh and CIE LCHuv (CIE 015), MSH (Moreland 2009), HSB (Smith 1978 calls it HSV), HSL (Joblove and Greenberg 1978), CAM02-UCS (Luo et al. 2006) and Display P3 (Apple); JzCzHz (Safdar 2017 gives no name to the polar form) and DCI-P3 (RP 431-2 does not use the name). Variants on another parent add the parent's name in parentheses, for example "CIE LCh (Oklab)".

## Library-defined models

These models have no verified source. Their formulas, as implemented, are the definition:

- **HCB** (hue, chroma, brightness, also called HCV): hue of the hexcone, C = max - min, B = max, on unit RGB. Derived from HSB by exposing the raw chroma.
- **HCL** (hue, chroma, lightness): hue of the hexcone, C = max - min, L = (max + min) / 2. Derived from HSL by exposing the raw chroma. It is not the HCL of Sarifuddin and Missaoui (2005), nor the polar CIE Luv some tools call HCL.
- **HCY** (hue, chroma, luma): hue of the hexcone, C = max - min, Y = the parent's luma of the encoded channels. The name follows K. Shapran's HCY (2009), which was not found.
- **HSI** (hue, saturation, intensity): I = (R + G + B) / 3, S = 1 - min / I, hue by atan2 of the opponent axes, as in Gonzalez and Woods (1992), not checked against the book.
- **CMY**: the complement of unit RGB.
- **CMYK**: K = min(C, M, Y) and the rest rescaled by 1 - K, from CMY. It is not a printing model or an ICC profile.

## Errata and divergences from the sources

- **ZCAM, equation (4)** (Safdar 2021, p. 6041) is printed X' = bX - (b - 1)X and Y' = gY - (g - 1)Y, which leaves b and g without effect. The library implements Jzazbz equation (8) (Safdar 2017, PDF p. 12), -(b - 1)Z and -(g - 1)X, which ZCAM p. 6042 refers to and colour-science implements.
- **EBU Tech. 3213** prints the white as x = 0.313, y = 0.329 (D65 rounded to 3 decimals; BT.470-6 Table 2 item 2.2 prints the same). The library uses D65 0.3127, 0.3290.
- **ROMM RGB**: the data sheet prints the threshold as 0.001953; the library uses 1/512 = 0.001953125, of which the printed value is the rounding.
- **SMPTE 240M**: the published alpha 1.1115 does not make the two segments meet at 0.0228 (continuity gives 1.111572); the library keeps the published constants.
- **BT.709 OETF**: BT.709-6 item 1.2 and SMPTE 170M print 1.099 and 0.018; the library uses the exact values those round, alpha = 1.09929682680944 and beta = 0.018053968510807, which BT.2020-2 publishes (Table 4, p. 6), for BT.601, BT.2020 and SMPTE C Gamma.

## Choices of the library

- **Viewing conditions of CIECAM02 and CAM16**: average surround, D65 adopted white, La = 64 cd/m², Yb = 20, Yw = 100, on relative XYZ. The value of La is the library's choice; no saved source fixes it. ZCAM uses Lw = 203 cd/m² (BT.2408 reference white) and La = Lw Yb / 100 = 40.6 (Safdar 2021, p. 6040), on absolute XYZ. HCT uses material-color-utilities' default (La = 200 / pi times Y at L\* 50 / 100, background L\* 50).
- **Lab and Luv on another white**: CIE Lab and CIE Luv built on a white other than their default (`CieLab.of`, `CieLuv.of`) keep the default white's ranges, not measured for that white and not flagged nominal. The 8-bit sRGB cube exceeds them on a\* by 5.02% (D65, 98.2374), 3.72% (D60, 97.0171) and 9.62% (DCI, 102.5364) in CIE Lab, and on u\* by 0.015% (D50, 175.0358), 0.094% (D60, 175.1738) and 0.44% (DCI, 175.7764) in CIE Luv; b\* and v\* stay inside.
- **Nominal ranges** come from the 8-bit sRGB cube, so a wider-gamut color can lie outside them; they set `normalize`, not a limit.
