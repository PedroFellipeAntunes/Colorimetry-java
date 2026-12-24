package colorimetry.spaces.perceptual;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.rgb.Bt2020;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * ICtCp color space descriptor.
 *
 * Source: ITU-R BT.2100-2, "Image parameter values for high dynamic range
 *         television for use in production and international programme exchange".
 *         Dolby Laboratories, "ICtCp" white paper.
 *
 * A perceptually uniform space for HDR/WCG content. Uses the Perceptual
 * Quantizer (PQ, SMPTE ST 2084) transfer function.
 *
 * SDR white (Y=1 in the library's XYZ scale) is mapped to 203 cd/m² per
 * ITU-R BT.2408 before PQ encoding.
 *
 * Domain of the inverse: the PQ EOTF has a value only for signals below
 * (c2 / c3)^m2 (about 1.0726; 1 is 10000 cd/m²). An ICtCp value whose
 * L'M'S' signals reach that limit, such as an intensity far above 1, has no
 * color: the conversion to the parent gives NaN in every channel.
 *
 * Nominal ranges of the unbounded channels come from the extent of the sRGB
 * cube in ICtCp (8 bits per channel): opponent channels symmetric at their
 * largest magnitude, other channels from 0 to their maximum, rounded outward
 * to 4 decimals.
 */
public final class ICtCp extends LmsOpponentSpace {
    // Extent of the 8-bit sRGB cube: Ct -0.281248 to 0.277440, Cp -0.161371 to 0.278729
    private static final double CT_MAX = 0.2813;
    private static final double CP_MAX = 0.2788;

    // ===== METADATA =====

    // PQ (ST 2084) exponent m2
    private static final double PQ_M2 = 2523.0 / 4096.0 * 128.0;

    // SDR reference white luminance (BT.2408)
    private static final double SDR_WHITE = 203.0;

    // BT.2020 linear RGB -> LMS crosstalk matrix (BT.2100)
    private static final double[][] RGB_TO_LMS = {
        {1688.0 / 4096.0, 2146.0 / 4096.0,  262.0 / 4096.0},
        { 683.0 / 4096.0, 2951.0 / 4096.0,  462.0 / 4096.0},
        {  99.0 / 4096.0,  309.0 / 4096.0, 3688.0 / 4096.0}
    };

    // LMS -> BT.2020 linear RGB inverse crosstalk matrix
    private static final double[][] LMS_TO_RGB = ColorMath.invert(RGB_TO_LMS);

    // PQ-encoded L'M'S' -> ICtCp matrix (BT.2100 opponent matrix)
    private static final double[][] LMSP_TO_ICTCP = {
        {2048.0 / 4096.0,   2048.0 / 4096.0,     0.0 / 4096.0},
        {6610.0 / 4096.0, -13613.0 / 4096.0,  7003.0 / 4096.0},
        {17933.0 / 4096.0, -17390.0 / 4096.0,  -543.0 / 4096.0}
    };

    // ICtCp -> PQ-encoded L'M'S' matrix
    private static final double[][] ICTCP_TO_LMSP = ColorMath.invert(LMSP_TO_ICTCP);

    // Channel maximum of the parent RGB space, the scale of its raw values
    private final double parentMax;

    public static final ICtCp INSTANCE = new ICtCp();

    private ICtCp() {
        super("ICtCp", Bt2020.INSTANCE, ChannelLayout.of(false, Channel.of("Intensity", 0.0, 1.0).withRole(ChannelRole.LIGHTNESS).withBound(), Channel.of("Tritan", -CT_MAX, CT_MAX).withNominalRange(), Channel.of("Protan", -CP_MAX, CP_MAX).withNominalRange()), LMSP_TO_ICTCP, ICTCP_TO_LMSP);
        this.parentMax = parentScale();
    }

    // ===== PARENT HIERARCHY =====

    @Override
    double[] lmsOf(double[] parentRaw) {
        // BT.2020 linear raw [0, parentMax] -> [0,1]
        double[] rgb = {parentRaw[0] / parentMax, parentRaw[1] / parentMax, parentRaw[2] / parentMax};
        // BT.2020 linear -> LMS (crosstalk)
        double[] lms = ColorMath.multiply(RGB_TO_LMS, rgb);
        // Scale to absolute luminance (SDR white = 203 nits per BT.2408)
        lms[0] *= SDR_WHITE;
        lms[1] *= SDR_WHITE;
        lms[2] *= SDR_WHITE;

        return lms;
    }

    @Override
    double[] parentOf(double[] lms) {
        // Remove SDR scaling
        lms[0] /= SDR_WHITE;
        lms[1] /= SDR_WHITE;
        lms[2] /= SDR_WHITE;
        // LMS -> BT.2020 linear [0,1] -> raw [0, parentMax]
        double[] rgb = ColorMath.multiply(LMS_TO_RGB, lms);

        return new double[] {rgb[0] * parentMax, rgb[1] * parentMax, rgb[2] * parentMax};
    }

    @Override
    double[] compress(double[] lms) {
        return ColorMath.pqEncode(lms, PQ_M2);
    }

    @Override
    double[] expand(double[] lmsP) {
        double[] lms = ColorMath.pqDecode(lmsP, PQ_M2);

        // A signal past the PQ limit has no luminance: no color
        if (!Double.isFinite(lms[0]) || !Double.isFinite(lms[1]) || !Double.isFinite(lms[2])) {
            return new double[] {Double.NaN, Double.NaN, Double.NaN};
        }

        return lms;
    }

    // ===== COLORSPACE OVERRIDES =====
}
