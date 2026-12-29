package colorimetry;

import colorimetry.math.ColorMath;

/**
 * Descriptor for a color space. Each color space is one class in
 * colorimetry.spaces; most extend {@link colorimetry.types.AbstractColorSpace},
 * which answers every metadata method from a
 * {@link colorimetry.types.ChannelLayout} given at construction.
 *
 * Parent hierarchy:
 *   All spaces descend from XyzE (the root). Each child declares parentSpace(),
 *   toParent() and fromParent(). Conversions walk up to the Lowest Common
 *   Ancestor (LCA) and back down, handled by {@link colorimetry.engine.ColorConverter}.
 *
 * Normalization contract (user convenience only):
 *   normalize: maps each channel's range onto [0, 1], affine and without a clamp;
 *     the hue wraps. Not used in the conversion pipeline.
 *   denormalize: inverse of normalize; the hue wraps into [0, its maximum).
 *
 * Metadata contract:
 *   displayName: canonical name ("sRGB", "Oklab", etc.).
 *   componentCount: number of channels (3 for most, 4 for CMYK).
 *   componentName: full or short name of channel i.
 *   componentMin/Max: raw value range for channel i.
 *
 * Cylindrical metadata:
 *   channelRole: role of channel i (hue, radial, lightness, ...); the queries below derive from it.
 *   isCylindrical: whether this space uses polar coordinates (hue + radius).
 *   hueChannel: index of the angular channel (0-360°). Throws if not cylindrical.
 *   radialChannel: index of the radial channel (chroma/saturation). Throws if not cylindrical.
 *   isZeroOnAchromaticAxis: whether channel i is 0 for every color neutral to the space's white.
 *
 * Bounds:
 *   isBounded: whether the space has a finite gamut that conversions map into.
 *   isChannelBounded: whether channel i is limited to its range.
 *   isRangeNominal: whether channel i's range is the measured sRGB extent, not defined by the model.
 *   isWithinBounds: whether raw values are inside the bounded channels, with a tolerance.
 *   isWithinBoundsFromParent: whether parent values convert to values inside the bounded channels.
 *   isBoxWithinParentGamut: whether every value inside the bounds converts into the parent's gamut.
 *   isWithinParentGamut: whether raw values convert into the parent's gamut, where the bounds do not imply it.
 *   isWithinGamut: isWithinBounds and isWithinParentGamut: whether raw values are a color of this space.
 *   clipToBounds: raw values clamped to the bounded channels, hue wrapped.
 */
public interface ColorSpace {
    // ===== NORMALIZATION (user convenience) =====

    /**
     * Maps raw values to [0, 1] per channel: the affine map of the channel's
     * range onto [0, 1], without a clamp, so values outside the range map
     * outside [0, 1]; a hue wraps into [0, 1). Not used in the conversion
     * pipeline.
     *
     * @param raw values in native units
     * @return normalized values, [0, 1] for values in the channels' ranges
     * @throws IllegalArgumentException if raw is null or does not hold
     *         one value per channel
     */
    double[] normalize(double[] raw);

    /**
     * Inverse of {@link #normalize}: maps [0, 1] back to raw values, and
     * values outside [0, 1] outside the channels' ranges; a hue wraps into
     * [0, its maximum).
     *
     * @param normalized normalized values
     * @return raw values in native units
     * @throws IllegalArgumentException if normalized is null or does not hold
     *         one value per channel
     */
    double[] denormalize(double[] normalized);

    // ===== GAMUT =====

    /**
     * Whether channel i has hard limits on its raw values.
     * Bounded channels are enforced by input validation when a
     * {@link ValidationMode} other than NONE is active.
     *
     * Spaces where all channels are bounded can rely on the default
     * (delegates to {@link #isBounded()}). Unbounded spaces should
     * override to return true only for channels with physical limits
     * (e.g. lightness, hue angles).
     *
     * @param i channel index
     * @return true if channel i has hard min/max limits
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    default boolean isChannelBounded(int i) {
        Preconditions.checkIndex(i, componentCount());

        return isBounded();
    }

    /**
     * Whether the range of channel i is nominal: the extent of the 8-bit
     * sRGB cube in this space, rounded outward to 4 decimals, rather than a
     * range the model defines. Values outside a nominal range are valid
     * colors; a nominal channel is never bounded.
     *
     * @param i channel index
     * @return true if channel i has a nominal range; false by default
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    default boolean isRangeNominal(int i) {
        Preconditions.checkIndex(i, componentCount());

        return false;
    }

    /**
     * Whether this space has a finite gamut (e.g. sRGB=true, Lab=false).
     * Bounded spaces require gamut mapping during conversion.
     * Child spaces inherit from their parent.
     *
     * @return true if the gamut is finite
     */
    default boolean isBounded() {
        ColorSpace parent = parentSpace();

        if (parent != null) {
            return parent.isBounded();
        }

        throw new UnsupportedOperationException(displayName() + " must implement isBounded or declare a parent");
    }

    /**
     * Tests whether raw values are within this space's channel bounds.
     * A NaN value in any channel counts as outside. Only bounded channels
     * (see {@link #isChannelBounded(int)}) are tested; each is inside when
     * {@code min - tolerance <= value <= max + tolerance}, with
     * {@code tolerance = absoluteTolerance + rangeTolerance * (max - min)}.
     *
     * The tolerances apply to raw values. An RGB space encoded by a pure
     * power curve (Adobe RGB, DCI-P3, EBU Tech 3213) has infinite slope at
     * 0, so linear rounding noise near 0 can encode to a value just below 0
     * and be reported outside: a linear channel of -4.8e-14 encodes to
     * -1.8e-5 through the exponent 256/563, and 39,375 colors of the 8-bit
     * sRGB cube converted to Adobe RGB (1998) Gamma with convertRaw are outside at
     * an absolute tolerance of 1e-6. ColorConverter.convert clips such a
     * value to the bound.
     *
     * In this default implementation a bounded channel with an infinite
     * range makes the tolerance NaN, so that channel never counts as
     * outside. {@link colorimetry.types.AbstractColorSpace} cannot have
     * such a channel: its {@link colorimetry.types.ChannelLayout} rejects
     * non-finite bounds.
     *
     * @param raw values in this space's native units
     * @param absoluteTolerance margin added to every bound, in raw units
     * @param rangeTolerance margin added to every bound, as a fraction of
     *        the channel's range
     * @return true if no channel is NaN and every bounded channel is within
     *         its widened range
     */
    default boolean isWithinBounds(double[] raw, double absoluteTolerance, double rangeTolerance) {
        int count = componentCount();

        for (int i = 0; i < count; i++) {
            if (Double.isNaN(raw[i])) {
                return false;
            }

            if (isChannelBounded(i)) {
                double min = componentMin(i);
                double max = componentMax(i);
                double tolerance = absoluteTolerance + rangeTolerance * (max - min);

                if (raw[i] < min - tolerance || raw[i] > max + tolerance) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Whether parent values convert to values within this space's bounds:
     * the answer of {@link #isWithinBounds(double[], double, double)} on
     * {@link #fromParent(double[])} of them. Gamut mapping asks this at every
     * bisection step, where only the answer is needed; a space whose
     * conversion is costly outside its gamut may answer without computing
     * it, and documents how.
     *
     * @param parentRaw values in the parent space's native units
     * @param absoluteTolerance margin added to every bound, in raw units
     * @param rangeTolerance margin added to every bound, as a fraction of
     *        the channel's range
     * @return true if the converted values are within the widened bounds
     */
    default boolean isWithinBoundsFromParent(double[] parentRaw, double absoluteTolerance, double rangeTolerance) {
        return isWithinBounds(fromParent(parentRaw), absoluteTolerance, rangeTolerance);
    }

    /**
     * Whether every value within this space's bounds converts, through
     * {@link #toParent(double[])}, to a value in the parent's gamut (see
     * {@link #isWithinGamut(double[], double, double)}). When true, this
     * space's gamut is its box and the gamut check stops here. This default
     * answers false, so the check goes on to the parent;
     * {@link colorimetry.types.AbstractColorSpace} derives it from its
     * layout's declaration
     * ({@link colorimetry.types.ChannelLayout#withBoxWithinParentBounds()})
     * and its parent.
     *
     * @return true if the box lies within the parent's gamut
     */
    default boolean isBoxWithinParentGamut() {
        return false;
    }

    /**
     * The parent part of {@link #isWithinGamut(double[], double, double)},
     * for values already known to be within this space's bounds: true when
     * {@link #isBoxWithinParentGamut()} is true or this space or its parent
     * is not bounded; otherwise whether {@link #toParent(double[])} of them
     * is in the parent's gamut. Validation checks the bounds itself and
     * then asks only this.
     *
     * @param raw values in this space's native units, within its bounds
     * @param absoluteTolerance margin added to every bound, in raw units
     * @param rangeTolerance margin added to every bound, as a fraction of
     *        the channel's range
     * @return true if no bounded ancestor the check reaches rejects them
     */
    default boolean isWithinParentGamut(double[] raw, double absoluteTolerance, double rangeTolerance) {
        ColorSpace parent = parentSpace();

        if (isBoxWithinParentGamut() || !isBounded() || parent == null || !parent.isBounded()) {
            return true;
        }

        return parent.isWithinGamutUnchecked(toParent(raw), absoluteTolerance, rangeTolerance);
    }

    /**
     * Whether raw values are in this space's gamut: within its bounds
     * ({@link #isWithinBounds(double[], double, double)}) and in its
     * parent's gamut where the bounds do not imply it
     * ({@link #isWithinParentGamut(double[], double, double)}), recursively
     * up the bounded ancestors. A space whose box is larger than its
     * parent's gamut (HCB's chroma can exceed its brightness, for example)
     * holds values within its bounds that are not colors: HCB
     * (127.25, 7.47, 6.08) is sRGB (-3.54, 15.50, -1.24). The tolerances
     * apply at every level. Validation reads this check; conversions check
     * each step's bounds.
     *
     * @param raw values in this space's native units
     * @param absoluteTolerance margin added to every bound, in raw units
     * @param rangeTolerance margin added to every bound, as a fraction of
     *        the channel's range
     * @return true if the values are within the bounds of this space and of
     *         every bounded ancestor the check reaches
     * @throws IllegalArgumentException if raw is null or does not hold
     *         one value per channel
     */
    default boolean isWithinGamut(double[] raw, double absoluteTolerance, double rangeTolerance) {
        Preconditions.requireLength(raw, componentCount(), "raw");

        return isWithinGamutUnchecked(raw, absoluteTolerance, rangeTolerance);
    }

    /**
     * {@link #isWithinGamut(double[], double, double)} without the check of
     * raw, for code that has already checked it: the library's gamut
     * mapping and validation call it in their loops. raw must not be null
     * and must hold one value per channel; other input gives an undefined
     * result or an unchecked exception.
     *
     * @param raw values in this space's native units, one per channel
     * @param absoluteTolerance margin added to every bound, in raw units
     * @param rangeTolerance margin added to every bound, as a fraction of
     *        the channel's range
     * @return true if the values are within the bounds of this space and of
     *         every bounded ancestor the check reaches
     */
    default boolean isWithinGamutUnchecked(double[] raw, double absoluteTolerance, double rangeTolerance) {
        return isWithinBounds(raw, absoluteTolerance, rangeTolerance) && isWithinParentGamut(raw, absoluteTolerance, rangeTolerance);
    }

    /**
     * Constrains raw values to this space's channel bounds. Non-finite
     * values (NaN, infinity) pass unchanged: there is no correct value to
     * resolve them to. For cylindrical spaces the hue channel is wrapped
     * into [0, max) with {@link ColorMath#wrap(double, double)}, also when it is not
     * declared bounded: a hue is an angle in every space. Every other
     * bounded channel is clamped to [min, max]; unbounded channels pass
     * unchanged.
     *
     * @param raw values in this space's native units
     * @return new array of constrained values
     */
    default double[] clipToBounds(double[] raw) {
        double[] result = raw.clone();
        int hueIdx = isCylindrical() ? hueChannel() : -1;
        int count = componentCount();

        for (int i = 0; i < count; i++) {
            if (!Double.isFinite(result[i])) {
                continue;
            }

            if (i == hueIdx) {
                // Hue is angular: wrap around instead of clamping, bounded or not
                result[i] = ColorMath.wrap(result[i], componentMax(i));
            } else if (isChannelBounded(i)) {
                result[i] = ColorMath.clamp(result[i], componentMin(i), componentMax(i));
            }
        }

        return result;
    }

    /**
     * Returns the midpoint of all channels. Gamut mapping bisects from the
     * source's midpoint, or, when that lies outside the destination's gamut,
     * from the destination's midpoint, which a fully bounded space contains.
     * Computed from componentMin/componentMax, no override needed.
     *
     * @return raw values at the center of each channel's range
     */
    default double[] getMidPoint() {
        double[] neutral = new double[componentCount()];

        for (int i = 0; i < neutral.length; i++) {
            neutral[i] = (componentMin(i) + componentMax(i)) / 2.0;
        }

        return neutral;
    }

    // ===== METADATA =====

    /**
     * Canonical display name of this color space (e.g. "sRGB", "OKLAB").
     *
     * @return display name
     */
    String displayName();

    /**
     * Number of channels (3 for most spaces, 4 for CMYK).
     *
     * @return channel count
     */
    int componentCount();

    /**
     * Name of channel i in full or abbreviated form.
     *
     * @param i channel index
     * @param full true for full name ("Saturation"), false for short ("S")
     * @return channel name
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    String componentName(int i, boolean full);

    /**
     * All channel names as an array.
     *
     * @param full true for full names, false for short
     * @return array of channel names
     */
    default String[] componentNames(boolean full) {
        int count = componentCount();
        String[] names = new String[count];

        for (int i = 0; i < count; i++) {
            names[i] = componentName(i, full);
        }

        return names;
    }

    /**
     * Display name of a space built on a parent: the name alone when the
     * parent is the space's default parent, otherwise the name followed by
     * the parent's display name in parentheses, e.g. "HSB (Display P3 Gamma)".
     *
     * @param name name of the space
     * @param parent parent the space is built on
     * @param defaultParent the space's default parent
     * @return "name" or "name (parent)"
     * @throws IllegalArgumentException if an argument is null
     */
    static String nameWithParent(String name, ColorSpace parent, ColorSpace defaultParent) {
        Preconditions.requireNonNull(name, "name");
        Preconditions.requireNonNull(parent, "parent");
        Preconditions.requireNonNull(defaultParent, "defaultParent");

        if (parent == defaultParent) {
            return name;
        }

        return name + " (" + parent.displayName() + ")";
    }

    /**
     * Minimum raw value for channel i.
     *
     * @param i channel index
     * @return minimum in native units
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    double componentMin(int i);

    /**
     * Maximum raw value for channel i.
     *
     * @param i channel index
     * @return maximum in native units
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    double componentMax(int i);

    // ===== CYLINDRICAL METADATA =====

    /**
     * What channel i stands for: the hue, a radial channel measured from the
     * achromatic axis, a lightness or value, whiteness or blackness, a
     * magnitude, or none of these. See {@link ChannelRole} for each role and
     * the achromatic conditions they define.
     *
     * In this default, derived from {@link #isCylindrical()},
     * {@link #hueChannel()}, {@link #hasRadialChannel()} and
     * {@link #radialChannel()}: {@link ChannelRole#HUE},
     * {@link ChannelRole#RADIAL} or {@link ChannelRole#NONE}. A space built
     * on AbstractColorSpace declares the role of each channel, and those
     * four methods derive from it instead.
     *
     * @param i channel index
     * @return role of channel i
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    default ChannelRole channelRole(int i) {
        Preconditions.checkIndex(i, componentCount());

        if (isCylindrical() && hueChannel() == i) {
            return ChannelRole.HUE;
        }

        if (hasRadialChannel() && radialChannel() == i) {
            return ChannelRole.RADIAL;
        }

        return ChannelRole.NONE;
    }

    /**
     * Whether this space uses cylindrical coordinates (a hue angle, usually
     * with a radial channel).
     * Cylindrical spaces require angular interpolation on the hue channel and
     * polar layout in UI representations.
     *
     * @return true if this space has a hue angle channel
     */
    default boolean isCylindrical() {
        return false;
    }

    /**
     * Whether this space has a radial channel: a channel that is the distance
     * from the achromatic axis, 0 on it (chroma, saturation). A cylindrical
     * space may have none: HWB's whiteness and blackness are not.
     *
     * @return true if this space has a radial channel; by default, whether
     *         it is cylindrical
     */
    default boolean hasRadialChannel() {
        return isCylindrical();
    }

    /**
     * Index of the hue channel (angle in degrees, 0-360). Only meaningful when
     * {@link #isCylindrical()} returns true.
     *
     * @return channel index of the hue angle
     */
    default int hueChannel() {
        throw new UnsupportedOperationException(displayName() + " is not cylindrical");
    }

    /**
     * Index of the channel with a role ({@link #channelRole(int)}), or -1
     * when no channel has it. A space that implements this interface
     * directly finds it by asking each channel's role;
     * {@link colorimetry.types.AbstractColorSpace} reads it from its layout.
     *
     * @param role a role other than {@link ChannelRole#NONE}
     * @return index of the channel with the role, or -1 if none has it
     * @throws IllegalArgumentException if the role is null or NONE
     */
    default int channelWithRole(ChannelRole role) {
        if (role == null || role == ChannelRole.NONE) {
            throw new IllegalArgumentException("Role must be one a single channel holds");
        }

        int count = componentCount();

        for (int i = 0; i < count; i++) {
            if (channelRole(i) == role) {
                return i;
            }
        }

        return -1;
    }

    /**
     * Index of the radial channel (chroma or saturation). Only meaningful when
     * {@link #hasRadialChannel()} returns true.
     *
     * @return channel index of the radial component
     */
    default int radialChannel() {
        throw new UnsupportedOperationException(displayName() + " is not cylindrical");
    }

    /**
     * Whether channel i is 0 for every color neutral to this space's white,
     * by the model's definition: the saturation of HSB, the chroma of
     * CIE LCh. A color appearance model with incomplete adaptation gives
     * its white a chroma, and answers false.
     * {@link colorimetry.types.AbstractColorSpace} reads it from its layout
     * ({@link colorimetry.types.Channel#withZeroOnAchromaticAxis()}).
     *
     * @param i channel index
     * @return true if channel i is declared 0 on the achromatic axis; false
     *         by default
     * @throws IndexOutOfBoundsException if i is not a channel index
     */
    default boolean isZeroOnAchromaticAxis(int i) {
        Preconditions.checkIndex(i, componentCount());

        return false;
    }

    /**
     * Whether raw values of this space lie on its achromatic axis, where the
     * hue is undefined. The test reads the channel roles
     * ({@link #channelRole(int)}); a color is achromatic when any of these
     * holds:
     * <ul>
     * <li>its {@link ChannelRole#RADIAL} or {@link ChannelRole#SATURATION}
     * value is within the tolerance of 0;</li>
     * <li>it has a saturation and its {@link ChannelRole#LIGHTNESS} is at
     * or beyond either end, or its {@link ChannelRole#VALUE} at or below its
     * minimum, where the saturation is 0/0;</li>
     * <li>its {@link ChannelRole#MAGNITUDE} is at or below its minimum;</li>
     * <li>its {@link ChannelRole#WHITENESS} plus
     * {@link ChannelRole#BLACKNESS} reach the whiteness maximum.</li>
     * </ul>
     * The tolerance of a channel is 1e-9 of its range: 3,500 times the
     * largest rounding residual of a gray in any space (2.8e-13, Okhsl) and
     * 34,000 times below the smallest radial value a model gives a gray of
     * the 8-bit sRGB cube (3.4e-5, JzCzHz at gray 1).
     * {@link #fromParent(double[])} of
     * {@link colorimetry.types.AbstractColorSpace} sets the hue and radial of
     * such a color to 0.
     *
     * @param values raw values in this space's native units
     * @return true if this space is cylindrical and the color is
     *         achromatic; false for a space that is not cylindrical
     * @throws IllegalArgumentException if values is null or does not hold
     *         one value per channel
     */
    default boolean isAchromatic(double[] values) {
        Preconditions.requireLength(values, componentCount(), "values");

        return isAchromaticUnchecked(values);
    }

    /**
     * {@link #isAchromatic(double[])} without the check of values, for code
     * that has already checked them: the library calls it in
     * {@link colorimetry.types.AbstractColorSpace#fromParent(double[])} and
     * in {@link colorimetry.value.ColorValue#lerp(colorimetry.value.ColorValue, double)}.
     * This method holds the test; a space that changes it overrides this
     * method. values must not be null and must hold one value per channel;
     * other input gives an undefined result or an unchecked exception.
     *
     * @param values raw values in this space's native units, one per channel
     * @return true if this space is cylindrical and the color is
     *         achromatic; false for a space that is not cylindrical
     */
    default boolean isAchromaticUnchecked(double[] values) {
        if (!isCylindrical()) {
            return false;
        }

        // Each role's channel is read right before its test; the radial channel holds RADIAL or SATURATION
        if (hasRadialChannel()) {
            int radial = radialChannel();

            if (Math.abs(values[radial]) <= achromaticTolerance(radial)) {
                return true;
            }

            if (channelRole(radial) == ChannelRole.SATURATION && atLightnessEnd(values)) {
                return true;
            }
        }

        int magnitude = channelWithRole(ChannelRole.MAGNITUDE);

        if (magnitude >= 0 && atOrBelowMin(values, magnitude)) {
            return true;
        }

        int whiteness = channelWithRole(ChannelRole.WHITENESS);

        if (whiteness < 0) {
            return false;
        }

        double sum = values[whiteness] + values[channelWithRole(ChannelRole.BLACKNESS)];

        return Double.isFinite(sum) && sum >= componentMax(whiteness) - achromaticTolerance(whiteness);
    }

    /**
     * @param values raw values in this space's native units
     * @return true if the lightness is at or beyond either end, or the value
     *         at or below its minimum, where a saturation is 0/0
     */
    private boolean atLightnessEnd(double[] values) {
        int lightness = channelWithRole(ChannelRole.LIGHTNESS);

        if (lightness >= 0) {
            return atOrBelowMin(values, lightness) || Double.isFinite(values[lightness]) && values[lightness] >= componentMax(lightness) - achromaticTolerance(lightness);
        }

        return atOrBelowMin(values, channelWithRole(ChannelRole.VALUE));
    }

    /**
     * @param values raw values in this space's native units
     * @param i channel index
     * @return true if channel i is finite and within the tolerance of its
     *         minimum, or below it
     */
    private boolean atOrBelowMin(double[] values, int i) {
        return Double.isFinite(values[i]) && values[i] <= componentMin(i) + achromaticTolerance(i);
    }

    /**
     * @param i channel index
     * @return the achromatic tolerance of channel i: 1e-9 of its range
     */
    private double achromaticTolerance(int i) {
        return 1e-9 * (componentMax(i) - componentMin(i));
    }

    /**
     * Returns the interface type accepted by this space's {@code of()} factory,
     * or {@code null} if this space has a fixed parent.
     *
     * Enables runtime discovery of valid parents via the registry:
     * {@code ColorSpaceRegistry.INSTANCE.getEntries().stream().filter(type::isInstance)}
     *
     * @return parent type class, or null if parent is not configurable
     */
    default Class<? extends ColorSpace> acceptedParentType() {
        return null;
    }

    // ===== RAW VALUE FORMATTING =====

    /**
     * Formats a raw channel value for external reading. Override in spaces
     * where raw values are expected as integers (e.g. RGB 0-255).
     * Not used in the conversion pipeline.
     *
     * @param value raw channel value
     * @return formatted value (default: unchanged)
     */
    default double formatRaw(double value) {
        return value;
    }

    // ===== PARENT HIERARCHY =====

    /**
     * Returns the parent space in the conversion hierarchy, or null for root spaces.
     * Child spaces convert through their parent instead of XYZ when possible,
     * avoiding redundant round-trips.
     *
     * @return parent color space, or null if this is a root space
     */
    default ColorSpace parentSpace() {
        return null;
    }

    /**
     * Converts raw values in this space to raw values in the parent space.
     * Only meaningful when parentSpace() != null.
     *
     * The method must not modify the input array, must not keep a reference
     * to it after returning, and must return a new array.
     *
     * @param raw values in this space's native units
     * @return values in the parent space's native units, in a new array
     */
    default double[] toParent(double[] raw) {
        throw new UnsupportedOperationException(displayName() + " is a root space and has no parent conversion");
    }

    /**
     * Converts raw values from the parent space to raw values in this space.
     * Only meaningful when parentSpace() != null.
     *
     * The method must not modify the input array, must not keep a reference
     * to it after returning, and must return a new array.
     *
     * @param parentRaw values in the parent space's native units
     * @return values in this space's native units, in a new array
     */
    default double[] fromParent(double[] parentRaw) {
        throw new UnsupportedOperationException(displayName() + " is a root space and has no parent conversion");
    }
}
