package colorimetry.interpolation;

import colorimetry.HueInterpolation;

/**
 * The arc on which the hue only decreases: the CSS "decreasing" method.
 * Equal hues give an arc of 0.
 */
public final class Decreasing implements HueInterpolation {
    public static final Decreasing INSTANCE = new Decreasing();

    private Decreasing() {
    }

    @Override
    public String displayName() {
        return "Decreasing";
    }

    @Override
    public double arc(double h1, double h2, double period) {
        double d = h2 - h1;

        if (d > 0.0) {
            return d - period;
        }

        return d;
    }
}
