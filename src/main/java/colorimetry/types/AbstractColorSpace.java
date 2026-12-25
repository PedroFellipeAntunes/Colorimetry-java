package colorimetry.types;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;

import java.util.Arrays;

/**
 * Skeletal implementation of {@link ColorSpace}: the display name, the
 * parent and every channel property come from data given at construction,
 * so a subclass writes only its conversion to and from the parent.
 *
 * Extending this class: a subclass passes a name, a parent and a
 * {@link ChannelLayout} to one of the constructors, and implements
 * {@link #convertToParent(double[])} and {@link #convertFromParent(double[])}.
 * {@code convertToParent} receives raw values in this space's ranges and
 * returns raw values in the parent's ranges; {@code convertFromParent} is
 * its inverse. The final {@link #toParent(double[])} and
 * {@link #fromParent(double[])} call them, after the rules for non-finite
 * input, negative radial values and achromatic colors that they document.
 * Both return new arrays and do not keep their argument.
 * {@link #parentToUnit(double[])} and {@link #unitToParent(double[])} map
 * the parent's raw values to [0, 1] by each parent channel's range and back,
 * for conversions defined on unit values.
 *
 * Every method that answers from the name, the parent or the layout (names,
 * ranges, bounds, hue channel, formatting, normalization, the bound
 * checks {@link #isWithinBounds(double[], double, double)} and
 * {@link #clipToBounds(double[])}, and the gamut checks
 * {@link #isWithinParentGamut(double[], double, double)} and
 * {@link #isWithinGamut(double[], double, double)}) is final, so a space's
 * metadata is exactly what it passed to the constructor.
 * {@link #isBoxWithinParentGamut()} is derived once: the layout declares
 * its box within the parent's box, and the parent's box is the parent's
 * gamut (the parent is not bounded, its own parent is not bounded or
 * absent, or its {@code isBoxWithinParentGamut()} is true).
 *
 * The parent is fixed at construction and must be fully constructed when it
 * is passed. Its metadata must not change afterwards: this class reads the
 * parent's channel ranges, roles and hue maximum once, in the constructor.
 * Bounds are not inherited from the parent: the layout states them.
 */
public abstract class AbstractColorSpace implements ColorSpace {
    private final String displayName;
    private final ColorSpace parent;
    private final Class<? extends ColorSpace> acceptedParentType;
    private final ChannelLayout layout;

    // Parent's channel minimums, maximums and ranges read at construction; null for a root
    private final double[] parentMins;
    private final double[] parentMaxs;
    private final double[] parentRanges;

    // Channel properties resolved once from the layout and, for bounds, the parent
    private final double[] mins;
    private final double[] maxs;
    private final double[] ranges;
    private final boolean[] zeroMin;
    private final boolean bounded;
    private final boolean[] channelBounded;

    // Derived once from the layout's declaration and the parent
    private final boolean boxWithinParentGamut;

    /**
     * Radial value below which a color counts as achromatic, as a fraction of
     * the radial channel's range: 3,500 times the largest rounding residual
     * of a gray in any space (2.8e-13, Okhsl) and 34,000 times below the
     * smallest radial value a model gives a gray of the 8-bit sRGB cube
     * (3.4e-5, JzCzHz at gray 1).
     */
    static final double ACHROMATIC_TOLERANCE = 1e-9;

    // The parent's hue and radial channel, or -1, and its hue maximum: the negative-radial rule on fromParent's input
    private final int parentHueChannel;
    private final int parentRadialChannel;
    private final double parentHueMax;

    /**
     * Creates a space with a fixed display name.
     *
     * @param displayName display name of the space
     * @param parent parent space, or null for a root
     * @param layout the channels of the space
     * @throws IllegalArgumentException if the name or layout is null
     */
    protected AbstractColorSpace(String displayName, ColorSpace parent, ChannelLayout layout) {
        this(requireName(displayName), parent, null, layout);
    }

    /**
     * Creates a space whose display name is
     * {@link ColorSpace#nameWithParent(String, ColorSpace, ColorSpace)}: the
     * name alone with the default parent, the parent's name in parentheses
     * with any other.
     *
     * @param name name of the space
     * @param parent parent space
     * @param defaultParent parent for which the name stands alone
     * @param acceptedParentType type every parent of this space has
     * @param layout the channels of the space
     * @throws IllegalArgumentException if an argument is null, or the parent
     *         is not an instance of the accepted type
     */
    protected AbstractColorSpace(String name, ColorSpace parent, ColorSpace defaultParent,
            Class<? extends ColorSpace> acceptedParentType, ChannelLayout layout) {
        this(ColorSpace.nameWithParent(name, parent, defaultParent), parent, requireAccepted(acceptedParentType, parent), layout);
    }

    private AbstractColorSpace(String displayName, ColorSpace parent, Class<? extends ColorSpace> acceptedParentType,
            ChannelLayout layout) {
        if (layout == null) {
            throw new IllegalArgumentException("Layout must not be null");
        }

        int count = layout.count();

        this.displayName = displayName;
        this.parent = parent;
        this.acceptedParentType = acceptedParentType;
        this.layout = layout;
        this.parentMins = parent == null ? null : new double[parent.componentCount()];
        this.parentMaxs = parent == null ? null : new double[parent.componentCount()];
        this.parentRanges = parent == null ? null : new double[parent.componentCount()];
        this.mins = new double[count];
        this.maxs = new double[count];
        this.ranges = new double[count];
        this.zeroMin = new boolean[count];
        this.channelBounded = new boolean[count];
        this.bounded = layout.isBounded();

        for (int i = 0; i < count; i++) {
            mins[i] = layout.min(i);
            maxs[i] = layout.max(i);
            ranges[i] = maxs[i] - mins[i];
            zeroMin[i] = mins[i] == 0.0;
            channelBounded[i] = layout.isChannelBounded(i);
        }

        for (int i = 0; parent != null && i < parentMins.length; i++) {
            parentMins[i] = parent.componentMin(i);
            parentMaxs[i] = parent.componentMax(i);
            parentRanges[i] = parentMaxs[i] - parentMins[i];
        }

        boolean parentPolar = parent != null && parent.isCylindrical() && parent.hasRadialChannel();
        this.parentHueChannel = parentPolar ? parent.hueChannel() : -1;
        this.parentRadialChannel = parentPolar ? parent.radialChannel() : -1;
        this.parentHueMax = parentPolar ? parent.componentMax(parentHueChannel) : Double.NaN;
        this.boxWithinParentGamut = layout.isBoxWithinParentBounds() && parent != null && isBoxTheGamut(parent);
    }

    /**
     * Whether a space's box is its gamut: it is not bounded, its parent is
     * absent or not bounded, or its box lies within its parent's gamut.
     *
     * @param space color space
     * @return true if every value within the space's bounds is in its gamut
     */
    private static boolean isBoxTheGamut(ColorSpace space) {
        ColorSpace parent = space.parentSpace();

        return !space.isBounded() || parent == null || !parent.isBounded() || space.isBoxWithinParentGamut();
    }

    // ===== METADATA =====

    @Override
    public final String displayName() {
        return displayName;
    }

    @Override
    public final int componentCount() {
        return maxs.length;
    }

    @Override
    public final String componentName(int i, boolean full) {
        return full ? layout.name(i) : layout.shortName(i);
    }

    @Override
    public final double componentMin(int i) {
        return mins[i];
    }

    @Override
    public final double componentMax(int i) {
        return maxs[i];
    }

    @Override
    public final boolean isChannelBounded(int i) {
        return channelBounded[i];
    }

    @Override
    public final boolean isRangeNominal(int i) {
        return layout.isRangeNominal(i);
    }

    @Override
    public final boolean isBounded() {
        return bounded;
    }

    /**
     * {@inheritDoc}
     * The role comes from the layout; {@link #isCylindrical()},
     * {@link #hueChannel()}, {@link #hasRadialChannel()} and
     * {@link #radialChannel()} derive from the roles.
     */
    @Override
    public final ChannelRole channelRole(int i) {
        return layout.role(i);
    }

    @Override
    public final boolean isCylindrical() {
        return layout.isCylindrical();
    }

    @Override
    public final int hueChannel() {
        requireCylindrical();

        return layout.hueChannel();
    }

    @Override
    public final boolean hasRadialChannel() {
        return layout.hasRadialChannel();
    }

    @Override
    public final int radialChannel() {
        requireCylindrical();

        if (!layout.hasRadialChannel()) {
            throw new UnsupportedOperationException(displayName + " has no radial channel");
        }

        return layout.radialChannel();
    }

    @Override
    public final boolean isZeroOnAchromaticAxis(int i) {
        return layout.isZeroOnAchromaticAxis(i);
    }

    @Override
    public final double formatRaw(double value) {
        return layout.rounds() ? Math.round(value) : value;
    }

    // ===== GAMUT =====

    @Override
    public final boolean isWithinBounds(double[] raw, double absoluteTolerance, double rangeTolerance) {
        for (int i = 0; i < maxs.length; i++) {
            if (Double.isNaN(raw[i])) {
                return false;
            }

            if (channelBounded[i]) {
                double tolerance = absoluteTolerance + rangeTolerance * ranges[i];

                if (raw[i] < mins[i] - tolerance || raw[i] > maxs[i] + tolerance) {
                    return false;
                }
            }
        }

        return true;
    }

    @Override
    public final boolean isBoxWithinParentGamut() {
        return boxWithinParentGamut;
    }

    @Override
    public final boolean isWithinParentGamut(double[] raw, double absoluteTolerance, double rangeTolerance) {
        return ColorSpace.super.isWithinParentGamut(raw, absoluteTolerance, rangeTolerance);
    }

    @Override
    public final boolean isWithinGamut(double[] raw, double absoluteTolerance, double rangeTolerance) {
        return isWithinBounds(raw, absoluteTolerance, rangeTolerance) && isWithinParentGamut(raw, absoluteTolerance, rangeTolerance);
    }

    @Override
    public final double[] clipToBounds(double[] raw) {
        double[] result = raw.clone();

        for (int i = 0; i < maxs.length; i++) {
            if (!Double.isFinite(result[i])) {
                continue;
            }

            if (layout.role(i) == ChannelRole.HUE) {
                // Hue is angular: wrap around instead of clamping, bounded or not
                result[i] = ColorMath.wrap(result[i], maxs[i]);
            } else if (channelBounded[i]) {
                result[i] = ColorMath.clamp(result[i], mins[i], maxs[i]);
            }
        }

        return result;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public final ColorSpace parentSpace() {
        return parent;
    }

    @Override
    public final Class<? extends ColorSpace> acceptedParentType() {
        return acceptedParentType;
    }

    /**
     * Converts raw values from the parent space through
     * {@link #convertFromParent(double[])}, then applies one rule to the hue
     * of a cylindrical space, derived from the channels' roles
     * ({@link ChannelRole}). The color is achromatic when one of these holds,
     * each within {@code 1e-9} of the channel's range, comparisons
     * inclusive:
     * <ul>
     * <li>the radial channel is at an end where it is achromatic: 0, or for
     * an {@link ChannelRole#INCLINATION} also its maximum;</li>
     * <li>the radial channel is a {@link ChannelRole#SATURATION} and the
     * {@link ChannelRole#LIGHTNESS} is at or beyond either end, or the
     * {@link ChannelRole#VALUE} at or below its minimum: the largest chroma
     * vanishes there and the saturation is 0/0;</li>
     * <li>the {@link ChannelRole#MAGNITUDE} is at or below its minimum;</li>
     * <li>{@link ChannelRole#WHITENESS} plus {@link ChannelRole#BLACKNESS}
     * reaches the whiteness maximum.</li>
     * </ul>
     * An achromatic color gets the radial channel's nearest achromatic end
     * and hue 0; no other channel changes. Any other finite hue outside
     * [0, max) is wrapped into it. A NaN hue stays NaN. Radial values a
     * model gives grays (CAM16 white chroma 1.71, ZCAM white colorfulness
     * 0.379) are far above the tolerance and stay. Before all this, a NaN or
     * infinite channel gives NaN in every channel, and when the parent has a
     * hue and a radial channel, a negative radial value of the parent
     * becomes |radial| at hue + 180 degrees, as in
     * {@link #toParent(double[])}.
     * <p>
     * The rule also applies at every intermediate step of a conversion
     * chain: a radial value below the tolerance in an intermediate
     * cylindrical space becomes 0 even when the destination would have kept
     * it. HSB (180, 1e-7, 50) to HSLuv goes through CIE LCHuv, whose chroma
     * is below 1.8e-7 there, so the HSLuv saturation is 0 rather than
     * 1.75e-7, and the HSB round trip through HSLuv loses it. The rule lives
     * here so that a direct call to this method applies it too.
     *
     * @param parentRaw values in the parent space's native units
     * @return values in this space's native units, in a new array
     */
    @Override
    public final double[] fromParent(double[] parentRaw) {
        // A NaN or infinite channel has no color
        if (parent != null && !isAllFinite(parentRaw)) {
            return allNaN(layout.count());
        }

        // A polar parent value with a negative radial takes its canonical form, as toParent of the parent gives it
        boolean negativeRadial = parentRadialChannel >= 0 && parentRaw[parentRadialChannel] < 0.0;
        double[] input = negativeRadial ? withPositiveRadial(parentRaw, parentHueChannel, parentRadialChannel, parentHueMax) : parentRaw;
        double[] result = convertFromParent(input);

        if (layout.isCylindrical()) {
            applyHueRule(result);
        }

        return result;
    }

    /**
     * Achromatic rule and hue wrap of {@link #fromParent(double[])}.
     *
     * @param raw values in this space's native units, changed in place
     */
    private void applyHueRule(double[] raw) {
        int hue = layout.hueChannel();
        double hueValue = raw[hue];

        if (Double.isNaN(hueValue)) {
            return;
        }

        if (isAchromatic(raw)) {
            if (layout.hasRadialChannel()) {
                int radial = layout.radialChannel();
                boolean upper = layout.role(radial) == ChannelRole.INCLINATION && raw[radial] > maxs[radial] / 2.0;

                raw[radial] = upper ? maxs[radial] : 0.0;
            }

            raw[hue] = 0.0;
        } else if (Double.isFinite(hueValue) && (hueValue < 0.0 || hueValue >= maxs[hue])) {
            // Only a hue outside [0, max) is wrapped
            double wrapped = ColorMath.wrap(hueValue, maxs[hue]);

            // Wrapping a tiny negative hue can round to the maximum itself
            raw[hue] = wrapped < maxs[hue] ? wrapped : 0.0;
        }
    }

    /**
     * The achromatic conditions of {@link #fromParent(double[])}, read from
     * the roles of the layout.
     *
     * @param raw values in this space's native units
     * @return true if the color is achromatic
     */
    private boolean isAchromatic(double[] raw) {
        if (layout.hasRadialChannel()) {
            int radial = layout.radialChannel();
            ChannelRole role = layout.role(radial);
            double value = raw[radial];

            if (Math.abs(value) <= tolerance(radial) || role == ChannelRole.INCLINATION && Math.abs(maxs[radial] - value) <= tolerance(radial)) {
                return true;
            }

            if (role == ChannelRole.SATURATION && atLightnessEnd(raw)) {
                return true;
            }
        }

        int magnitude = layout.channelWithRole(ChannelRole.MAGNITUDE);

        if (magnitude >= 0 && atOrBelowMin(raw, magnitude)) {
            return true;
        }

        int whiteness = layout.channelWithRole(ChannelRole.WHITENESS);

        if (whiteness < 0) {
            return false;
        }

        double sum = raw[whiteness] + raw[layout.channelWithRole(ChannelRole.BLACKNESS)];

        return Double.isFinite(sum) && sum >= maxs[whiteness] - tolerance(whiteness);
    }

    /**
     * @param raw values in this space's native units
     * @return true if the lightness is at or beyond either end, or the value
     *         at or below its minimum, where a saturation is 0/0
     */
    private boolean atLightnessEnd(double[] raw) {
        int lightness = layout.channelWithRole(ChannelRole.LIGHTNESS);

        if (lightness >= 0) {
            return atOrBelowMin(raw, lightness) || Double.isFinite(raw[lightness]) && raw[lightness] >= maxs[lightness] - tolerance(lightness);
        }

        return atOrBelowMin(raw, layout.channelWithRole(ChannelRole.VALUE));
    }

    /**
     * @param raw values in this space's native units
     * @param i channel index
     * @return true if channel i is finite and within the tolerance of its
     *         minimum, or below it
     */
    private boolean atOrBelowMin(double[] raw, int i) {
        return Double.isFinite(raw[i]) && raw[i] <= mins[i] + tolerance(i);
    }

    /**
     * @param i channel index
     * @return the achromatic tolerance of channel i: 1e-9 of its range
     */
    private double tolerance(int i) {
        return ACHROMATIC_TOLERANCE * ranges[i];
    }

    /**
     * Converts raw values in this space to raw values in the parent space
     * through {@link #convertToParent(double[])}, after two rules:
     * <ul>
     * <li>A NaN or infinite channel has no color: every channel of the
     * result is NaN.</li>
     * <li>In a space with a hue and a radial channel, a negative radial
     * value is the same distance from the achromatic axis on the opposite
     * side: it becomes |radial| at hue + 180 degrees, wrapped into [0, 360),
     * as polar coordinates read it.</li>
     * </ul>
     *
     * @param raw values in this space's native units
     * @return values in the parent space's native units, in a new array
     */
    @Override
    public final double[] toParent(double[] raw) {
        if (parent != null && !isAllFinite(raw)) {
            return allNaN(parent.componentCount());
        }

        if (layout.hasRadialChannel() && raw[layout.radialChannel()] < 0.0) {
            int hue = layout.hueChannel();

            return convertToParent(withPositiveRadial(raw, hue, layout.radialChannel(), maxs[hue]));
        }

        return convertToParent(raw);
    }

    /**
     * The same color with a non-negative radial value: |radial| at the
     * opposite hue. Both templates use it, toParent on this space's values
     * and fromParent on the parent's.
     *
     * @param raw values with a negative radial value; not modified
     * @param hue index of the hue channel
     * @param radial index of the radial channel
     * @param hueMax maximum of the hue channel (360)
     * @return a new array with radial |radial| and hue + half a turn, wrapped into [0, hueMax)
     */
    private static double[] withPositiveRadial(double[] raw, int hue, int radial, double hueMax) {
        double[] opposite = raw.clone();
        double hueValue = ColorMath.wrap(raw[hue] + hueMax / 2.0, hueMax);

        opposite[radial] = -raw[radial];

        // Wrapping can round to the maximum itself
        opposite[hue] = hueValue < hueMax ? hueValue : 0.0;

        return opposite;
    }

    /**
     * Converts raw values in this space to raw values in the parent space.
     * Called only by {@link #toParent(double[])}.
     *
     * The method must not modify the input array, must not keep a reference
     * to it after returning, and must return a new array. A root space, which
     * has no parent, throws UnsupportedOperationException.
     *
     * @param raw values in this space's native units
     * @return values in the parent space's native units, in a new array
     */
    protected abstract double[] convertToParent(double[] raw);

    /**
     * Converts raw values from the parent space to raw values in this space:
     * the inverse of {@link #convertToParent(double[])}. Called only by
     * {@link #fromParent(double[])}.
     *
     * The method must not modify the input array, must not keep a reference
     * to it after returning, and must return a new array. A root space, which
     * has no parent, throws UnsupportedOperationException.
     *
     * @param parentRaw values in the parent space's native units
     * @return values in this space's native units, in a new array
     */
    protected abstract double[] convertFromParent(double[] parentRaw);

    // ===== NORMALIZATION =====

    /**
     * Maps raw values to [0, 1] per channel: the hue channel wraps into
     * [0, max) and is divided by max; every other channel is the affine map
     * of [min, max] to [0, 1], without a clamp, so values outside the range
     * map outside [0, 1]. A channel starting at 0 is divided by its maximum,
     * so -0.0 stays -0.0.
     *
     * @param raw raw values, one per channel
     * @return new array of normalized values
     */
    @Override
    public final double[] normalize(double[] raw) {
        double[] result = new double[maxs.length];

        for (int i = 0; i < result.length; i++) {
            result[i] = normalizeChannel(i, raw[i]);
        }

        return result;
    }

    /**
     * Inverse of {@link #normalize(double[])}: the hue channel is multiplied
     * by its maximum and wrapped into [0, max), so every raw hue is in
     * [0, 360); a channel starting at 0 is multiplied by its maximum (so
     * -0.0 stays -0.0), any other channel by its range plus its minimum.
     *
     * @param normalized normalized values, one per channel
     * @return new array of raw values
     */
    @Override
    public final double[] denormalize(double[] normalized) {
        double[] result = new double[maxs.length];

        for (int i = 0; i < result.length; i++) {
            result[i] = denormalizeChannel(i, normalized[i]);
        }

        return result;
    }

    // ===== SUBCLASS HELPERS =====

    /**
     * Returns the channels of this space.
     *
     * @return the channels of this space
     */
    protected final ChannelLayout layout() {
        return layout;
    }

    /**
     * Maps the parent's raw values to [0, 1] per channel, by the parent's
     * ranges read at construction: the affine map of [min, max] to [0, 1],
     * without a clamp. A channel starting at 0 is divided by its maximum, so
     * -0.0 stays -0.0.
     *
     * @param parentRaw values in the parent's native units, one per parent channel
     * @return new array of the parent's values on [0, 1]
     * @throws IllegalStateException if this space is a root
     */
    protected final double[] parentToUnit(double[] parentRaw) {
        requireParent();

        double[] unit = new double[parentMins.length];

        for (int i = 0; i < unit.length; i++) {
            unit[i] = parentMins[i] == 0.0 ? parentRaw[i] / parentMaxs[i] : (parentRaw[i] - parentMins[i]) / parentRanges[i];
        }

        return unit;
    }

    /**
     * Inverse of {@link #parentToUnit(double[])}: maps values on [0, 1] to
     * the parent's raw values per channel. A channel starting at 0 is
     * multiplied by its maximum, so -0.0 stays -0.0.
     *
     * @param unit the parent's values on [0, 1], one per parent channel
     * @return new array of values in the parent's native units
     * @throws IllegalStateException if this space is a root
     */
    protected final double[] unitToParent(double[] unit) {
        requireParent();

        double[] parentRaw = new double[parentMins.length];

        for (int i = 0; i < parentRaw.length; i++) {
            parentRaw[i] = parentMins[i] == 0.0 ? unit[i] * parentMaxs[i] : unit[i] * parentRanges[i] + parentMins[i];
        }

        return parentRaw;
    }

    // ===== LIGHTNESS DOMAIN =====
    // The saturation models (radial = chroma / capacity) compute 0/0 at
    // black and white, and some bound lightness to their domain there; the
    // achromatic decision itself is the rule of fromParent.

    /**
     * Tolerance on normalized lightness (value, intensity): within this of
     * 0 or 1 a color counts as black or white, where saturation is 0/0.
     */
    protected static final double LIGHTNESS_EPSILON = 1e-9;

    /**
     * Whether a normalized lightness is at black or white, where saturation
     * is defined as 0.
     *
     * @param lightness lightness normalized to [0, 1]
     * @return true within {@link #LIGHTNESS_EPSILON} of 0 or 1 (or beyond);
     *         false for NaN and infinity, which go through the regular formula
     */
    protected static final boolean isLightnessExtreme(double lightness) {
        return isBlack(lightness, LIGHTNESS_EPSILON) || isWhite(lightness, 1.0 - LIGHTNESS_EPSILON);
    }

    /**
     * Whether a finite lightness is at or below the black threshold. NaN and
     * infinity are not black: no shortcut may turn them into a color.
     *
     * @param lightness lightness in the caller's units
     * @param threshold largest lightness that counts as black
     * @return true if lightness is finite and at most threshold
     */
    protected static final boolean isBlack(double lightness, double threshold) {
        return Double.isFinite(lightness) && lightness <= threshold;
    }

    /**
     * Whether a finite lightness is at or above the white threshold. NaN and
     * infinity are not white: no shortcut may turn them into a color.
     *
     * @param lightness lightness in the caller's units
     * @param threshold smallest lightness that counts as white
     * @return true if lightness is finite and at least threshold
     */
    protected static final boolean isWhite(double lightness, double threshold) {
        return Double.isFinite(lightness) && lightness >= threshold;
    }

    // ===== INTERNALS =====

    /**
     * @param values values to test
     * @return true if no value is NaN or infinite
     */
    private static boolean isAllFinite(double[] values) {
        for (double v : values) {
            if (!Double.isFinite(v)) {
                return false;
            }
        }

        return true;
    }

    /**
     * @param count number of channels
     * @return a new array of NaN
     */
    private static double[] allNaN(int count) {
        double[] nan = new double[count];
        Arrays.fill(nan, Double.NaN);

        return nan;
    }

    private double normalizeChannel(int i, double x) {
        if (layout.role(i) == ChannelRole.HUE) {
            return ColorMath.wrap(x, maxs[i]) / maxs[i];
        }

        return zeroMin[i] ? x / maxs[i] : (x - mins[i]) / ranges[i];
    }

    private double denormalizeChannel(int i, double n) {
        if (layout.role(i) == ChannelRole.HUE) {
            return ColorMath.wrap(n * maxs[i], maxs[i]);
        }

        if (zeroMin[i]) {
            return n * maxs[i];
        }

        return n * ranges[i] + mins[i];
    }

    private void requireParent() {
        if (parent == null) {
            throw new IllegalStateException(displayName + " is a root space and has no parent");
        }
    }

    private void requireCylindrical() {
        if (!layout.isCylindrical()) {
            throw new UnsupportedOperationException(displayName + " is not cylindrical");
        }
    }

    private static String requireName(String displayName) {
        if (displayName == null) {
            throw new IllegalArgumentException("Display name must not be null");
        }

        return displayName;
    }

    private static Class<? extends ColorSpace> requireAccepted(Class<? extends ColorSpace> acceptedParentType, ColorSpace parent) {
        if (acceptedParentType == null) {
            throw new IllegalArgumentException("Accepted parent type must not be null");
        }

        if (parent != null && !acceptedParentType.isInstance(parent)) {
            throw new IllegalArgumentException("Parent must be a " + acceptedParentType.getSimpleName());
        }

        return acceptedParentType;
    }
}
