# Extending Colorimetry

How to create a color space or a grayscale method. [Contributing](../CONTRIBUTING.md) covers the rest of the workflow for a change to the library: where the class goes, registration, the tests to run and pull requests.

## Table of contents

- [Creating a color space](#creating-a-color-space)
- [Channel layout](#channel-layout)
- [Configurable parents](#configurable-parents)
- [Polar forms of a Lab-like space](#polar-forms-of-a-lab-like-space)
- [Gamut test from the parent](#gamut-test-from-the-parent)
- [Implementing ColorSpace directly](#implementing-colorspace-directly)
- [Creating a grayscale method](#creating-a-grayscale-method)

## Creating a color space

A new space needs only its conversion to and from its parent: it then works with every other space in the library.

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

Add a `public static final INSTANCE` singleton as the first field. Pass the constructor a display name, the parent (the closest existing space in the hierarchy) and the channel layout. Name the space as its defining source prints it, with subscripts as lowercase letters (see [Display names](COLOR_SPACES.md#display-names)), and cite the source, with edition, section and page, in the class Javadoc.

`toParent` and `fromParent` are final: they apply the rules of [Domain of a conversion](ARCHITECTURE.md#domain-of-a-conversion) (non-finite input, negative radial values, the achromatic rule) and call `convertToParent` and `convertFromParent`, which receive only finite values. Both return new arrays and never modify their argument.

Where the formulas stop holding, follow [Domain of a conversion](ARCHITECTURE.md#domain-of-a-conversion): state an input with no color in the class Javadoc under "Domain of the inverse" and list it in `src/test/resources/domain/documented-nan.txt`. Do not clamp inside the formula: an out-of-gamut result is the conversion engine's to map.

Everything else comes from the name, the parent and the layout, and those methods are final: channel names and ranges, bounds, channel roles and the hue and radial channels, `normalize` and `denormalize`, `formatRaw`, and the bound checks `isWithinBounds` and `clipToBounds` that gamut handling and `RESOLVE` use.

## Channel layout

A `ChannelLayout` is one `Channel` per channel. Each channel has its range, its role (`ChannelRole`), whether it is bounded, and whether its range is nominal (measured from the 8-bit sRGB cube, rounded outward to 4 decimals; see [Nominal ranges](COLOR_SPACES.md#nominal-ranges)). Each `with` method of `Channel` returns a new channel:

- `withRole(role)` places the channel: `HUE` (in degrees, starts at 0 and wraps) and one radial role (`RADIAL`, `SATURATION` or `INCLINATION`) make the space cylindrical; `LIGHTNESS`, `VALUE`, `WHITENESS`, `BLACKNESS` and `MAGNITUDE` tell the achromatic rule and gamut mapping where the achromatic axis is. `ChannelLayout.of` rejects inconsistent roles (a role twice, a radial channel without a hue, a saturation without exactly one lightness or value, whiteness without blackness).
- `withBound()` limits the channel to its range; the space is bounded, with a gamut that conversions map into, when every channel is.
- `withNominalRange()` marks a range measured rather than defined by the model; such a channel is never bounded.
- `withRounding()` shows raw values rounded (every channel of a layout must agree), and `withShortName(...)` replaces the short name derived from the full one.

## Configurable parents

For a configurable parent, use the constructor that also takes the default parent and the accepted parent type: it names the space with `ColorSpace.nameWithParent`, rejects a null parent or one of the wrong type with `IllegalArgumentException`, and leaves the `of(parent)` factory a one-liner. `parentToUnit(parentRaw)` and `unitToParent(unit)` map the parent's values to `[0, 1]` by each parent channel's range and back, for models defined on unit values. The accepted parent type is `RgbLike.class`, `XyzLike.class` or `LabLike.class` (see [Configurable parents](COLOR_SPACES.md#configurable-parents)). Add a static `of(parent)` factory.

An RGB space that implements `RgbLike` provides `linear()` and `gamma()` methods returning cached instances, with `INSTANCE` being the linear variant. Put the class in `colorimetry.spaces.rgb`: derive the RGB-to-XYZ matrix from the primaries and the parent's white with `RgbPrimaryMatrix.rgbToXyz(PRIMARIES, parent.referenceWhite())` and its inverse with `ColorMath.invert` (never paste matrix literals), and describe the gamma curve with a `TransferCurve` (both are package-private helpers of that package). `lumaCoefficients()` reads the Y row of the matrix through the linear variant's conversion; override it with the published weights when the standard publishes luma weights. Models defined on display values (hue spaces, CMY) take the gamma variant as their default parent. A `LabLike` space declares `chromaExtent()` and `magnitudeExtent()`.

## Polar forms of a Lab-like space

A polar form of a Lab-like space (lightness, chroma, hue) extends `PolarLabSpace`, which fixes the conversion and the channel layout; the subclass gives only its name, parent, default parent and channel names, as `CieLch`, `CieLchuv`, `Oklch` and `JzCzHz` do. The chroma range is the parent's `chromaExtent()`.

## Gamut test from the parent

A space whose inverse is costly outside its gamut can override `isWithinBoundsFromParent(parentRaw, absoluteTolerance, rangeTolerance)`, which gamut mapping asks at every bisection step ([Gamut mapping](ARCHITECTURE.md#gamut-mapping) gives the default and RYB's override).

## Implementing ColorSpace directly

Implementing `ColorSpace` directly also works: the metadata methods are then written by hand, and the interface's defaults cover the rest (bounds inherited from the parent, channel roles from `isCylindrical`, `hueChannel` and `radialChannel`, `isWithinBounds`, `clipToBounds`, the midpoint). The domain rules are then the implementation's own.

## Creating a grayscale method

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

Add a `public static final INSTANCE` singleton. Pass the native space to the constructor - the color space where the method operates (e.g. `CieLab.INSTANCE`, `Oklab.INSTANCE`, `Bt709.INSTANCE.gamma()`). Implement `toGrayNative()` - receives raw values in the native space, returns achromatic values in the same space (e.g. zero chromatic channels). `AbstractGrayscale.toGray` handles conversion to/from the native space.

For luma-weighted methods, put the class in `colorimetry.grayscale.luma` and extend the package-private `LumaGrayscale`, passing the RGB space; it weighs the channels by the space's `lumaCoefficients()` (see [Configurable parents](COLOR_SPACES.md#configurable-parents)). Do not hardcode coefficients in the grayscale method.
