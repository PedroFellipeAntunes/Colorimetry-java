package colorimetry.spaces.rgb;

import colorimetry.spaces.xyz.XyzD65;

/**
 * DaVinci Wide Gamut color space descriptor.
 *
 * Source: Blackmagic Design, "DaVinci Resolve 17 Wide Gamut Intermediate",
 *         August 2021 (white paper).
 *         Primaries: R(0.8000, 0.3130), G(0.1682, 0.9877), B(0.0790, -0.1155).
 *         White point: D65.
 *
 * The internal working color space of DaVinci Resolve. Designed to encompass
 * all professional camera gamuts without clipping. Uses imaginary primaries
 * (green and blue fall outside the spectral locus).
 *
 * Natively linear, scene-referred, no standardized gamma curve.
 */
public final class DaVinciWideGamut extends SceneLinearRgbSpace {
    public static final DaVinciWideGamut INSTANCE = new DaVinciWideGamut();

    private DaVinciWideGamut() {
        // DaVinci Wide Gamut primaries (xy)
        super("DaVinci Wide Gamut", XyzD65.INSTANCE, new double[][] {{0.8000, 0.3130}, {0.1682, 0.9877}, {0.0790, -0.1155}});
    }

    @Override
    public double componentStep(int i) {
        return 1.0;
    }
}
