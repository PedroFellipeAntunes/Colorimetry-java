package colorimetry.registry;

import colorimetry.HueInterpolation;
import colorimetry.interpolation.Decreasing;
import colorimetry.interpolation.Increasing;
import colorimetry.interpolation.Longer;
import colorimetry.interpolation.Shorter;

/**
 * Central registry for hue interpolation modes.
 * Pre-populated with the built-in modes in the static initializer.
 * Users can add custom modes via {@link Registry#register(Object)}.
 */
public final class HueInterpolationRegistry {
    public static final Registry<HueInterpolation> INSTANCE = new Registry<>("HueInterpolation", HueInterpolation::displayName);

    static {
        INSTANCE.register(Shorter.INSTANCE);
        INSTANCE.register(Longer.INSTANCE);
        INSTANCE.register(Increasing.INSTANCE);
        INSTANCE.register(Decreasing.INSTANCE);
    }

    private HueInterpolationRegistry() {}
}
