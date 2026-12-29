package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD65;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * An RGB space whose primaries give a singular matrix cannot be built:
 * three primaries on one line of the chromaticity diagram throw
 * IllegalArgumentException when the conversion every RGB space uses is
 * created.
 */
class SingularPrimariesTests {
    @Test
    void primariesOnOneLineThrow() {
        double[][] collinear = {{0.2, 0.2}, {0.3, 0.3}, {0.4, 0.4}};

        assertThrows(IllegalArgumentException.class, () -> new PrimariesConversion(collinear, XyzD65.INSTANCE, 255.0));
    }
}
