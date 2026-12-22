package colorimetry.spaces.hue;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.rgb.Bt709;

/**
 * HSP (Hue, Saturation, Perceived brightness) color space descriptor.
 *
 * Source: D. R. Finley, "HSP Color Model - Alternative to HSV (HSB) and HSL",
 *         http://alienryderflex.com/hsp.html
 *
 * P = sqrt(0.299 R^2 + 0.587 G^2 + 0.114 B^2), with Finley's weights, which
 * are part of the model and do not depend on the parent. The parent only
 * decides which RGB values the formula reads: BT.709 Gamma (sRGB) by default.
 */
public final class Hsp extends RgbHueModelSpace {
    public static final Hsp INSTANCE = new Hsp(Bt709.INSTANCE.gamma());

    // ===== METADATA =====

    private static final double[] DEFAULTS = {0.0, 100.0, 100.0};

    // Finley's brightness weights, fixed by the model
    private static final double WR = 0.299;
    private static final double WG = 0.587;
    private static final double WB = 0.114;

    private Hsp(RgbLike parent) {
        super("HSP", Bt709.INSTANCE.gamma(), parent, new String[] {"Hue", "Saturation", "Perceived Brightness"});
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

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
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
     * @return RGB in [0, 1]
     */
    private double[] hspToRgb(double hue, double saturation, double perceived) {
        double s = saturation / 100.0;
        double p = perceived / 100.0;

        if (p == 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        // Achromatic: all channels equal to perceived brightness
        if (s == 0.0) {
            return new double[] {p, p, p};
        }

        double h = ColorSpace.wrap(hue, 360.0) / 360.0;
        double segment = h * 6.0;
        int sector = (int) segment;
        double fraction = segment - sector;

        double red;
        double green;
        double blue;

        // Each sector rotates which channel is max/mid/min and which luma weights apply.
        // solveMaxChannel finds the max value that satisfies P² = Σ(wi * ci²).
        // mid = max*(1-s*(1-t)), min = max*(1-s) where t is the hue fraction.
        switch (sector % 6) {
            case 0: {
                double max = solveMaxChannel(p, s, fraction, WR, WG, WB);
                red = max;
                green = max * (1.0 - s * (1.0 - fraction));
                blue = max * (1.0 - s);
                break;
            }
            case 1: {
                double max = solveMaxChannel(p, s, 1.0 - fraction, WG, WR, WB);
                green = max;
                red = max * (1.0 - s * fraction);
                blue = max * (1.0 - s);
                break;
            }
            case 2: {
                double max = solveMaxChannel(p, s, fraction, WG, WB, WR);
                green = max;
                blue = max * (1.0 - s * (1.0 - fraction));
                red = max * (1.0 - s);
                break;
            }
            case 3: {
                double max = solveMaxChannel(p, s, 1.0 - fraction, WB, WG, WR);
                blue = max;
                green = max * (1.0 - s * fraction);
                red = max * (1.0 - s);
                break;
            }
            case 4: {
                double max = solveMaxChannel(p, s, fraction, WB, WR, WG);
                blue = max;
                red = max * (1.0 - s * (1.0 - fraction));
                green = max * (1.0 - s);
                break;
            }
            default: {
                double max = solveMaxChannel(p, s, 1.0 - fraction, WR, WB, WG);
                red = max;
                blue = max * (1.0 - s * fraction);
                green = max * (1.0 - s);
                break;
            }
        }

        return new double[] {
            ColorSpace.clamp(red, 0.0, 1.0),
            ColorSpace.clamp(green, 0.0, 1.0),
            ColorSpace.clamp(blue, 0.0, 1.0)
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
    private double[] rgbToHsp(double red, double green, double blue) {
        double max = Math.max(red, Math.max(green, blue));
        double min = Math.min(red, Math.min(green, blue));
        double delta = max - min;
        // Saturation identical to HSB: chroma relative to max channel
        double saturation = SaturationSingularity.relativeChroma(delta, max);

        // Perceived brightness: weighted RMS instead of simple max
        double perceived = Math.sqrt(WR * red * red + WG * green * green + WB * blue * blue);

        double hue = Hexcone.hue(red, green, blue, max, min);

        return new double[] {hue * 360.0, saturation * 100.0, perceived * 100.0};
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        // HSP → RGB [0,1] → Rgb raw [0, parentMax]
        double[] rgb = hspToRgb(raw[0], raw[1], raw[2]);

        return toParentRange(rgb);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Rgb raw [0, parentMax] → RGB [0,1] → HSP
        return rgbToHsp(unitOf(parentRaw[0]), unitOf(parentRaw[1]), unitOf(parentRaw[2]));
    }

    // ===== COLORSPACE OVERRIDES =====

}