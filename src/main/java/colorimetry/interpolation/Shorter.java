package colorimetry.interpolation;

import colorimetry.HueInterpolation;

/**
 * The shorter arc between two hues, at most half the circle: the CSS
 * "shorter" method. Hues half a circle apart keep the direction of
 * h2 - h1. {@link colorimetry.value.ColorValue#lerp(colorimetry.value.ColorValue, double)}
 * uses this mode.
 */
public final class Shorter implements HueInterpolation {
    public static final Shorter INSTANCE = new Shorter();

    private Shorter() {
    }

    @Override
    public String displayName() {
        return "Shorter";
    }

    @Override
    public double arc(double h1, double h2, double period) {
        double d = h2 - h1;

        if (d > period / 2.0) {
            return d - period;
        }

        if (d < -period / 2.0) {
            return d + period;
        }

        return d;
    }
}
