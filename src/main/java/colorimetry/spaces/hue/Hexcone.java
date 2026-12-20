package colorimetry.spaces.hue;

import colorimetry.ColorSpace;

/**
 * Hexcone model shared by HSB, HCB and HwB: a hue, a saturation and a value
 * (the largest channel) give RGB through six 60 degree sectors.
 */
final class Hexcone {
    private Hexcone() {
    }

    /**
     * Converts hue, saturation and value to RGB.
     *
     * A NaN hue (or an infinite one, which wraps to NaN) selects no sector,
     * so every channel is NaN instead of the channels of sector 0.
     *
     * @param hue hue in degrees, wrapped to [0, 360)
     * @param saturation saturation in [0, 1]
     * @param value largest channel in [0, 1]
     * @return RGB in [0, 1]
     */
    static double[] toRgb(double hue, double saturation, double value) {
        double h = ColorSpace.wrap(hue, 360.0) / 360.0;

        if (Double.isNaN(h)) {
            return new double[] {Double.NaN, Double.NaN, Double.NaN};
        }

        // Split into 6 sectors of 60 degrees each
        int sector = (int) (h * 6.0);
        double fraction = h * 6.0 - sector;
        // low = minimum channel, rising/falling = channels transitioning across the sector
        double low = value * (1.0 - saturation);
        double falling = value * (1.0 - fraction * saturation);
        double rising = value * (1.0 - (1.0 - fraction) * saturation);

        // Each sector rotates which channel is max, rising, or low
        switch (sector % 6) {
            case 0: return new double[] {value, rising, low};
            case 1: return new double[] {falling, value, low};
            case 2: return new double[] {low, value, rising};
            case 3: return new double[] {low, falling, value};
            case 4: return new double[] {rising, low, value};
            default: return new double[] {value, low, falling};
        }
    }
}
