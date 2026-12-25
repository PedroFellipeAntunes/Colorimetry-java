package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.RgbLike;

/**
 * HSP (Hue, Saturation, Perceived brightness) color space descriptor.
 *
 * Source: D. R. Finley, "HSP Color Model - Alternative to HSV (HSB) and HSL",
 *         http://alienryderflex.com/hsp.html
 *
 * P = sqrt(0.299 R^2 + 0.587 G^2 + 0.114 B^2), with Finley's weights: the
 * first formula of the page and the constants Pr, Pg, Pb of its C code
 * (saved copy: references/finley-hsp.html). They are the model's
 * definition, not the luma weights of the parent, so they do not depend
 * on the parent and do not follow {@link RgbLike#lumaCoefficients()}.
 * The page notes the author first used 0.241, 0.691 and 0.068 and adopted
 * 0.299, 0.587 and 0.114 as more accurate. The parent only decides which
 * RGB values the formula reads: sRGB by default.
 *
 * Saturation is 0 on the achromatic axis: Finley's code sets S = 0 when
 * R = G = B, and otherwise gives HSB's saturation.
 *
 * Checked against the page's C code, RGBtoHSP and HSPtoRGB: the same
 * weights, hue, saturation and brightness, and the same inverse. Values
 * outside the ranges are handled differently by design. Finley's
 * HSPtoRGB uses the S = 1 formulas for any S of at least 1 and neither
 * clamps nor wraps; here a saturation above 100 is not limited, and the
 * converter's gamut mapping brings the result into the parent's gamut.
 * The hue is wrapped into [0, 360).
 */
public final class Hsp extends RgbHueModel {
    public static final Hsp INSTANCE = new Hsp(Bt709.INSTANCE.gamma());

    // Finley's brightness weights, fixed by the model
    private static final double WR = 0.299;
    private static final double WG = 0.587;
    private static final double WB = 0.114;

    // The same weights indexed by RGB channel
    private static final double[] WEIGHTS = {WR, WG, WB};

    private Hsp(RgbLike parent) {
        super("HSP", parent, Bt709.INSTANCE.gamma(), new String[] {"Hue", "Saturation", "Perceived Brightness"}, ChannelRole.SATURATION, ChannelRole.VALUE);
    }

    /**
     * Creates an instance whose parent is the given RGB space. The model is
     * defined on display (gamma-encoded) values, so pass the gamma variant,
     * e.g. {@code Bt2020.INSTANCE.gamma()}.
     *
     * @param parent the RGB space this HSP derives from
     * @return a new HSP descriptor parented to the given RGB
     * @throws IllegalArgumentException if parent is null
     */
    public static Hsp of(RgbLike parent) {
        return new Hsp(parent);
    }

    // ===== MATH =====

    /**
     * Solves for the maximum channel value given perceived brightness, saturation,
     * hue fraction, and per-channel luma weights.
     *
     * P^2 = wMax*max^2 + wMid*(max*(1-s*(1-t)))^2 + wMin*(max*(1-s))^2
     * max = P / sqrt(wMax + wMid*(1-s*(1-t))^2 + wMin*(1-s)^2)
     *
     * @param perceived perceived brightness in [0, 1]
     * @param saturation saturation in [0, 1]
     * @param hueFraction position within the current 60° sector [0, 1]
     * @param weightMax luma weight of the dominant channel
     * @param weightMid luma weight of the transitioning channel
     * @param weightMin luma weight of the minimum channel
     * @return maximum channel value
     */
    private double solveMaxChannel(double perceived, double saturation, double hueFraction, double weightMax, double weightMid, double weightMin) {
        double mid = 1.0 - saturation * (1.0 - hueFraction);
        double min = 1.0 - saturation;
        double denominator = weightMax + weightMid * mid * mid + weightMin * min * min;

        if (denominator <= 0.0) {
            return 0.0;
        }

        return perceived / Math.sqrt(denominator);
    }

    /**
     * Converts HSP to RGB [0,1].
     * Each 60° sector solves for the max channel that satisfies the perceived
     * brightness equation, then derives mid and min channels from saturation.
     *
     * @param hue hue in degrees [0, 360)
     * @param saturation saturation percentage [0, 100]
     * @param perceived perceived brightness percentage [0, 100]
     * @return unit RGB, outside [0, 1] for an input outside the gamut
     */
    @Override
    double[] toUnitRgb(double hue, double saturation, double perceived) {
        double s = saturation / 100.0;
        double p = perceived / 100.0;

        if (p == 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        // Achromatic: all channels equal to perceived brightness
        if (s == 0.0) {
            return new double[] {p, p, p};
        }

        double h = ColorMath.wrap(hue, 360.0) / 360.0;
        double segment = h * 6.0;
        int sector = (int) segment;
        double fraction = segment - sector;

        // Each sector rotates which channel is max/mid/min and which luma weights apply.
        // solveMaxChannel finds the max value that satisfies P² = Σ(wi * ci²).
        // mid = max*(1-s*(1-t)), min = max*(1-s) where t is the hue fraction.
        double[] weights = Hexcone.readInSector(sector, WEIGHTS);
        double max;
        double mid;

        if (sector % 2 == 0) {
            max = solveMaxChannel(p, s, fraction, weights[0], weights[1], weights[2]);
            mid = max * (1.0 - s * (1.0 - fraction));
        } else {
            max = solveMaxChannel(p, s, 1.0 - fraction, weights[0], weights[1], weights[2]);
            mid = max * (1.0 - s * fraction);
        }

        double[] rgb = Hexcone.placeInSector(sector, max, mid, max * (1.0 - s));

        return new double[] {
            rgb[0],
            rgb[1],
            rgb[2]
        };
    }

    /**
     * Converts RGB [0,1] to HSP.
     * Hue and saturation are computed identically to HSB.
     * Perceived brightness uses the weighted root-mean-square: P = sqrt(Σ wi*ci²).
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return HSP as [hue 0-360, saturation 0-100, perceived 0-100]
     */
    @Override
    double[] fromUnitRgb(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));
        double delta = max - min;
        // Saturation identical to HSB: chroma relative to max channel
        double saturation = relativeChroma(delta, max);

        // Perceived brightness: weighted RMS instead of simple max
        double perceived = Math.sqrt(WR * red * red + WG * green * green + WB * blue * blue);

        double hue = Hexcone.hue(red, green, blue, max, min);

        return new double[] {hue * 360.0, saturation * 100.0, perceived * 100.0};
    }

    /**
     * Chroma over the largest channel, HSB's saturation. The largest channel
     * is not a channel of HSP, so the achromatic rule of the base, which
     * reads HSP's perceived brightness, does not cover a largest channel at
     * or below 0: there the ratio is 0/0 or negative and the result is 0
     * where the largest channel is at most {@link #LIGHTNESS_EPSILON}. A NaN
     * chroma or largest channel reaches the result.
     *
     * @param chroma largest minus smallest channel
     * @param max largest channel, in [0, 1] inside the gamut
     * @return chroma / max, or 0 where max is at most LIGHTNESS_EPSILON
     */
    private static double relativeChroma(double chroma, double max) {
        if (max <= LIGHTNESS_EPSILON) {
            return 0.0;
        }

        return chroma / max;
    }
}
