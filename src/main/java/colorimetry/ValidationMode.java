package colorimetry;

/**
 * Controls how the library handles invalid or incompatible input.
 *
 * Chosen per value at creation: ColorValue.of(mode, space, values).
 *
 * NONE: no validation, values pass through unchanged (default), even a
 *   number of values other than the space's channel count.
 * RESOLVE: silently resolves what it can: clamps out-of-range bounded
 *   channels to [min, max], wraps the hue, brings values within the ranges
 *   but outside the space's gamut into it at the same hue, converts
 *   mismatched color spaces, etc. It corrects with the space's own data:
 *   extra values are dropped and a missing channel takes the space's
 *   midpoint ({@link ColorSpace#getMidPoint()}); infinity in a bounded
 *   channel becomes the bound it points to; NaN, and infinity in an
 *   unbounded channel, become the midpoint's channel; an alpha that is
 *   NaN becomes 1, and an infinite one 0 or 1. It throws only when the
 *   input carries nothing to read, as unreadable hex text does.
 * ERROR: throws IllegalArgumentException on invalid input: a value that
 *   is not finite, a number of values other than the channel count, a
 *   bounded channel out of range, or values within the ranges that are not
 *   in the space's gamut.
 *
 * The gamut is {@link ColorSpace#isWithinGamut(double[], double, double)}:
 * the box of channel bounds, and the parent's gamut where the box is
 * larger. HCB (127.25, 7.47, 6.08) is within HCB's ranges, but it is sRGB
 * (-3.54, 15.50, -1.24): ERROR rejects it and RESOLVE gives
 * (127.25, 6.08, 6.08).
 *
 * Unbounded channels are never affected regardless of mode.
 *
 * The mode governs input, not results: a conversion, a harmony and a gray
 * are mapped into the target's gamut by their mapping mode in every
 * validation mode, since a conversion has no result without gamut mapping.
 * Programming errors throw in every mode ({@link Preconditions}): a null
 * argument, a channel index out of range, an array of the wrong length,
 * and an invalid space definition.
 */
public enum ValidationMode {
    NONE,
    RESOLVE,
    ERROR
}
