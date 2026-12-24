package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD60;

/**
 * ACES 2065-1 (AP0) linear RGB color space descriptor.
 *
 * Source: SMPTE ST 2065-1:2021, "Academy Color Encoding Specification",
 *         Table 1, p. 7.
 *         Primaries: R(0.7347, 0.2653), G(0.0, 1.0), B(0.0001, -0.077).
 *         White point: D60.
 *
 * Scene-referred, unbounded, no standardized gamma curve.
 */
public final class Aces2065 extends SceneLinearRgbSpace {
    public static final Aces2065 INSTANCE = new Aces2065();

    private Aces2065() {
        // ACES AP0 primaries (xy)
        super("ACES 2065-1", XyzD60.INSTANCE, new double[][] {{0.7347, 0.2653}, {0.0, 1.0}, {0.0001, -0.077}});
    }
}
