package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.types.RgbLike;

import java.util.Collection;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.junit.jupiter.api.Named;

/**
 * Color spaces for parameterized tests, each named by its display name:
 * the registered spaces or the golden snapshot spaces (registered spaces
 * and parent variants), optionally filtered by type or metadata, or given
 * space instances. The predicates select by public accessors only; no
 * space is selected by name.
 */
public final class TestSpaces {
    private TestSpaces() {}

    /**
     * @return every registered space
     */
    public static Stream<Named<ColorSpace>> registered() {
        return spaces(ColorSpaceRegistry.INSTANCE.getEntries());
    }

    /**
     * @param filter which spaces to keep
     * @return the registered spaces the filter keeps
     */
    public static Stream<Named<ColorSpace>> registered(Predicate<? super ColorSpace> filter) {
        return ColorSpaceRegistry.INSTANCE.getEntries().stream().filter(filter).map(TestSpaces::named);
    }

    /**
     * @param type type to keep
     * @param <T> type of the spaces
     * @return the registered spaces of the given type
     */
    public static <T extends ColorSpace> Stream<Named<T>> registeredOfType(Class<T> type) {
        return ColorSpaceRegistry.INSTANCE.getEntries().stream().filter(type::isInstance).map(type::cast).map(TestSpaces::named);
    }

    /**
     * @return every registered space and every parent variant, as in
     *         {@link GoldenConversionSnapshot#snapshotSpaces()}
     */
    public static Stream<Named<ColorSpace>> snapshot() {
        return spaces(GoldenConversionSnapshot.snapshotSpaces());
    }

    /**
     * @param filter which spaces to keep
     * @return the snapshot spaces the filter keeps
     */
    public static Stream<Named<ColorSpace>> snapshot(Predicate<? super ColorSpace> filter) {
        return GoldenConversionSnapshot.snapshotSpaces().stream().filter(filter).map(TestSpaces::named);
    }

    /**
     * For a selection no public metadata expresses; each such use says
     * which metadata is missing.
     *
     * @param spaces space instances, in the order to supply them
     * @return the given spaces
     */
    public static Stream<Named<ColorSpace>> spaces(Collection<? extends ColorSpace> spaces) {
        return spaces.stream().map(TestSpaces::named);
    }

    /**
     * @param space space, may be null
     * @return true if the space has a parent
     */
    public static boolean hasParent(ColorSpace space) {
        return space.parentSpace() != null;
    }

    /**
     * @param space space, may be null
     * @return true for the linear variant of an RGB space
     */
    public static boolean isLinearRgb(ColorSpace space) {
        return space instanceof RgbLike && ((RgbLike) space).linear() == space;
    }

    /**
     * @param space space
     * @return true for a bounded space whose parent is the linear variant of
     *         an RGB space: every gamma variant, and other curves on RGB
     *         primaries such as SMPTE 240M
     */
    public static boolean isEncodedRgb(ColorSpace space) {
        return space.isBounded() && isLinearRgb(space.parentSpace());
    }

    /**
     * @param space space
     * @return true for a space built on any RGB space (accepted parent type
     *         RgbLike): the hue models and CMY
     */
    public static boolean isRgbDerived(ColorSpace space) {
        return space.acceptedParentType() == RgbLike.class;
    }

    /**
     * @param space space
     * @param <T> type of the space
     * @return the space named by its display name
     */
    private static <T extends ColorSpace> Named<T> named(T space) {
        return Named.of(space.displayName(), space);
    }
}
