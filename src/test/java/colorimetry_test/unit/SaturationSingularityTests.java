package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.ColorValue;
import colorimetry.engine.ColorConverter;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.hue.Hsi;
import colorimetry.spaces.hue.Hsl;
import colorimetry.spaces.hue.Hsluv;
import colorimetry.spaces.hue.Hsp;
import colorimetry.spaces.rgb.Bt2020;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.xyz.XyzD65;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Black, white and the 254 sRGB grays in every cylindrical space, through
 * to() and convertRaw, from sources that add rounding noise (sRGB, XYZ D65,
 * CIE Lab, BT.2020). No value may be non-finite, and the saturation or
 * chroma of the hue models is 0 at black and white (saturation is 0/0 there;
 * the library defines it as 0).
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
        return ColorSpaceRegistry.INSTANCE.getEntries().stream()
            .filter(ColorSpace::isCylindrical)
            .map(space -> Named.of(space.displayName(), space));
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

    /**
     * Index of the saturation or chroma channel, or -1 if the space has none
     * (e.g. HwB).
     *
     * @param space cylindrical space
     * @return channel index or -1
     */
    private static int saturationChannel(ColorSpace space) {
        for (int i = 0; i < space.componentCount(); i++) {
            String name = space.componentName(i, true);

            if (i != space.hueChannel() && (name.equals("Saturation") || name.equals("Chroma"))) {
                return i;
            }
        }

        return -1;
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

    @ParameterizedTest(name = "{0}")
    @MethodSource("cylindricalSpaces")
    void saturationIsZeroAtBlackAndWhite(ColorSpace space) {
        int s = saturationChannel(space);

        // Hue models only: color appearance models keep a real chroma at white (incomplete adaptation)
        if (s < 0 || !space.getClass().getPackageName().equals("colorimetry.spaces.hue")) {
            return;
        }

        for (int v : new int[] {0, 255}) {
            for (ColorValue source : sources(v)) {
                double viaTo = source.to(space).get(s);
                double viaRaw = ColorConverter.convertRaw(source.getSpace(), space, source.get())[s];
                String from = source.getSpace().displayName() + " gray " + v;

                assertEquals(0.0, viaTo / space.componentMax(s), TOL, () -> "to() from " + from);
                assertEquals(0.0, viaRaw / space.componentMax(s), TOL, () -> "convertRaw from " + from);
            }
        }
    }

    @Test
    void nanIsNotASingularity() {
        // NaN must reach the result (R4): it is not black or white, and saturation is not 0.
        // A NaN channel makes the capacity NaN in the ratio models (relativeChroma)
        for (ColorSpace space : new ColorSpace[] {Hsl.INSTANCE, Hsb.INSTANCE, Hsi.INSTANCE, Hsp.INSTANCE}) {
            double[] hsx = space.fromParent(new double[] {Double.NaN, 128, 128});

            assertTrue(Double.isNaN(hsx[1]), () -> space.displayName() + " saturation " + hsx[1]);
        }

        // A NaN lightness is not an extreme (isLightnessExtreme) in HSLuv: taken
        // as black or white it would give the finite color {H, 0, 0 or 100}
        double[] hsluv = Hsluv.INSTANCE.fromParent(new double[] {Double.NaN, 50, 30});

        assertFalse(Arrays.stream(hsluv).allMatch(Double::isFinite), () -> "HSLuv " + Arrays.toString(hsluv));
    }
}
