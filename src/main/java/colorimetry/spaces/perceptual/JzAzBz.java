package colorimetry.spaces.perceptual;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.LabLike;

/**
 * JzAzBz color space descriptor.
 *
 * Source: Safdar, Cui, Kim and Luo (2017), "Perceptually uniform color space for image
 *         signals including high dynamic range and wide gamut", Optics Express
 *         25(13), 15131.
 *
 * A perceptually uniform space designed for HDR/WCG content. Uses the Perceptual
 * Quantizer (SMPTE ST 2084) transfer function internally with a re-optimized m2
 * exponent.
 *
 * SDR white (Y=1 in the library's XYZ scale) is mapped to 203 cd/m² per
 * ITU-R BT.2408 before PQ encoding.
 *
 * Domain of the inverse: the PQ EOTF has a value only below a signal limit.
 * A JzAzBz value whose L'M'S' signals reach it, such as az or bz far
 * outside their range, has no color: the conversion to the parent gives
 * NaN in every channel. JzCzHz, built on JzAzBz, shares this domain.
 *
 * No channel is bounded: the definition bounds none.
 *
 * Nominal ranges of the unbounded channels come from the extent of the sRGB
 * cube in JzAzBz (8 bits per channel): opponent channels symmetric at their
 * largest magnitude, other channels from 0 to their maximum, rounded outward
 * to 4 decimals.
 */
public final class JzAzBz extends LmsOpponentSpace implements LabLike {
    // Extent of the 8-bit sRGB cube: Jz 0 to 0.222065, az -0.109043 to 0.129672, bz -0.185854 to 0.134787
    private static final double JZ_MAX = 0.2221;
    private static final double AZ_MAX = 0.1297;
    private static final double BZ_MAX = 0.1859;

    // Extent of the 8-bit sRGB cube: chroma 0 to 0.190290, magnitude 0 to 0.250837
    private static final double CHROMA_EXTENT = 0.1903;
    private static final double MAGNITUDE_EXTENT = 0.2509;

    // Jz adjustment constants, Eq. (12)
    private static final double D = -0.56;
    private static final double D0 = 1.6295499532821566e-11;

    // SDR reference white luminance (BT.2408)
    private static final double SDR_WHITE = 203.0;

    // PQ-encoded L'M'S' -> IzAzBz, Eq. (11): Iz = (L' + M') / 2
    private static final double[][] LMS_P_TO_IZAZBZ = Safdar2017PqLms.opponentMatrix(new double[] {0.5, 0.5, 0.0});

    // IzAzBz -> PQ-encoded L'M'S', derived
    private static final double[][] IZAZBZ_TO_LMS_P = ColorMath.invert(LMS_P_TO_IZAZBZ);

    public static final JzAzBz INSTANCE = new JzAzBz();

    private JzAzBz() {
        super("Jzazbz", XyzD65.INSTANCE, ChannelLayout.of(
            Channel.of("Jz", 0.0, JZ_MAX).withRole(ChannelRole.LIGHTNESS).withNominalRange(),
            Channel.of("az", -AZ_MAX, AZ_MAX).withShortName("A").withNominalRange(),
            Channel.of("bz", -BZ_MAX, BZ_MAX).withShortName("B").withNominalRange()),
            LMS_P_TO_IZAZBZ, IZAZBZ_TO_LMS_P);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    double[] lmsOf(double[] parentRaw) {
        // Library XYZ [0, 1] to absolute cd/m^2 (BT.2408), then cone responses
        return Safdar2017PqLms.lmsOf(new double[] {parentRaw[0] * SDR_WHITE, parentRaw[1] * SDR_WHITE, parentRaw[2] * SDR_WHITE});
    }

    @Override
    double[] parentOf(double[] lms) {
        double[] xyz = Safdar2017PqLms.xyzOf(lms);

        // Remove SDR scaling
        return new double[] {xyz[0] / SDR_WHITE, xyz[1] / SDR_WHITE, xyz[2] / SDR_WHITE};
    }

    @Override
    double[] compress(double[] lms) {
        return Safdar2017PqLms.encode(lms);
    }

    @Override
    double[] expand(double[] lmsP) {
        return Safdar2017PqLms.decode(lmsP);
    }

    @Override
    double[] opponentOf(double[] lmsP) {
        double[] iab = super.opponentOf(lmsP);
        // Iz → Jz: perceptual adjustment for lightness
        double Jz = ((1.0 + D) * iab[0]) / (1.0 + D * iab[0]) - D0;

        return new double[] {Jz, iab[1], iab[2]};
    }

    @Override
    double[] compressedOf(double[] raw) {
        double Jz = raw[0];
        // Jz → Iz: undo the perceptual adjustment
        double Iz = (Jz + D0) / (1.0 + D - D * (Jz + D0));

        return super.compressedOf(new double[] {Iz, raw[1], raw[2]});
    }

    // ===== COLORSPACE OVERRIDES =====

    /**
     * @return {@value #CHROMA_EXTENT}, the largest chroma of the 8-bit sRGB cube in JzAzBz
     */
    @Override
    public double chromaExtent() {
        return CHROMA_EXTENT;
    }

    /**
     * @return {@value #MAGNITUDE_EXTENT}, the largest magnitude of the 8-bit sRGB cube in JzAzBz
     */
    @Override
    public double magnitudeExtent() {
        return MAGNITUDE_EXTENT;
    }
}
