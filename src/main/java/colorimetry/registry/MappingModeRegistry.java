package colorimetry.registry;

import colorimetry.MappingMode;
import colorimetry.mapping.HuePreserving;
import colorimetry.mapping.Stepwise;

/**
 * Central registry for gamut mapping modes.
 * Pre-populated with the built-in modes in the static initializer.
 * Users can add custom modes via {@link Registry#register(Object)}.
 */
public final class MappingModeRegistry {
    public static final Registry<MappingMode> INSTANCE = new Registry<>("MappingMode", MappingMode::displayName);

    static {
        INSTANCE.register(Stepwise.INSTANCE);
        INSTANCE.register(HuePreserving.INSTANCE);
    }

    private MappingModeRegistry() {}
}
