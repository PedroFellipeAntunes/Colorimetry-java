package colorimetry.spaces.hue;

import colorimetry.ColorSpace;

/**
 * Hexcone geometry shared by the hue models.
 *
 * The hue of an RGB color, used by HSB, HSL, HCB, HCL, HCY, HSP and HwB.
 * The inverse of HSB, HCB and HwB: a hue, a saturation and a value (the
 * largest channel) give RGB through six 60 degree sectors. The inverse of
 * HSL and HCL: a hue and the smallest and largest channel give RGB.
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

    /**
     * Hue of an RGB color as a fraction of a full turn, from the channel
     * that is largest. A gray (max equal to min) has hue 0.
     *
     * @param red red channel
     * @param green green channel
     * @param blue blue channel
     * @param max largest of the three channels
     * @param min smallest of the three channels
     * @return hue in [0, 1] for channels in [0, 1] (1 when a tiny negative
     *         offset rounds up); NaN if a channel is NaN
     */
    static double hue(double red, double green, double blue, double max, double min) {
        double delta = max - min;

        // Which channel is largest determines the 60 degree sector offset
        if (delta == 0.0) {
            return 0.0;
        } else if (max == red) {
            return ((green - blue) / delta + (green < blue ? 6.0 : 0.0)) / 6.0;
        } else if (max == green) {
            return ((blue - red) / delta + 2.0) / 6.0;
        } else {
            return ((red - green) / delta + 4.0) / 6.0;
        }
    }

    /**
     * Converts a hue and the smallest and largest channel to RGB, as HSL and
     * HCL do: each channel is offset by a third of the hue circle.
     *
     * @param hue hue in degrees, wrapped to [0, 360)
     * @param lower smallest channel
     * @param upper largest channel
     * @return RGB; every channel NaN for a NaN or infinite hue
     */
    static double[] rgbBetween(double hue, double lower, double upper) {
        double h = ColorSpace.wrap(hue, 360.0) / 360.0;

        return new double[] {
            interpolateChannel(lower, upper, h + 1.0 / 3.0),
            interpolateChannel(lower, upper, h),
            interpolateChannel(lower, upper, h - 1.0 / 3.0)
        };
    }

    /**
     * Value of one channel at a hue offset: rising, plateau at upper,
     * falling, floor at lower.
     *
     * @param lower smallest channel
     * @param upper largest channel
     * @param hueOffset hue of the channel as a fraction of a turn, in
     *        (-1/3, 4/3)
     * @return channel value; NaN for a NaN offset
     */
    private static double interpolateChannel(double lower, double upper, double hueOffset) {
        // Wrap hue offset into [0, 1)
        if (hueOffset < 0.0) {
            hueOffset += 1.0;
        }

        if (hueOffset > 1.0) {
            hueOffset -= 1.0;
        }

        if (hueOffset < 1.0 / 6.0) {
            return lower + (upper - lower) * 6.0 * hueOffset; // rising
        }

        if (hueOffset < 0.5) {
            return upper; // plateau
        }

        if (hueOffset < 2.0 / 3.0) {
            return lower + (upper - lower) * (2.0 / 3.0 - hueOffset) * 6.0; // falling
        }

        if (hueOffset <= 1.0) {
            return lower; // floor
        }

        // Only NaN (from a NaN or infinite hue) fails every zone test: it reaches the result
        return Double.NaN;
    }
}
