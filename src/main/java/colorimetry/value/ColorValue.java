package colorimetry.value;

import colorimetry.ColorSpace;
import colorimetry.DistanceMetric;
import colorimetry.Grayscale;
import colorimetry.Harmony;
import colorimetry.HueInterpolation;
import colorimetry.MappingMode;
import colorimetry.Preconditions;
import colorimetry.ValidationMode;
import colorimetry.contrast.ContrastMethod;
import colorimetry.engine.ColorConverter;
import colorimetry.interpolation.Shorter;
import colorimetry.mapping.HuePreserving;
import colorimetry.math.ColorMath;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * An immutable color value in a specific color space, stored as raw doubles
 * in the native units of that space. Every operation returns a new instance.
 *
 * Alpha is carried as a separate field, never used in color math.
 * Conversions preserve it unchanged.
 *
 * Creation:
 *   of(space, values...): from raw values
 *   of(space, values, alpha): from raw values with explicit alpha
 *   ofNormalized(space, values...): from normalized values
 *   ofNormalized(space, values, alpha): from normalized values with explicit alpha
 *
 * Reading:
 *   get(i): value of component i, formatted by the space
 *   get(): all values, formatted by the space
 *   getNormalized(i): normalized value for component i
 *   getNormalized(): all normalized values
 *   alpha(): alpha value
 *   space(): color space descriptor
 *
 * Conversion:
 *   to(target): converts via parent hierarchy
 *   toGrayscale(method): achromatic equivalent, stays in same space
 *
 * Comparison:
 *   distance(other, metric): distance using a DistanceMetric
 *   lerp(other, t): linear interpolation by factor t
 *
 * Hex strings and java.awt.Color go through colorimetry.bridge (ColorHex,
 * ColorAwt).
 *
 * Each value carries a {@link ValidationMode}, chosen at creation (NONE
 * unless given). The factories validate the values with it against the
 * space's gamut ({@link ColorSpace#isWithinGamut(double[], double, double)}):
 * ERROR rejects values outside it, RESOLVE brings them into it. to, lerp
 * and toGrayscale pass the mode to their result, and distance and lerp use
 * it to resolve a color of another space.
 */
public final class ColorValue {
    // Basic metadata for alpha channel used in all colorspaces
    public static final String ALPHA_LABEL = "Alpha";
    public static final double ALPHA_MIN = 0.0;
    public static final double ALPHA_MAX = 1.0;

    private final double[] raw;
    private final ColorSpace space;
    private final double alpha;
    private final ValidationMode mode;

    /**
     * Internal constructor. Clones the array to preserve immutability.
     * Alpha is validated with the given mode.
     *
     * @param raw channel values in native units
     * @param space color space descriptor
     * @param alpha opacity in [0.0, 1.0]
     * @param mode validation mode of the value
     */
    private ColorValue(double[] raw, ColorSpace space, double alpha, ValidationMode mode) {
        this(raw, space, alpha, mode, true);
    }

    /**
     * Internal constructor. Alpha is validated with the given mode.
     *
     * @param raw channel values in native units
     * @param space color space descriptor
     * @param alpha opacity in [0.0, 1.0]
     * @param mode validation mode of the value
     * @param copy false only for an array this class made and no one else
     *        holds, which the value then keeps without a copy
     */
    private ColorValue(double[] raw, ColorSpace space, double alpha, ValidationMode mode, boolean copy) {
        this.raw = copy ? raw.clone() : raw;
        this.space = space;
        this.mode = mode;
        this.alpha = validateBounded(mode, alpha, ALPHA_MIN, ALPHA_MAX, ALPHA_MAX, ALPHA_LABEL);
    }

    // ===== VALIDATION =====

    /**
     * Validates a single value against a bounded range.
     *
     * @param mode validation mode
     * @param value input value
     * @param min range minimum
     * @param max range maximum
     * @param label display label for error messages
     * @param fallback value RESOLVE gives for NaN
     * @return validated value
     * @throws IllegalArgumentException in ERROR mode if not finite or
     *         outside [min, max]
     */
    private static double validateBounded(ValidationMode mode, double value, double min, double max, double fallback, String label) {
        if (mode == ValidationMode.NONE) {
            return value;
        }

        if (mode == ValidationMode.ERROR) {
            if (!Double.isFinite(value)) {
                throw notFinite(label, value);
            }

            if (value < min || value > max) {
                throw outOfRange(label, value, min, max);
            }
        }

        return ColorMath.clamp(resolveValue(value, min, max, true, fallback), min, max);
    }

    /**
     * The correction RESOLVE makes to one value that is not finite, shared
     * by the channels, the alpha and the factor t of lerp. A finite value
     * is returned as it is, for the range check that follows. Positive
     * infinity in a bounded value becomes its maximum and negative infinity
     * its minimum, as any value out of range is clamped. NaN, and infinity
     * in an unbounded value, which has no bound to move to, become the
     * fallback: the matching channel of the space's midpoint, 1 for the
     * alpha, 0.5 for t.
     *
     * @param value value as given
     * @param min minimum of the value's range
     * @param max maximum of the value's range
     * @param bounded whether the range bounds the value
     * @param fallback value for NaN, and for infinity when not bounded
     * @return a finite value
     */
    private static double resolveValue(double value, double min, double max, boolean bounded, double fallback) {
        if (Double.isFinite(value)) {
            return value;
        }

        if (Double.isNaN(value) || !bounded) {
            return fallback;
        }

        return value > 0.0 ? max : min;
    }

    /**
     * Whether RESOLVE can read values as they are: one per channel of the
     * space, every one finite.
     *
     * @param space color space descriptor
     * @param values channel values as given
     * @return true if no correction is needed before the range checks
     */
    private static boolean isReadable(ColorSpace space, double[] values) {
        if (values.length != space.componentCount()) {
            return false;
        }

        for (double value : values) {
            if (!Double.isFinite(value)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Values as RESOLVE reads them: one per channel of the space, every one
     * finite. Extra values are dropped, a missing channel takes the
     * matching channel of the space's midpoint ({@link ColorSpace#getMidPoint()},
     * the anchor of gamut mapping), and each value that is not finite is
     * corrected by {@link #resolveValue(double, double, double, boolean, double)}
     * against the channel's range. Called only for values that
     * {@link #isReadable(ColorSpace, double[])} rejects, so valid input
     * never reaches it.
     *
     * @param space color space descriptor
     * @param values channel values as given
     * @param normalized true for values in [0, 1] per channel, false for
     *        raw values
     * @return values with one finite value per channel
     */
    private static double[] resolveValues(ColorSpace space, double[] values, boolean normalized) {
        int count = space.componentCount();
        double[] mid = normalized ? space.normalize(space.getMidPoint()) : space.getMidPoint();
        double[] result = new double[count];

        for (int i = 0; i < count; i++) {
            double min = normalized ? 0.0 : space.componentMin(i);
            double max = normalized ? 1.0 : space.componentMax(i);
            result[i] = i < values.length ? resolveValue(values[i], min, max, space.isChannelBounded(i), mid[i]) : mid[i];
        }

        return result;
    }

    /**
     * Validates raw channel values against the space's gamut.
     * RESOLVE corrects from the space's own data: it reads one finite value
     * per channel with {@link #resolveValues(ColorSpace, double[], boolean)}
     * and resolves them through {@link #resolveToGamut(ColorSpace, double[])}.
     * ERROR throws for a number of values other than the space's channel
     * count, for a non-finite value in any channel, for a bounded
     * channel ({@link ColorSpace#isChannelBounded(int)}) out of range, and
     * for values within the ranges that are not in the space's gamut
     * ({@link ColorSpace#isWithinParentGamut(double[], double, double)},
     * after the ranges are checked).
     * The channel label of the error message is built only when a check
     * fails.
     *
     * @param mode validation mode
     * @param space color space descriptor
     * @param values raw channel values
     * @return validated values (a new array unless the mode is NONE)
     * @throws IllegalArgumentException in ERROR mode if the number of values
     *         is not the space's channel count, a value is not finite, a
     *         bounded channel is outside its range or the values are not in
     *         the space's gamut
     */
    private static double[] validate(ValidationMode mode, ColorSpace space, double[] values) {
        if (mode == ValidationMode.NONE) {
            return values;
        }

        // RESOLVE corrects with the space's bounds and midpoint, then brings the values into the gamut
        if (mode == ValidationMode.RESOLVE) {
            return resolveToGamut(space, isReadable(space, values) ? values : resolveValues(space, values, false));
        }

        // ERROR rejects what is not a color
        Preconditions.requireLength(values, space.componentCount(), "values");

        for (int i = 0; i < values.length; i++) {
            double value = values[i];

            if (!Double.isFinite(value)) {
                throw notFinite(channelLabel(space, i), value);
            }

            if (space.isChannelBounded(i) && (value < space.componentMin(i) || value > space.componentMax(i))) {
                throw outOfRange(channelLabel(space, i), value, space.componentMin(i), space.componentMax(i));
            }
        }

        if (!space.isWithinParentGamut(values, 0.0, ColorConverter.GAMUT_TOLERANCE)) {
            throw notAColor(space, values);
        }

        return space.clipToBounds(values);
    }

    /**
     * Raw values brought into the space's gamut. Clamped and wrapped by
     * {@link ColorSpace#clipToBounds(double[])} first, which puts them
     * within the bounds; if they are not in the parent's gamut
     * ({@link ColorSpace#isWithinParentGamut(double[], double, double)}),
     * the step to the parent is gamut mapped by
     * {@link ColorConverter#mapToParent(ColorSpace, double[])}, bisecting in
     * this space so that its hue is kept, the parent's values are brought
     * into the parent's gamut the same way, and the result is converted
     * back and clamped to the bounds against rounding. Non-finite values
     * are left as clipToBounds leaves them: they propagate through
     * conversions.
     *
     * @param space color space descriptor
     * @param values raw channel values
     * @return new array of values in the space's gamut, for finite input
     */
    private static double[] resolveToGamut(ColorSpace space, double[] values) {
        double[] clipped = space.clipToBounds(values);

        // A space whose box lies in its parent's gamut answers at once; non-finite values have no color to map to
        if (space.isWithinParentGamut(clipped, 0.0, ColorConverter.GAMUT_TOLERANCE) || !isFinite(clipped)) {
            return clipped;
        }

        // Outside the gamut within the bounds: the parent is bounded, and its values go into its own gamut before coming back
        ColorSpace parent = space.parentSpace();
        double[] parentValues = resolveToGamut(parent, ColorConverter.mapToParent(space, clipped));

        return space.clipToBounds(space.fromParent(parentValues));
    }

    /**
     * @param values values to test
     * @return true if every value is finite
     */
    private static boolean isFinite(double[] values) {
        for (double value : values) {
            if (!Double.isFinite(value)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Label of a channel in error messages: space and short channel name.
     *
     * @param space color space
     * @param channel channel index
     * @return label, for example "HSB H"
     */
    private static String channelLabel(ColorSpace space, int channel) {
        return space.displayName() + " " + space.componentName(channel, false);
    }

    /**
     * Error for a value that is not finite (NaN or infinity).
     *
     * @param label channel label
     * @param value rejected value
     * @return exception to throw
     */
    private static IllegalArgumentException notFinite(String label, double value) {
        return new IllegalArgumentException(label + ": " + value + " is not a finite number");
    }

    /**
     * Error for values within the channel ranges that are not a color of
     * the parent space.
     *
     * @param space color space
     * @param values rejected values
     * @return exception to throw
     */
    private static IllegalArgumentException notAColor(ColorSpace space, double[] values) {
        return new IllegalArgumentException(space.displayName() + ": " + Arrays.toString(values) + " is within the channel ranges but not a color of "
            + space.parentSpace().displayName());
    }

    /**
     * Error for a value outside [min, max].
     *
     * @param label channel label
     * @param value rejected value
     * @param min range minimum
     * @param max range maximum
     * @return exception to throw
     */
    private static IllegalArgumentException outOfRange(String label, double value, double min, double max) {
        return new IllegalArgumentException(label + ": " + value + " outside of [" + min + ", " + max + "]");
    }

    // ===== FACTORIES =====

    /**
     * Creates a ColorValue from raw values with alpha=1.0 and mode NONE.
     *
     * @param space color space descriptor
     * @param values channel values in native units
     * @return new ColorValue
     * @throws IllegalArgumentException if space or values is null
     */
    public static ColorValue of(ColorSpace space, double... values) {
        return of(ValidationMode.NONE, space, values, ALPHA_MAX);
    }

    /**
     * Creates a ColorValue from raw values with explicit alpha and mode NONE.
     *
     * @param space color space descriptor
     * @param values channel values in native units
     * @param alpha opacity in [0.0, 1.0]
     * @return new ColorValue
     * @throws IllegalArgumentException if space or values is null
     */
    public static ColorValue of(ColorSpace space, double[] values, double alpha) {
        return of(ValidationMode.NONE, space, values, alpha);
    }

    /**
     * Creates a ColorValue from raw values with alpha=1.0, validated with
     * the given mode, which the value keeps.
     *
     * @param mode validation mode of the value
     * @param space color space descriptor
     * @param values channel values in native units
     * @return new ColorValue
     * @throws IllegalArgumentException if mode, space or values is null, or
     *         in ERROR mode if the number of values is not the space's
     *         channel count or a value or the alpha is not finite or out of
     *         range; RESOLVE corrects these from the space's bounds and
     *         midpoint
     */
    public static ColorValue of(ValidationMode mode, ColorSpace space, double... values) {
        return of(mode, space, values, ALPHA_MAX);
    }

    /**
     * Creates a ColorValue from raw values with explicit alpha, validated
     * with the given mode, which the value keeps.
     *
     * @param mode validation mode of the value
     * @param space color space descriptor
     * @param values channel values in native units
     * @param alpha opacity in [0.0, 1.0]
     * @return new ColorValue
     * @throws IllegalArgumentException if mode, space or values is null, or
     *         in ERROR mode if the number of values is not the space's
     *         channel count or a value or the alpha is not finite or out of
     *         range; RESOLVE corrects these from the space's bounds and
     *         midpoint
     */
    public static ColorValue of(ValidationMode mode, ColorSpace space, double[] values, double alpha) {
        requireArguments(mode, space, values);

        return new ColorValue(validate(mode, space, values), space, alpha, mode);
    }

    /**
     * Creates a ColorValue from [0,1] normalized values with alpha=1.0 and
     * mode NONE. Values are denormalized to native units via the space's
     * denormalize().
     *
     * @param space color space descriptor
     * @param values normalized channel values in [0, 1]
     * @return new ColorValue
     * @throws IllegalArgumentException if space or values is null, or the
     *         number of values is not the space's channel count, which
     *         denormalizing needs in NONE mode
     */
    public static ColorValue ofNormalized(ColorSpace space, double... values) {
        return ofNormalized(ValidationMode.NONE, space, values, ALPHA_MAX);
    }

    /**
     * Creates a ColorValue from [0,1] normalized values with explicit alpha
     * and mode NONE. Values are denormalized to native units via the
     * space's denormalize().
     *
     * @param space color space descriptor
     * @param values normalized channel values in [0, 1]
     * @param alpha opacity in [0.0, 1.0]
     * @return new ColorValue
     * @throws IllegalArgumentException if space or values is null, or the
     *         number of values is not the space's channel count, which
     *         denormalizing needs in NONE mode
     */
    public static ColorValue ofNormalized(ColorSpace space, double[] values, double alpha) {
        return ofNormalized(ValidationMode.NONE, space, values, alpha);
    }

    /**
     * Creates a ColorValue from [0,1] normalized values with alpha=1.0,
     * validated with the given mode, which the value keeps.
     *
     * @param mode validation mode of the value
     * @param space color space descriptor
     * @param values normalized channel values in [0, 1]
     * @return new ColorValue
     * @throws IllegalArgumentException if mode, space or values is null; in
     *         NONE or ERROR mode if the number of values is not the space's
     *         channel count, which denormalizing needs; or in ERROR mode if
     *         a value or the alpha is not finite or out of range. RESOLVE
     *         corrects these from the space's bounds and midpoint
     */
    public static ColorValue ofNormalized(ValidationMode mode, ColorSpace space, double... values) {
        return ofNormalized(mode, space, values, ALPHA_MAX);
    }

    /**
     * Creates a ColorValue from [0,1] normalized values with explicit alpha,
     * validated with the given mode, which the value keeps.
     *
     * @param mode validation mode of the value
     * @param space color space descriptor
     * @param values normalized channel values in [0, 1]
     * @param alpha opacity in [0.0, 1.0]
     * @return new ColorValue
     * @throws IllegalArgumentException if mode, space or values is null; in
     *         NONE or ERROR mode if the number of values is not the space's
     *         channel count, which denormalizing needs; or in ERROR mode if
     *         a value or the alpha is not finite or out of range. RESOLVE
     *         corrects these from the space's bounds and midpoint
     */
    public static ColorValue ofNormalized(ValidationMode mode, ColorSpace space, double[] values, double alpha) {
        requireArguments(mode, space, values);
        // RESOLVE corrects the count and the non-finite values in [0, 1] units, so infinity in a bounded channel becomes 0 or 1
        double[] normalized = mode != ValidationMode.RESOLVE || isReadable(space, values) ? values : resolveValues(space, values, true);

        return new ColorValue(validate(mode, space, space.denormalize(normalized)), space, alpha, mode);
    }

    /**
     * @param mode validation mode given to a factory
     * @param space color space given to it
     * @param values values given to it
     * @throws IllegalArgumentException if any is null
     */
    private static void requireArguments(ValidationMode mode, ColorSpace space, double[] values) {
        Preconditions.requireNonNull(mode, "mode");
        Preconditions.requireNonNull(space, "space");
        Preconditions.requireNonNull(values, "values");
    }

    /**
     * Returns this color with another validation mode: the raw values and
     * alpha are validated with it, as {@link #of(ValidationMode, ColorSpace,
     * double[], double)} does.
     *
     * @param mode validation mode of the result
     * @return new ColorValue with the given mode
     * @throws IllegalArgumentException if mode is null, or in ERROR mode if
     *         a value or the alpha is not finite or out of range; RESOLVE
     *         corrects these from the space's bounds and midpoint
     */
    public ColorValue withMode(ValidationMode mode) {
        return of(mode, space, raw, alpha);
    }

    // ===== CONVERSION =====

    /**
     * Converts this color to a different color space.
     * Delegates to {@link ColorConverter} which uses the parent hierarchy
     * when possible, falling back to the XYZ hub otherwise. A color outside
     * the target's gamut is mapped stepwise
     * ({@link colorimetry.mapping.Stepwise}). The result is mapped into the target's gamut in every validation
     * mode: the mode governs the input, and a conversion has no result
     * without gamut mapping.
     *
     * @param target destination color space
     * @return new ColorValue in the target space, alpha and mode preserved
     * @throws IllegalArgumentException if target is null
     */
    public ColorValue to(ColorSpace target) {
        Preconditions.requireNonNull(target, "target");

        if (space == target) {
            return new ColorValue(raw, space, alpha, mode);
        }

        return new ColorValue(ColorConverter.convert(space, target, raw), target, alpha, mode);
    }

    /**
     * Converts this color to a different color space, mapping a color
     * outside the target's gamut with the given mode, such as
     * {@link colorimetry.mapping.HuePreserving}. A color already in the
     * target space is returned as it is, as by {@link #to(ColorSpace)}. The result is mapped into the target's gamut in every validation
     * mode: the mode governs the input, and a conversion has no result
     * without gamut mapping.
     *
     * @param target destination color space
     * @param mapping how a color outside the target's gamut is brought into it
     * @return new ColorValue in the target space, alpha and mode preserved
     * @throws IllegalArgumentException if target or mapping is null
     */
    public ColorValue to(ColorSpace target, MappingMode mapping) {
        Preconditions.requireNonNull(target, "target");
        Preconditions.requireNonNull(mapping, "mapping");

        if (space == target) {
            return new ColorValue(raw, space, alpha, mode);
        }

        return new ColorValue(mapping.map(space, target, raw), target, alpha, mode);
    }

    /**
     * Converts this color to its achromatic equivalent using the given grayscale
     * method. The result stays in the same color space as the original.
     * Delegates entirely to {@link Grayscale#toGray(ColorSpace, double[])}.
     * The gray is mapped into this space's gamut, as a conversion is, in
     * every validation mode.
     *
     * @param method grayscale conversion strategy
     * @return new ColorValue with the gray equivalent, alpha and mode preserved
     * @throws IllegalArgumentException if method is null
     */
    public ColorValue toGrayscale(Grayscale method) {
        Preconditions.requireNonNull(method, "method");

        return new ColorValue(method.toGray(space, raw), space, alpha, mode);
    }

    /**
     * Builds a color harmony from this color, mapping a member outside this
     * space's gamut with {@link HuePreserving}, so every member keeps the
     * hue and lightness the harmony asks for. Delegates to
     * {@link Harmony#harmony(ColorSpace, double[], MappingMode)}.
     *
     * @param harmony the harmony to build
     * @return the members in this color's space, this color first, alpha and
     *         mode preserved, in an unmodifiable list
     * @throws IllegalArgumentException if harmony is null
     */
    public List<ColorValue> harmony(Harmony harmony) {
        return harmony(harmony, HuePreserving.INSTANCE);
    }

    /**
     * Builds a color harmony from this color, mapping a member outside this
     * space's gamut with the given mode, in every validation mode. Delegates
     * to {@link Harmony#harmony(ColorSpace, double[], MappingMode)}.
     *
     * @param harmony the harmony to build
     * @param mapping how a member outside this space's gamut is brought into it
     * @return the members in this color's space, this color first, alpha and
     *         mode preserved, in an unmodifiable list
     * @throws IllegalArgumentException if harmony or mapping is null
     */
    public List<ColorValue> harmony(Harmony harmony, MappingMode mapping) {
        Preconditions.requireNonNull(harmony, "harmony");
        Preconditions.requireNonNull(mapping, "mapping");
        double[][] members = harmony.harmony(space, raw, mapping);
        List<ColorValue> colors = new ArrayList<>(members.length);

        for (double[] member : members) {
            colors.add(new ColorValue(member, space, alpha, mode));
        }

        return Collections.unmodifiableList(colors);
    }

    // ===== COMPARISON =====

    /**
     * Computes the distance between this color and another using the given metric.
     * A metric with a native space ({@link DistanceMetric#nativeSpace()})
     * converts both colors into it, through
     * {@link DistanceMetric#distance(ColorSpace, double[], ColorSpace, double[])}.
     * A generic metric computes in this color's space: another space is
     * resolved with this color's {@link ValidationMode}. For a metric that is
     * not symmetric, this color is the reference.
     *
     * @param other color to compare against
     * @param metric distance metric to use
     * @return non-negative distance
     * @throws IllegalArgumentException if other or metric is null; for a
     *         metric with a native space, if a color's number of values is
     *         not its space's channel count; for a generic metric, if the
     *         two colors' numbers of values differ once other is resolved,
     *         or in ERROR mode if the spaces differ
     */
    public double distance(ColorValue other, DistanceMetric metric) {
        Preconditions.requireNonNull(other, "other");
        Preconditions.requireNonNull(metric, "metric");

        if (metric.nativeSpace() != null) {
            return metric.distance(space, raw, other.space, other.raw);
        }

        // RESOLVE and ERROR fixed the count when the colors were created: the arrays only need the same length
        double[] otherRaw = resolveOther(other);
        Preconditions.requireSameLength(raw, "values", otherRaw, "other values");

        return metric.computeUnchecked(raw, otherRaw);
    }

    /**
     * Computes the contrast between this color and another with the given
     * method. Both colors are converted into the method's native space
     * ({@link ContrastMethod#nativeSpace()}), each from its own space, as a
     * distance metric with a native space does, so colors of different
     * spaces and validation modes compare without resolving one into the
     * other. For a method that is not symmetric, this color is the first.
     *
     * @param other color to compare against
     * @param method contrast method to use
     * @return the contrast; NaN if either color has a NaN channel
     * @throws IllegalArgumentException if other or method is null, or a
     *         color's number of values is not its space's channel count
     */
    public double contrast(ColorValue other, ContrastMethod method) {
        Preconditions.requireNonNull(other, "other");
        Preconditions.requireNonNull(method, "method");

        return method.contrast(space, raw, other.space, other.raw);
    }

    /**
     * Linearly interpolates between this color and another by factor t,
     * with the hue on the shorter arc: {@link #lerp(ColorValue, double, HueInterpolation)}
     * with {@link Shorter}.
     *
     * @param other target color
     * @param t interpolation factor, [0.0, 1.0] between the two colors
     * @return new ColorValue in this space, alpha interpolated
     * @throws IllegalArgumentException if other is null; if the two colors'
     *         numbers of values differ once other is resolved; or in ERROR
     *         mode if t is not finite or outside [0, 1] or the spaces differ
     */
    public ColorValue lerp(ColorValue other, double t) {
        return lerp(other, t, Shorter.INSTANCE);
    }

    /**
     * Linearly interpolates between this color and another by factor t.
     * t=0.0 returns this color, t=1.0 returns the other, t=0.5 returns the midpoint.
     * In a cylindrical space ({@link ColorSpace#isCylindrical()}) the hue
     * channel travels the arc the hue mode chooses. The hue of an achromatic
     * color ({@link ColorSpace#isAchromatic(double[])}) has no meaning: when
     * one of the two colors is achromatic, the result keeps the hue of the
     * other in every mode, and when both are, the hue is 0.
     * Another space is resolved with this color's {@link ValidationMode},
     * which the result keeps.
     *
     * The factor t is handled with this color's mode, as other out-of-range
     * input is: NONE uses it as given, so a t outside [0, 1] extrapolates
     * past either color (values and alpha alike), and a non-finite t gives
     * NaN in every value and in the alpha; RESOLVE clamps t to [0, 1], with
     * positive infinity as 1, negative infinity as 0 and NaN as 0.5; ERROR
     * throws for a t outside [0, 1] or not finite.
     *
     * @param other target color
     * @param t interpolation factor, [0.0, 1.0] between the two colors
     * @param hueMode which way around the hue circle the hue travels
     * @return new ColorValue in this space, alpha interpolated
     * @throws IllegalArgumentException if other or hueMode is null; if the
     *         two colors' numbers of values differ once other is resolved;
     *         or in ERROR mode if t is not finite or outside [0, 1] or the
     *         spaces differ
     */
    public ColorValue lerp(ColorValue other, double t, HueInterpolation hueMode) {
        Preconditions.requireNonNull(other, "other");
        Preconditions.requireNonNull(hueMode, "hueMode");

        t = lerpFactor(t);

        double[] otherRaw = resolveOther(other);
        Preconditions.requireSameLength(raw, "values", otherRaw, "other values");
        double[] result = new double[raw.length];

        for (int i = 0; i < raw.length; i++) {
            result[i] = raw[i] + (otherRaw[i] - raw[i]) * t;
        }

        if (space.isCylindrical()) {
            result[space.hueChannel()] = hueAt(otherRaw, t, hueMode);
        }

        double lerpAlpha = alpha + (other.alpha - alpha) * t;

        // result is a new array that only this method holds
        return new ColorValue(result, space, lerpAlpha, mode, false);
    }

    /**
     * The hue of {@link #lerp(ColorValue, double, HueInterpolation)}.
     *
     * @param otherRaw raw values of the other color in this space
     * @param t interpolation factor
     * @param hueMode which way around the hue circle the hue travels
     * @return the hue at factor t, in [0, max); NaN if t is NaN
     */
    private double hueAt(double[] otherRaw, double t, HueInterpolation hueMode) {
        int hue = space.hueChannel();
        double period = space.componentMax(hue);
        boolean grayStart = space.isAchromaticUnchecked(raw);
        boolean grayEnd = space.isAchromaticUnchecked(otherRaw);

        if (grayStart && grayEnd) {
            // 0, or NaN for a NaN t, as in every other channel
            return 0.0 * t;
        }

        if (grayStart || grayEnd) {
            double kept = grayStart ? otherRaw[hue] : raw[hue];

            // The shorter arc from a hue to itself is 0: the hue stays, wrapped, in every mode
            return Shorter.INSTANCE.interpolate(kept, kept, t, period);
        }

        return hueMode.interpolate(raw[hue], otherRaw[hue], t, period);
    }

    /**
     * The interpolation factor as this color's mode handles it.
     *
     * @param t interpolation factor as given
     * @return t (NaN for a non-finite t in NONE mode), or t clamped to
     *         [0, 1] in RESOLVE mode, where positive infinity is 1,
     *         negative infinity 0 and NaN 0.5
     * @throws IllegalArgumentException in ERROR mode if t is not finite or
     *         is outside [0, 1]
     */
    private double lerpFactor(double t) {
        if (mode == ValidationMode.NONE) {
            // An infinite t would give infinity in some channels and NaN where the colors agree: NaN in all
            return Double.isFinite(t) ? t : Double.NaN;
        }

        return validateBounded(mode, t, 0.0, 1.0, 0.5, "t");
    }

    /**
     * Resolves the raw values of another color for comparison or interpolation.
     * If both colors share the same space, returns the other's raw values directly.
     * Otherwise, behavior depends on this color's {@link ValidationMode}.
     *
     * @param other the other color
     * @return raw values in this color's space
     * @throws IllegalArgumentException in ERROR mode if spaces differ
     */
    private double[] resolveOther(ColorValue other) {
        if (other.space == space) {
            return other.raw;
        }

        if (mode == ValidationMode.ERROR) {
            throw new IllegalArgumentException(
                "Color space mismatch: "
                + space.displayName() + " and " + other.space.displayName()
            );
        }

        if (mode == ValidationMode.RESOLVE) {
            return ColorConverter.convert(other.space, space, other.raw);
        }

        // NONE: use raw values directly
        return other.raw;
    }

    // ===== ACCESSORS =====

    /**
     * Returns the raw value for a single channel, formatted by the space.
     * Non-finite values are returned as they are.
     *
     * @param i channel index
     * @return raw value in native units
     * @throws IndexOutOfBoundsException if i is not the index of one of
     *         this color's values
     */
    public double get(int i) {
        return format(raw[Preconditions.checkIndex(i, raw.length)]);
    }

    /**
     * Returns a copy of all raw channel values, formatted by the space.
     * Non-finite values are returned as they are.
     *
     * @return raw values array
     */
    public double[] get() {
        double[] result = new double[raw.length];

        for (int i = 0; i < raw.length; i++) {
            result[i] = format(raw[i]);
        }

        return result;
    }

    /**
     * Formats a raw value through the space, leaving NaN and infinity
     * untouched (rounding would turn NaN into 0, a valid color).
     *
     * @param value raw channel value
     * @return formatted value
     */
    private double format(double value) {
        return Double.isFinite(value) ? space.formatRaw(value) : value;
    }

    /**
     * Returns the normalized [0,1] value for a single channel.
     *
     * @param i channel index
     * @return normalized value in [0, 1]
     * @throws IndexOutOfBoundsException if i is not a channel index of the
     *         space
     * @throws IllegalArgumentException if this color's number of values is
     *         not the space's channel count
     */
    public double getNormalized(int i) {
        Preconditions.checkIndex(i, space.componentCount());

        return space.normalize(raw)[i];
    }

    /**
     * Returns all channel values normalized to [0,1].
     *
     * @return normalized values array
     * @throws IllegalArgumentException if this color's number of values is
     *         not the space's channel count
     */
    public double[] getNormalized() {
        return space.normalize(raw);
    }

    /**
     * Returns the alpha (opacity) value.
     *
     * @return alpha in [0.0, 1.0]
     */
    public double alpha() {
        return alpha;
    }

    /**
     * Returns the validation mode of this value.
     *
     * @return validation mode
     */
    public ValidationMode mode() {
        return mode;
    }

    /**
     * Returns the color space this value belongs to.
     *
     * @return color space descriptor
     */
    public ColorSpace space() {
        return space;
    }

    /**
     * Two colors are equal when they are in the same space (the same
     * instance), hold the same stored values ({@link Arrays#equals(double[], double[])},
     * so NaN equals NaN and 0.0 differs from -0.0) and have the same alpha
     * ({@link Double#compare(double, double)}). The {@link ValidationMode}
     * does not take part. The stored values are compared, not the values
     * {@link #get()} formats.
     *
     * @param o another object
     * @return true if o is an equal color
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }

        if (!(o instanceof ColorValue)) {
            return false;
        }

        ColorValue other = (ColorValue) o;

        return space == other.space && Double.compare(alpha, other.alpha) == 0 && Arrays.equals(raw, other.raw);
    }

    /**
     * Consistent with {@link #equals(Object)}: built from the space's
     * identity, the stored values and the alpha.
     *
     * @return hash code
     */
    @Override
    public int hashCode() {
        int hash = System.identityHashCode(space);
        hash = 31 * hash + Arrays.hashCode(raw);

        return 31 * hash + Double.hashCode(alpha);
    }

    /**
     * Debug representation: "SpaceName[v0, v1, v2] alpha=A", with the stored
     * values, not the values {@link #get()} formats.
     *
     * @return string representation
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(space.displayName()).append('[');

        for (int i = 0; i < raw.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }

            sb.append(raw[i]);
        }

        return sb.append("] alpha=").append(alpha).toString();
    }
}
