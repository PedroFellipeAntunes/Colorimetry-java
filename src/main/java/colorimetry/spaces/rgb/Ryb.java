package colorimetry.spaces.rgb;

import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;

/**
 * RYB (Red, Yellow, Blue) color space descriptor.
 *
 * Source: Gossett and Chen, "Paint Inspired Color Mixing and Compositing
 *         for Visualization", IEEE INFOVIS, 2004.
 *
 * Uses trilinear interpolation of 8 RGB corners to map the RYB cube to RGB,
 * as the paper's text and worked example do (its appendix code uses a
 * cubic weight instead). Corner values approximate Johannes Itten's color
 * wheel for subtractive paint mixing. Parent is the gamma-encoded BT.709
 * variant (sRGB).
 *
 * Its box lies within sRGB's box by construction: trilinear interpolation
 * gives each RGB channel as a weighted mean of the corners' values, with
 * weights in [0, 1] summing to 1 for RYB in its box, and every corner is in
 * [0, 1].
 *
 * Inverse: the paper gives none. RGB to RYB returns the solution of the
 * trilinear system nearest the RYB cube (the smallest largest distance
 * outside [0, 1] on any axis). Inside the RYB gamut (32.0% of the 8-bit
 * sRGB cube) that solution is the only one in the cube, and a Newton
 * iteration from an inverse-distance guess finds it; otherwise the system
 * is solved exactly: elimination to a polynomial of degree 6 in blue, its
 * real roots, and the nearest solution polished by Newton. Every color of the 8-bit sRGB cube has a real solution
 * (verified over all 16777216 colors, each returning to its RGB value);
 * outside the gamut it lies outside the RYB cube (red -284.7 to 377.2,
 * yellow -360.6 to 380.4, blue 0 to 506.7 on [0, 255]), and the conversion
 * engine maps it into range. The choice is not continuous there: 25494 pairs
 * of adjacent 8-bit colors differ by more than 0.05 of the range, the
 * largest jump 407 on [0, 255], between sRGB (0, 0, 255) and (0, 1, 255).
 * The Newton iteration alone, used before, was not continuous there either.
 *
 * Domain of the inverse: an RGB value outside [0, 255] can have no real
 * solution (for example (300, -255, -150)); converting it to RYB gives NaN
 * in every channel.
 */
public final class Ryb extends AbstractColorSpace {
    public static final Ryb INSTANCE = new Ryb();

    // Raw value of a full RYB channel
    private static final double MAX = 255.0;

    private Ryb() {
        super("RYB", Bt709.INSTANCE.gamma(), ChannelLayout.of(
            Channel.of("Red", 0.0, MAX).withBound().withRounding(),
            Channel.of("Yellow", 0.0, MAX).withBound().withRounding(),
            Channel.of("Blue", 0.0, MAX).withBound().withRounding()).withBoxWithinParentBounds());
    }

    // ===== GAMUT =====

    /**
     * Whether an RGB value converts inside the RYB cube, answered by the
     * Newton fast path alone: true when it finds a solution of the system
     * (residual within 1e-12) whose raw values are within the bounds with
     * the given tolerances. Inside the cube the solution is unique, so this
     * agrees with converting and checking. A value whose solution lies
     * outside the cube, or whose Newton iteration finds none, is outside
     * without running the exact solver.
     *
     * @param parentRaw RGB values in the parent's native units
     * @param absoluteTolerance margin added to every bound, in raw units
     * @param rangeTolerance margin added to every bound, as a fraction of
     *        the channel's range
     * @return true if the RGB value converts within the widened bounds
     */
    @Override
    public boolean isWithinBoundsFromParent(double[] parentRaw, double absoluteTolerance, double rangeTolerance) {
        double[] rgb = parentToUnit(parentRaw);
        double[] fast = RybCube.newtonFromGuess(rgb[0], rgb[1], rgb[2]);

        if (!(RybCube.residual(rgb, fast[0], fast[1], fast[2]) <= RybCube.ROOT_TOLERANCE)) {
            return false;
        }

        return isWithinBounds(new double[] {fast[0] * MAX, fast[1] * MAX, fast[2] * MAX}, absoluteTolerance, rangeTolerance);
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected double[] convertToParent(double[] raw) {
        return unitToParent(RybCube.rybToRgb(raw[0] / MAX, raw[1] / MAX, raw[2] / MAX));
    }

    @Override
    protected double[] convertFromParent(double[] parentRaw) {
        double[] rgb = parentToUnit(parentRaw);

        double[] ryb = RybCube.rgbToRyb(rgb[0], rgb[1], rgb[2]);

        return new double[] {ryb[0] * MAX, ryb[1] * MAX, ryb[2] * MAX};
    }
}
