package colorimetry.spaces.cie;

import colorimetry.ColorSpace;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.XyzLike;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Nominal extents of a Lab-like space of CIE 015 on a white the library
 * does not register: the extent of the 8-bit sRGB cube in the space,
 * rounded outward to 4 decimals, the library's rule for nominal ranges.
 * The extremes lie on the cube's surface, so only its 6 faces of 256 by
 * 256 colors are converted. The extents depend on how the parent adapts
 * XYZ to its white, not only on the white, so each result is cached per
 * space kind and parent instance, compared by identity and held weakly.
 */
final class SrgbCubeExtent {
    // Rounding noise ignored by the outward rounding, in units of the 4th decimal
    private static final double NOISE = 1e-8;

    // Measured entries; guarded by its own lock
    private static final List<CachedExtent> CACHE = new ArrayList<>();

    private SrgbCubeExtent() {}

    /**
     * @param kind 0 for CIE Lab, 1 for CIE Luv: part of the cache key
     * @param parent XYZ space whose white the space uses: part of the cache key, by identity
     * @param fromXyz the space's values of an XYZ triple in the parent
     * @return {largest |first opponent|, largest |second opponent|, largest
     *         chroma, largest magnitude}, each rounded outward to 4 decimals
     */
    static double[] of(int kind, XyzLike parent, UnaryOperator<double[]> fromXyz) {
        synchronized (CACHE) {
            CACHE.removeIf(CachedExtent::isCleared);

            for (CachedExtent entry : CACHE) {
                if (entry.isFor(kind, parent)) {
                    return entry.extent();
                }
            }

            CachedExtent entry = new CachedExtent(kind, parent, measure(parent, fromXyz));
            CACHE.add(entry);

            return entry.extent();
        }
    }

    /**
     * @param parent XYZ space whose white the space uses
     * @param fromXyz the space's values of an XYZ triple in the parent
     * @return the rounded extents, as {@link #of(int, XyzLike, UnaryOperator)}
     */
    private static double[] measure(XyzLike parent, UnaryOperator<double[]> fromXyz) {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        List<ColorSpace> up = new ArrayList<>();
        List<ColorSpace> down = new ArrayList<>();
        path(srgb, parent, up, down);
        double[] extent = new double[4];

        for (int r = 0; r < 256; r++) {
            for (int g = 0; g < 256; g++) {
                boolean inner = r != 0 && r != 255 && g != 0 && g != 255;

                for (int b = 0; b < 256; b = inner && b == 0 ? 255 : b + 1) {
                    double[] v = fromXyz.apply(convert(up, down, new double[] {r, g, b}));
                    double chroma = Math.sqrt(v[1] * v[1] + v[2] * v[2]);

                    extent[0] = Math.max(extent[0], Math.abs(v[1]));
                    extent[1] = Math.max(extent[1], Math.abs(v[2]));
                    extent[2] = Math.max(extent[2], chroma);
                    extent[3] = Math.max(extent[3], Math.sqrt(v[0] * v[0] + chroma * chroma));
                }
            }
        }

        for (int i = 0; i < extent.length; i++) {
            extent[i] = Math.ceil(extent[i] * 1e4 - NOISE) / 1e4;
        }

        return extent;
    }

    /**
     * The path through the hierarchy, without gamut handling: up from the
     * source to the first space the target shares, then down to the target.
     *
     * @param source source space
     * @param target target space
     * @param up filled with the spaces whose toParent applies, in order
     * @param down filled with the spaces whose fromParent applies, in order
     */
    private static void path(ColorSpace source, ColorSpace target, List<ColorSpace> up, List<ColorSpace> down) {
        List<ColorSpace> ancestors = new ArrayList<>();

        for (ColorSpace s = source; s != null; s = s.parentSpace()) {
            ancestors.add(s);
        }

        ColorSpace common = target;

        while (!ancestors.contains(common)) {
            down.add(0, common);
            common = common.parentSpace();
        }

        for (ColorSpace s = source; s != common; s = s.parentSpace()) {
            up.add(s);
        }
    }

    /**
     * @param up spaces whose toParent applies, in order
     * @param down spaces whose fromParent applies, in order
     * @param raw values in the first space of the path
     * @return values in the last space of the path
     */
    private static double[] convert(List<ColorSpace> up, List<ColorSpace> down, double[] raw) {
        double[] values = raw;

        for (ColorSpace s : up) {
            values = s.toParent(values);
        }

        for (ColorSpace s : down) {
            values = s.fromParent(values);
        }

        return values;
    }
}
