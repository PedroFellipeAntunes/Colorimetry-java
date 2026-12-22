package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD60;

/**
 * ACEScg (AP1) linear RGB color space descriptor.
 *
 * Source: SMPTE S-2014-004, "ACEScg - A Working Space for CGI Render
 *         and Compositing".
 *         Primaries: R(0.713, 0.293), G(0.165, 0.830), B(0.128, 0.044).
 *         White point: D60.
 *
 * Scene-referred, unbounded, no standardized gamma curve.
 */
public final class AcesCg extends SceneLinearRgbSpace {
    public static final AcesCg INSTANCE = new AcesCg();

    private AcesCg() {
        // ACES AP1 primaries (xy)
        super("ACEScg", XyzD60.INSTANCE, new double[][] {{0.713, 0.293}, {0.165, 0.830}, {0.128, 0.044}});
    }
}
