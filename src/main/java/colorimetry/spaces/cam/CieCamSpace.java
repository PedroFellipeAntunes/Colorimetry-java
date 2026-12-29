package colorimetry.spaces.cam;

import colorimetry.ChannelRole;
import colorimetry.Preconditions;
import colorimetry.math.ColorMath;
import colorimetry.types.AbstractColorSpace;
import colorimetry.types.Channel;
import colorimetry.types.ChannelLayout;
import colorimetry.types.XyzLike;

import java.util.function.UnaryOperator;

/**
 * Math shared by CIECAM02 and CAM16: the values derived from the viewing
 * conditions given at construction (the public instances use La = 64 cd/m²,
 * Yb = 20, average surround), the von Kries adaptation to the adopted white
 * of the parent, the post-adaptation compression and the
 * appearance correlates J, C and h.
 *
 * The models differ only in the matrices around the adaptation: a subclass
 * gives its chromatic adaptation matrix and the step from adapted cone
 * signals to the domain where the compression is applied (none for CAM16,
 * through XYZ to Hunt-Pointer-Estévez for CIECAM02). Its conversions
 * apply its own matrices and call the helpers here.
 *
 * Lightness J at or below 0 gives black: J = 0 is black, and below 0 the
 * achromatic response would be a power of a negative number, which has no
 * real value (the inverse of the forward rule A &lt; 0 gives J = 0).
 *
 * Internally works in XYZ scale [0, 100], as both papers specify; the
 * library's XYZ uses [0, 1].
 */
abstract class CieCamSpace extends AbstractColorSpace {
    // Viewing condition values, from the conditions given at construction
    private final double cSur;
    private final double nc;
    private final double fl;
    private final double n;
    private final double nbb;
    private final double ncb;
    private final double z;

    // Von Kries factors and white achromatic response, from the parent's white
    private final double[] dRgb;
    private final double aW;

    /**
     * Builds the metadata and the adaptation to the parent's white.
     *
     * @param displayName name of the space
     * @param parent adapted XYZ space whose white is the adopted white
     * @param conditions viewing conditions
     * @param adaptation chromatic adaptation matrix, XYZ [0, 100] to cone signals
     * @param compressionDomainOf maps adapted cone signals to the signals
     *        the compression is applied to
     * @param chromaMax nominal maximum chroma
     * @param nominal whether chromaMax is the measured sRGB extent (the
     *        public instance's conditions)
     * @throws IllegalArgumentException if an argument is null
     */
    CieCamSpace(String displayName, XyzLike parent, ViewingConditions conditions, double[][] adaptation, UnaryOperator<double[]> compressionDomainOf, double chromaMax, boolean nominal) {
        this(displayName, parent, parent == null ? null : parent.referenceWhite(), conditions, adaptation, compressionDomainOf, chromaMax, nominal);
    }

    /**
     * Builds the metadata and the adaptation to an adopted white given as
     * tristimulus values, for a model whose definition fixes its white.
     *
     * @param displayName name of the space
     * @param parent XYZ parent
     * @param white adopted white, [0, 1] scale with Y = 1
     * @param conditions viewing conditions
     * @param adaptation chromatic adaptation matrix, XYZ [0, 100] to cone signals
     * @param compressionDomainOf maps adapted cone signals to the signals
     *        the compression is applied to
     * @param chromaMax nominal maximum chroma
     * @param nominal whether chromaMax is the measured sRGB extent (the
     *        public instance's conditions)
     * @throws IllegalArgumentException if an argument is null
     */
    CieCamSpace(String displayName, XyzLike parent, double[] white, ViewingConditions conditions, double[][] adaptation, UnaryOperator<double[]> compressionDomainOf, double chromaMax, boolean nominal) {
        super(displayName, parent, layout(chromaMax, nominal));

        Preconditions.requireNonNull(white, "white");
        Preconditions.requireNonNull(conditions, "conditions");
        Preconditions.requireNonNull(adaptation, "adaptation");
        Preconditions.requireNonNull(compressionDomainOf, "compressionDomainOf");

        this.cSur = conditions.c();
        this.nc = conditions.nc();
        this.fl = conditions.fl();
        this.n = conditions.n();
        this.nbb = conditions.nbb();
        this.ncb = conditions.ncb();
        this.z = conditions.z();

        double yw = conditions.yw();
        double d = conditions.d();

        // White point in [0, 100] scale
        double[] rgbW = ColorMath.multiply(adaptation, new double[] {white[0] * yw, white[1] * yw, white[2] * yw});
        this.dRgb = vonKriesFactors(rgbW, yw, d);

        // White point achromatic response
        double[] rgbCw = new double[] {
            rgbW[0] * dRgb[0],
            rgbW[1] * dRgb[1],
            rgbW[2] * dRgb[2]
        };

        this.aW = achromaticResponse(compress(compressionDomainOf.apply(rgbCw)));
    }

    /**
     * Lightness [0, 100] and hue [0, 360) bounded; chroma [0, chromaMax] not.
     *
     * @param chromaMax nominal maximum chroma
     * @param nominal whether chromaMax is the measured sRGB extent
     * @return the channel layout
     */
    private static ChannelLayout layout(double chromaMax, boolean nominal) {
        Channel chroma = Channel.of("Chroma", 0.0, chromaMax).withRole(ChannelRole.RADIAL);

        return ChannelLayout.of(
            Channel.of("Lightness", 0.0, 100.0).withRole(ChannelRole.LIGHTNESS).withBound(),
            nominal ? chroma.withNominalRange() : chroma,
            Channel.of("Hue", 0.0, 360.0).withRole(ChannelRole.HUE).withBound());
    }

    // ===== PARENT HIERARCHY =====

    @Override
    protected final double[] convertToParent(double[] raw) {
        // J = 0 is black; J below 0 is outside the model's domain: black
        if (raw[0] <= 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        return xyzOf(raw);
    }

    /**
     * XYZ of appearance correlates with J above 0.
     *
     * @param raw {J, C, h}: lightness above 0, chroma at least 0, hue in degrees
     * @return XYZ in the library's scale
     */
    abstract double[] xyzOf(double[] raw);

    // ===== MATH =====

    /**
     * Von Kries factors D Yw / Rw + 1 - D of each cone signal of a white.
     *
     * @param rgbW cone signals of the white
     * @param yw luminance of the white, on the scale of rgbW
     * @param d degree of adaptation D
     * @return the three factors, in a new array
     */
    static double[] vonKriesFactors(double[] rgbW, double yw, double d) {
        return new double[] {
            d * yw / rgbW[0] + 1.0 - d,
            d * yw / rgbW[1] + 1.0 - d,
            d * yw / rgbW[2] + 1.0 - d
        };
    }

    /**
     * Nonlinear post-adaptation compression. Applies a sigmoidal response
     * curve to an adapted cone signal in [0, 100] scale.
     *
     * @param x adapted cone signal (may be negative for out-of-gamut)
     * @return compressed response
     */
    private double adaptResponse(double x) {
        double abs = Math.abs(x);
        double p = Math.pow(fl * abs / 100.0, 0.42);

        return Math.signum(x) * 400.0 * p / (p + 27.13) + 0.1;
    }

    /**
     * Inverse of the post-adaptation compression.
     *
     * @param x compressed response value
     * @return adapted cone signal in [0, 100] scale
     */
    private double invertResponse(double x) {
        double t = x - 0.1;
        double abs = ColorMath.clamp(Math.abs(t), 0.0, 399.999);

        return Math.signum(t) * 100.0 / fl * Math.pow(27.13 * abs / (400.0 - abs), 1.0 / 0.42);
    }

    /**
     * Achromatic response A of compressed responses.
     *
     * @param rgbA compressed responses
     * @return achromatic response
     */
    private double achromaticResponse(double[] rgbA) {
        return (2.0 * rgbA[0] + rgbA[1] + rgbA[2] / 20.0 - 0.305) * nbb;
    }

    /**
     * Chroma scale (1.64 - 0.29^n)^0.73 of the viewing conditions.
     *
     * @return chroma scale
     */
    private double chromaScale() {
        return Math.pow(1.64 - Math.pow(0.29, n), 0.73);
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
    final double[] compress(double[] signals) {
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
     * Outside the model's domain (Gao, Melgosa, Xiao, Pointer and Li,
     * "Domain and range of the CIECAM16 forward transformation", Optics
     * Express 31(14), 2023: the cone responses of real colours are not
     * negative), the achromatic response A or the base t of the chroma can
     * be negative, and their powers have no real value. Neither the model
     * nor Gao et al. nor Schlomer ("Algorithmic improvements for the
     * CIECAM02 and CAM16 color appearance models", arXiv:1802.06067v2, 2021)
     * defines a result there; this library defines one: A &lt; 0 gives
     * J = 0, C = 0 and hue 0, and t &lt; 0 gives C = 0 and hue 0. NaN
     * responses still give NaN.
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

        // Lightness; A < 0 is outside the domain: black
        double A = achromaticResponse(rgbA);
        if (A < 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }
        double J = 100.0 * Math.pow(A / aW, cSur * z);

        // Chroma
        double t = 50000.0 / 13.0 * nc * ncb * et * ColorMath.chroma(a, b) / (rgbA[0] + rgbA[1] + 21.0 * rgbA[2] / 20.0);

        // t < 0 is outside the domain: achromatic
        if (t < 0.0) {
            return new double[] {J, 0.0, 0.0};
        }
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
        double hDeg = ColorMath.wrap(raw[2], 360.0);
        double hRad = Math.toRadians(hDeg);

        // J → achromatic response A
        double A = aW * Math.pow(J / 100.0, 1.0 / (cSur * z));
        double p2 = A / nbb + 0.305;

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
            double p1 = 50000.0 / 13.0 * nc * ncb * et;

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
    private double[] decompress(double[] rgbA) {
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
        return fl;
    }
}
