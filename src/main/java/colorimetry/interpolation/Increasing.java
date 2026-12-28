package colorimetry.interpolation;

import colorimetry.HueInterpolation;

/**
 * The arc on which the hue only increases: the CSS "increasing" method.
 * Equal hues give an arc of 0.
 */
public final class Increasing implements HueInterpolation {
    public static final Increasing INSTANCE = new Increasing();

    private Increasing() {
    }

    @Override
    public String displayName() {
        return "Increasing";
    }

    @Override
    public double arc(double h1, double h2, double period) {
        double d = h2 - h1;

        if (d < 0.0) {
            return d + period;
        }

        return d;
    }
}
