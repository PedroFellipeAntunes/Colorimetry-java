package colorimetry_test;

import colorimetry.ColorSpace;
import colorimetry.ValidationMode;
import colorimetry.bridge.ColorHex;
import colorimetry.engine.ColorConverter;
import colorimetry.math.ColorMath;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.cie.CieLab;
import colorimetry.spaces.hue.Hsb;
import colorimetry.spaces.hue.Hsluv;
import colorimetry.spaces.perceptual.Oklab;
import colorimetry.spaces.perceptual.Oklch;
import colorimetry.spaces.rgb.Bt2020;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.spaces.rgb.Cmyk;
import colorimetry.spaces.rgb.DisplayP3;
import colorimetry.spaces.rgb.ProPhotoRgb;
import colorimetry.value.ColorValue;
import colorimetry_test.utils.BenchmarkLauncher;
import colorimetry_test.utils.BenchmarkRunner;
import colorimetry_test.utils.BenchmarkSamples;
import colorimetry_test.utils.TreeUtil;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntToDoubleFunction;

/**
 * Conversion timing benchmark: ns/op and B/op of common conversions, gamut
 * mapping, chain cache use, the hex bridge, and every registered space to
 * and from sRGB. Each case cycles through {@link BenchmarkSamples#COUNT}
 * fixed colors.
 *
 * Uses only API that exists in v3.0.0, so the same file runs against the
 * tag for a before/after comparison on one machine.
 *
 * Output: console only.
 *
 * Usage:
 *   java ConversionBenchmarkTest
 *     2000000 iterations, 5 repetitions, every case
 *   java ConversionBenchmarkTest 500000
 *     custom iteration count
 *   java ConversionBenchmarkTest 500000 hsluv
 *     only cases whose name contains "hsluv"
 *   java ConversionBenchmarkTest 500000 "=toHex" 10
 *     only the case named "toHex", 10 repetitions
 *   java ConversionBenchmarkTest --list
 *     case names, one per line
 *   java ConversionBenchmarkTest --per-case 2000000 5
 *     every case in its own JVM
 */
public final class ConversionBenchmarkTest {
    /** Timed iterations per repetition. Overridden by args[0]. */
    private static final int DEFAULT_ITERATIONS = 2000000;

    /** Timed repetitions per case. Overridden by args[2]. */
    private static final int DEFAULT_REPETITIONS = 5;

    private static final int MASK = BenchmarkSamples.MASK;

    private ConversionBenchmarkTest() {}

    /**
     * Runs every case whose name matches the filter.
     *
     * @param args [0] iteration count, [1] case name filter, [2] repetitions;
     *        or "--list" to print the case names, one per line; or
     *        "--per-case" [iterations] [repetitions] to run every case in
     *        its own JVM
     */
    public static void main(String[] args) {
        if (BenchmarkLauncher.handleOptions(args, ConversionBenchmarkTest.class, cases().keySet(), DEFAULT_ITERATIONS, DEFAULT_REPETITIONS)) {
            return;
        }

        int iterations = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_ITERATIONS;
        String filter = args.length > 1 ? args[1] : "";
        int repetitions = args.length > 2 ? Integer.parseInt(args[2]) : DEFAULT_REPETITIONS;
        BenchmarkRunner runner = new BenchmarkRunner(iterations, filter, repetitions);

        runner.printHeader("Conversion Benchmark");
        printGamutSamples();

        for (Map.Entry<String, IntToDoubleFunction> c : cases().entrySet()) {
            runner.run(c.getKey(), c.getValue());
        }

        runner.finish();
    }

    /**
     * Builds the cases, in run order. Sample setup happens here, outside the
     * timed loops. Prints nothing, so "--list" output holds only names.
     *
     * @return case names and bodies
     */
    static Map<String, IntToDoubleFunction> cases() {
        Map<String, IntToDoubleFunction> cases = new LinkedHashMap<>();
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        double[][] srgbRaw = BenchmarkSamples.srgb();
        ColorValue[] srgbColors = BenchmarkSamples.colors(srgb);

        // Longest path in the tree, converted there and back
        Map<ColorSpace, List<ColorSpace>> adj = TreeUtil.buildAdjacency();
        ColorSpace[] ends = TreeUtil.findDiameter(adj);
        ColorSpace a = ends[0];
        ColorSpace b = ends[1];
        double[] midA = a.getMidPoint();
        String diameter = "diameter round trip (" + TreeUtil.bfsDistance(a, b, adj) + " steps, " + a.displayName() + " <-> " + b.displayName() + ")";

        cases.put(diameter, i -> ColorConverter.convert(b, a, ColorConverter.convert(a, b, midA))[0]);

        // Fixed pair present in every version: same endpoints, the internal path may differ
        ColorSpace cmyk = Cmyk.INSTANCE;
        ColorSpace proPhoto = ProPhotoRgb.INSTANCE.gamma();
        double[][] cmykRaw = new double[BenchmarkSamples.COUNT][];

        for (int k = 0; k < cmykRaw.length; k++) {
            cmykRaw[k] = ColorConverter.convertRaw(srgb, cmyk, srgbRaw[k]);
        }

        cases.put("CMYK <-> ROMM RGB Gamma round trip", i -> ColorConverter.convert(proPhoto, cmyk, ColorConverter.convert(cmyk, proPhoto, cmykRaw[i & MASK]))[0]);

        cases.put("convertRaw sRGB -> Oklab", i -> ColorConverter.convertRaw(srgb, Oklab.INSTANCE, srgbRaw[i & MASK])[0]);

        // Gamut mapping: OkLch chroma beyond sRGB, P3 just outside sRGB, BT.2020 green far outside
        ColorSpace p3 = DisplayP3.INSTANCE.gamma();
        ColorSpace bt2020 = Bt2020.INSTANCE.gamma();
        double[][] oklchRaw = oklchOutOfSrgb();
        double[][] p3Raw = p3SlightlyOutOfSrgb();
        double[][] bt2020Raw = bt2020GreenOutOfSrgb();

        ColorValue[] oklchOut = colorsOf(Oklch.INSTANCE, oklchRaw);
        ColorValue[] p3Slightly = colorsOf(p3, p3Raw);
        ColorValue[] bt2020Green = colorsOf(bt2020, bt2020Raw);

        cases.put("OkLch -> sRGB, out of gamut", i -> oklchOut[i & MASK].to(srgb).get(0));
        cases.put("Display P3 -> sRGB, slightly out", i -> p3Slightly[i & MASK].to(srgb).get(0));
        cases.put("BT.2020 green -> sRGB, strongly out", i -> bt2020Green[i & MASK].to(srgb).get(1));

        // Chain cache: one pair repeated, two pairs alternating, then 4 and 17 pairs called in turn
        cases.put("same pair repeated (sRGB -> Oklab)", i -> ColorConverter.convert(srgb, Oklab.INSTANCE, srgbRaw[i & MASK])[0]);
        cases.put("alternating pairs (sRGB -> Oklab, CIE Lab)", i -> ColorConverter.convert(srgb, (i & 1) == 0 ? Oklab.INSTANCE : CieLab.INSTANCE, srgbRaw[i & MASK])[0]);
        ColorSpace[] four = {Oklab.INSTANCE, CieLab.INSTANCE, p3, Hsb.INSTANCE};
        cases.put("cycling 4 pairs (sRGB -> Oklab, CIE Lab, Display P3 Gamma, HSB)", i -> ColorConverter.convert(srgb, four[i & 3], srgbRaw[i & MASK])[0]);
        ColorSpace[] seventeen = ColorSpaceRegistry.INSTANCE.getEntries().stream().filter(s -> s != srgb).limit(17).toArray(ColorSpace[]::new);
        cases.put("cycling 17 pairs (sRGB -> the first 17 registered spaces)", i -> ColorConverter.convert(srgb, seventeen[i % 17], srgbRaw[i & MASK])[0]);

        // Hex bridge
        String[] hex = new String[BenchmarkSamples.COUNT];

        for (int k = 0; k < hex.length; k++) {
            hex[k] = String.format(Locale.ROOT, "#%02X%02X%02X", (int) srgbRaw[k][0], (int) srgbRaw[k][1], (int) srgbRaw[k][2]);
        }

        cases.put("fromHex (ColorHex.parse)", i -> ColorHex.parse(hex[i & MASK]).get(0));
        cases.put("toHex", i -> ColorHex.toHex(srgbColors[i & MASK]).charAt(1));

        // Every registered space other than sRGB, both ways, in registry order
        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            if (space == srgb) {
                continue;
            }

            ColorValue[] own = BenchmarkSamples.colors(space);

            putNew(cases, "sRGB -> " + space.displayName(), i -> srgbColors[i & MASK].to(space).get(0));
            putNew(cases, space.displayName() + " -> sRGB", i -> own[i & MASK].to(srgb).get(0));
        }

        // ColorValue.of with valid input in the default mode, and in RESOLVE with a channel to clamp
        double[][] overRed = new double[srgbRaw.length][];

        for (int k = 0; k < overRed.length; k++) {
            overRed[k] = srgbRaw[k].clone();
            overRed[k][0] += 300.0;
        }

        putNew(cases, "ColorValue.of sRGB, valid", i -> ColorValue.of(srgb, srgbRaw[i & MASK]).get(0));
        putNew(cases, "ColorValue.of sRGB, RESOLVE, red to clamp", i -> ColorValue.of(ValidationMode.RESOLVE, srgb, overRed[i & MASK]).get(0));

        // RESOLVE validation of a hue below 0, which is wrapped
        for (ColorSpace space : new ColorSpace[] {Hsb.INSTANCE, Hsluv.INSTANCE, Oklch.INSTANCE}) {
            int hue = space.hueChannel();
            ColorValue[] own = BenchmarkSamples.colors(space);
            double[][] raw = new double[own.length][];

            for (int k = 0; k < raw.length; k++) {
                raw[k] = own[k].get();
                raw[k][hue] -= 400.0;
            }

            cases.put("ColorValue.of " + space.displayName() + ", RESOLVE, hue below 0", i -> resolvedHue(space, raw[i & MASK], hue));
        }

        return cases;
    }

    /**
     * Adds a case whose name is not taken yet, so no case replaces another.
     *
     * @param cases cases so far
     * @param name case name
     * @param body case body
     */
    private static void putNew(Map<String, IntToDoubleFunction> cases, String name, IntToDoubleFunction body) {
        if (cases.put(name, body) != null) {
            throw new IllegalStateException("Duplicate benchmark case " + name);
        }
    }

    /**
     * Creates a color in RESOLVE mode and reads its hue.
     *
     * @param space cylindrical space
     * @param raw raw values, hue out of range
     * @param hue hue channel index
     * @return resolved hue
     */
    private static double resolvedHue(ColorSpace space, double[] raw, int hue) {
        return ColorValue.of(ValidationMode.RESOLVE, space, raw).get(hue);
    }

    /**
     * Prints, for each gamut mapping case, how many samples fall outside sRGB
     * and the largest overshoot.
     */
    private static void printGamutSamples() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();

        printGamut("OkLch -> sRGB", Oklch.INSTANCE, oklchOutOfSrgb(), srgb);
        printGamut("Display P3 -> sRGB", DisplayP3.INSTANCE.gamma(), p3SlightlyOutOfSrgb(), srgb);
        printGamut("BT.2020 green -> sRGB", Bt2020.INSTANCE.gamma(), bt2020GreenOutOfSrgb(), srgb);
        System.out.println();
    }

    /**
     * OkLch values with chroma beyond the sRGB gamut at every hue.
     *
     * @return raw sample values
     */
    private static double[][] oklchOutOfSrgb() {
        double[][] colors = new double[BenchmarkSamples.COUNT][];

        for (int k = 0; k < colors.length; k++) {
            double l = 0.4 + 0.4 * ((k * 37) & 255) / 255.0;
            double c = 0.25 + 0.12 * ((k * 91) & 255) / 255.0;
            double h = 360.0 * k / colors.length;

            colors[k] = new double[] {l, c, h};
        }

        return colors;
    }

    /**
     * Display P3 colors on the sRGB gamut boundary pushed 0.1% further from
     * their gray, so most fall just outside sRGB, within the converter's
     * clip threshold (1% of the range): the case measures the transfer
     * curves and the clip, not the bisection.
     *
     * @return raw sample values
     */
    private static double[][] p3SlightlyOutOfSrgb() {
        ColorSpace srgb = Bt709.INSTANCE.gamma();
        ColorSpace p3 = DisplayP3.INSTANCE.gamma();
        double[][] raw = BenchmarkSamples.srgb();
        double[][] colors = new double[BenchmarkSamples.COUNT][];

        for (int k = 0; k < colors.length; k++) {
            // Put the sample on the sRGB boundary: lowest channel to 0
            double[] s = raw[k].clone();
            int low = s[0] <= s[1] && s[0] <= s[2] ? 0 : (s[1] <= s[2] ? 1 : 2);
            s[low] = 0.0;

            double[] p = ColorConverter.convertRaw(srgb, p3, s);
            double gray = (p[0] + p[1] + p[2]) / 3.0;

            for (int j = 0; j < 3; j++) {
                p[j] = ColorMath.clamp(gray + (p[j] - gray) * 1.001, 0.0, 255.0);
            }

            colors[k] = p;
        }

        return colors;
    }

    /**
     * BT.2020 Gamma values near its green primary, far outside sRGB.
     *
     * @return raw sample values
     */
    private static double[][] bt2020GreenOutOfSrgb() {
        double[][] colors = new double[BenchmarkSamples.COUNT][];

        for (int k = 0; k < colors.length; k++) {
            double r = (k * 13) % 41;
            double g = 215 + (k * 7) % 41;
            double b = (k * 29) % 41;

            colors[k] = new double[] {r, g, b};
        }

        return colors;
    }

    /**
     * Prints how many samples fall outside the target's gamut and the
     * largest overshoot, so the gamut cases show what they measure.
     *
     * Reads the raw sample values: get() of an RGB color rounds to
     * integers, which would move the samples.
     *
     * @param label case label
     * @param source sample space
     * @param samples raw sample values
     * @param target target space
     */
    private static void printGamut(String label, ColorSpace source, double[][] samples, ColorSpace target) {
        int out = 0;
        double overshoot = 0.0;

        for (double[] sample : samples) {
            double[] raw = ColorConverter.convertRaw(source, target, sample);

            if (!target.isWithinBounds(raw, 0.0, ColorConverter.GAMUT_TOLERANCE)) {
                out++;
            }

            for (int j = 0; j < raw.length; j++) {
                double below = target.componentMin(j) - raw[j];
                double above = raw[j] - target.componentMax(j);

                overshoot = Math.max(overshoot, Math.max(below, above) / (target.componentMax(j) - target.componentMin(j)));
            }
        }

        System.out.println(String.format(Locale.ROOT, "%s samples: %d of %d out of gamut, largest overshoot %.2f%% of the range",
            label, out, samples.length, 100.0 * overshoot));
    }

    /**
     * Creates colors from raw values.
     *
     * @param space space of the values
     * @param raw raw values, one array per color
     * @return colors
     */
    private static ColorValue[] colorsOf(ColorSpace space, double[][] raw) {
        ColorValue[] colors = new ColorValue[raw.length];

        for (int k = 0; k < raw.length; k++) {
            colors[k] = ColorValue.of(space, raw[k]);
        }

        return colors;
    }
}
