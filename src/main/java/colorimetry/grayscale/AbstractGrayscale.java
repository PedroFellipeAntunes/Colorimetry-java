package colorimetry.grayscale;

import colorimetry.ColorSpace;
import colorimetry.Grayscale;
import colorimetry.Preconditions;
import colorimetry.engine.ColorConverter;

/**
 * Base of the grayscale methods: holds the native space and the display
 * name, and converts to and from the native space around the core
 * operation, so a subclass writes only {@link #toGrayNative}.
 */
public abstract class AbstractGrayscale implements Grayscale {
    private final ColorSpace nativeSpace;
    private final String displayName;

    /**
     * @param nativeSpace space the core operation works in
     * @param displayName name of the grayscale
     */
    protected AbstractGrayscale(ColorSpace nativeSpace, String displayName) {
        this.nativeSpace = nativeSpace;
        this.displayName = displayName;
    }

    @Override
    public ColorSpace nativeSpace() {
        return nativeSpace;
    }

    @Override
    public String displayName() {
        return displayName;
    }

    /**
     * Converts a color to its achromatic equivalent.
     * If the input is already in the native space, applies the core operation
     * directly. Otherwise, converts to the native space, applies, and converts back.
     *
     * @param space color space of the input values
     * @param raw values in the input space's raw units
     * @return achromatic values in the input space's raw units
     * @throws IllegalArgumentException if space or raw is null, or raw does
     *         not hold one value per channel of space
     */
    @Override
    public double[] toGray(ColorSpace space, double[] raw) {
        Preconditions.requireNonNull(space, "space");
        Preconditions.requireLength(raw, space.componentCount(), "raw");

        if (space == nativeSpace) {
            return toGrayNative(raw);
        }

        double[] converted = ColorConverter.convert(space, nativeSpace, raw);
        double[] gray = toGrayNative(converted);

        return ColorConverter.convert(nativeSpace, space, gray);
    }
}
