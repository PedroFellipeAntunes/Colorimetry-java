package colorimetry.metric;

import colorimetry.spaces.perceptual.ICtCp;

/**
 * Delta E ITP color difference, scaled so that 1 is a just noticeable
 * difference in the most critical state of adaptation.
 *
 * Formula: 720 sqrt(dI^2 + dT^2 + dP^2), with I = I, T = 0.5 CT and P = CP
 *
 * Source: ITU-R BT.2124-0 (01/2019), "Objective metric for the assessment
 *         of the potential visibility of colour differences in television",
 *         Annex 1, section 2, steps 4 and 5.
 *
 * Native space: ICtCp. BT.2124 starts from display-referred linear BT.2020
 * RGB in cd/m^2 (steps 1 to 3 are BT.2100's ICtCp); the library's ICtCp
 * shows the relative white, Y = 1, at 203 cd/m^2 (ITU-R BT.2408), so the
 * difference is that of the colors on such a display. Symmetric.
 */
public final class DeltaEItp extends AbstractDistanceMetric {
    public static final DeltaEItp INSTANCE = new DeltaEItp();

    private DeltaEItp() {
        super(ICtCp.INSTANCE, "ΔEITP", true);
    }

    @Override
    public double computeUnchecked(double[] a, double[] b) {
        double deltaI = a[0] - b[0];
        double deltaT = 0.5 * (a[1] - b[1]);
        double deltaP = a[2] - b[2];

        return 720.0 * Math.sqrt(deltaI * deltaI + deltaT * deltaT + deltaP * deltaP);
    }
}
