package colorimetry.spaces.cam;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.perceptual.Safdar2017PqLms;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.XyzLike;
import java.util.Arrays;

/**
 * ZCAM color appearance model descriptor (JMh form).
 *
 * Source: Safdar, Hardeberg and Luo, "ZCAM, a colour appearance model based
 *         on a high dynamic range uniform colour space", Optics Express 29(4),
 *         6036-6052, 2021, Section 4 (pp. 6040-6043). DOI: 10.1364/OE.413659
 *
 * Input is absolute CIE XYZ (cd/m^2): the library's XYZ, Y = 1 at the
 * reference white, times the white luminance Lw. Step 0 adapts it to D65
 * with CAT02 when the adopted white is not D65; Step 1 derives Fs, Fb and FL
 * from the viewing conditions (Eqs. 1-3); Step 2 forms Iz = G' - epsilon and
 * az, bz on the PQ-encoded cone stage of JzAzBz (Eqs. 4-8); Jz, Mz and hz
 * follow Eqs. 9 and 11-14.
 *
 * Eq. (4) is printed as X' = bX - (b - 1)X and Y' = gY - (g - 1)Y, which
 * would make b and g inert; the stage is implemented as JzAzBz's Eq. (8),
 * X' = bX - (b - 1)Z and Y' = gY - (g - 1)X, which the paper states it
 * shares (p. 6042) and colour-science applies.
 *
 * The paper does not give the degree of adaptation of Step 0 nor say which
 * white the white's Iz,w is computed from: as colour-science does, D is
 * CIECAM02's F (1 - (1 / 3.6) e^(-(La + 42) / 92)) and Iz,w comes from the
 * unadapted white (identical for a D65 white).
 *
 * The public instance: D65 white, Lw = 203 cd/m^2 (ITU-R BT.2408), Yb = 20,
 * Yw = 100, La = Lw Yb / 100 = 40.6 (p. 6040), average surround (Fs = 0.69).
 *
 * Channels: Jz (lightness 0-100), Mz (colorfulness), hz (hue 0-360).
 *
 * Domain of the inverse: the PQ EOTF of JzAzBz's cone stage has a value only
 * below a signal limit. A ZCAM value whose L'M'S' signals reach it has no
 * color: the conversion to the parent gives NaN in every channel.
 *
 * The nominal range of colorfulness comes from the extent of the sRGB cube in ZCAM
 * (8 bits per channel): 0 to its maximum, rounded outward to 4 decimals.
 */
public final class Zcam extends AbstractColorSpace {
    // Extent of the 8-bit sRGB cube: colorfulness 0 to 61.911819
    private static final double M_MAX = 61.9119;

    // Iz = G' - epsilon, Eq. (8)
    private static final double EPSILON = 3.7035226210190005e-11;

    // L'M'S' -> Iz + epsilon, az, bz, Eqs. (7) and (8)
    private static final double[][] LMS_P_TO_IZAZBZ = Safdar2017PqLms.opponentMatrix(new double[] {0.0, 1.0, 0.0});

    // Iz + epsilon, az, bz -> L'M'S', derived
    private static final double[][] IZAZBZ_TO_LMS_P = ColorMath.invert(LMS_P_TO_IZAZBZ);

    // Surround factor Fs for an average surround, Eq. (1), and CIECAM02's F for Step 0
    private static final double FS_AVERAGE = 0.69;
    private static final double F_AVERAGE = 1.0;

    // SDR reference white luminance (BT.2408)
    private static final double SDR_WHITE = 203.0;

    // Background luminance factor of the public instance
    private static final double YB_DEFAULT = 20.0;

    public static final Zcam INSTANCE = new Zcam(XyzD65.INSTANCE, SDR_WHITE, SDR_WHITE * YB_DEFAULT / 100.0, YB_DEFAULT, 100.0, FS_AVERAGE, F_AVERAGE);

    // White luminance Lw: library XYZ times lw is absolute
    private final double lw;

    // Viewing-condition factors, Eqs. (1)-(3)
    private final double fb;
    private final double fl;

    // Qz = 2700 Iz^qzExponent qzScale, Eq. (12)
    private final double qzExponent;
    private final double qzScale;

    // White achromatic response and brightness
    private final double izW;
    private final double qzW;

    // Step 0 CAT02 factors to D65 on the MCAT02 signals; null for a D65 white
    private final double[] toD65;

    /**
     * A ZCAM under other viewing conditions, for the published examples; the
     * public instance uses D65 and the conditions above.
     *
     * @param parent adopted white, as an XYZ space
     * @param lw luminance of the white Lw in cd/m^2
     * @param la adapting field luminance La in cd/m^2
     * @param yb background luminance Yb
     * @param yw white luminance Yw, on the scale of Yb
     * @param fs surround factor Fs, Eq. (1)
     * @param f CIECAM02 surround factor F, for the degree of adaptation of Step 0
     */
    Zcam(XyzLike parent, double lw, double la, double yb, double yw, double fs, double f) {
        super("ZCAM", parent, ChannelLayout.of(false,
            Channel.of("Lightness", 0.0, 100.0).withRole(ChannelRole.LIGHTNESS).withBound(),
            colorfulness(isPublic(parent, lw, la, yb, yw, fs, f)),
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE).withBound()));
        this.lw = lw;

        // Step 1: Eqs. (2) and (3)
        this.fb = Math.sqrt(yb / yw);
        this.fl = 0.171 * Math.cbrt(la) * (1.0 - Math.exp(-48.0 / 9.0 * la));
        this.qzExponent = 1.6 * fs / Math.pow(fb, 0.12);
        this.qzScale = Math.pow(fs, 2.2) * Math.pow(fb, 0.5) * Math.pow(fl, 0.2);

        // Step 0: CAT02 from the adopted white to D65 with the same D on both sides
        double[] white = parent.referenceWhite();
        double[] d65 = XyzD65.INSTANCE.referenceWhite();
        if (Arrays.equals(white, d65)) {
            this.toD65 = null;
        } else {
            double d = ViewingConditions.degreeOfAdaptation(f, la);
            double[] fromWhite = CieCamSpace.vonKriesFactors(ColorMath.multiply(Cam02.MCAT02, white), white[1], d);
            double[] fromD65 = CieCamSpace.vonKriesFactors(ColorMath.multiply(Cam02.MCAT02, d65), d65[1], d);
            this.toD65 = new double[] {fromWhite[0] / fromD65[0], fromWhite[1] / fromD65[1], fromWhite[2] / fromD65[2]};
        }

        this.izW = izAzBzOf(new double[] {white[0] * lw, white[1] * lw, white[2] * lw})[0];
        this.qzW = brightness(izW);
    }

    /**
     * @param nominal whether the range is the measured sRGB extent
     * @return the colorfulness channel, radial
     */
    private static Channel colorfulness(boolean nominal) {
        Channel channel = Channel.of("Colorfulness", 0.0, M_MAX).withRole(ChannelRole.RADIAL);

        return nominal ? channel.withNominalRange() : channel;
    }

    /**
     * @return true if the arguments are those of {@link #INSTANCE}, whose
     *         colorfulness range is the measured sRGB extent
     */
    private static boolean isPublic(XyzLike parent, double lw, double la, double yb, double yw, double fs, double f) {
        return parent == XyzD65.INSTANCE && lw == SDR_WHITE && la == SDR_WHITE * YB_DEFAULT / 100.0 && yb == YB_DEFAULT
            && yw == 100.0 && fs == FS_AVERAGE && f == F_AVERAGE;
    }

    // ===== MATH =====

    /**
     * Iz, az and bz of absolute XYZ D65, Eqs. (4)-(8).
     *
     * @param xyz absolute CIE XYZ D65 in cd/m^2
     * @return Iz, az, bz
     */
    private static double[] izAzBzOf(double[] xyz) {
        double[] lmsP = Safdar2017PqLms.encode(Safdar2017PqLms.lmsOf(xyz));
        double[] iab = ColorMath.multiply(LMS_P_TO_IZAZBZ, lmsP);

        return new double[] {iab[0] - EPSILON, iab[1], iab[2]};
    }

    /**
     * Absolute XYZ D65 of Iz, az and bz; the inverse of {@link #izAzBzOf}.
     *
     * @param iab Iz, az, bz
     * @return absolute CIE XYZ D65 in cd/m^2
     */
    private static double[] xyzOf(double[] iab) {
        double[] lmsP = ColorMath.multiply(IZAZBZ_TO_LMS_P, new double[] {iab[0] + EPSILON, iab[1], iab[2]});

        return Safdar2017PqLms.xyzOf(Safdar2017PqLms.decode(lmsP));
    }

    /**
     * Brightness Qz of an achromatic response, Eq. (12); the sign of Iz is kept.
     *
     * @param iz achromatic response Iz
     * @return brightness Qz
     */
    private double brightness(double iz) {
        return 2700.0 * Math.copySign(Math.pow(Math.abs(iz), qzExponent), iz) * qzScale;
    }

    /**
     * Factor of (az^2 + bz^2)^0.37 in the colorfulness Mz, Eq. (14).
     *
     * @param hz hue angle in degrees
     * @return 100 ez^0.068 FL^0.2 / (Fb^0.1 Iz,w^0.78)
     */
    private double colorfulnessScale(double hz) {
        // Eq. (11)
        double ez = 1.015 + Math.cos(Math.toRadians(89.038 + hz));

        return 100.0 * Math.pow(ez, 0.068) * Math.pow(fl, 0.2) / (Math.pow(fb, 0.1) * Math.pow(izW, 0.78));
    }

    /**
     * Applies the Step 0 factors, or their inverse, to absolute XYZ.
     *
     * @param xyz absolute CIE XYZ in cd/m^2
     * @param forward true from the adopted white to D65
     * @return adapted XYZ, or the input when the white is D65
     */
    private double[] adaptToD65(double[] xyz, boolean forward) {
        if (toD65 == null) {
            return xyz;
        }

        double[] rgb = ColorMath.multiply(Cam02.MCAT02, xyz);
        for (int i = 0; i < 3; i++) {
            rgb[i] = forward ? rgb[i] * toD65[i] : rgb[i] / toD65[i];
        }

        return ColorMath.multiply(Cam02.MCAT02_INV, rgb);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        double jz = raw[0];
        double mz = raw[1];
        double hz = ColorMath.wrap(raw[2], 360.0);

        // Black; NaN and infinity are not black and go through the formula
        if (Double.isFinite(jz) && jz <= 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        // Eqs. (13) and (12) inverted: Jz -> Qz -> Iz
        double qz = jz * qzW / 100.0;
        double iz = Math.pow(qz / (2700.0 * qzScale), 1.0 / qzExponent);

        // Eq. (14) inverted: Mz -> chroma radius (az^2 + bz^2)^0.5
        double radius = Math.pow(mz / colorfulnessScale(hz), 1.0 / 0.74);

        double[] xyz = adaptToD65(xyzOf(ColorMath.toCartesian(iz, radius, hz)), false);

        return new double[] {xyz[0] / lw, xyz[1] / lw, xyz[2] / lw};
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        double[] xyz = adaptToD65(new double[] {parentRaw[0] * lw, parentRaw[1] * lw, parentRaw[2] * lw}, true);

        double[] iab = izAzBzOf(xyz);
        double iz = iab[0];
        double az = iab[1];
        double bz = iab[2];

        // Eq. (9)
        double hz = ColorMath.hueDegrees(az, bz);

        // Eqs. (12) and (13)
        double jz = 100.0 * brightness(iz) / qzW;

        // Eq. (14)
        double mz = Math.pow(az * az + bz * bz, 0.37) * colorfulnessScale(hz);

        return new double[] {jz, mz, hz};
    }

    // ===== COLORSPACE OVERRIDES =====

}
