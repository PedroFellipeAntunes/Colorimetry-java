package colorimetry.spaces.hue;

/**
 * HPLuv color space descriptor.
 *
 * Source: Alexei Boronine, 2012. https://www.hsluv.org/math/
 *
 * Pastel variant of HSLuv. Uses the minimum perpendicular distance to the
 * sRGB gamut boundary lines instead of ray intersection. This guarantees
 * that all hues at a given S and L produce valid sRGB colors, but limits
 * the output to pastel tones only. sRGB colors outside that circle have
 * S above 100 (up to 1784.2 over the 8-bit sRGB cube, and 14,013,288 of
 * its 16,777,216 colors are above 100), so saturation is not bounded.
 */
public final class Hpluv extends LuvChromaBoundSpace {
    public static final Hpluv INSTANCE = new Hpluv();

    private Hpluv() {
        super("HPLuv", false);
    }

    // ===== MATH =====

    /**
     * Maximum chroma that fits all hues in sRGB at the given lightness.
     * Uses perpendicular distance to the boundary lines instead of
     * ray intersection, producing the inscribed circle. The hue is not
     * used.
     *
     * @param L lightness in [0, 100]
     * @param H hue in degrees, not used
     * @return maximum safe chroma for all hues
     */
    @Override
    double maxChroma(double L, double H) {
        double minLen = Double.MAX_VALUE;

        for (double[] bound : getBounds(L)) {
            double len = Math.abs(bound[1]) / Math.sqrt(bound[0] * bound[0] + 1.0);
            minLen = Math.min(minLen, len);
        }

        return minLen;
    }
}
