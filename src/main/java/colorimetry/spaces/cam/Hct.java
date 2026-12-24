package colorimetry.spaces.cam;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * HCT (Hue, Chroma, Tone) color space descriptor.
 *
 * Source: material-color-utilities (Apache-2.0), Google LLC, which defines
 *         HCT: hct/Hct.java lines 173-179 (hue and chroma of CAM16, tone =
 *         L* of Y), hct/Cam16.java lines 202-288 (sRGB to CAM16),
 *         hct/ViewingConditions.java lines 107-175 (default conditions),
 *         utils/ColorUtils.java lines 50, 170-203 and 246-264 (white, L*),
 *         hct/HctSolver.java lines 572-631 (inverse).
 *         CAM16: Li, Li, Wang, Xu, Luo, Cui, Melgosa, Brill and Pointer,
 *         Color Research and Application 42(6), 703-718, 2017.
 *
 * Hue and chroma are CAM16's, computed by the library's CAM16 with
 * material-color-utilities' default viewing conditions
 * (ViewingConditions.java lines 168-175): white (95.047, 100, 108.883)
 * (ColorUtils.java line 50), adapting luminance 200 / pi * Y(L* 50) / 100,
 * background L* 50 (Yb = Y(L* 50), n = Yb / 100), surround 2 (F = 0.8 +
 * 2 / 10 = 1, c = 0.69, Nc = F), illuminant not discounted. Tone is CIE L*
 * of Y.
 *
 * Deviations from Li et al. (2017) as the library implements CAM16, followed
 * here:
 * - HCT is defined on sRGB: linear sRGB in [0, 1] goes to XYZ through
 *   material-color-utilities' own matrix (Cam16.java lines 210-212), whose
 *   white is (95.047, 100, 108.883) and not the library's D65 white. The
 *   parent stays CIE XYZ D65: its values are taken to linear sRGB by the
 *   library's BT.709 Linear (raw [0, 255] divided by 255), then through that
 *   matrix. A BT.709 Linear parent would put HCT's midpoint, chroma 60,
 *   outside its parent's gamut, which gamut mapping uses as its anchor.
 * - The adopted white is that white, not the parent's.
 * Differences that are only rounding and are not followed: FL is written
 * k^4 La + 0.1 (1 - k^4)^2 (5 La)^(1/3) (ViewingConditions.java line 140)
 * and Nbb 0.725 / n^0.2 (line 143); the compressed responses omit the +0.1
 * that A then removes with -0.305 (Cam16.java lines 234-254); the inverse
 * CAM16 matrix is listed (Cam16.java lines 48-52), here derived; L* takes
 * Math.pow(t, 1 / 3) (ColorUtils.java line 250), here the cube root.
 *
 * Inverse: material-color-utilities' solver (HctSolver.java lines 572-631)
 * finds J for the hue, chroma and the Y of the tone by Newton steps
 * j - (fn(j) - y) j / (2 fn(j)) from j = 11 sqrt(y), with Y on [0, 100];
 * it stops after 5 steps or within 0.002 of Y, then rounds to 8-bit sRGB and,
 * when the color is outside sRGB, returns the sRGB color of most chroma
 * (lines 643-656). Here the same steps run until Y is matched to the last
 * bit, without rounding to 8 bits or limiting to sRGB, so every HCT value
 * has its own color and out-of-gamut colors round-trip. Far outside any
 * gamut, where the steps do not reach Y within 1e-12 of it, J is bisected
 * in [0, 100] instead, in the place of the solver's own fallback to the
 * sRGB limit (bisectToLimit, lines 519-556).
 *
 * The nominal range of chroma comes from the extent of the sRGB cube in HCT
 * (8 bits per channel): 0 to its maximum, rounded outward to 4 decimals.
 */
public final class Hct extends AbstractColorSpace {
    // Extent of the 8-bit sRGB cube: chroma 0 to 113.357887
    private static final double C_MAX = 113.3579;

    // Linear sRGB [0, 1] -> XYZ, Y = 1 at white (Cam16.java lines 210-212)
    private static final double[][] LINEAR_SRGB_TO_XYZ = {
        {0.41233895, 0.35762064, 0.18051042},
        {0.2126, 0.7152, 0.0722},
        {0.01932141, 0.11916382, 0.95034478}
    };

    // XYZ -> linear sRGB [0, 1], derived
    private static final double[][] XYZ_TO_LINEAR_SRGB = ColorMath.invert(LINEAR_SRGB_TO_XYZ);

    // Adopted white (ColorUtils.java line 50), Y = 1
    private static final double[] WHITE = {0.95047, 1.0, 1.08883};

    // Background L* 50 and its Y on [0, 100] (ViewingConditions.java lines 36, 141)
    private static final double BACKGROUND_Y = CieLab.relativeYOf(50.0) * 100.0;

    // Default conditions (ViewingConditions.java lines 168-175): La = 200 / pi * Y(L* 50) / 100, surround 2 -> F 1, c 0.69, Nc 1
    static final ViewingConditions CONDITIONS = new ViewingConditions(200.0 / Math.PI * BACKGROUND_Y / 100.0, BACKGROUND_Y, 100.0, 1.0, 0.69, 1.0);

    private static final Cam16 CAM16 = new Cam16(XyzD65.INSTANCE, WHITE, CONDITIONS);

    // Raw maximum of BT.709 Linear
    private static final double LINEAR_MAX = Bt709.INSTANCE.componentMax(0);

    // Newton steps of the inverse; each step gains about one digit
    private static final int MAX_STEPS = 100;

    // Relative Y error above which the Newton result is replaced by bisection
    private static final double Y_TOLERANCE = 1e-12;

    // Bisection of J in [0, 100] when Newton fails, halving to below one ulp of 100
    private static final int BISECTION_STEPS = 60;

    public static final Hct INSTANCE = new Hct();

    private Hct() {
        // Hue [0, 360) and tone [0, 100] bounded; chroma [0, C_MAX] not
        super("HCT", XyzD65.INSTANCE, ChannelLayout.of(false,
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE).withBound(),
            Channel.of("Chroma", 0.0, C_MAX).withRole(ChannelRole.RADIAL).withNominalRange(),
            Channel.of("Tone", 0.0, 100.0).withRole(ChannelRole.LIGHTNESS).withBound()));
    }

    // ===== MATH =====

    /**
     * XYZ of a hue, chroma and Y: Newton steps on CAM16 J as in
     * HctSolver.findResultByJ, until Y is matched.
     *
     * @param hue CAM16 hue in degrees
     * @param chroma CAM16 chroma
     * @param y target Y, Y = 1 at white
     * @return XYZ, Y = 1 at white
     */
    private static double[] xyzOf(double hue, double chroma, double y) {
        double j = Math.sqrt(y * 100.0) * 11.0;
        double[] xyz = CAM16.toParent(new double[] {j, chroma, hue});

        for (int step = 0; step < MAX_STEPS && xyz[1] != y; step++) {
            // fn'(j) approximated by 2 fn(j) / j
            double next = j - (xyz[1] - y) * j / (2.0 * xyz[1]);
            if (!(next > 0.0) || next == j) {
                break;
            }
            j = next;
            xyz = CAM16.toParent(new double[] {j, chroma, hue});
        }

        if (Math.abs(xyz[1] - y) <= Y_TOLERANCE * y) {
            return xyz;
        }

        // Newton did not reach Y (far outside any gamut): bisect J, Y taken as rising with J
        double jLow = 0.0;
        double jHigh = 100.0;
        double[] best = xyz;
        for (int step = 0; step < BISECTION_STEPS; step++) {
            double jMid = (jLow + jHigh) / 2.0;
            double[] mid = CAM16.toParent(new double[] {jMid, chroma, hue});
            if (Math.abs(mid[1] - y) < Math.abs(best[1] - y)) {
                best = mid;
            }
            if (mid[1] < y) {
                jLow = jMid;
            } else {
                jHigh = jMid;
            }
        }

        return best;
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        double hue = raw[0];
        double chroma = raw[1];
        double y = CieLab.relativeYOf(raw[2]);

        // A target luminance that is NaN or infinite has no J
        if (!Double.isFinite(y)) {
            return new double[] {y, y, y};
        }

        if (y <= 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        double[] rgb = ColorMath.multiply(XYZ_TO_LINEAR_SRGB, xyzOf(hue, chroma, y));

        return Bt709.INSTANCE.toParent(new double[] {rgb[0] * LINEAR_MAX, rgb[1] * LINEAR_MAX, rgb[2] * LINEAR_MAX});
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        double[] linear = Bt709.INSTANCE.fromParent(parentRaw);
        double[] rgb = {linear[0] / LINEAR_MAX, linear[1] / LINEAR_MAX, linear[2] / LINEAR_MAX};
        double[] xyz = ColorMath.multiply(LINEAR_SRGB_TO_XYZ, rgb);

        double[] jch = CAM16.fromParent(xyz);

        return new double[] {jch[2], jch[1], CieLab.lightnessOf(xyz[1])};
    }

    // ===== COLORSPACE OVERRIDES =====

}
