package colorimetry.interpolation;

import colorimetry.HueInterpolation;

/**
 * The longer arc between two hues, at least half the circle: the CSS
 * "longer" method. Equal hues travel the whole circle, increasing, and
 * hues half a circle apart keep the direction of h2 - h1.
 */
public final class Longer implements HueInterpolation {
    public static final Longer INSTANCE = new Longer();

    private Longer() {
    }

    @Override
    public String displayName() {
        return "Longer";
    }

    @Override
    public double arc(double h1, double h2, double period) {
        double d = h2 - h1;

        if (d > 0.0 && d < period / 2.0) {
            return d - period;
        }

        if (d > -period / 2.0 && d <= 0.0) {
            return d + period;
        }

        return d;
    }
}
