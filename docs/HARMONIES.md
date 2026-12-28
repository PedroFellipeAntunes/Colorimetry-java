# Harmonies

All color harmonies in Colorimetry. A harmony builds a set of colors from one color by rotating its hue and moving its lightness in a native color space, then converts each member back to the color's own space:

```
ColorValue ──harmony(h)──▷ List<ColorValue> (same space, the color first)
```

Every built-in harmony uses OkLCh as its native space, so a hue offset is an angle on a perceptual hue circle and a lightness mix moves OkLCh lightness. [Extending](EXTENDING.md#creating-a-harmony) shows how to add one.

Every harmony of sRGB (230, 96, 40). The hue harmonies are joined by their shape on the OkLCh hue circle, and the lightness harmonies sit on a lightness line at the color's hue; the color is the square:

<p align="center"><img src="../images/harmonies.png" alt="The nine harmonies of one orange color" /></p>

Usage:

```java
import colorimetry.bridge.ColorHex;
import colorimetry.harmony.Complementary;
import colorimetry.harmony.Triadic;
import colorimetry.mapping.Stepwise;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;
import java.util.List;

ColorValue orange = ColorValue.of(Bt709.INSTANCE.gamma(), 230, 96, 40);

// The color first, then the members, all in the color's space: #E66028, #00AA71, #7F7DF9
List<ColorValue> triad = orange.harmony(Triadic.INSTANCE);

// Another mapping mode for members outside the color's gamut: #E66028, #00A9D5
List<ColorValue> pair = orange.harmony(Complementary.INSTANCE, Stepwise.INSTANCE);
String hex = ColorHex.toHex(pair.get(1));
```

## Table of contents

- [Members](#members)
- [Mapping](#mapping)
- [Hue harmonies](#hue-harmonies)
- [Lightness harmonies](#lightness-harmonies)

## Members

Each member is a hue offset in degrees and a lightness mix in [-1, 1]:

- The offset is added to the hue and wrapped into [0, 360). An offset of 0 keeps the hue as it is.
- A negative mix moves the lightness toward the channel's minimum: min + (L - min) × (1 + mix). A mix of -0.5 halves the distance to black.
- A positive mix moves it toward the maximum: L + mix × (max - L). A mix of 0.5 halves the distance to white.
- A mix of 0 keeps the lightness. Chroma is always kept.

The first member of every harmony has offset 0 and mix 0: it is the input color itself, returned as it is, not converted to OkLCh and back. The base class, `AbstractHarmony` in `colorimetry.harmony`, finds the hue and lightness channels of the native space by their roles (hue, and lightness or value), so any space with both can be a native space.

## Mapping

The color is converted to the native space without gamut mapping. A member can fall outside the gamut of the color's space, such as a hue rotated to where that space holds less chroma at the same lightness. Each member after the first is converted back with a mapping mode:

- `color.harmony(h)` uses `HuePreserving`: a member outside the gamut keeps its OkLCh hue and lightness and gives up chroma, so the hue relations of the harmony hold in the result. Next to a corner of the gamut the chroma it keeps can change steeply with the hue: OkLCh blue, sRGB (0, 0, 255), with its hue lowered by 0.04 degrees at the same lightness maps to sRGB (0.0, 50.0, 227.9), its chroma falling from 0.3132 to 0.2629 ([Architecture](ARCHITECTURE.md#gamut-mapping) describes why).
- `color.harmony(h, Stepwise.INSTANCE)` uses the converter's own mapping, as `to(space)` does, which can move a member's hue.

[Architecture](ARCHITECTURE.md#gamut-mapping) describes both modes.

## Hue harmonies

Members at the color's lightness and chroma, at other hues (package `colorimetry.harmony`).

<div align="center">

| Name | Hue offsets (degrees) | Source |
|------|-----------------------|--------|
| Complementary | 0, 180 | Itten, 1960, as summarized by Cohen-Or et al., 2006 |
| Triadic | 0, 120, 240 | Itten, 1960, as summarized by Cohen-Or et al., 2006 |
| Square | 0, 90, 180, 270 | Itten, 1960, as summarized by Cohen-Or et al., 2006 |
| Analogous | 0, -30, 30 | None (convention) |
| Split-complementary | 0, 150, 210 | None (convention) |
| Tetradic | 0, 60, 180, 240 | None (convention) |
| Double split-complementary | 0, 30, 150, 210, 330 | None (convention) |

</div>

Cohen-Or, Sorkine, Gal, Leyvand and Xu, "Color Harmonization" (ACM Transactions on Graphics 25(3), 2006), section 2, summarize Itten's harmonies: complementary colors as a two-color harmony, hues forming an equilateral triangle as a three-color harmony, and hues forming a square as a four-color harmony. The other hue sets are conventions of color tools and design handbooks with no single defining reference. Some tools use the name double split-complementary for other sets of hues.

## Lightness harmonies

Members at the color's hue and chroma, at other lightnesses (package `colorimetry.harmony`).

<div align="center">

| Name | Lightness mixes | Source |
|------|-----------------|--------|
| Monochromatic | 0, -0.5, -0.25, 0.25, 0.5 | None (convention) |
| Shades | 0, -0.25, -0.5, -0.75 | None (convention) |

</div>

Monochromatic lists the color first, as every harmony does; sorted by lightness its members are -0.5, -0.25, 0, 0.25 and 0.5.
