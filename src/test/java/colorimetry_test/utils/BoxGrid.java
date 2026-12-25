package colorimetry_test.utils;

import colorimetry.ColorSpace;

import java.util.ArrayList;
import java.util.List;

/**
 * Points of a space's channel box: a regular grid over every channel's
 * range, corners and edges included.
 */
public final class BoxGrid {
    private BoxGrid() {}

    /**
     * @param space color space
     * @param perChannel points per channel, at least 2
     * @return every point of the grid, perChannel to the power of the
     *         channel count
     */
    public static List<double[]> points(ColorSpace space, int perChannel) {
        int count = space.componentCount();
        int[] index = new int[count];
        List<double[]> points = new ArrayList<>();

        while (true) {
            double[] point = new double[count];

            for (int i = 0; i < count; i++) {
                point[i] = space.componentMin(i) + (space.componentMax(i) - space.componentMin(i)) * index[i] / (perChannel - 1.0);
            }

            points.add(point);
            int channel = 0;

            while (channel < count && ++index[channel] == perChannel) {
                index[channel] = 0;
                channel++;
            }

            if (channel == count) {
                return points;
            }
        }
    }
}
