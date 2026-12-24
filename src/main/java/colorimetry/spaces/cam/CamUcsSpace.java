package colorimetry.spaces.cam;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * The uniform color spaces built on an appearance model (CAM02-UCS, CAM16
 * UCS): compressed lightness J' in [0, 100], bounded, and the opponent
 * coordinates a' and b' in [-100, 100], unbounded. Both spaces have the same
 * channels, ranges and compression; only the parent model differs, and
 * with it the luminance adaptation factor FL that turns chroma into
 * colorfulness.
 *
 * Source: Luo, Cui, Li, "Uniform colour spaces based on CIECAM02 colour
 *         appearance model", Color Research &amp; Application, 2006
 *         (CAM02-UCS, K_L = 1); Li, Li, Wang, Xu, Luo, Cui, Melgosa, Brill,
 *         Pointer, 2017 (CAM16-UCS, same compression). Neither paper is
 *         saved; the formulas are read in colour-science's transcription
 *         (colour/appearance/cam02_ucs.py, develop, lines 199-200 and
 *         272-277): J' = (1 + 100 c1) J / (1 + c1 J), M' = ln(1 + c2 M) / c2,
 *         and their inverses J = J' / (1 + 100 c1 - c1 J') and
 *         M = (e^(c2 M') - 1) / c2, with c1 = 0.007 and c2 = 0.0228.
 *
 * Scaling maps J' by its maximum and each opponent channel from [min, max]
 * to [0, 1].
 *
 * Domain of the inverse: J' below 0 gives black, as J below 0 does in the
 * model. The lightness compression J' = (1 + 100 c1) J / (1 + c1 J) reaches
 * J' = 100 + 1 / c1 (242.86) only as J grows without bound: a J' at or above
 * it has no color, and the inverse gives NaN in every channel. The
 * colorfulness compression is logarithmic, and its inverse is defined for
 * every M'.
 */
abstract class CamUcsSpace extends AbstractColorSpace {
    // UCS compression constants
    private static final double C1 = 0.007;
    private static final double C2 = 0.0228;

    // J' that the lightness compression reaches only at infinite J
    private static final double J_PRIME_LIMIT = 100.0 + 1.0 / C1;

    private final CieCamSpace parent;

    /**
     * Builds the metadata.
     *
     * @param displayName name of the space
     * @param parent appearance model this space compresses
     * @param aMax nominal maximum magnitude of a'
     * @param bMax nominal maximum magnitude of b'
     * @param nominal whether aMax and bMax are the measured sRGB extent (the
     *        public instances) rather than ranges chosen for other conditions
     * @throws IllegalArgumentException if an argument is null
     */
    CamUcsSpace(String displayName, CieCamSpace parent, double aMax, double bMax, boolean nominal) {
        super(displayName, parent, layout(aMax, bMax, nominal));
        this.parent = parent;
    }

    /**
     * J' in [0, 100], bounded; a' and b' symmetric and unbounded.
     *
     * @param aMax nominal maximum magnitude of a'
     * @param bMax nominal maximum magnitude of b'
     * @param nominal whether a' and b' ranges are the measured sRGB extent
     * @return the channel layout
     */
    private static ChannelLayout layout(double aMax, double bMax, boolean nominal) {
        Channel a = Channel.of("Green-Red", -aMax, aMax);
        Channel b = Channel.of("Blue-Yellow", -bMax, bMax);

        return ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0).withRole(ChannelRole.LIGHTNESS).withBound(),
            nominal ? a.withNominalRange() : a,
            nominal ? b.withNominalRange() : b);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        double jPrime = raw[0];
        double aPrime = raw[1];
        double bPrime = raw[2];

        // At or past the lightness compression's limit there is no color
        if (jPrime >= J_PRIME_LIMIT) {
            return new double[] {Double.NaN, Double.NaN, Double.NaN};
        }

        // J' below 0 is outside the domain: black
        if (jPrime < 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        // J' → J: invert compressive lightness
        double J = jPrime / (1.0 + 100.0 * C1 - C1 * jPrime);

        // Recover M' and h from Cartesian a', b'
        double mPrime = ColorMath.chroma(aPrime, bPrime);
        double hDeg = ColorMath.hueDegrees(aPrime, bPrime);

        // M' → M: invert the logarithmic colorfulness compression
        double M = Math.expm1(C2 * mPrime) / C2;

        // M → C: colorfulness to chroma via FL
        double C = M / Math.pow(parent.luminanceAdaptationFactor(), 0.25);

        return new double[] {J, C, hDeg};
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        double J = parentRaw[0];
        double chroma = parentRaw[1];
        double hDeg = parentRaw[2];

        // J → J': compressive lightness
        double jPrime = (1.0 + 100.0 * C1) * J / (1.0 + C1 * J);

        // C → M: chroma to colorfulness via FL
        double M = chroma * Math.pow(parent.luminanceAdaptationFactor(), 0.25);

        // M → M': logarithmic colorfulness compression
        double mPrime = Math.log1p(C2 * M) / C2;

        // M', h → Cartesian a', b'
        return ColorMath.toCartesian(jPrime, mPrime, ColorMath.wrap(hDeg, 360.0));
    }
}
