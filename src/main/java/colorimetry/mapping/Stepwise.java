package colorimetry.mapping;

import colorimetry.ColorSpace;
import colorimetry.MappingMode;
import colorimetry.engine.ColorConverter;

/**
 * The converter's own mapping, {@link ColorConverter#convert(ColorSpace, ColorSpace, double[])}:
 * each step of the conversion path whose bound applies is checked, and a
 * step that leaves its space's gamut is mapped there by bisection toward an
 * anchor inside it. The mapping keeps the hue of the space the step starts
 * from, which is not always the source's. {@link colorimetry.value.ColorValue#to(ColorSpace)}
 * uses this mode.
 */
public final class Stepwise implements MappingMode {
    public static final Stepwise INSTANCE = new Stepwise();

    private Stepwise() {
    }

    @Override
    public String displayName() {
        return "Stepwise";
    }

    @Override
    public double[] map(ColorSpace source, ColorSpace target, double[] raw) {
        return ColorConverter.convert(source, target, raw);
    }
}
