# Grayscale

All grayscale methods in Colorimetry. Each method declares a native color space and a core operation that zeroes the chromatic channels. The method converts to and from the native space itself, so the result stays in the original color space:

```
ColorValue ──toGrayscale(method)──▷ ColorValue (gray, same space)
```

Each method uses the color space that natively represents its concept. [Extending](EXTENDING.md#creating-a-grayscale-method) shows how to add one.

Every method on the same photo ([credits](../images/CREDITS.md)):

<p align="center"><img src="../images/grayscale.jpg" alt="A photo of a hot air balloon under every grayscale method" /></p>

Usage:

```java
import colorimetry.grayscale.luma.Bt709Luma;
import colorimetry.grayscale.perceptual.OklabLightness;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

ColorValue orange = ColorValue.of(Bt709.INSTANCE.gamma(), 230, 96, 40);

// The gray stays in the color's space: sRGB[120.4452, 120.4452, 120.4452]
ColorValue luma = orange.toGrayscale(Bt709Luma.INSTANCE);

// In OkLCh the method keeps the lightness and zeroes the chroma: OkLCh[0.6514435116762761, 0.0, 0.0]
ColorValue lightness = orange.to(Oklch.INSTANCE).toGrayscale(OklabLightness.INSTANCE);
```

## Table of contents

- [Channel-based](#channel-based)
- [Simple statistics](#simple-statistics)
- [Luma and luminance](#luma-and-luminance)
- [Perceptual](#perceptual)

## Channel-based

Keeps a single channel of the native space as the gray value (package `colorimetry.grayscale.channel`).

<div align="center">

| Name | Native space | Formula | Source |
|------|--------------|---------|--------|
| Red Channel | sRGB | R | None (library-defined) |
| Green Channel | sRGB | G | None (library-defined) |
| Blue Channel | sRGB | B | None (library-defined) |
| HSL Lightness | HSL | L = (max + min) / 2 | Joblove and Greenberg, 1978 |

</div>

## Simple statistics

Computes gray from basic statistics of sRGB channels (package `colorimetry.grayscale.simple`).

<div align="center">

| Name | Formula | Source |
|------|---------|--------|
| Average | (R + G + B) / 3 | None (library-defined) |
| Median | median(R, G, B) | None (library-defined) |
| Max | max(R, G, B) | None (library-defined) |
| Min | min(R, G, B) | None (library-defined) |

</div>

## Luma and luminance

Luma is a weighted sum of gamma-encoded channels, each applied in its own standard's RGB space. The weights come from the space's `lumaCoefficients()`, which returns the weights the standard publishes. Relative luminance is the Y of linear light. The package `colorimetry.grayscale.luma` holds both.

<div align="center">

| Name | Native space | Formula | Source |
|------|--------------|---------|--------|
| BT.601 Luma | BT.601 Gamma | 0.299R' + 0.587G' + 0.114B' | ITU-R BT.601-7 (2011) |
| BT.709 Luma | sRGB | 0.2126R' + 0.7152G' + 0.0722B' | ITU-R BT.709-6 (2015), item 3.2 |
| BT.2020 Luma | BT.2020 Gamma | 0.2627R' + 0.6780G' + 0.0593B' | ITU-R BT.2020-2 (2015), Table 4 |
| SMPTE 240M Luma | SMPTE 240M | 0.212R' + 0.701G' + 0.087B' | SMPTE 240M-1999, section 5 |
| Relative Luminance (CIE Y) | BT.709 Linear | Y row of BT.709's RGB-to-XYZ matrix: 0.212639R + 0.715169G + 0.072192B | CIE 1931 Y of linear BT.709 |

</div>

The relative luminance weights are derived from the BT.709 primaries and the D65 white, so they differ from the rounded 0.2126, 0.7152, 0.0722 that BT.709-6 publishes for luma.

## Perceptual

Methods that use perceptual color spaces (package `colorimetry.grayscale.perceptual`).

<div align="center">

| Name | Native space | Formula | Source |
|------|--------------|---------|--------|
| CIE L\* Lightness | CIE Lab | L\* from CIE Lab | CIE 015:2018 |
| Oklab L Lightness | Oklab | L from Oklab | Ottosson, 2020 |
| HSP Perceived Brightness | HSP | √(0.299R² + 0.587G² + 0.114B²) on sRGB channels | Finley |

</div>
