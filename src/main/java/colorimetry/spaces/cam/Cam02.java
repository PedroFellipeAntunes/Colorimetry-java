package colorimetry.spaces.cam;

import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.XyzLike;

/**
 * CIECAM02 color appearance model descriptor.
 *
 * Source: CIE 159:2004, "A Colour Appearance Model for Colour Management
 *         Systems: CIECAM02". Moroney, Fairchild, Hunt, Li, Luo, Newman.
 *
 * Stores J (lightness), C (chroma), h (hue angle). Uses fixed average-surround
 * viewing conditions with D65 adapted white, La = 64 cd/m², Yb = 20.
 *
 * Internally operates in XYZ scale [0, 100] as specified by the paper.
 * The library's XYZ D65 uses [0, 1], so fromParent/toParent scale by 100.
 *
 * Unlike CAM16 which uses M16 for both adaptation and post-adaptation,
 * CIECAM02 uses MCAT02 for chromatic adaptation and then converts to
 * Hunt-Pointer-Estévez (HPE) space for post-adaptation compression.
 */
public final class Cam02 extends CieCamSpace {
    // ===== ADAPTATION MATRICES =====

    // MCAT02 forward matrix (XYZ → sharpened RGB)
    private static final double[][] MCAT02 = {
        { 0.7328,  0.4296, -0.1624},
        {-0.7036,  1.6975,  0.0061},
        { 0.0030,  0.0136,  0.9834}
    };

    // MCAT02 inverse matrix
    private static final double[][] MCAT02_INV = {
        { 1.096124, -0.278869,  0.182745},
        { 0.454369,  0.473533,  0.072098},
        {-0.009628, -0.005698,  1.015326}
    };

    // Hunt-Pointer-Estévez (HPE) matrix for post-adaptation
    private static final double[][] MHPE = {
        { 0.38971, 0.68898, -0.07868},
        {-0.22981, 1.18340,  0.04641},
        { 0.00000, 0.00000,  1.00000}
    };

    // HPE inverse matrix
    private static final double[][] MHPE_INV = {
        { 1.910197, -1.112124,  0.201908},
        { 0.370950,  0.629054, -0.000008},
        { 0.000000,  0.000000,  1.000000}
    };

    public static final Cam02 INSTANCE = new Cam02(XyzD65.INSTANCE, ViewingConditions.DEFAULT);

    /**
     * A CAM02 under other viewing conditions, for the published worked
     * examples; the public instance uses D65 and the default conditions.
     *
     * @param parent adopted white, as an XYZ space
     * @param conditions viewing conditions
     */
    Cam02(XyzLike parent, ViewingConditions conditions) {
        super("CAM02", parent, conditions, MCAT02, Cam02::hpeOf);
    }

    /**
     * Compression domain of CIECAM02: adapted MCAT02 signals back to XYZ,
     * then to Hunt-Pointer-Estévez.
     *
     * @param rgbC adapted MCAT02 signals
     * @return HPE signals
     */
    private static double[] hpeOf(double[] rgbC) {
        double[] xyzC = ColorMath.multiply(MCAT02_INV, rgbC);

        return ColorMath.multiply(MHPE, xyzC);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        // Black
        if (raw[0] == 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        // HPE → XYZ → MCAT02 adapted
        double[] hpe = compressionSignalsOf(raw);
        double[] xyzC = ColorMath.multiply(MHPE_INV, hpe);
        double[] rgbC = ColorMath.multiply(MCAT02, xyzC);
        double[] rgb = unadapt(rgbC);

        // MCAT02 inverse → XYZ in [0, 100] scale
        return toLibraryScale(ColorMath.multiply(MCAT02_INV, rgb));
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // XYZ [0,100] → MCAT02 sharpened → adapted
        double[] rgb = ColorMath.multiply(MCAT02, toModelScale(parentRaw));
        double[] rgbC = adapt(rgb);

        return appearanceOf(compress(hpeOf(rgbC)));
    }
}
