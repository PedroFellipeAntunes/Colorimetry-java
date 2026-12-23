# Grayscale Methods

All grayscale methods in Colorimetry. Each method declares a native color space and a core operation that zeroes chromatic channels. `AbstractGrayscale` (package `colorimetry.grayscale`) implements `toGray`, the conversion to and from the native space; a method that keeps one channel of its native space extends `ChannelGrayscale`. See the [grayscale pipeline](../README.md#grayscale) for how they work.

## Table of contents

- [Channel-based](#channel-based)
- [Simple statistics](#simple-statistics)
- [Luma (gamma-weighted)](#luma-gamma-weighted)
- [Perceptual](#perceptual)

## Channel-based

Extracts a single BT.709 Gamma channel and uses it as the gray value.

<div align="center">

| Name | Formula | Source |
|------|---------|--------|
| Red Channel | R | - |
| Green Channel | G | - |
| Blue Channel | B | - |

</div>

## Simple statistics

Computes gray from basic statistics of BT.709 Gamma channels.

<div align="center">

| Name | Formula | Source |
|------|---------|--------|
| Average | (R+G+B) / 3 | - |
| Median | median(R, G, B) | - |
| Max | max(R, G, B) | - |
| Min | min(R, G, B) | - |
| Lightness (HSL) | (max+min) / 2 | Joblove & Greenberg, 1978 |

</div>

## Luma (gamma-weighted)

Weighted sum of gamma-encoded channels, each applied in its own standard's RGB space (BT.601 Luma on BT.601 Gamma, BT.709 Luma on BT.709 Gamma, BT.2020 Luma on BT.2020 Gamma, SMPTE 240M Luma on SMPTE 240M). The coefficients come from the space's `lumaCoefficients()`: by default the Y-row of its RGB-to-XYZ matrix, replaced by the standard's own constants where the standard defines them (BT.601, SMPTE 240M).

<div align="center">

| Name | Formula | Source |
|------|---------|--------|
| BT.601 Luma | 0.299R + 0.587G + 0.114B | ITU-R BT.601, 1982 |
| BT.709 Luma | 0.2126R + 0.7152G + 0.0722B | ITU-R BT.709, 1990 |
| BT.2020 Luma | 0.2627R + 0.6780G + 0.0593B | ITU-R BT.2020, 2012 |
| SMPTE 240M Luma | 0.212R + 0.701G + 0.087B | SMPTE 240M, 1988 |

</div>

## Perceptual

Methods that use linearized or perceptual color spaces for more accurate brightness representation.

<div align="center">

| Name | Formula | Source |
|------|---------|--------|
| Relative Luminance (CIE Y) | 0.2126Rl + 0.7152Gl + 0.0722Bl | CIE 1931 |
| CIE L\* Lightness | L\* from CIE Lab | CIE 1976 |
| Oklab L Lightness | L from Oklab | B. Ottosson, 2020 |
| HSP Perceived Brightness | √(0.299R² + 0.587G² + 0.114B²) on BT.709 Gamma channels | D. R. Finley |

</div>
