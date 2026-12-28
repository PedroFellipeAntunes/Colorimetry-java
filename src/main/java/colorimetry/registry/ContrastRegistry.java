package colorimetry.registry;

import colorimetry.contrast.ContrastMethod;
import colorimetry.contrast.Lstar;
import colorimetry.contrast.Michelson;
import colorimetry.contrast.Wcag21;
import colorimetry.contrast.Weber;

/**
 * Central registry for contrast methods.
 * Pre-populated with the built-in methods in the static initializer.
 * Users can add custom methods via {@link Registry#register(Object)}.
 */
public final class ContrastRegistry {
    public static final Registry<ContrastMethod> INSTANCE = new Registry<>("ContrastMethod", ContrastMethod::displayName);

    static {
        INSTANCE.register(Wcag21.INSTANCE);
        INSTANCE.register(Lstar.INSTANCE);
        INSTANCE.register(Weber.INSTANCE);
        INSTANCE.register(Michelson.INSTANCE);
    }

    private ContrastRegistry() {}
}
