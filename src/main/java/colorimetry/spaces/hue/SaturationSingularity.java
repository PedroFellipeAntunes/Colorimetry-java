package colorimetry.spaces.hue;

/**
 * Convention for the saturation singularities of the hue models: at black
 * and white the largest chroma the model allows vanishes, the saturation
 * ratio is 0/0, and saturation is defined as 0.
 */
final class SaturationSingularity {
    /**
     * Tolerance on normalized lightness (value, intensity): within this of 0
     * or 1 a color counts as black or white, where saturation is 0/0.
     */
    static final double LIGHTNESS_EPSILON = 1e-9;

    private SaturationSingularity() {
    }

    /**
     * Saturation-type ratio: chroma over the largest chroma the model allows
     * at the color's lightness (capacity, normalized so 1 is the widest).
     *
     * At black and white the capacity vanishes and the ratio is 0/0, made
     * arbitrary (even infinite or negative) by rounding noise. Convention:
     * saturation is 0 where the capacity is at most {@link #LIGHTNESS_EPSILON}.
     * NaN is not a singularity: a NaN chroma or capacity reaches the result.
     *
     * @param chroma chroma of the color, same units as capacity
     * @param capacity maximum chroma at the color's lightness, in [0, 1]
     * @return chroma / capacity, or 0 at the black and white singularities
     */
    static double relativeChroma(double chroma, double capacity) {
        if (capacity <= LIGHTNESS_EPSILON) {
            return 0.0;
        }

        return chroma / capacity;
    }

    /**
     * Whether a normalized lightness is at black or white, where saturation
     * is defined as 0.
     *
     * @param lightness lightness normalized to [0, 1]
     * @return true within {@link #LIGHTNESS_EPSILON} of 0 or 1 (or beyond);
     *         false for NaN and infinity, which go through the regular formula
     */
    static boolean isLightnessExtreme(double lightness) {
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
    static boolean isBlack(double lightness, double threshold) {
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
    static boolean isWhite(double lightness, double threshold) {
        return Double.isFinite(lightness) && lightness >= threshold;
    }
}
