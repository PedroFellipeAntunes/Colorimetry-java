package colorimetry.spaces.hue;

import colorimetry.ColorSpace;
import colorimetry.types.RgbLike;
import colorimetry.spaces.rgb.Bt709;

/**
 * HSI (Hue, Saturation, Intensity) color space descriptor.
 *
 * Source: R. Gonzalez and R. Woods, "Digital Image Processing",
 *         Addison-Wesley, 1992.
 */
public final class Hsi extends RgbHueModelSpace {
    public static final Hsi INSTANCE = new Hsi(Bt709.INSTANCE.gamma());

    // ===== METADATA =====

    private static final double[] DEFAULTS = {0.0, 100.0, 100.0};

    private Hsi(RgbLike parent) {
        super("HSI", Bt709.INSTANCE.gamma(), parent, new String[] {"Hue", "Saturation", "Intensity"});
    }

    /**
     * Creates an instance whose parent is the given RGB space. The model is
     * defined on display (gamma-encoded) values, so pass the gamma variant,
     * e.g. {@code Bt2020.INSTANCE.gamma()}.
     *
     * @param parent the RGB space this HSI derives from
     * @return a new HSI descriptor parented to the given RGB
     * @throws IllegalArgumentException if parent is null
     */
    public static Hsi of(RgbLike parent) {
        return new Hsi(parent);
    }

    @Override
    public double componentDefault(int i) {
        return DEFAULTS[i];
    }

    // ===== MATH =====

    // Sector boundaries for the trig-based HSI model (3 sectors of 120° each)
    private static final double TWO_PI = 2.0 * Math.PI;
    private static final double TWO_PI_THIRDS = TWO_PI / 3.0;    // 120°
    private static final double FOUR_PI_THIRDS = 4.0 * Math.PI / 3.0; // 240°
    private static final double PI_THIRDS = Math.PI / 3.0;       // 60°

    /**
     * Converts HSI to RGB [0,1] using the Gonzalez-Woods cosine formula.
     * Unlike HSB/HSL sector arithmetic, HSI uses cos(h)/cos(60°-h) ratios
     * within three 120° sectors, then derives the third channel from I = (R+G+B)/3.
     *
     * @param hue hue in degrees [0, 360)
     * @param saturation saturation percentage [0, 100]
     * @param intensity intensity percentage [0, 100]
     * @return RGB in [0, 1]
     */
    private static double[] hsiToRgb(double hue, double saturation, double intensity) {
        double s = saturation / 100.0;
        double i = intensity / 100.0;

        // Achromatic: no hue contribution
        if (s == 0.0) {
            return new double[] {i, i, i};
        }

        double hRad = ColorSpace.wrap(hue, 360.0) * TWO_PI / 360.0;

        // A NaN hue selects no sector; without this it would fall into the last one
        if (Double.isNaN(hRad)) {
            return new double[] {Double.NaN, Double.NaN, Double.NaN};
        }

        double red;
        double green;
        double blue;

        // Each 120° sector computes the dominant channel via cosine ratio,
        // the minimum channel via (1-s), and the third from the intensity constraint
        if (hRad < TWO_PI_THIRDS) {
            // Red-dominant sector (0°–120°)
            blue = i * (1.0 - s);
            red = i * (1.0 + s * Math.cos(hRad) / Math.cos(PI_THIRDS - hRad));
            green = 3.0 * i - red - blue;
        } else if (hRad < FOUR_PI_THIRDS) {
            // Green-dominant sector (120°–240°)
            hRad -= TWO_PI_THIRDS;
            red = i * (1.0 - s);
            green = i * (1.0 + s * Math.cos(hRad) / Math.cos(PI_THIRDS - hRad));
            blue = 3.0 * i - red - green;
        } else {
            // Blue-dominant sector (240°–360°)
            hRad -= FOUR_PI_THIRDS;
            green = i * (1.0 - s);
            blue = i * (1.0 + s * Math.cos(hRad) / Math.cos(PI_THIRDS - hRad));
            red = 3.0 * i - green - blue;
        }

        return new double[] {
            ColorSpace.clamp(red, 0.0, 1.0),
            ColorSpace.clamp(green, 0.0, 1.0),
            ColorSpace.clamp(blue, 0.0, 1.0)
        };
    }

    /**
     * Converts RGB [0,1] to HSI.
     * Hue is derived from the angle of the (R-G, R-B) projection via arccos.
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return HSI as [hue 0-360, saturation 0-100, intensity 0-100]
     */
    private static double[] rgbToHsi(double red, double green, double blue) {
        // Intensity = arithmetic mean of the three channels
        double intensity = (red + green + blue) / 3.0;

        // Saturation = 1 - (darkest channel / intensity), 0 at black
        double min = Math.min(red, Math.min(green, blue));
        double saturation = SaturationSingularity.relativeChroma(intensity - min, intensity);

        // Hue via arccos of the projection of (R-G, R-B) onto the chroma axis
        double numerator = 0.5 * ((red - green) + (red - blue));
        double denominator = Math.sqrt((red - green) * (red - green) + (red - blue) * (green - blue));
        double hue;

        if (denominator == 0.0) {
            hue = 0.0;
        } else {
            // Clamp to [-1,1] to guard against floating-point drift in acos
            hue = Math.acos(ColorSpace.clamp(numerator / denominator, -1.0, 1.0));

            // arccos gives [0, π]; mirror to [π, 2π] when blue > green
            if (blue > green) {
                hue = TWO_PI - hue;
            }

            hue = hue / TWO_PI;
        }

        return new double[] {hue * 360.0, saturation * 100.0, intensity * 100.0};
    }

    // ===== PARENT HIERARCHY =====

    @Override
    public double[] toParent(double[] raw) {
        // HSI → RGB [0,1] → Rgb raw [0, parentMax]
        double[] rgb = hsiToRgb(raw[0], raw[1], raw[2]);

        return toParentRange(rgb);
    }

    @Override
    public double[] fromParent(double[] parentRaw) {
        // Rgb raw [0, parentMax] → RGB [0,1] → HSI
        return rgbToHsi(unitOf(parentRaw[0]), unitOf(parentRaw[1]), unitOf(parentRaw[2]));
    }

    // ===== COLORSPACE OVERRIDES =====

}