package colorimetry.metric;

import colorimetry.spaces.perceptual.Oklab;

/**
 * Delta E OK color difference: the Euclidean distance in Oklab.
 *
 * Formula: sqrt(dL^2 + da^2 + db^2), with L from 0 to 1
 *
 * Source: W3C, "CSS Color Module Level 4", section 20.3, "ΔEOK": Oklab
 *         needs no correction of hue linearity, hue uniformity or chroma,
 *         so the difference is its Euclidean distance. The library's Oklab
 *         has the scale the section uses, L from 0 to 1.
 *
 * Native space: Oklab. Symmetric.
 */
public final class DeltaEok extends AbstractDistanceMetric {
    public static final DeltaEok INSTANCE = new DeltaEok();

    private DeltaEok() {
        super(Oklab.INSTANCE, "ΔEOK", true);
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        return Euclidean.INSTANCE.computeUnchecked(a, b);
    }
}
