# Extending Colorimetry

How to create a color space, a grayscale method, a distance metric, a contrast method, a harmony, a mapping mode or a hue interpolation mode. [Contributing](../CONTRIBUTING.md) covers the rest of the workflow for a change to the library: where the class goes, registration, the tests to run and pull requests.

## Table of contents

- [Creating a color space](#creating-a-color-space)
- [Channel layout](#channel-layout)
- [Configurable parents](#configurable-parents)
- [Polar forms of a Lab-like space](#polar-forms-of-a-lab-like-space)
- [Gamut test from the parent](#gamut-test-from-the-parent)
- [Implementing ColorSpace directly](#implementing-colorspace-directly)
- [Creating a grayscale method](#creating-a-grayscale-method)
- [Creating a distance metric](#creating-a-distance-metric)
- [Creating a contrast method](#creating-a-contrast-method)
- [Creating a harmony](#creating-a-harmony)
- [Creating a mapping mode](#creating-a-mapping-mode)
- [Creating a hue interpolation mode](#creating-a-hue-interpolation-mode)

## Creating a color space

A new space needs only its conversion to and from its parent. It then works with every other space in the library.

A space extends `AbstractColorSpace`, describes its channels with a `ChannelLayout`, and writes the conversion to and from the parent. This example is sRGB with each channel scaled from [0, 255] to [0, 1]:

```java
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * sRGB with each channel scaled from [0, 255] to [0, 1].
 */
public final class MySpace extends AbstractColorSpace {
    public static final MySpace INSTANCE = new MySpace();

    private static final double SCALE = 255.0;

    private MySpace() {
        super("My Space", Bt709.INSTANCE.gamma(), ChannelLayout.of(
            Channel.of("Red", 0.0, 1.0).withBound(),
            Channel.of("Green", 0.0, 1.0).withBound(),
            Channel.of("Blue", 0.0, 1.0).withBound()));
    }

    @Override
    protected double[] convertToParent(double[] raw) {
        // A real model's inverse formulas go here: this space's raw values to the parent's
        return new double[] {raw[0] * SCALE, raw[1] * SCALE, raw[2] * SCALE};
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        // A real model's forward formulas go here: the parent's raw values to this space's
        return new double[] {parentRaw[0] / SCALE, parentRaw[1] / SCALE, parentRaw[2] / SCALE};
    }
}
```

The space is registered once. It then converts to and from every other space:

```java
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.hue.Hsb;
import colorimetry.value.ColorValue;

public final class MySpaceExample {
    public static void main(String[] args) {
        ColorSpaceRegistry.INSTANCE.register(MySpace.INSTANCE);

        ColorValue orange = ColorValue.of(MySpace.INSTANCE, 1.0, 0.4, 0.0);
        // Prints HSB[24.0, 100.0, 100.0] alpha=1.0
        System.out.println(orange.to(Hsb.INSTANCE));
    }
}
```

The class follows these rules:

- A `public static final INSTANCE` singleton is the first field.
- The constructor takes a display name, the parent (the closest existing space in the hierarchy) and the channel layout.
- The display name is the form the defining source prints, with subscripts as lowercase letters (see [Display names](COLOR_SPACES.md#display-names)).
- The class Javadoc cites the source, with edition, section and page.

`toParent` and `fromParent` are final. They apply the rules of [Domain of a conversion](ARCHITECTURE.md#domain-of-a-conversion) (non-finite input, negative radial values and the achromatic rule), then call `convertToParent` and `convertFromParent`. These two methods receive only finite values. Both return new arrays and never modify their argument.

Where the formulas stop holding, the space follows [Domain of a conversion](ARCHITECTURE.md#domain-of-a-conversion). An input with no color is stated in the class Javadoc under "Domain of the inverse" and listed in `src/test/resources/domain/documented-nan.txt`. The formula does not clamp: mapping an out-of-gamut result is the conversion engine's job.

Everything else comes from the name, the parent and the layout, through final methods: channel names and ranges, bounds, channel roles, the hue and radial channels, `normalize` and `denormalize`, `formatRaw`, the bound checks `isWithinBounds` and `clipToBounds` that gamut handling and `RESOLVE` use, and the gamut checks `isWithinParentGamut` and `isWithinGamut` that validation uses.

## Channel layout

A `ChannelLayout` is one `Channel` per channel. Each channel has a range, a role (`ChannelRole`), and flags for whether it is bounded and whether its range is nominal, that is, measured from the 8-bit sRGB cube and rounded outward to 4 decimals (see [Nominal ranges](COLOR_SPACES.md#nominal-ranges)). `Channel.of(name, min, max)` creates a channel, and each `with` method returns a new one:

| Method | Effect |
|--------|--------|
| `withRole(role)` | Places the channel. `HUE` (in degrees, starts at 0 and wraps) and one radial role (`RADIAL` or `SATURATION`) make the space cylindrical. `LIGHTNESS`, `VALUE`, `WHITENESS`, `BLACKNESS` and `MAGNITUDE` tell the achromatic rule and gamut mapping where the achromatic axis is. A space with `HUE` and `LIGHTNESS` or `VALUE` can be the native space of a harmony. |
| `withBound()` | Limits the channel to its range. A space is bounded, with a gamut that conversions map into, when every channel is. |
| `withNominalRange()` | Marks a range measured rather than defined by the model. Such a channel is never bounded. |
| `withRounding()` | `ColorValue.get()` returns the channel's value rounded to an integer; the stored value, which conversions and `toString()` use, is not rounded. Every channel of a layout must agree. |
| `withShortName(name)` | Replaces the short name derived from the full one. |
| `withZeroOnAchromaticAxis()` | Declares the channel 0 for every color neutral to the space's white, by the model's definition, as HSB's saturation and CIE Lab's a\* and b\* are. Allowed on a radial channel or one with no role. Declare it only where the model's source defines it, and cite the source in the class Javadoc: a color appearance model with incomplete adaptation gives white a chroma and does not declare it. `ColorSpace.isZeroOnAchromaticAxis(i)` reads it, and the tests of the radial channel at white select spaces by it. A polar form of a Lab-like space derives it from the parent's two opponent channels. |

`ChannelLayout.of` rejects inconsistent roles: a role twice, a radial channel without a hue, a saturation without exactly one lightness or value, and whiteness without blackness.

`withBoxWithinParentBounds()`, on the layout, returns a copy that declares the box within the parent's box: every value within the bounds converts, through `toParent`, to a value within the parent's bounds, whatever parent the space accepts. Validation then stops its gamut check at the space when the parent's box is also the parent's gamut (see [Gamut of a space](ARCHITECTURE.md#gamut-of-a-space)). Declare it only where it holds by the model's construction or its source, and give the reason in the class Javadoc. HSB declares it because the hexcone gives every RGB channel between B (1 - S) and B; an RGB space's encoded variant, because its transfer curve maps [0, 1] onto [0, 1]. A model whose channels can combine past the parent's gamut does not declare it: HCB's chroma can exceed its brightness. Without the declaration the check converts to the parent, which is always correct and costs one conversion. `BoxDeclarationTests` checks every declaration on a grid over the box.

## Configurable parents

A space with a configurable parent uses the constructor that also takes the default parent and the accepted parent type: `RgbLike.class`, `XyzLike.class` or `LabLike.class`. That constructor names the space with `ColorSpace.nameWithParent` and rejects a null parent, or one of the wrong type, with `IllegalArgumentException`. The space adds a static `of(parent)` factory, which the constructor reduces to one line.

`parentToUnit(parentRaw)` maps the parent's values to `[0, 1]` by each parent channel's range, and `unitToParent(unit)` maps them back. They serve models defined on unit values.

An RGB space that implements `RgbLike` follows these rules:

- It provides `linear()` and `gamma()` methods that return cached instances, and `INSTANCE` is the linear variant.
- The class goes in `colorimetry.spaces.rgb`.
- A display RGB space extends the package-private `RgbConversionSpace` with the layout `DisplayRgb.LAYOUT`. The linear variant passes `DisplayRgb.linear(primaries, parent)`, which derives the RGB-to-XYZ matrix from the primaries and the parent's white with `RgbPrimaryMatrix` and its inverse with `ColorMath.invert`. Matrix literals are never pasted. The encoded variant passes `DisplayRgb.encoded(curve)`, with a `TransferCurve` for the gamma curve. `Bt709` shows both.
- A scene-linear space, unbounded with no transfer curve, extends `SceneLinearRgbSpace` with its name, parent and primaries, as `AcesCg` does.
- A space whose standard publishes luma weights overrides `lumaCoefficients()` with those weights.

Models defined on display values (hue spaces, CMY) take the gamma variant as their default parent. A `LabLike` space declares `chromaExtent()` and `magnitudeExtent()`. What each method of the parent types returns, and how a space on another parent is named, is in [Configurable parents](COLOR_SPACES.md#configurable-parents).

## Polar forms of a Lab-like space

A polar form of a Lab-like space (lightness, chroma, hue) extends `PolarLabSpace`, which fixes the conversion and the channel layout. The subclass gives only its name, parent, default parent and channel names, as `CieLch`, `CieLchuv`, `Oklch` and `JzCzHz` do. The chroma range is the parent's `chromaExtent()`.

## Gamut test from the parent

A space whose inverse is costly outside its gamut can override `isWithinBoundsFromParent(parentRaw, absoluteTolerance, rangeTolerance)`, which gamut mapping asks at every bisection step. [Gamut mapping](ARCHITECTURE.md#gamut-mapping) gives the default and RYB's override.

## Implementing ColorSpace directly

A space can also implement `ColorSpace` directly. Its metadata methods are then written by hand, and the interface's defaults cover the rest: bounds inherited from the parent, channel roles from `isCylindrical`, `hueChannel` and `radialChannel`, `isWithinBounds`, `clipToBounds`, `isWithinGamut`, the midpoint, and `isAchromatic`, which then tests only the radial channel. `isBoxWithinParentGamut()` answers false unless overridden, so the gamut check goes on to the parent. The domain rules are then the implementation's own.

## Creating a grayscale method

A grayscale method extends `AbstractGrayscale` (package `colorimetry.grayscale`), which converts to and from the native space, and is registered. A method that keeps one channel of its native space extends `ChannelGrayscale` instead:

```java
import colorimetry.grayscale.AbstractGrayscale;
import colorimetry.spaces.perceptual.Oklab;

/**
 * Keeps the Oklab lightness and zeroes both opponent channels.
 */
public final class MyGrayscale extends AbstractGrayscale {
    public static final MyGrayscale INSTANCE = new MyGrayscale();

    private MyGrayscale() {
        // The native space: the space where the operation is defined
        super(Oklab.INSTANCE, "My Method");
    }

    @Override
    public double[] toGrayNative(double[] raw) {
        // A real method's formula goes here; this one zeroes the chromatic channels
        return new double[] {raw[0], 0.0, 0.0};
    }
}
```

The method is registered once, and then applies to a color in any space:

```java
import colorimetry.registry.GrayscaleRegistry;
import colorimetry.spaces.hue.Hsb;
import colorimetry.value.ColorValue;

public final class MyGrayscaleExample {
    public static void main(String[] args) {
        GrayscaleRegistry.INSTANCE.register(MyGrayscale.INSTANCE);

        ColorValue sky = ColorValue.of(Hsb.INSTANCE, 210, 80, 90);
        // Prints HSB[0.0, 0.0, 53.15238725729866] alpha=1.0
        System.out.println(sky.toGrayscale(MyGrayscale.INSTANCE));
    }
}
```

The method follows these rules:

- A `public static final INSTANCE` singleton holds the method.
- The constructor receives the native space, the color space where the method operates, such as `CieLab.INSTANCE`, `Oklab.INSTANCE` or `Bt709.INSTANCE.gamma()`.
- `toGrayNative()` receives raw values in the native space and returns achromatic values in the same space, for example by zeroing the chromatic channels.
- `AbstractGrayscale.toGray` handles the conversion to and from the native space.

A luma-weighted method goes in `colorimetry.grayscale.luma` and extends the package-private `LumaGrayscale`, which receives the RGB space. `LumaGrayscale` weighs the channels by the space's `lumaCoefficients()` (see [Configurable parents](COLOR_SPACES.md#configurable-parents)), so the method does not hardcode coefficients.

## Creating a distance metric

A distance metric extends `AbstractDistanceMetric` (package `colorimetry.metric`) and is registered. A color-difference metric gives the base its native space, and the base converts both colors into it before the formula:

```java
import colorimetry.metric.AbstractDistanceMetric;
import colorimetry.spaces.perceptual.Oklab;

/**
 * The Euclidean distance in Oklab with the opponent channels doubled.
 */
public final class MyMetric extends AbstractDistanceMetric {
    public static final MyMetric INSTANCE = new MyMetric();

    private MyMetric() {
        // The native space, the display name and the symmetry
        super(Oklab.INSTANCE, "My Metric", true);
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        // A real metric's formula goes here, on values of the native space
        double dL = a[0] - b[0];
        double da = 2.0 * (a[1] - b[1]);
        double db = 2.0 * (a[2] - b[2]);

        return Math.sqrt(dL * dL + da * da + db * db);
    }
}
```

The metric is registered once, and then measures colors in any spaces:

```java
import colorimetry.registry.MetricRegistry;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

public final class MyMetricExample {
    public static void main(String[] args) {
        MetricRegistry.INSTANCE.register(MyMetric.INSTANCE);

        ColorValue sky = ColorValue.of(Hsb.INSTANCE, 210, 80, 90);
        ColorValue sea = ColorValue.of(Bt709.INSTANCE.gamma(), 20, 110, 160);
        // Prints 0.16131210734995666
        System.out.println(sky.distance(sea, MyMetric.INSTANCE));
    }
}
```

The metric follows these rules:

- A `public static final INSTANCE` singleton holds the metric.
- The constructor receives the native space, the space where the formula is defined, such as `CieLab.INSTANCE` or `Oklab.INSTANCE`, the display name, and whether the distance from a to b equals the distance from b to a.
- `computeUnchecked()` holds the formula. It receives two arrays of raw values in the native space, already checked, and must not modify them. When the metric is not symmetric, the first array is the reference and the second the sample. The public `compute()` is final in the base: it checks the arrays, one value per channel of the native space (equal lengths for a generic metric), then calls `computeUnchecked()`. The library calls `computeUnchecked()` once it has checked the colors itself.
- `AbstractDistanceMetric.distance` converts each color into the native space with `ColorConverter.convertRawUnchecked`, after checking both colors. The converted values are used only inside the metric, so they are not mapped into a gamut and no bounded channel is clamped: two colors above white keep their different lightness.
- `isSymmetric()` returns the symmetry given to the constructor, and `MetricTests` checks it.

A generic metric, which computes in the colors' own space, passes null as the native space, as `Euclidean` does: `super(null, "Euclidean", true)`. For two colors in different spaces, `ColorValue.distance` then follows the first color's `ValidationMode`: `RESOLVE` converts the other color into the first color's space, `ERROR` throws and `NONE` uses the other color's values as they are. `MetricTests` checks every registered metric, and checks symmetry for the metrics that declare it.

## Creating a contrast method

A contrast method extends `AbstractContrastMethod` (package `colorimetry.contrast`) and is registered. The base converts both colors into CIE XYZ D65 with `ColorConverter.convertRaw`, as a distance metric's base converts into its native space, reads the relative luminance Y of each, and passes the two to `fromLuminance()`:

```java
import colorimetry.contrast.AbstractContrastMethod;

/**
 * The difference of relative luminance, |Ya - Yb|, from 0 to 1.
 */
public final class MyContrast extends AbstractContrastMethod {
    public static final MyContrast INSTANCE = new MyContrast();

    private MyContrast() {
        // The display name and the symmetry; the native space is CIE XYZ D65
        super("My Contrast", true);
    }

    @Override
    protected double fromLuminance(double ya, double yb) {
        // A real method's formula goes here, on two luminances of 0 or more, 1 at the white
        return Math.abs(ya - yb);
    }
}
```

The method is registered once, and then compares colors in any spaces:

```java
import colorimetry.registry.ContrastRegistry;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

public final class MyContrastExample {
    public static void main(String[] args) {
        ContrastRegistry.INSTANCE.register(MyContrast.INSTANCE);

        ColorValue sky = ColorValue.of(Hsb.INSTANCE, 210, 80, 90);
        ColorValue sea = ColorValue.of(Bt709.INSTANCE.gamma(), 20, 110, 160);
        // Prints 0.1051542017916045
        System.out.println(sky.contrast(sea, MyContrast.INSTANCE));
    }
}
```

The method follows these rules:

- A `public static final INSTANCE` singleton holds the method.
- The constructor receives the display name and whether the contrast of a and b equals the contrast of b and a. The native space is CIE XYZ D65, whose white has Y = 1.
- `fromLuminance()` receives the two luminances in the order of the colors, the first being the color `contrast` is called on. The base has already clamped a negative Y to 0 and returned NaN for a NaN Y, so the formula never sees either.
- A method that needs more than the luminance, or another native space, implements `ContrastMethod` directly, or extends `AbstractColorPairMeasure` (package `colorimetry.measure`) with its own native space, writes its formula in `computeUnchecked()` and calls `computeInNativeSpace` from `contrast()`.
- `ContrastTests` checks every registered method: symmetry when `isSymmetric()` is true, finite results on sRGB colors other than black, the contrast of a color with itself, the clamp and NaN.

## Creating a harmony

A harmony extends `AbstractHarmony` (package `colorimetry.harmony`) and is registered. It passes its native space and its members to the constructor, and the base builds the members and converts to and from the native space:

```java
import colorimetry.harmony.AbstractHarmony;
import colorimetry.spaces.perceptual.Oklch;

/**
 * The color, its complement, and both a quarter of the way toward black.
 */
public final class MyHarmony extends AbstractHarmony {
    public static final MyHarmony INSTANCE = new MyHarmony();

    private MyHarmony() {
        // The native space, the display name, then each member's hue offset in degrees and lightness mix in [-1, 1]
        super(Oklch.INSTANCE, "My Harmony", new double[] {0, 180, 0, 180}, new double[] {0, 0, -0.25, -0.25});
    }
}
```

The harmony is registered once, and then applies to a color in any space:

```java
import colorimetry.registry.HarmonyRegistry;
import colorimetry.spaces.hue.Hsb;
import colorimetry.value.ColorValue;

public final class MyHarmonyExample {
    public static void main(String[] args) {
        HarmonyRegistry.INSTANCE.register(MyHarmony.INSTANCE);

        ColorValue sky = ColorValue.of(Hsb.INSTANCE, 210, 80, 90);
        // Prints the four members in HSB, the color first:
        // HSB[210.0, 80.0, 90.0] alpha=1.0
        // HSB[39.1033653264933, 99.99988700943405, 72.27913887376015] alpha=1.0
        // HSB[207.17247155542952, 99.99998034393741, 65.13390035812333] alpha=1.0
        // HSB[38.39179898292065, 99.99985604523582, 48.78622869874816] alpha=1.0
        sky.harmony(MyHarmony.INSTANCE).forEach(System.out::println);
    }
}
```

The harmony follows these rules:

- A `public static final INSTANCE` singleton holds the harmony.
- The constructor receives the native space, the display name, and one hue offset and one lightness mix per member. The native space needs a channel with the hue role and one with the lightness or value role; `AbstractHarmony` finds them by role, so OkLCh, CIE LCh, HSB and HSL all work, and rejects a space without them.
- The first member has offset 0 and mix 0: `harmony()` returns the input color itself there. The constructor rejects any other first member.
- An offset is added to the hue and wrapped; a negative mix moves the lightness toward the channel's minimum, a positive one toward its maximum (see [Harmonies](HARMONIES.md#members)). Every other channel is kept.
- `ColorValue.harmony(h)` brings a member outside the color's gamut into it with `HuePreserving`, and `harmony(h, mode)` with any mapping mode.

## Creating a mapping mode

A mapping mode implements `MappingMode` (package `colorimetry`) and is registered. `map()` receives a color in one space and returns it in another, inside that space's gamut:

```java
import colorimetry.ColorSpace;
import colorimetry.MappingMode;
import colorimetry.engine.ColorConverter;

/**
 * Converts without mapping, then clamps each channel into its bounds: inside
 * the gamut of a space whose gamut is its box of channel ranges, such as an
 * RGB space, but not of HSI or HCB, whose box holds values that are not
 * colors.
 */
public final class MyMapping implements MappingMode {
    public static final MyMapping INSTANCE = new MyMapping();

    private MyMapping() {
    }

    @Override
    public String displayName() {
        return "My Mapping";
    }

    @Override
    public double[] map(ColorSpace source, ColorSpace target, double[] raw) {
        // clipToBounds returns a new array, and convertRaw leaves the input untouched
        return target.clipToBounds(ColorConverter.convertRaw(source, target, raw));
    }
}
```

The mode is registered once, and then converts a color into any space:

```java
import colorimetry.registry.MappingModeRegistry;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.value.ColorValue;

public final class MyMappingExample {
    public static void main(String[] args) {
        MappingModeRegistry.INSTANCE.register(MyMapping.INSTANCE);

        ColorValue green = ColorValue.of(Oklch.INSTANCE, 0.6, 0.3, 150);
        // Prints sRGB[0.0, 169.67489141562137, 0.0] alpha=1.0
        System.out.println(green.to(Bt709.INSTANCE.gamma(), MyMapping.INSTANCE));
    }
}
```

The mode follows these rules:

- A `public static final INSTANCE` singleton holds the mode.
- `map()` must not modify its input array, which may be a color's internal storage, and returns a new array in the target's raw units.
- A finite result lies inside the target's gamut (`isWithinGamut` with `ColorConverter.GAMUT_TOLERANCE`), and non-finite input gives NaN in every channel, as `ColorConverter.convert` does.
- `ColorValue.to(space, mode)` and `ColorValue.harmony(h, mode)` use the mode; `to(space)` always maps stepwise.

## Creating a hue interpolation mode

A hue interpolation mode implements `HueInterpolation` (package `colorimetry`) and is registered. `arc()` receives two hues in [0, period) and returns the signed arc from the first to the second; the hue at factor t is h1 + arc * t, wrapped into [0, period):

```java
import colorimetry.HueInterpolation;

/**
 * The shorter arc, with hues half a circle apart always increasing:
 * Shorter keeps the direction of h2 - h1 there.
 */
public final class MyHueInterpolation implements HueInterpolation {
    public static final MyHueInterpolation INSTANCE = new MyHueInterpolation();

    private MyHueInterpolation() {
    }

    @Override
    public String displayName() {
        return "My Hue Interpolation";
    }

    @Override
    public double arc(double h1, double h2, double period) {
        double d = h2 - h1;

        if (d > period / 2.0) {
            return d - period;
        }

        if (d <= -period / 2.0) {
            return d + period;
        }

        return d;
    }
}
```

The mode is registered once, and then interpolates colors in any cylindrical space:

```java
import colorimetry.registry.HueInterpolationRegistry;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.value.ColorValue;

public final class MyHueInterpolationExample {
    public static void main(String[] args) {
        HueInterpolationRegistry.INSTANCE.register(MyHueInterpolation.INSTANCE);

        ColorValue cyan = ColorValue.of(Oklch.INSTANCE, 0.7, 0.1, 180);
        ColorValue pink = ColorValue.of(Oklch.INSTANCE, 0.7, 0.1, 0);
        // Prints OkLCh[0.7, 0.1, 90.0] alpha=1.0: Shorter keeps the direction of 0 - 180
        System.out.println(cyan.lerp(pink, 0.5));
        // Prints OkLCh[0.7, 0.1, 270.0] alpha=1.0
        System.out.println(cyan.lerp(pink, 0.5, MyHueInterpolation.INSTANCE));
    }
}
```

The mode follows these rules:

- A `public static final INSTANCE` singleton holds the mode.
- `arc()` returns h2 - h1 with the period added or taken away; the default `interpolate()` wraps the hues and the result.
- `ColorValue.lerp(other, t, mode)` uses the mode for two chromatic colors. When one color is achromatic, the result keeps the other's hue and the mode is not called; `lerp(other, t)` uses `Shorter`.
