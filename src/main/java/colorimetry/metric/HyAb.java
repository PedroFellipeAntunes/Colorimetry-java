package colorimetry.metric;

import colorimetry.ChannelRole;
import colorimetry.ColorSpace;
import colorimetry.spaces.cie.CieLab;

/**
 * HyAB color difference, for large differences: the city block distance
 * of lightness plus the Euclidean distance of the two opponent channels.
 *
 * Formula: |dL*| + sqrt(da*^2 + db*^2)
 *
 * Source: S. Abasi, M. Amani Tehran, M. D. Fairchild, "Distance metrics for
 *         very large color differences", Color Research and Application
 *         45(2), 208-223, 2020, as transcribed with citation by
 *         colour-science, colour/difference/delta_e.py, delta_E_HyAB (the
 *         paper itself was not checked).
 *
 * Native space: CIE Lab on its default white, D50, whose lightness channel
 * is found by its LIGHTNESS role. Symmetric: every term is an absolute or
 * squared difference.
 */
public final class HyAb extends AbstractDistanceMetric {
    public static final HyAb INSTANCE = new HyAb();

    // Lightness channel of the native space and its two other channels
    private final int lightness;
    private final int first;
    private final int second;

    private HyAb() {
        super(CieLab.INSTANCE, "HyAB", true);
        ColorSpace space = CieLab.INSTANCE;
        int found = 0;

        for (int i = 0; i < space.componentCount(); i++) {
            if (space.channelRole(i) == ChannelRole.LIGHTNESS) {
                found = i;
            }
        }

        this.lightness = found;
        this.first = found == 0 ? 1 : 0;
        this.second = 3 - found - first;
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        return Math.abs(a[lightness] - b[lightness]) + Math.hypot(a[first] - b[first], a[second] - b[second]);
    }
}
