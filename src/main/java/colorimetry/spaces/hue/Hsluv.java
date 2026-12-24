package colorimetry.spaces.hue;

/**
 * HSLuv color space descriptor.
 *
 * Source: Alexei Boronine, 2012. https://www.hsluv.org/math/
 *
 * A human-friendly alternative to HSL where saturation is normalized
 * to the maximum chroma achievable in sRGB at the given lightness and hue.
 * S=100 always produces the most saturated sRGB color possible, so the
 * space is the sRGB gamut: hue, saturation and lightness are bounded.
 *
 * Uses ray-line intersection against the 6 sRGB gamut boundary lines
 * projected into the CIE LCHuv chromaticity plane.
 */
public final class Hsluv extends LuvChromaBoundSpace {
    public static final Hsluv INSTANCE = new Hsluv();

    private Hsluv() {
        super("HSLuv", true);
    }

    // ===== MATH =====

    /**
     * Maximum chroma achievable in sRGB at the given lightness and hue.
     *
     * @param L lightness in [0, 100]
     * @param H hue in degrees [0, 360)
     * @return maximum chroma, or NaN if L or H is not finite
     */
    @Override
    double maxChroma(double L, double H) {
        // No bound accepts a NaN length, so the search would return its start value
        if (!Double.isFinite(L) || !Double.isFinite(H)) {
            return Double.NaN;
        }

        double hrad = Math.toRadians(H);
        double minLen = Double.MAX_VALUE;

        for (double[] bound : getBounds(L)) {
            double len = bound[1] / (Math.sin(hrad) - bound[0] * Math.cos(hrad));

            if (len >= 0.0) {
                minLen = Math.min(minLen, len);
            }
        }

        return minLen;
    }
}
