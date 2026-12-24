# Grayscale Methods

All grayscale methods in Colorimetry. Each method declares a native color space and a core operation that zeroes chromatic channels. `AbstractGrayscale` (package `colorimetry.grayscale`) implements `toGray`, the conversion to and from the native space; a method that keeps one channel of its native space extends `ChannelGrayscale`. See the [grayscale pipeline](../README.md#grayscale) for how they work.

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
| Red Channel | sRGB | R | - |
| Green Channel | sRGB | G | - |
| Blue Channel | sRGB | B | - |
| HSL Lightness | HSL | L = (max + min) / 2 | Joblove and Greenberg, 1978 |

</div>

## Simple statistics

Computes gray from basic statistics of sRGB channels (package `colorimetry.grayscale.simple`).

<div align="center">

| Name | Formula | Source |
|------|---------|--------|
| Average | (R + G + B) / 3 | - |
| Median | median(R, G, B) | - |
| Max | max(R, G, B) | - |
| Min | min(R, G, B) | - |

</div>

## Luma and luminance

Luma is a weighted sum of gamma-encoded channels, each applied in its own standard's RGB space. The weights come from the space's `lumaCoefficients()`, which returns the weights the standard publishes. Relative luminance is the Y of linear light (package `colorimetry.grayscale.luma` holds both).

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
| Oklab L Lightness | Oklab | L from Oklab | B. Ottosson, 2020 |
| HSP Perceived Brightness | HSP | √(0.299R² + 0.587G² + 0.114B²) on sRGB channels | D. R. Finley |

</div>
