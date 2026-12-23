package colorimetry.spaces.rgb;

/**
 * RGB transfer function (encode/decode pair) shared by all RGB spaces.
 *
 * Encode, linear light L to encoded value V, for L at or above 0:
 *   V = slope * L, for L below beta
 *   V = alpha * L^gamma - (alpha - 1), for L at or above beta
 *
 * Decode is the exact inverse, switching at slope * beta. A pure power
 * curve is the case alpha = 1, beta = 0.
 *
 * Negative values are mirrored, f(-x) = -f(x), in both directions (the
 * extended transfer of CSS Color 4). Out-of-gamut values therefore stay
 * finite and round-trip exactly instead of producing NaN.
 */
final class TransferCurve {
    /**
     * sRGB curve (IEC 61966-2-1), also used by Display P3, with its published
     * constants; at 0.0031308 the linear segment is 2.85e-8 above the power
     * segment.
     */
    static final TransferCurve SRGB = piecewise(1.055, 1.0 / 2.4, 0.0031308, 12.92);

    /**
     * BT.709 OETF (ITU-R BT.709-6), also used by BT.2020 and SMPTE 170M, with
     * the exact constants ITU-R BT.2020-2 publishes for this formula (Table 4,
     * note 4, p. 6): alpha = 1.09929682680944 and beta = 0.018053968510807,
     * the solutions of the conditions that the segments meet in value and
     * slope. BT.709-6's 1.099 and 0.018 are their rounded values.
     */
    static final TransferCurve BT709_OETF = piecewise(1.09929682680944, 0.45, 0.018053968510807, 4.5);

    private final double alpha;
    private final double gamma;
    private final double beta;
    private final double slope;
    private final double encodedBeta;

    private TransferCurve(double alpha, double gamma, double beta, double slope) {
        this.alpha = alpha;
        this.gamma = gamma;
        this.beta = beta;
        this.slope = slope;
        this.encodedBeta = slope * beta;
    }

    /**
     * Piecewise curve with a linear segment near black.
     *
     * @param alpha scale of the power segment
     * @param gamma encoding exponent of the power segment
     * @param beta linear-light value where the power segment starts
     * @param slope slope of the linear segment
     * @return transfer curve
     */
    static TransferCurve piecewise(double alpha, double gamma, double beta, double slope) {
        return new TransferCurve(alpha, gamma, beta, slope);
    }

    /**
     * Pure power curve: V = L^gamma.
     *
     * @param gamma encoding exponent
     * @return transfer curve
     */
    static TransferCurve power(double gamma) {
        return new TransferCurve(1.0, gamma, 0.0, 1.0);
    }

    // ===== SCALAR =====

    /**
     * Encodes a linear-light value.
     *
     * @param linear linear-light value, nominally in [0, 1]
     * @return encoded value
     */
    double encode(double linear) {
        if (linear < 0.0) {
            return -encode(-linear);
        }

        if (linear < beta) {
            return slope * linear;
        }

        return alpha * Math.pow(linear, gamma) - (alpha - 1.0);
    }

    /**
     * Decodes an encoded value to linear light.
     *
     * @param encoded encoded value, nominally in [0, 1]
     * @return linear-light value
     */
    double decode(double encoded) {
        if (encoded < 0.0) {
            return -decode(-encoded);
        }

        if (encoded < encodedBeta) {
            return encoded / slope;
        }

        return Math.pow((encoded + (alpha - 1.0)) / alpha, 1.0 / gamma);
    }

    // ===== CHANNELS =====

    /**
     * Encodes each channel of a linear triplet stored in [0, max].
     *
     * @param raw linear channels in [0, max]
     * @param max channel scale
     * @return encoded channels in [0, max]
     */
    double[] encode(double[] raw, double max) {
        return new double[] {
            encode(raw[0] / max) * max,
            encode(raw[1] / max) * max,
            encode(raw[2] / max) * max
        };
    }

    /**
     * Decodes each channel of an encoded triplet stored in [0, max].
     *
     * @param raw encoded channels in [0, max]
     * @param max channel scale
     * @return linear channels in [0, max]
     */
    double[] decode(double[] raw, double max) {
        return new double[] {
            decode(raw[0] / max) * max,
            decode(raw[1] / max) * max,
            decode(raw[2] / max) * max
        };
    }
}
