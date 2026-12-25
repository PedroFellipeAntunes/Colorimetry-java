package colorimetry.spaces.hue;

import colorimetry.ChannelRole;
import colorimetry.math.ColorMath;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.RgbLike;

/**
 * HSI (Hue, Saturation, Intensity) color space descriptor.
 *
 * After R. Gonzalez and R. Woods, "Digital Image Processing", 2nd edition,
 * Prentice Hall, 2002: on unit RGB, I = (R + G + B) / 3, S = 1 - min / I,
 * and the hue the angle of the opponent vector
 * (R - (G + B) / 2, sqrt(3) / 2 (G - B)), taken by atan2.
 *
 * Checked against the equations as reproduced, with citation of the book,
 * by B. Mac Namee, "Digital Image Processing: Color Image Processing",
 * lecture slides, 2014; the book itself was not checked. The forward
 * equations match: atan2 of the opponent vector gives the same angle as
 * the slides' arccos with H = 360 - theta when B is greater than G. The
 * inverse uses the reduced sector form in all three 120 degree sectors,
 * cos(H') / cos(60 - H') with H' the hue less 0, 120 or 240 degrees, which
 * is consistent across the sectors. The slides print the green-blue and
 * blue-red sectors with the hue not reduced, which does not agree with
 * their red-green sector.
 *
 * Saturation is 0 on the achromatic axis: S = 1 - min / I, and min = I
 * when R = G = B.
 */
public final class Hsi extends RgbHueModel {
    public static final Hsi INSTANCE = new Hsi(Bt709.INSTANCE.gamma());

    private Hsi(RgbLike parent) {
        super("HSI", parent, Bt709.INSTANCE.gamma(), new String[] {"Hue", "Saturation", "Intensity"}, ChannelRole.SATURATION, ChannelRole.VALUE);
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

    // ===== MATH =====

    // Sector boundaries for the trig-based HSI model (3 sectors of 120° each)
    private static final double TWO_PI = 2.0 * Math.PI;
    private static final double TWO_PI_THIRDS = TWO_PI / 3.0;    // 120°
    private static final double FOUR_PI_THIRDS = 4.0 * Math.PI / 3.0; // 240°
    private static final double PI_THIRDS = Math.PI / 3.0;       // 60°

    // sin 60°, weight of G - B in the second opponent axis
    private static final double SIN_PI_THIRDS = Math.sqrt(3.0) / 2.0;

    /**
     * Converts HSI to RGB [0,1] using the Gonzalez-Woods cosine formula.
     * Unlike HSB/HSL sector arithmetic, HSI uses cos(h)/cos(60°-h) ratios
     * within three 120° sectors, then derives the third channel from I = (R+G+B)/3.
     *
     * @param hue hue in degrees [0, 360)
     * @param saturation saturation percentage [0, 100]
     * @param intensity intensity percentage [0, 100]
     * @return unit RGB, outside [0, 1] for an input outside the gamut
     */
    @Override
    double[] toUnitRgb(double hue, double saturation, double intensity) {
        double s = saturation / 100.0;
        double i = intensity / 100.0;

        // Achromatic: no hue contribution
        if (s == 0.0) {
            return new double[] {i, i, i};
        }

        double hRad = ColorMath.wrap(hue, 360.0) * TWO_PI / 360.0;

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
            // Red-dominant sector (0°-120°)
            blue = i * (1.0 - s);
            red = i * (1.0 + s * Math.cos(hRad) / Math.cos(PI_THIRDS - hRad));
            green = 3.0 * i - red - blue;
        } else if (hRad < FOUR_PI_THIRDS) {
            // Green-dominant sector (120°-240°)
            hRad -= TWO_PI_THIRDS;
            red = i * (1.0 - s);
            green = i * (1.0 + s * Math.cos(hRad) / Math.cos(PI_THIRDS - hRad));
            blue = 3.0 * i - red - green;
        } else {
            // Blue-dominant sector (240°-360°)
            hRad -= FOUR_PI_THIRDS;
            green = i * (1.0 - s);
            blue = i * (1.0 + s * Math.cos(hRad) / Math.cos(PI_THIRDS - hRad));
            red = 3.0 * i - green - blue;
        }

        return new double[] {
            red,
            green,
            blue
        };
    }

    /**
     * Converts RGB [0,1] to HSI.
     * Hue is Gonzalez and Woods' angle theta = arccos(num / den), with
     * num = ((R - G) + (R - B)) / 2 and den = sqrt((R - G)^2 + (R - B)(G - B)),
     * mirrored to 360 - theta when B > G. Since den^2 = num^2 +
     * (sqrt(3) / 2 (G - B))^2, that is the angle of (num, sqrt(3) / 2 (G - B)),
     * taken here with atan2: arccos of a ratio near 1 loses half the digits.
     *
     * @param red red channel in [0, 1]
     * @param green green channel in [0, 1]
     * @param blue blue channel in [0, 1]
     * @return HSI as [hue 0-360, saturation 0-100, intensity 0-100]
     */
    @Override
    double[] fromUnitRgb(double red, double green, double blue) {
        // Intensity = arithmetic mean of the three channels
        double intensity = (red + green + blue) / 3.0;

        // Saturation = 1 - (darkest channel / intensity), 0 at black
        double min = Math.min(red, Math.min(green, blue));
        double saturation = (intensity - min) / intensity;

        // Hue: angle of the opponent vector (R - (G + B) / 2, sqrt(3) / 2 (G - B))
        double x = 0.5 * ((red - green) + (red - blue));
        double y = SIN_PI_THIRDS * (green - blue);
        double hue;

        if (x == 0.0 && y == 0.0) {
            hue = 0.0;
        } else if (Double.isInfinite(x) || Double.isInfinite(y)) {
            // An infinite channel has no angle (atan2 would give a multiple of 45 degrees)
            hue = Double.NaN;
        } else {
            hue = Math.atan2(y, x);

            // atan2 gives (-π, π]; below 0 is the mirrored half (blue > green)
            if (hue < 0.0) {
                hue += TWO_PI;
            }

            hue = hue / TWO_PI;
        }

        return new double[] {hue * 360.0, saturation * 100.0, intensity * 100.0};
    }
}
