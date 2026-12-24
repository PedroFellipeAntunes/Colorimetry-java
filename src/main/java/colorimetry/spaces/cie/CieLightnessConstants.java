package colorimetry.spaces.cie;

/**
 * Exact CIE 015:2018 constants of the L* function, shared by CIE Lab and
 * CIE Luv. The rounded values 0.008856 and 903.3 leave the two branches
 * discontinuous; these keep them continuous.
 */
final class CieLightnessConstants {
    /** CIE epsilon (6/29)^3: boundary between the linear and cube-root parts of L*. */
    static final double EPSILON = 216.0 / 24389.0;

    /** CIE kappa (29/3)^3: slope of the linear part of L*. */
    static final double KAPPA = 24389.0 / 27.0;

    private CieLightnessConstants() {
    }
}
