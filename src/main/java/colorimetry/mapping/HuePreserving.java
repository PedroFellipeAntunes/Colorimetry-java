package colorimetry.mapping;

import colorimetry.ColorSpace;
import colorimetry.MappingMode;
import colorimetry.engine.ColorConverter;
import colorimetry.math.ColorMath;
import colorimetry.spaces.perceptual.Oklch;

/**
 * Chroma reduction in OkLCh at constant lightness and hue. A color that
 * converts without mapping at any step
 * ({@link ColorConverter#convertIfInGamut(ColorSpace, ColorSpace, double[])}
 * gives a result) converts as in {@link Stepwise}, bit for bit. Any other
 * color is converted to OkLCh, and its chroma is bisected at constant
 * lightness and hue, until the interval is narrower than 1e-7; each
 * candidate is converted to the target with the same method. The largest
 * chroma that converts without mapping is then converted again without
 * the snap ({@link ColorConverter#convertRaw(ColorSpace, ColorSpace, double[])}),
 * since a snap near black moves lightness and hue; if that result is
 * outside the target's gamut, a search below that chroma, by steps of
 * 1e-7 that double until inside and then a bisection of the last step,
 * finds the largest chroma whose result without the snap is inside.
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
        if (!isFinite(raw)) {
            return ColorConverter.convert(source, target, raw);
        }

        double[] direct = withoutMapping(source, target, raw);

        if (direct != null) {
            return direct;
        }

        double[] lch = ColorConverter.convertRaw(source, Oklch.INSTANCE, raw);

        if (!isFinite(lch)) {
            return ColorConverter.convert(source, target, raw);
        }

        double lightness = lch[0];

        // A hue given outside [0, 360) (an OkLCh source out of its range) is the same angle
        double hue = ColorMath.wrap(lch[2], Oklch.INSTANCE.componentMax(2));
        double[] best = attempt(target, lightness, 0.0, hue);

        if (best == null) {
            lightness = nearestGray(target, lightness, hue);
            best = Double.isNaN(lightness) ? null : attempt(target, lightness, 0.0, hue);

            if (best == null) {
                // No gray of OkLCh is inside the target's gamut
                return ColorConverter.convert(source, target, raw);
            }
        }

        double inside = 0.0;
        double outside = lch[1];

        while (outside - inside > EPSILON) {
            double chroma = 0.5 * (inside + outside);
            double[] candidate = attempt(target, lightness, chroma, hue);

            if (candidate != null) {
                inside = chroma;
                best = candidate;
            } else {
                outside = chroma;
            }
        }

        // The snap of a conversion moves a channel near a bound by up to 1e-8 of its range, which Oklab's cube root
        // made 9.7e-4 of lightness near black in ROMM RGB: the result is the unsnapped conversion of the kept chroma
        double[] exact = unsnapped(target, lightness, inside, hue);

        if (exact != null) {
            return exact;
        }

        // Unsnapped, the kept chroma is outside: a later transfer curve amplified what the snap removed (sRGB's slope
        // of 12.92 near 0 takes a BT.709 Linear value 2.55e-6 below 0 to 3.3e-5). That happens only just below the
        // kept chroma: step back by EPSILON, doubling the step until inside, then bisect the last step
        double high = inside;
        double step = EPSILON;
        double low = Math.max(0.0, inside - step);
        double[] found = unsnapped(target, lightness, low, hue);

        while (found == null && low > 0.0) {
            high = low;
            step *= 2.0;
            low = Math.max(0.0, inside - step);
            found = unsnapped(target, lightness, low, hue);
        }

        if (found == null) {
            return best;
        }

        while (high - low > EPSILON) {
            double chroma = 0.5 * (low + high);
            double[] candidate = unsnapped(target, lightness, chroma, hue);

            if (candidate != null) {
                low = chroma;
                found = candidate;
            } else {
                high = chroma;
            }
        }

        return found;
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
        double[] values = ColorConverter.convertRaw(Oklch.INSTANCE, target, new double[] {lightness, chroma, hue});

        return isFinite(values) && target.isWithinGamut(values, 0.0, ColorConverter.GAMUT_TOLERANCE) ? values : null;
    }

    /**
     * @param target target space
     * @param lightness OkLCh lightness
     * @param chroma OkLCh chroma
     * @param hue OkLCh hue
     * @return the OkLCh color in the target, if it converts without mapping
     *         to a finite result inside the target's gamut, otherwise null
     */
    private static double[] attempt(ColorSpace target, double lightness, double chroma, double hue) {
        return withoutMapping(Oklch.INSTANCE, target, new double[] {lightness, chroma, hue});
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

        return !descends(target, source) || target.isWithinGamut(values, 0.0, ColorConverter.GAMUT_TOLERANCE) ? values : null;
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

        if (attempt(target, MID_GRAY, 0.0, hue) != null) {
            inside = MID_GRAY;
        } else {
            for (int k = 0; k <= GRAY_STEPS; k++) {
                double candidate = (double) k / GRAY_STEPS;

                if (attempt(target, candidate, 0.0, hue) != null && (Double.isNaN(inside) || Math.abs(candidate - lightness) < Math.abs(inside - lightness))) {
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

            if (attempt(target, mid, 0.0, hue) != null) {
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
