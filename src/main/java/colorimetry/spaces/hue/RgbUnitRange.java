package colorimetry.spaces.hue;

/**
 * Scaling of the RGB hue models between unit RGB [0, 1], where their math
 * works, and the raw range [0, max] of the parent RGB space.
 */
final class RgbUnitRange {
    private RgbUnitRange() {}

    /**
     * @param unitRgb red, green and blue in [0, 1]
     * @param max channel maximum of the parent RGB space
     * @return a new array of raw values in [0, max]
     */
    static double[] toRaw(double[] unitRgb, double max) {
        return new double[] {unitRgb[0] * max, unitRgb[1] * max, unitRgb[2] * max};
    }
}
