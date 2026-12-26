package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.harmony.AbstractHarmony;

/**
 * A harmony with any native space and members, for tests of
 * {@link AbstractHarmony}: a space with a hue role and a lightness or value
 * role works, any other is rejected by the constructor.
 */
public final class HarmonyFixture extends AbstractHarmony {
    /**
     * @param nativeSpace space the members are built in
     * @param hueOffsets hue offset of each member, in degrees
     * @param lightnessMixes lightness mix of each member, in [-1, 1]
     */
    public HarmonyFixture(ColorSpace nativeSpace, double[] hueOffsets, double[] lightnessMixes) {
        super(nativeSpace, "Test harmony in " + nativeSpace.displayName(), hueOffsets, lightnessMixes);
    }
}
