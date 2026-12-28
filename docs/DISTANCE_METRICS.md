# Distance Metrics

All distance metrics in Colorimetry, in package `colorimetry.metric`. `ColorValue.distance(other, metric)` measures the distance from a color to another:

```
ColorValue ──distance(other, metric)──▷ double
```

A color-difference formula has a native space, the space it is defined in. It converts both colors into that space, each from its own space, and computes there, so the result does not depend on the space the colors are in. A generic metric has no native space (`nativeSpace()` is null): it computes on the raw values of the first color's space. For a color in another space it follows the first color's `ValidationMode`: `RESOLVE` converts the color into the first color's space, `ERROR` throws and `NONE` uses its values as they are; `ColorValue.lerp` treats a color in another space the same way. Its result depends on the space, so the same pair gives different distances in sRGB and in CIE Lab. [Extending](EXTENDING.md#creating-a-distance-metric) shows how to add a metric.

A metric declares whether the distance from a to b equals the distance from b to a (`isSymmetric()`). A metric that is not symmetric weights the difference by the first color, the reference, against which the second, the sample, is compared: `reference.distance(sample, metric)`.

The colors at an equal distance from seven centers in the CIE Lab a\*-b\* plane at L\* 65, for eight metrics. Each metric's distance is set so that its contours average a CIE76 radius of 12, so their shapes and sizes can be compared. Euclidean computes on the CIE Lab values here, which makes it CIE76. On a plane of constant L\*, ΔL\* is 0, so HyAB, \|ΔL\*\| + √(Δa\*² + Δb\*²), equals CIE76: that is why the Euclidean and HyAB panels match.

<p align="center"><img src="../images/distance.png" alt="Contours of equal distance around seven colors for eight metrics" /></p>

Usage:

```java
import colorimetry.metric.Ciede2000;
import colorimetry.metric.Euclidean;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

ColorValue orange = ColorValue.of(Bt709.INSTANCE.gamma(), 230, 96, 40);
ColorValue sky = ColorValue.of(Hsb.INSTANCE, 210, 80, 90);

// A color difference converts both colors into its native space, CIE Lab: 51.53557775940145
double deltaE = orange.distance(sky, Ciede2000.INSTANCE);

// A generic metric computes in the first color's space, so both are in Oklab: 0.3299179742235391
double euclidean = orange.to(Oklab.INSTANCE).distance(sky.to(Oklab.INSTANCE), Euclidean.INSTANCE);
```

## Table of contents

- [Color differences](#color-differences)
- [Generic metrics](#generic-metrics)

## Color differences

Each converts both colors into its native space before the formula, with `ColorConverter.convertRaw`. The converted values are used only inside the metric, so they are not mapped into a gamut and no bounded channel, such as CIE Lab's L\* or ICtCp's I, is clamped. Two colors above white, such as ACEScg (2, 2, 2) and (3, 3, 3), keep their different L\* (130.15 and 151.30) and their distance.

<div align="center">

| Name | Native space | Symmetric | Formula | Source |
|------|--------------|-----------|---------|--------|
| CIEDE2000 | CIE Lab | Yes | ΔL', ΔC' and ΔH' weighted by SL, SC, SH and the rotation term RT, kL = kC = kH = 1 | Sharma, Wu and Dalal, Color Research and Application 30(1), 2005 |
| CIE94 (graphic arts) | CIE Lab | No | √((ΔL / kL)² + (ΔC / SC)² + (ΔH / SH)²), SC = 1 + K1 C1, SH = 1 + K2 C1, kL = 1, K1 = 0.045, K2 = 0.015 | CIE 116-1995, as given by Lindbloom |
| CIE94 (textiles) | CIE Lab | No | As CIE94 (graphic arts), with kL = 2, K1 = 0.048, K2 = 0.014 | CIE 116-1995, as given by Lindbloom |
| CMC(2:1) | CIE Lab | No | √((ΔL / (l SL))² + (ΔC / (c SC))² + (ΔH / SH)²), l = 2, c = 1 | Clarke, McDonald and Rigg, 1984, as given by Lindbloom |
| CMC(1:1) | CIE Lab | No | As CMC(2:1), with l = 1 | Clarke, McDonald and Rigg, 1984, as given by Lindbloom |
| HyAB | CIE Lab | Yes | \|ΔL\*\| + √(Δa\*² + Δb\*²) | Abasi, Amani Tehran and Fairchild, Color Research and Application 45(2), 2020, as transcribed by colour-science |
| ΔEOK | Oklab | Yes | √(ΔL² + Δa² + Δb²), L from 0 to 1 | CSS Color Module Level 4, section 20.3 |
| ΔEz | Jzazbz | Yes | √(ΔJz² + ΔCz² + ΔHz²), ΔHz = 2 √(Cz1 Cz2) sin(Δhz / 2) | Safdar, Cui, Kim and Luo, Optics Express 25(13), 2017, equation (15) |
| ΔEITP | ICtCp | Yes | 720 √(ΔI² + ΔT² + ΔP²), T = 0.5 CT, P = CP | ITU-R BT.2124-0 (2019), Annex 1, section 2 |

</div>

In CIE94 and CMC, SL, SC and SH come from the first color, the reference. CIEDE2000 uses the mean of the two colors, so it is symmetric. HyAB finds the lightness channel by its `LIGHTNESS` role.

ΔEITP is defined on display-referred light in cd/m² (BT.2124 starts from linear BT.2020 RGB of a display). The library's ICtCp shows the relative white, Y = 1, at 203 cd/m² (ITU-R BT.2408), so the difference is that of the two colors on such a display. A value of 1 is a just noticeable difference in the most critical state of adaptation.

The test data of Sharma, Wu and Dalal (34 pairs) are reproduced to the 4 decimals they print. CIE94, CMC and HyAB agree with colour-science's `delta_e.py` to 6e-14 on 3000 pairs of sRGB colors.

## Generic metrics

Compute on the raw values of the first color's space.

<div align="center">

| Name | Symmetric | Formula | Source |
|------|-----------|---------|--------|
| Euclidean | Yes | √Σ(aᵢ - bᵢ)² | None (standard) |
| Squared Euclidean | Yes | Σ(aᵢ - bᵢ)² | None (standard) |
| Manhattan | Yes | Σ\|aᵢ - bᵢ\| | None (standard) |
| Chebyshev | Yes | max \|aᵢ - bᵢ\| | None (standard) |
| Canberra | Yes | Σ \|aᵢ - bᵢ\| / (\|aᵢ\| + \|bᵢ\|) | Lance and Williams, The Computer Journal, 1966 |
| Bray-Curtis | Yes | Σ\|aᵢ - bᵢ\| / Σ\|aᵢ + bᵢ\| | Bray and Curtis, Ecological Monographs, 1957 |
| Cosine | Yes | 1 - (a · b) / (\|a\| \|b\|) | None (standard) |
| Correlation | Yes | 1 - Pearson correlation of a and b | None (standard) |

</div>

Bray-Curtis is defined for values that are not negative: on signed channels (CIE Lab a\* and b\*, Oklab) Σ\|aᵢ + bᵢ\| can cancel. Cosine and Correlation ignore the magnitude, so two colors with the same channel proportions have distance 0. The Euclidean distance in CIE Lab is the CIE 1976 color difference, ΔE\*ab.
