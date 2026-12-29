package colorimetry.mapping;

import colorimetry.ColorSpace;
import colorimetry.MappingMode;
import colorimetry.Preconditions;
import colorimetry.engine.ColorConverter;
import colorimetry.math.ColorMath;
import colorimetry.spaces.perceptual.Oklch;

/**
 * Chroma reduction in OkLCh at constant lightness and hue. A color that
 * converts without mapping at any step
 * ({@link ColorConverter#convertIfInGamut(ColorSpace, ColorSpace, double[])}
 * gives a result) converts as in {@link Stepwise}, bit for bit. Any other
 * color is converted to OkLCh, and its chroma is bisected at constant
 * lightness and hue, until the interval is narrower than 1e-7. Each
 * candidate is converted to the target without mapping or snap
 * ({@link ColorConverter#convertRaw(ColorSpace, ColorSpace, double[])}) and
 * tested with {@link ColorSpace#isWithinGamut(double[], double, double)}
 * and {@link ColorConverter#GAMUT_TOLERANCE}; the result of the largest
 * chroma inside is returned. Without the snap the lightness and hue stay
 * exact: near black a snap of 1e-8 of a channel's range moved OkLCh
 * lightness by up to 9.7e-4 in ROMM RGB.
 *
 * When the gray of the color's lightness is itself outside the target's
 * gamut (an OkLCh lightness above the target's white or below its black),
 * the lightness is first moved to the nearest in-gamut gray, bisected to
 * the same precision, and the chroma reduced there.
 *
 * The mapped color keeps the OkLCh hue and lightness that was asked for, so
 * the members of a color harmony keep their hue relations; the color
 * difference to the requested color is larger than the stepwise mapping's
 * on average, since only chroma is given up. A color whose conversion to
 * OkLCh is not finite (outside a model's domain) converts as in
 * {@link Stepwise}.
 */
public final class HuePreserving implements MappingMode {
    public static final HuePreserving INSTANCE = new HuePreserving();

    // Width at which the bisections of chroma and of lightness stop, in OkLCh units
    private static final double EPSILON = 1e-7;

    // OkLCh lightness of the gray tried first as the inside end of the lightness bisection
    private static final double MID_GRAY = 0.5;

    // Lightness steps scanned for an in-gamut gray when the mid gray is outside the target's gamut
    private static final int GRAY_STEPS = 64;

    private HuePreserving() {
    }

    @Override
    public String displayName() {
        return "Hue-preserving";
    }

    @Override
    public double[] map(ColorSpace source, ColorSpace target, double[] raw) {
        Preconditions.requireNonNull(source, "source");
        Preconditions.requireNonNull(target, "target");
        Preconditions.requireLength(raw, source.componentCount(), "raw");

        if (!isFinite(raw)) {
            return ColorConverter.convert(source, target, raw);
        }

        double[] direct = withoutMapping(source, target, raw);

        if (direct != null) {
            return direct;
        }

        double[] lch = ColorConverter.convertRawUnchecked(source, Oklch.INSTANCE, raw);

        if (!isFinite(lch)) {
            return ColorConverter.convert(source, target, raw);
        }

        double lightness = lch[0];

        // A hue given outside [0, 360) (an OkLCh source out of its range) is the same angle
        double hue = ColorMath.wrap(lch[2], Oklch.INSTANCE.componentMax(2));
        double[] best = unsnapped(target, lightness, 0.0, hue);

        if (best == null) {
            lightness = nearestGray(target, lightness, hue);
            best = Double.isNaN(lightness) ? null : unsnapped(target, lightness, 0.0, hue);

            if (best == null) {
                // No gray of OkLCh is inside the target's gamut
                return ColorConverter.convert(source, target, raw);
            }
        }

        double inside = 0.0;
        double outside = lch[1];

        while (outside - inside > EPSILON) {
            double chroma = 0.5 * (inside + outside);
            double[] candidate = unsnapped(target, lightness, chroma, hue);

            if (candidate != null) {
                inside = chroma;
                best = candidate;
            } else {
                outside = chroma;
            }
        }

        return best;
    }

    /**
     * @param target target space
     * @param lightness OkLCh lightness
     * @param chroma OkLCh chroma
     * @param hue OkLCh hue
     * @return the OkLCh color converted to the target without mapping or
     *         snap, if it is finite and inside the target's gamut, otherwise
     *         null
     */
    private static double[] unsnapped(ColorSpace target, double lightness, double chroma, double hue) {
        double[] values = ColorConverter.convertRawUnchecked(Oklch.INSTANCE, target, new double[] {lightness, chroma, hue});

        return isFinite(values) && target.isWithinGamutUnchecked(values, 0.0, ColorConverter.GAMUT_TOLERANCE) ? values : null;
    }

    /**
     * The conversion of {@link ColorConverter#convertIfInGamut(ColorSpace, ColorSpace, double[])},
     * if it gives a finite result inside the target's gamut. A result that is
     * not finite (RYB has no inverse far outside its gamut) counts as
     * outside. The converter does not check the source's own values: when
     * the target is the source or descends from it, the path only goes
     * down, and the result is checked against the target's gamut (sRGB
     * 382.5, 127.5, 127.5 reaches HSI inside its bounds but outside sRGB).
     *
     * @param source origin color space
     * @param target destination color space
     * @param raw values in source's native units
     * @return the stepwise result, or null
     */
    private static double[] withoutMapping(ColorSpace source, ColorSpace target, double[] raw) {
        double[] values = ColorConverter.convertIfInGamut(source, target, raw);

        if (values == null || !isFinite(values)) {
            return null;
        }

        return !descends(target, source) || target.isWithinGamutUnchecked(values, 0.0, ColorConverter.GAMUT_TOLERANCE) ? values : null;
    }

    /**
     * @param space a color space
     * @param ancestor another color space
     * @return true if the space is the ancestor or one of its descendants
     */
    private static boolean descends(ColorSpace space, ColorSpace ancestor) {
        for (ColorSpace s = space; s != null; s = s.parentSpace()) {
            if (s == ancestor) {
                return true;
            }
        }

        return false;
    }

    /**
     * The in-gamut gray nearest to a lightness whose gray is outside the
     * target's gamut, by bisection between that lightness and a gray inside:
     * the mid gray, or else the scanned gray nearest to the lightness.
     *
     * @param target target space
     * @param lightness OkLCh lightness whose gray is outside the gamut
     * @param hue OkLCh hue, kept
     * @return the OkLCh lightness of the nearest in-gamut gray, or NaN if no
     *         scanned gray is inside the gamut
     */
    private static double nearestGray(ColorSpace target, double lightness, double hue) {
        double inside = Double.NaN;

        if (unsnapped(target, MID_GRAY, 0.0, hue) != null) {
            inside = MID_GRAY;
        } else {
            for (int k = 0; k <= GRAY_STEPS; k++) {
                double candidate = (double) k / GRAY_STEPS;

                if (unsnapped(target, candidate, 0.0, hue) != null && (Double.isNaN(inside) || Math.abs(candidate - lightness) < Math.abs(inside - lightness))) {
                    inside = candidate;
                }
            }

            if (Double.isNaN(inside)) {
                return Double.NaN;
            }
        }

        double outside = lightness;

        while (Math.abs(outside - inside) > EPSILON) {
            double mid = 0.5 * (inside + outside);

            if (unsnapped(target, mid, 0.0, hue) != null) {
                inside = mid;
            } else {
                outside = mid;
            }
        }

        return inside;
    }

    private static boolean isFinite(double[] values) {
        for (double v : values) {
            if (!Double.isFinite(v)) {
                return false;
            }
        }

        return true;
    }
}
