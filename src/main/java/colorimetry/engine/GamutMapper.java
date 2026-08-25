package colorimetry.engine;

import colorimetry.ColorSpace;

/**
 * Binary-search gamut mapper. Bisects in the source space, checks gamut
 * in the destination space.
 *
 * The conversion direction (toParent or fromParent) is deduced from the
 * parent-child relationship between source and destination. Works for
 * both ascent and descent with the same method.
 */
public final class GamutMapper {
    private static final int ITERATIONS = 20;

    private GamutMapper() {}

    /**
     * Maps an out-of-gamut color to the nearest in-gamut color by bisecting
     * in the source space and checking gamut in the destination space.
     *
     * @param raw values in the source space that produce out-of-gamut results
     * @param source space where bisection occurs (provides midpoint anchor)
     * @param destination space where gamut is verified
     * @return values in the destination's native units, within channel bounds
     */
    public static double[] map(double[] raw, ColorSpace source, ColorSpace destination) {
        boolean descending = destination.parentSpace() == source;
        double[] inside = source.getMidPoint();
        double[] outside = raw.clone();

        for (int i = 0; i < ITERATIONS; i++) {
            double[] mid = midpoint(inside, outside);
            double[] candidate = descending ? destination.fromParent(mid) : source.toParent(mid);

            if (ColorConverter.inGamut(destination, candidate)) {
                inside = mid;
            } else {
                outside = mid;
            }
        }

        return descending ? destination.fromParent(inside) : source.toParent(inside);
    }

    /**
     * Component-wise midpoint of two vectors.
     *
     * @param a first vector
     * @param b second vector
     * @return element-wise average
     */
    private static double[] midpoint(double[] a, double[] b) {
        double[] result = new double[a.length];

        for (int i = 0; i < a.length; i++) {
            result[i] = (a[i] + b[i]) / 2.0;
        }

        return result;
    }
}