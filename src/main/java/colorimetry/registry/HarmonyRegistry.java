package colorimetry.registry;

import colorimetry.Harmony;
import colorimetry.harmony.Analogous;
import colorimetry.harmony.Complementary;
import colorimetry.harmony.DoubleSplitComplementary;
import colorimetry.harmony.Monochromatic;
import colorimetry.harmony.Shades;
import colorimetry.harmony.SplitComplementary;
import colorimetry.harmony.Square;
import colorimetry.harmony.Tetradic;
import colorimetry.harmony.Triadic;

/**
 * Central registry for color harmonies.
 * Pre-populated with the built-in harmonies in the static initializer.
 * Users can add custom harmonies via {@link Registry#register(Object)}.
 */
public final class HarmonyRegistry {
    public static final Registry<Harmony> INSTANCE = new Registry<>("Harmony", Harmony::displayName);

    static {
        // Hue: Itten's two-, three- and four-color harmonies
        INSTANCE.register(Complementary.INSTANCE);
        INSTANCE.register(Triadic.INSTANCE);
        INSTANCE.register(Square.INSTANCE);

        // Hue: conventions
        INSTANCE.register(Analogous.INSTANCE);
        INSTANCE.register(SplitComplementary.INSTANCE);
        INSTANCE.register(Tetradic.INSTANCE);
        INSTANCE.register(DoubleSplitComplementary.INSTANCE);

        // Lightness
        INSTANCE.register(Monochromatic.INSTANCE);
        INSTANCE.register(Shades.INSTANCE);
    }

    private HarmonyRegistry() {}
}
