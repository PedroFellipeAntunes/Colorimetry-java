package colorimetry_test;

import colorimetry.*;
import colorimetry.spaces.rgb.SRgb;
import colorimetry_test.utils.*;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Exports the 3D gamut of every registered color space as CSV files.
 *
 * For each space, the sRGB cube is sampled at intervals of {@code step}.
 * Each sample is converted from sRGB to the target space, and the resulting
 * coordinates are written as one CSV row.
 *
 * When {@code volume} is true, all interior points are included.
 * When false, only surface points (where at least one channel is 0 or maxVal)
 * are exported, producing a hollow shell suitable for 3D mesh construction.
 *
 * Output: color_tests/gamut/gamut_{spaceName}.csv
 *
 * Usage:
 *   java ColorSpaceGamutExport                     all spaces, step=1, volume
 *   java ColorSpaceGamutExport "sRGB" 5 false      specific space, step=5, surface only
 */
public final class ColorSpaceGamutExport {
    /** Optional: filter by space name. Empty = all spaces. Overridden by args[0]. */
    private static final String DEFAULT_SPACE = "";

    /** RGB sampling step. Lower = more samples, higher resolution. Overridden by args[1]. */
    private static final int DEFAULT_STEP = 1;

    /** Whether to export all interior points or just the surface. Overridden by args[2]. */
    private static final boolean DEFAULT_VOLUME = true;

    /** Estimated bytes per concurrent batch task (for BatchRunner sizing). */
    private static final long BYTES_PER_TASK = 16L * 1024 * 1024;

    /**
     * Parses arguments, resolves matching color spaces, and exports
     * the gamut of each as a CSV file.
     *
     * @param args [0] space filter, [1] step size, [2] volume boolean
     * @throws Exception if batch processing or writing fails
     */
    public static void main(String[] args) throws Exception {
        String filterSpace = args.length > 0 ? args[0] : DEFAULT_SPACE;
        int step = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_STEP;
        boolean volume = args.length > 2 ? Boolean.parseBoolean(args[2]) : DEFAULT_VOLUME;

        File outputDir = new File("color_tests/gamut");
        outputDir.mkdirs();

        List<ColorSpace> spaces = ColorTestUtil.filterSpaces(filterSpace);

        if (spaces.isEmpty()) {
            System.err.println("No matching color spaces found.");

            return;
        }

        CubeSampler sampler = new CubeSampler(step);

        System.out.println("=== Gamut Export ===");
        System.out.println("Spaces: " + spaces.size() + " | Step: " + step + " | Mode: " + (volume ? "Volume" : "Surface"));

        // Build task list: one task per space
        List<ColorSpace> tasks = new ArrayList<>(spaces);

        BatchRunner.run(tasks, BYTES_PER_TASK, space -> {
            try {
                exportGamut(space, sampler, volume, outputDir);
            } catch (IOException e) {
                System.err.println("Failed to export " + space.displayName() + ": " + e.getMessage());
            }
        });
    }

    /**
     * Exports the gamut of a single color space to a CSV file.
     *
     * Iterates the sRGB cube via {@link CubeSampler}, converts each sample
     * to the target space, and writes the sRGB input and target output
     * as comma-separated values.
     *
     * @param space target color space
     * @param sampler cube sampler defining the sample grid
     * @param volume if true, export all interior points; if false, surface only
     * @param outputDir directory to write the CSV file
     * @throws IOException if writing fails
     */
    private static void exportGamut(ColorSpace space, CubeSampler sampler, boolean volume, File outputDir) throws IOException {
        String name = ColorTestUtil.sanitizeName(space.displayName());
        long start = System.currentTimeMillis();
        ErrorLog log = new ErrorLog();

        int componentCount = space.componentCount();
        int maxVal = sampler.maxVal();
        File outputFile = new File(outputDir, "gamut_" + name + ".csv");

        try (PrintWriter writer = new PrintWriter(new BufferedWriter(new FileWriter(outputFile)))) {
            // Header: sR,sG,sB,{target component names}
            writer.print("sR,sG,sB");

            for (int c = 0; c < componentCount; c++) {
                writer.print("," + space.componentName(c, false));
            }

            writer.println();

            // Process all samples
            for (int idx = 0; idx < sampler.total(); idx++) {
                int[] rgb = sampler.indexToRgb(idx);

                // Surface-only filter
                if (!volume && rgb[0] > 0 && rgb[0] < maxVal
                    && rgb[1] > 0 && rgb[1] < maxVal
                    && rgb[2] > 0 && rgb[2] < maxVal) {
                    continue;
                }

                double[] norm = sampler.indexToNormalized(idx);

                try {
                    ColorValue srgb = ColorValue.ofNormalized(SRgb.INSTANCE, norm);
                    ColorValue converted = srgb.to(space);
                    double[] raw = converted.get();

                    writer.print(rgb[0] + "," + rgb[1] + "," + rgb[2]);

                    for (int c = 0; c < componentCount; c++) {
                        writer.print("," + raw[c]);
                    }

                    writer.println();
                } catch (Exception e) {
                    String context = String.format("rgb=(%d,%d,%d)", rgb[0], rgb[1], rgb[2]);
                    log.log(context, e);
                }
            }
        }

        ColorTestUtil.printResult(outputFile.getName(), System.currentTimeMillis() - start, log);
    }
}