package colorimetry.spaces.cam;

import colorimetry.ColorSpace;
import colorimetry.math.ColorMath;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.ChannelLayout;
import colorimetry.types.XyzLike;

import java.util.function.UnaryOperator;

/**
 * Math shared by CIECAM02 and CAM16: the fixed average-surround viewing
 * conditions (La = 64 cd/m², Yb = 20), the von Kries adaptation to the
 * adopted white of the parent, the post-adaptation compression and the
 * appearance correlates J, C and h.
 *
 * The models differ only in the matrices around the adaptation: a subclass
 * gives its chromatic adaptation matrix and the step from adapted cone
 * signals to the domain where the compression is applied (none for CAM16,
 * through XYZ to Hunt-Pointer-Estévez for CIECAM02). Its toParent and
 * fromParent apply its own matrices and call the helpers here.
 *
 * Internally works in XYZ scale [0, 100], as both papers specify; the
 * library's XYZ uses [0, 1].
 */
abstract class CieCamSpace extends AbstractColorSpace {
    // Lightness [0, 100] and hue [0, 360) bounded; chroma [0, 120] not
    private static final ChannelLayout LAYOUT = ChannelLayout.of(new String[] {"Lightness", "Chroma", "Hue"}, new double[] {0.0, 0.0, 0.0}, new double[] {100.0, 120.0, 360.0})
        .withBoundedChannels(0, 2)
        .withHue(2, 1);

    // Surround: average
    private static final double C_SUR = 0.69;
    private static final double NC = 1.0;
    private static final double F_SUR = 1.0;

    // Luminance adaptation, all in [0, 100] scale
    private static final double LA = 64.0;
    private static final double YB = 20.0;
    private static final double YW = 100.0;

    // Viewing condition constants, the same for both models
    private static final double FL;
    private static final double N;
    private static final double NBB;
    private static final double NCB;
    private static final double Z;
    private static final double D;

    static {
        double k = 1.0 / (5.0 * LA + 1.0);
        double k4 = k * k * k * k;
        FL = 0.2 * k4 * (5.0 * LA) + 0.1 * (1.0 - k4) * (1.0 - k4) * Math.cbrt(5.0 * LA);
        N = YB / YW;
        NBB = 0.725 * Math.pow(1.0 / N, 0.2);
        NCB = NBB;
        Z = 1.48 + Math.sqrt(N);

        // Degree of adaptation
        double dRaw = F_SUR * (1.0 - (1.0 / 3.6) * Math.exp(-(LA + 42.0) / 92.0));
        D = Math.max(0.0, Math.min(1.0, dRaw));
    }

    // Von Kries factors and white achromatic response, from the parent's white
    private final double[] dRgb;
    private final double aW;

    /**
     * Builds the metadata and the adaptation to the parent's white.
     *
     * @param displayName name of the space
     * @param parent adapted XYZ space whose white is the adopted white
     * @param adaptation chromatic adaptation matrix, XYZ [0, 100] to cone signals
     * @param compressionDomainOf maps adapted cone signals to the signals
     *        the compression is applied to
     * @throws IllegalArgumentException if an argument is null
     */
    CieCamSpace(String displayName, XyzLike parent, double[][] adaptation, UnaryOperator<double[]> compressionDomainOf) {
        super(displayName, parent, LAYOUT);

        if (adaptation == null || compressionDomainOf == null) {
            throw new IllegalArgumentException("Adaptation and compression domain must not be null");
        }

        // White point in [0, 100] scale
        double[] white = parent.referenceWhite();
        double[] rgbW = ColorMath.multiply(adaptation, new double[] {white[0] * YW, white[1] * YW, white[2] * YW});
        this.dRgb = new double[] {
            D * YW / rgbW[0] + 1.0 - D,
            D * YW / rgbW[1] + 1.0 - D,
            D * YW / rgbW[2] + 1.0 - D
        };

        // White point achromatic response
        double[] rgbCw = new double[] {
            rgbW[0] * dRgb[0],
            rgbW[1] * dRgb[1],
            rgbW[2] * dRgb[2]
        };

        this.aW = achromaticResponse(compress(compressionDomainOf.apply(rgbCw)));
    }

    // ===== MATH =====

    /**
     * Nonlinear post-adaptation compression. Applies a sigmoidal response
     * curve to an adapted cone signal in [0, 100] scale.
     *
     * @param x adapted cone signal (may be negative for out-of-gamut)
     * @return compressed response
     */
    private static double adaptResponse(double x) {
        double abs = Math.abs(x);
        double p = Math.pow(FL * abs / 100.0, 0.42);

        return Math.signum(x) * 400.0 * p / (p + 27.13) + 0.1;
    }

    /**
     * Inverse of the post-adaptation compression.
     *
     * @param x compressed response value
     * @return adapted cone signal in [0, 100] scale
     */
    private static double invertResponse(double x) {
        double t = x - 0.1;
        double abs = ColorSpace.clamp(Math.abs(t), 0.0, 399.999);

        return Math.signum(t) * 100.0 / FL * Math.pow(27.13 * abs / (400.0 - abs), 1.0 / 0.42);
    }

    /**
     * Achromatic response A of compressed responses.
     *
     * @param rgbA compressed responses
     * @return achromatic response
     */
    private static double achromaticResponse(double[] rgbA) {
        return (2.0 * rgbA[0] + rgbA[1] + rgbA[2] / 20.0 - 0.305) * NBB;
    }

    /**
     * Chroma scale (1.64 - 0.29^n)^0.73 of the viewing conditions.
     *
     * @return chroma scale
     */
    private static double chromaScale() {
        return Math.pow(1.64 - Math.pow(0.29, N), 0.73);
    }

    /**
     * Eccentricity factor e_t of a hue angle.
     *
     * @param hRad hue angle in radians
     * @return eccentricity factor
     */
    private static double eccentricity(double hRad) {
        return 0.25 * (Math.cos(hRad + 2.0) + 3.8);
    }

    /**
     * Applies the post-adaptation compression to each signal.
     *
     * @param signals signals in the compression domain, [0, 100] scale
     * @return compressed responses
     */
    static double[] compress(double[] signals) {
        return new double[] {
            adaptResponse(signals[0]),
            adaptResponse(signals[1]),
            adaptResponse(signals[2])
        };
    }

    /**
     * Scales XYZ from the library's [0, 1] to the models' [0, 100].
     *
     * @param parentRaw XYZ in [0, 1] scale
     * @return XYZ in [0, 100] scale
     */
    static double[] toModelScale(double[] parentRaw) {
        return new double[] {
            parentRaw[0] * 100.0,
            parentRaw[1] * 100.0,
            parentRaw[2] * 100.0
        };
    }

    /**
     * Scales XYZ from the models' [0, 100] to the library's [0, 1].
     *
     * @param xyz100 XYZ in [0, 100] scale
     * @return XYZ in [0, 1] scale
     */
    static double[] toLibraryScale(double[] xyz100) {
        return new double[] {xyz100[0] / 100.0, xyz100[1] / 100.0, xyz100[2] / 100.0};
    }

    /**
     * Von Kries adaptation to the adopted white.
     *
     * @param rgb cone signals
     * @return adapted cone signals
     */
    final double[] adapt(double[] rgb) {
        return new double[] {
            rgb[0] * dRgb[0],
            rgb[1] * dRgb[1],
            rgb[2] * dRgb[2]
        };
    }

    /**
     * Undoes the von Kries adaptation.
     *
     * @param rgbC adapted cone signals
     * @return cone signals
     */
    final double[] unadapt(double[] rgbC) {
        return new double[] {
            rgbC[0] / dRgb[0],
            rgbC[1] / dRgb[1],
            rgbC[2] / dRgb[2]
        };
    }

    /**
     * Appearance correlates of compressed responses.
     *
     * @param rgbA compressed responses
     * @return {J, C, h}: lightness, chroma, hue in degrees
     */
    final double[] appearanceOf(double[] rgbA) {
        // Opponent signals
        double a = rgbA[0] - 12.0 * rgbA[1] / 11.0 + rgbA[2] / 11.0;
        double b = (rgbA[0] + rgbA[1] - 2.0 * rgbA[2]) / 9.0;

        // Hue angle
        double hRad = Math.atan2(b, a);
        double hDeg = ColorMath.hueDegreesOfRadians(hRad);

        // Eccentricity factor
        double et = eccentricity(hRad);

        // Lightness
        double A = achromaticResponse(rgbA);
        double J = 100.0 * Math.pow(A / aW, C_SUR * Z);

        // Chroma
        double t = 50000.0 / 13.0 * NC * NCB * et * ColorMath.chroma(a, b) / (rgbA[0] + rgbA[1] + 21.0 * rgbA[2] / 20.0);
        double n073 = chromaScale();
        double chroma = Math.pow(t, 0.9) * Math.sqrt(J / 100.0) * n073;

        return new double[] {J, chroma, hDeg};
    }

    /**
     * Signals in the compression domain that give the appearance correlates;
     * the inverse of compress followed by appearanceOf. J must not be 0.
     *
     * @param raw {J, C, h}: lightness, chroma, hue in degrees
     * @return signals in the compression domain, [0, 100] scale
     */
    final double[] compressionSignalsOf(double[] raw) {
        // Split in two so each part is small enough to be inlined and the returned array does not escape
        return decompress(compressedResponsesOf(raw));
    }

    /**
     * Compressed responses that give the appearance correlates.
     *
     * @param raw {J, C, h}: lightness, chroma, hue in degrees
     * @return compressed responses
     */
    private double[] compressedResponsesOf(double[] raw) {
        double J = raw[0];
        double chroma = raw[1];
        double hDeg = ColorSpace.wrap(raw[2], 360.0);
        double hRad = Math.toRadians(hDeg);

        // J → achromatic response A
        double A = aW * Math.pow(J / 100.0, 1.0 / (C_SUR * Z));
        double p2 = A / NBB + 0.305;

        // t from chroma and J
        double n073 = chromaScale();
        double sqrtJ = Math.sqrt(J / 100.0);
        double t = (chroma == 0.0 || sqrtJ == 0.0) ? 0.0 : Math.pow(chroma / (sqrtJ * n073), 1.0 / 0.9);

        double cosH = Math.cos(hRad);
        double sinH = Math.sin(hRad);
        double a;
        double b;

        if (t == 0.0) {
            a = 0.0;
            b = 0.0;
        } else {
            double et = eccentricity(hRad);
            double p1 = 50000.0 / 13.0 * NC * NCB * et;

            double denom = 1403.0 * p1 + t * (671.0 * cosH + 6588.0 * sinH);
            double r = 1403.0 * t * p2 / denom;
            a = r * cosH;
            b = r * sinH;
        }

        // Solve the 3x3 system for compressed responses from (a, b, p2)
        return new double[] {
            (460.0 * p2 + 451.0 * a + 288.0 * b) / 1403.0,
            (460.0 * p2 - 891.0 * a - 261.0 * b) / 1403.0,
            (460.0 * p2 - 220.0 * a - 6300.0 * b) / 1403.0
        };
    }

    /**
     * Inverts the post-adaptation compression of each response.
     *
     * @param rgbA compressed responses
     * @return signals in the compression domain, [0, 100] scale
     */
    private static double[] decompress(double[] rgbA) {
        return new double[] {
            invertResponse(rgbA[0]),
            invertResponse(rgbA[1]),
            invertResponse(rgbA[2])
        };
    }

    // ===== ACCESSORS FOR CHILD SPACES =====

    /**
     * Returns the luminance adaptation factor FL of this model's viewing
     * conditions, used by its UCS to compute colorfulness M from chroma C.
     *
     * @return FL for the fixed viewing conditions
     */
    final double luminanceAdaptationFactor() {
        return FL;
    }
}
