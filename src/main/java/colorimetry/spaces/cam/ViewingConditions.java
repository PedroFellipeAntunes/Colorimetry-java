package colorimetry.spaces.cam;

/**
 * Viewing conditions of CIECAM02 and CAM16: adapting luminance La,
 * background luminance Yb and white luminance Yw (cd/m^2 for La, the
 * [0, 100] scale for Yb and Yw), and the surround factors F, c and Nc.
 * The values the models derive from them (FL, n, Nbb, Ncb, z, D) are
 * computed once here, with the formulas of the sources cited by Cam02 and
 * Cam16.
 */
final class ViewingConditions {
    /** La 64, Yb 20, Yw 100, average surround: the conditions of the public instances. */
    static final ViewingConditions DEFAULT = new ViewingConditions(64.0, 20.0, 100.0, 1.0, 0.69, 1.0);

    private final double yw;
    private final double c;
    private final double nc;

    private final double fl;
    private final double n;
    private final double nbb;
    private final double ncb;
    private final double z;
    private final double d;

    /**
     * @param la adapting luminance La in cd/m^2
     * @param yb background luminance Yb, [0, 100] scale
     * @param yw white luminance Yw, [0, 100] scale
     * @param f surround factor F
     * @param c surround exponent c
     * @param nc chromatic induction factor Nc
     */
    ViewingConditions(double la, double yb, double yw, double f, double c, double nc) {
        this.yw = yw;
        this.c = c;
        this.nc = nc;

        double k = 1.0 / (5.0 * la + 1.0);
        double k4 = k * k * k * k;
        this.fl = 0.2 * k4 * (5.0 * la) + 0.1 * (1.0 - k4) * (1.0 - k4) * Math.cbrt(5.0 * la);
        this.n = yb / yw;
        this.nbb = 0.725 * Math.pow(1.0 / n, 0.2);
        this.ncb = nbb;
        this.z = 1.48 + Math.sqrt(n);

        this.d = degreeOfAdaptation(f, la);
    }

    /**
     * Degree of adaptation D = F (1 - (1 / 3.6) e^(-(La + 42) / 92)), limited
     * to [0, 1].
     *
     * @param f surround factor F
     * @param la adapting luminance La in cd/m^2
     * @return degree of adaptation D
     */
    static double degreeOfAdaptation(double f, double la) {
        double dRaw = f * (1.0 - (1.0 / 3.6) * Math.exp(-(la + 42.0) / 92.0));

        return Math.max(0.0, Math.min(1.0, dRaw));
    }

    /**
     * @return white luminance Yw
     */
    double yw() {
        return yw;
    }

    /**
     * @return surround exponent c
     */
    double c() {
        return c;
    }

    /**
     * @return chromatic induction factor Nc
     */
    double nc() {
        return nc;
    }

    /**
     * @return luminance-level adaptation factor FL
     */
    double fl() {
        return fl;
    }

    /**
     * @return background induction factor n = Yb / Yw
     */
    double n() {
        return n;
    }

    /**
     * @return background brightness induction factor Nbb
     */
    double nbb() {
        return nbb;
    }

    /**
     * @return chromatic brightness induction factor Ncb
     */
    double ncb() {
        return ncb;
    }

    /**
     * @return base exponential nonlinearity z
     */
    double z() {
        return z;
    }

    /**
     * @return degree of adaptation D, clamped to [0, 1]
     */
    double d() {
        return d;
    }
}
