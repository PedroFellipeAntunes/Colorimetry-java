package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.hue.Hcb;
import colorimetry.spaces.hue.Hcl;
import colorimetry.spaces.hue.Hcy;
import colorimetry.spaces.hue.Hpluv;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.hue.Hsi;
import colorimetry.spaces.hue.Hsl;
import colorimetry.spaces.hue.Hsluv;
import colorimetry.spaces.hue.Hsp;
import colorimetry.spaces.perceptual.OkHsl;
import colorimetry.spaces.perceptual.OkHsv;
import colorimetry.spaces.rgb.Bt2020;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.TestSpaces;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Black, white and the 254 sRGB grays in every cylindrical space, through
 * to() and convertRaw, from sources that add rounding noise (sRGB, XYZ D65,
 * CIE Lab, BT.2020). No value may be non-finite, the radial channel is 0 at
 * black and has one value at white whatever the source, and the saturation
 * models define their saturation or chroma as 0 at white (0/0 there).
 */
class SaturationSingularityTests {
    private static final ColorSpace SRGB = Bt709.INSTANCE.gamma();
    private static final double TOL = 1e-9;

    /**
     * Supplies every registered cylindrical space.
     *
     * @return named cylindrical spaces
     */
    static Stream<Named<ColorSpace>> cylindricalSpaces() {
        return TestSpaces.registered(ColorSpace::isCylindrical);
    }

    /**
     * @return every registered space with a radial channel
     */
    static Stream<Named<ColorSpace>> radialSpaces() {
        return TestSpaces.registered(ColorSpace::hasRadialChannel);
    }

    /**
     * Models whose radial channel is a saturation or chroma defined as 0 at
     * white. A documented convention: no public metadata says whether the
     * radial channel is defined as 0 at white (the color appearance models
     * give white a chroma), so the models are listed.
     *
     * @return named spaces
     */
    static Stream<Named<ColorSpace>> saturationModels() {
        return TestSpaces.spaces(Arrays.asList(Hsb.INSTANCE, Hsl.INSTANCE, Hsi.INSTANCE, Hcb.INSTANCE, Hcl.INSTANCE, Hcy.INSTANCE,
            Hsp.INSTANCE, Hsluv.INSTANCE, Hpluv.INSTANCE, OkHsl.INSTANCE, OkHsv.INSTANCE));
    }

    /**
     * Gray level v (0 to 255) expressed in several source spaces.
     *
     * @param v sRGB gray level
     * @return colors of the same gray in different spaces
     */
    private static List<ColorValue> sources(int v) {
        double[] rgb = {v, v, v};
        List<ColorValue> out = new ArrayList<>();

        out.add(ColorValue.of(SRGB, rgb));
        out.add(ColorValue.of(XyzD65.INSTANCE, ColorConverter.convertRaw(SRGB, XyzD65.INSTANCE, rgb)));
        out.add(ColorValue.of(CieLab.INSTANCE, ColorConverter.convertRaw(SRGB, CieLab.INSTANCE, rgb)));
        out.add(ColorValue.of(Bt2020.INSTANCE.gamma(), ColorConverter.convertRaw(SRGB, Bt2020.INSTANCE.gamma(), rgb)));

        return out;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cylindricalSpaces")
    void graysAreFinite(ColorSpace space) {
        for (int v = 0; v <= 255; v++) {
            for (ColorValue source : sources(v)) {
                double[] viaTo = source.to(space).get();
                double[] viaRaw = ColorConverter.convertRaw(source.getSpace(), space, source.get());
                String from = source.getSpace().displayName() + " gray " + v;

                assertTrue(Arrays.stream(viaTo).allMatch(Double::isFinite), () -> "to() from " + from + ": " + Arrays.toString(viaTo));
                assertTrue(Arrays.stream(viaRaw).allMatch(Double::isFinite), () -> "convertRaw from " + from + ": " + Arrays.toString(viaRaw));
            }
        }
    }

    /**
     * Radial channel of a gray reached from every source, through to() and
     * convertRaw, as a fraction of the channel's range.
     *
     * @param space cylindrical space
     * @param v sRGB gray level
     * @return labeled values, one per source and path
     */
    private static Map<String, Double> radialOfGray(ColorSpace space, int v) {
        int radial = space.radialChannel();
        double range = space.componentMax(radial) - space.componentMin(radial);
        Map<String, Double> values = new LinkedHashMap<>();

        for (ColorValue source : sources(v)) {
            String from = source.getSpace().displayName() + " gray " + v;

            values.put("to() from " + from, source.to(space).get(radial) / range);
            values.put("convertRaw from " + from, ColorConverter.convertRaw(source.getSpace(), space, source.get())[radial] / range);
        }

        return values;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("radialSpaces")
    void radialIsZeroAtBlack(ColorSpace space) {
        for (Map.Entry<String, Double> e : radialOfGray(space, 0).entrySet()) {
            assertEquals(0.0, e.getValue(), TOL, e::getKey);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("radialSpaces")
    void radialAtWhiteDoesNotDependOnSource(ColorSpace space) {
        // Not every model has radial 0 at white (the color appearance models
        // with incomplete adaptation), but it is one value whatever space the
        // white comes from
        Map<String, Double> values = radialOfGray(space, 255);
        double reference = values.values().iterator().next();

        for (Map.Entry<String, Double> e : values.entrySet()) {
            assertEquals(reference, e.getValue(), TOL, e::getKey);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("saturationModels")
    void saturationIsZeroAtWhite(ColorSpace space) {
        // Documented convention of these models (ARCHITECTURE, saturation at
        // black and white): saturation or chroma is 0 at white
        for (Map.Entry<String, Double> e : radialOfGray(space, 255).entrySet()) {
            assertEquals(0.0, e.getValue(), TOL, e::getKey);
        }
    }
}
