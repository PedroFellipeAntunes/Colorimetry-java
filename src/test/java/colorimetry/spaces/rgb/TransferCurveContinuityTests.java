package colorimetry.spaces.rgb;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The BT.709 OETF with the exact constants of ITU-R BT.2020-2 (10/2015),
 * Table 4 note 4, p. 6: alpha = 1.09929682680944... and
 * beta = 0.018053968510807... solve alpha beta^0.45 - (alpha - 1) = 4.5 beta
 * and 0.45 alpha beta^-0.55 = 4.5, the conditions that the linear and power
 * segments meet in value and slope.
 */
class TransferCurveContinuityTests {
    private static final double ALPHA = 1.09929682680944;
    private static final double BETA = 0.018053968510807;
    private static final double GAMMA = 0.45;
    private static final double SLOPE = 4.5;

    // Every 10-bit code
    private static final int CODES = 1023;

    // The printed pair meets in value and slope within what its printed digits allow
    @Test
    void publishedPairMeetsInValueAndSlope() {
        assertEquals(SLOPE * BETA, ALPHA * Math.pow(BETA, GAMMA) - (ALPHA - 1.0), 1e-14, "value at beta");
        assertEquals(SLOPE, GAMMA * ALPHA * Math.pow(BETA, GAMMA - 1.0), 1e-13, "slope at beta");
    }

    // The curve's two branches give the same value at beta
    @Test
    void bt709OetfIsContinuousAtBeta() {
        TransferCurve curve = TransferCurve.BT709_OETF;

        assertEquals(SLOPE * BETA, curve.encode(BETA), 1e-14, "power branch at beta");
        assertEquals(SLOPE * Math.nextDown(BETA), curve.encode(Math.nextDown(BETA)), 0.0, "linear branch below beta");
    }

    @Test
    void bt709OetfRoundTripsEveryTenBitCode() {
        TransferCurve curve = TransferCurve.BT709_OETF;

        for (int code = 0; code <= CODES; code++) {
            double encoded = code / (double) CODES;

            assertEquals(encoded, curve.encode(curve.decode(encoded)), 1e-15, "code " + code);
        }
    }
}
