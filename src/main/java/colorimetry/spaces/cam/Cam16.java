package colorimetry.spaces.cam;

import colorimetry.math.ColorMath;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.XyzLike;

/**
 * CAM16 color appearance model descriptor.
 *
 * Source: Li, Li, Wang, Xu, Luo, Cui, Melgosa, Brill, Pointer, "Comprehensive
 *         color solutions: CAM16, CAT16, and CAM16-UCS", Color Research &amp;
 *         Application 42(6), 703-718, 2017. DOI: 10.1002/col.22131
 *
 * Stores J (lightness), C (chroma), h (hue angle). Uses fixed average-surround
 * viewing conditions with D65 adapted white, La = 64 cd/m², Yb = 20.
 *
 * Internally operates in XYZ scale [0, 100] as specified by the paper.
 * The library's XYZ D65 uses [0, 1], so fromParent/toParent scale by 100.
 */
public final class Cam16 extends CieCamSpace {
    // ===== ADAPTATION MATRICES =====

    // CAT16 forward matrix (XYZ → sharpened cone-like RGB)
    private static final double[][] M16 = {
        { 0.401288,  0.650173, -0.051461},
        {-0.250268,  1.204414,  0.045854},
        {-0.002079,  0.048952,  0.953127}
    };

    // CAT16 inverse matrix
    private static final double[][] M16_INV = {
        { 1.862068, -1.011255,  0.149187},
        { 0.387527,  0.621447, -0.008974},
        {-0.015841, -0.034123,  1.049964}
    };

    public static final Cam16 INSTANCE = new Cam16(XyzD65.INSTANCE, ViewingConditions.DEFAULT);

    /**
     * A CAM16 under other viewing conditions, for the published worked
     * examples; the public instance uses D65 and the default conditions.
     *
     * @param parent adopted white, as an XYZ space
     * @param conditions viewing conditions
     */
    Cam16(XyzLike parent, ViewingConditions conditions) {
        super("CAM16", parent, conditions, M16, rgbC -> rgbC);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        // Black
        if (raw[0] == 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        // Compression domain of CAM16 is the adapted cone signals
        double[] rgbC = compressionSignalsOf(raw);
        double[] rgb = unadapt(rgbC);

        // M16 inverse → XYZ in [0, 100] scale
        return toLibraryScale(ColorMath.multiply(M16_INV, rgb));
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // XYZ [0,100] → sharpened cone response → adapted
        double[] rgb = ColorMath.multiply(M16, toModelScale(parentRaw));
        double[] rgbC = adapt(rgb);

        return appearanceOf(compress(rgbC));
    }
}
