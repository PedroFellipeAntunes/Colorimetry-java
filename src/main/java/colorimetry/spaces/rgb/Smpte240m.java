package colorimetry.spaces.rgb;

import colorimetry.types.RgbLike;

/**
 * SMPTE 240M color space descriptor.
 *
 * Source: SMPTE 240M-1999 (archived 2004), "for Television -- 1125-Line
 *         High-Definition Production Systems -- Signal Parameters", a
 *         revision of ANSI/SMPTE 240M-1995: primaries and white,
 *         section 4.2, p. 2; transfer characteristic, section 4.3, p. 2; luma,
 *         section 5, p. 2.
 *
 * An interim HDTV standard used from 1988 to 1998, superseded by BT.709.
 * Uses the same primaries as SMPTE C with a distinct transfer function
 * and luma coefficients. Parent is the linear variant of SMPTE C, which
 * {@link #linear()} returns; {@link #gamma()} returns this space. SMPTE C's
 * own {@code gamma()} is SMPTE C Gamma, not this space.
 *
 * Transfer function:
 *   Encode: V = 4 * L                            for L below 0.0228
 *           V = 1.1115 * L^0.45 - 0.1115         for L at or above 0.0228
 *   Decode: L = V / 4                            for V below 0.0913
 *           L = ((V + 0.1115) / 1.1115)^(1/0.45) for V at or above 0.0913
 * These are the standard's published constants (SMPTE 240M-1999, section
 * 4.3, p. 2); the standard does not derive them from continuity, and the
 * two segments do not meet at 0.0228: 4 * 0.0228 is 5.9e-5 above
 * 1.1115 * 0.0228^0.45 - 0.1115.
 */
public final class Smpte240m extends RgbConversionSpace implements RgbLike {
    public static final Smpte240m INSTANCE = new Smpte240m();

    // Luma constants published by SMPTE 240M-1999, section 5, p. 2
    private static final double[] LUMA = {0.212, 0.701, 0.087};

    private Smpte240m() {
        // Transfer function, SMPTE 240M: V = 4 * L below 0.0228, V = 1.1115 * L^0.45 - 0.1115 above
        super("SMPTE 240M", SmpteC.INSTANCE, DisplayRgb.encoded(TransferCurve.piecewise(1.1115, 0.45, 0.0228, 4.0)), DisplayRgb.LAYOUT);
    }

    /**
     * @return SMPTE C Linear, the linear form of these primaries
     */
    @Override
    public SmpteC linear() {
        return SmpteC.INSTANCE;
    }

    /**
     * @return this space: the SMPTE 240M encoding of the SMPTE C primaries
     */
    @Override
    public Smpte240m gamma() {
        return this;
    }

    /**
     * Returns the luma weights published by SMPTE 240M-1999, section 5,
     * p. 2: E'Y = 0.701 E'G + 0.087 E'B + 0.212 E'R. They are not the Y row
     * of the SMPTE C primaries.
     *
     * @return {0.212, 0.701, 0.087}
     */
    @Override
    public double[] lumaCoefficients() {
        return LUMA.clone();
    }
}
