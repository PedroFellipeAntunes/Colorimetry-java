# Contrast

All contrast methods in Colorimetry, in package `colorimetry.contrast`. `ColorValue.contrast(other, method)` measures how far apart the luminances of two colors are:

```
ColorValue ──contrast(other, method)──▷ double
```

A contrast method has a native space, as a color-difference metric does. It converts both colors into that space, each from its own space, with `ColorConverter.convertRaw`, and computes there, so colors of different spaces and validation modes compare without one being resolved into the other. The converted values are used only inside the method, so they are not mapped into a gamut and no bounded channel is clamped: a color above white keeps a Y above 1.

A method declares whether the contrast of a and b equals the contrast of b and a (`isSymmetric()`). WCAG 2.1, L\* Difference and Michelson are symmetric. Weber is not: `a.contrast(b, Weber.INSTANCE)` reads a as the target and b as its background.

Seven pairs of sRGB colors, each shown as text on a background, with the value of every method. Black on white gives 21 in WCAG 2.1, while sRGB red on green (0, 148, 0), whose luminances are 0.2126 and 0.2118, gives 1.003: the methods compare luminance only, not hue.

<p align="center"><img src="../images/contrast.png" alt="Seven color pairs as text on a background, with their WCAG 2.1, L* Difference, Weber and Michelson contrast" /></p>

Usage:

```java
import colorimetry.bridge.ColorHex;
import colorimetry.contrast.ContrastMethod;
import colorimetry.contrast.Wcag21;
import colorimetry.registry.ContrastRegistry;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

ColorValue orange = ColorValue.of(Bt709.INSTANCE.gamma(), 230, 96, 40);
ColorValue white = ColorHex.parse("#FFFFFF");

// The WCAG 2.1 contrast ratio: 3.4602484947636403
double ratio = orange.contrast(white, Wcag21.INSTANCE);

// Every registered method: L* Difference 42.59031284496099, Weber -0.7465535852153525, Michelson 0.5956007184747635
for (ContrastMethod method : ContrastRegistry.INSTANCE.getEntries()) {
    System.out.println(method.displayName() + ": " + orange.contrast(white, method));
}
```

## Table of contents

- [Methods](#methods)
- [Luminance rules](#luminance-rules)
- [Reference values](#reference-values)

## Methods

Each method reads the relative luminance Y of the two colors in CIE XYZ D65, whose white has Y = 1. Ymax is the larger Y of the two and Ymin the smaller. For Weber, Yt is the Y of this color, the target, and Yb the Y of the other color, the background.

<div align="center">

| Name | Native space | Symmetric | Formula | Range | Source |
|------|--------------|-----------|---------|-------|--------|
| WCAG 2.1 | CIE XYZ D65 | Yes | (Ymax + 0.05) / (Ymin + 0.05) | 1 to 21 | W3C, WCAG 2.1, 2018: definitions of contrast ratio and relative luminance |
| L\* Difference | CIE XYZ D65 | Yes | \|L\*1 − L\*2\|, L\* of Y with the white at Y = 1 | 0 to 100 | CIE 015:2018; the tone difference of HCT in Material Design |
| Weber | CIE XYZ D65 | No | (Yt − Yb) / Yb | −1 to positive infinity | Peli, Journal of the Optical Society of America A 7(10), 1990: Weber contrast relative to the background luminance |
| Michelson | CIE XYZ D65 | Yes | (Ymax − Ymin) / (Ymax + Ymin) | 0 to 1 | Michelson, Studies in Optics, 1927; Peli, 1990 |

</div>

WCAG 2.1 takes the luminance from the library's sRGB curve, whose linear segment ends at 0.04045 (IEC 61966-2-1). The WCAG text gives 0.03928. No 8-bit sRGB value lies between the two, so every 8-bit color gets the same Y either way; between them the two curves differ by less than 8e-7 in Y.

L\* Difference computes L\* with `CieLab.lightnessOf`, the function CIE Lab's L\* uses.

Weber divides by the background's luminance, so its sign says which color is brighter: negative for a target darker than its background, down to −1 for a black target, and positive for a brighter one. A background Y of 0 gives positive infinity when the target's Y is above 0, and 0 when both are 0. Michelson gives 0 for two luminances of 0.

## Luminance rules

Two rules hold for every method, before its formula:

- A negative Y, which raw values outside a bounded space can give, is clamped to 0.
- A NaN Y gives NaN.

## Reference values

Rounded to 3 decimals. Only Weber changes when the target and the background swap.

<div align="center">

| Target on background (sRGB) | WCAG 2.1 | L\* Difference | Weber | Michelson |
|-----------------------------|----------|----------------|-------|-----------|
| #000000 on #FFFFFF | 21 | 100 | −1 | 1 |
| #FFFFFF on #000000 | 21 | 100 | positive infinity | 1 |
| #777777 on #FFFFFF | 4.478 | 49.966 | −0.816 | 0.689 |
| #767676 on #FFFFFF | 4.542 | 50.363 | −0.819 | 0.693 |
| A color on itself | 1 | 0 | 0 | 0 |

</div>

#767676 is the lightest gray that reaches the 4.5 that WCAG 2.1 asks of body text on white.
