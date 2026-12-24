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
 * viewing conditions with D65 adapted white, La = 64 cd/m², Yb = 20. The
 * adapting luminance 64 is the library's choice: no saved source fixes it,
 * and the XYZ here is relative, with no absolute luminance to derive it
 * from (ZCAM, on absolute XYZ, derives La = Lw Yb / 100 from Lw = 203).
 *
 * Internally operates in XYZ scale [0, 100] as specified by the paper.
 * The library's XYZ D65 uses [0, 1], so fromParent/toParent scale by 100.
 *
 * The nominal range of chroma comes from the extent of the sRGB cube in CAM16
 * (8 bits per channel): 0 to its maximum, rounded outward to 4 decimals.
 */
public final class Cam16 extends CieCamSpace {
    // Extent of the 8-bit sRGB cube: chroma 0 to 113.531612
    private static final double C_MAX = 113.5317;

    // ===== ADAPTATION MATRICES =====

    // CAT16 forward matrix (XYZ → sharpened cone-like RGB)
    private static final double[][] M16 = {
        { 0.401288,  0.650173, -0.051461},
        {-0.250268,  1.204414,  0.045854},
        {-0.002079,  0.048952,  0.953127}
    };

    // CAT16 inverse matrix, derived
    private static final double[][] M16_INV = ColorMath.invert(M16);

    public static final Cam16 INSTANCE = new Cam16(XyzD65.INSTANCE, ViewingConditions.DEFAULT);

    /**
     * A CAM16 under other viewing conditions, for the published worked
     * examples; the public instance uses D65 and the default conditions.
     *
     * @param parent adopted white, as an XYZ space
     * @param conditions viewing conditions
     */
    Cam16(XyzLike parent, ViewingConditions conditions) {
        super("CAM16", parent, conditions, M16, rgbC -> rgbC, C_MAX, parent == XyzD65.INSTANCE && conditions == ViewingConditions.DEFAULT);
    }

    /**
     * A CAM16 with an adopted white given as tristimulus values, for a model
     * whose definition fixes its white (HCT).
     *
     * @param parent XYZ parent
     * @param white adopted white, [0, 1] scale with Y = 1
     * @param conditions viewing conditions
     */
    Cam16(XyzLike parent, double[] white, ViewingConditions conditions) {
        super("CAM16", parent, white, conditions, M16, rgbC -> rgbC, C_MAX, false);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    double[] xyzOf(double[] raw) {
        // Compression domain of CAM16 is the adapted cone signals
        double[] rgbC = compressionSignalsOf(raw);
        double[] rgb = unadapt(rgbC);

        // M16 inverse → XYZ in [0, 100] scale
        return toLibraryScale(ColorMath.multiply(M16_INV, rgb));
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        // XYZ [0,100] → sharpened cone response → adapted
        double[] rgb = ColorMath.multiply(M16, toModelScale(parentRaw));
        double[] rgbC = adapt(rgb);

        return appearanceOf(compress(rgbC));
    }
}
