package colorimetry_test.utils;

import colorimetry.ColorSpace;
import colorimetry.engine.ColorConverter;
import colorimetry.registry.ColorSpaceRegistry;
import colorimetry.spaces.rgb.Bt709;
import colorimetry.types.RgbLike;
import colorimetry.types.XyzLike;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Golden snapshot of every conversion, metadata and scaling method of every
 * registered space and of every variant with a non-default parent.
 *
 * For each registered space a fixed set of raw samples is built: black,
 * white, three grays, the sRGB primaries and secondaries (converted from
 * sRGB), a grid of fractions of each channel's range with the other
 * channels at the midpoint, fixed interior points, and NaN and infinity in
 * each channel. Each sample goes through convert and convertRaw to every
 * other registered space and through the space's own toParent and
 * fromParent (on the parent's samples). The same samples go through
 * normalize, denormalize, denormalize of normalize, and formatRaw (with fixed
 * values around rounding halves added); the metadata of each space is one
 * more line, and the role of each of its channels one more.
 *
 * Variants: for every registered space with an accepted parent type that has
 * a public static factory taking that type, one variant per registered space
 * of that type other than its default parent. A variant converts only to
 * and from the registered spaces of its accepted parent type: the rest of
 * each chain is already covered by the registered spaces' lines.
 *
 * One line per operation, source and target holds a SHA-256 of the results:
 * every value as its bits, NaN in canonical form ({@link Double#doubleToLongBits(double)}),
 * so 0.0 and -0.0 stay different, and every exception as its class and
 * message. Lines are "operation TAB source TAB target TAB hash".
 *
 * The v3.0.1 snapshot stays untouched. Each later release has its own
 * entries file ({@link #ENTRY_RELEASES}, applied in order), relative to the
 * state before it (the snapshot and the earlier releases): section CHANGED
 * holds lines whose key is in that state with another hash, each with a
 * one-line reason; section ADDED holds lines whose key is not in it,
 * with an optional reason (the one a renamed key carries from its old key);
 * section REMOVED holds keys of that state the code no longer produces,
 * each with a one-line reason.
 *
 * Usage (test classpath):
 *   GoldenConversionSnapshot write FILE                write the snapshot
 *   GoldenConversionSnapshot entries FILE              write the entries of the newest release; every
 *                                                       changed key needs a reason in its current file
 *   GoldenConversionSnapshot dump OPERATION SOURCE TARGET  print the raw results of one line
 *                                                       (metadata, channelRoles: the text)
 */
public final class GoldenConversionSnapshot {
    /** Classpath resource the tests compare against. */
    public static final String RESOURCE = "/golden/conversions-3.0.1.txt";

    /** Releases with an entries file (changed and added lines), in the order they apply. */
    public static final List<String> ENTRY_RELEASES = Collections.unmodifiableList(Arrays.asList("3.1.0", "3.2.0", "3.3.0", "3.4.0", "3.5.0", "3.6.1"));

    private static final String CHANGED_SECTION = "[CHANGED]";
    private static final String ADDED_SECTION = "[ADDED]";
    private static final String REMOVED_SECTION = "[REMOVED]";

    private static final String NONE = "-";
    private static final String SAMPLES = "samples";
    private static final String CONVERT = "convert";
    private static final String CONVERT_RAW = "convertRaw";
    private static final String TO_PARENT = "toParent";
    private static final String FROM_PARENT = "fromParent";
    private static final String METADATA = "metadata";
    private static final String CHANNEL_ROLES = "channelRoles";
    private static final String NORMALIZE = "normalize";
    private static final String DENORMALIZE = "denormalize";
    private static final String DENORMALIZE_OF_NORMALIZE = "denormalizeOfNormalize";
    private static final String FORMAT_RAW = "formatRaw";

    private static final double[] GRID = {-0.5, -1e-12, 0.0, 1e-9, 0.25, 0.5, 0.75, 1.0 - 1e-9, 1.0, 1.0 + 1e-12, 1.5};

    private static final double[][] SRGB_SAMPLES = {
        {0.0, 0.0, 0.0},
        {255.0, 255.0, 255.0},
        {64.0, 64.0, 64.0},
        {128.0, 128.0, 128.0},
        {192.0, 192.0, 192.0},
        {255.0, 0.0, 0.0},
        {0.0, 255.0, 0.0},
        {0.0, 0.0, 255.0},
        {0.0, 255.0, 255.0},
        {255.0, 0.0, 255.0},
        {255.0, 255.0, 0.0}
    };

    private static final double[][] INTERIOR_FRACTIONS = {
        {0.1, 0.3, 0.7, 0.2},
        {0.9, 0.2, 0.4, 0.6},
        {0.35, 0.65, 0.15, 0.85},
        {0.5, 0.05, 0.95, 0.5},
        {0.62, 0.81, 0.27, 0.13},
        {0.17, 0.44, 0.58, 0.91},
        {0.73, 0.36, 0.09, 0.47},
        {0.28, 0.92, 0.66, 0.31}
    };

    private static final double[] NON_FINITE = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};

    private static final double[] FORMAT_VALUES = {
        -0.5, -0.0, 0.0, 0.49999999999999994, 0.5, 1.5, 2.5, 127.5, 254.5, 255.5, 359.5, 1e300,
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    };

    private GoldenConversionSnapshot() {}

    /**
     * Raw samples of a space, in a fixed order.
     *
     * @param space color space
     * @return samples, each a new array
     */
    public static List<double[]> samples(ColorSpace space) {
        List<double[]> samples = new ArrayList<>();
        int count = space.componentCount();

        for (double[] rgb : SRGB_SAMPLES) {
            samples.add(ColorConverter.convertRaw(Bt709.INSTANCE, space, rgb.clone()));
        }

        for (int channel = 0; channel < count; channel++) {
            for (double fraction : GRID) {
                double[] sample = space.getMidPoint();
                sample[channel] = at(space, channel, fraction);
                samples.add(sample);
            }
        }

        for (double[] fractions : INTERIOR_FRACTIONS) {
            double[] sample = new double[count];

            for (int channel = 0; channel < count; channel++) {
                sample[channel] = at(space, channel, fractions[channel]);
            }

            samples.add(sample);
        }

        for (int channel = 0; channel < count; channel++) {
            for (double value : NON_FINITE) {
                double[] sample = space.getMidPoint();
                sample[channel] = value;
                samples.add(sample);
            }
        }

        return samples;
    }

    /**
     * Every snapshot line of one source space, keyed by "operation TAB source
     * TAB target", in a fixed order. A registered source converts to every
     * other registered space; a source outside the registry converts to and
     * from the registered spaces of its accepted parent type.
     *
     * @param source source space
     * @param spaces every registered space
     * @return hash per key
     */
    public static Map<String, String> lines(ColorSpace source, List<ColorSpace> spaces) {
        Map<String, String> lines = new LinkedHashMap<>();
        List<double[]> samples = samples(source);
        ColorSpace parent = source.parentSpace();
        boolean registered = spaces.contains(source);

        put(lines, key(SAMPLES, source, null), hash(samples, sample -> sample));
        put(lines, key(METADATA, source, null), hashText(metadata(source, false)));
        put(lines, key(CHANNEL_ROLES, source, null), hashText(channelRoles(source)));

        for (String operation : new String[] {NORMALIZE, DENORMALIZE, DENORMALIZE_OF_NORMALIZE, FORMAT_RAW}) {
            put(lines, key(operation, source, null), hash(inputs(operation, source, null), step(operation, source, null)));
        }

        for (ColorSpace target : spaces) {
            if (target == source || (!registered && !source.acceptedParentType().isInstance(target))) {
                continue;
            }

            put(lines, key(CONVERT, source, target), hash(samples, step(CONVERT, source, target)));
            put(lines, key(CONVERT_RAW, source, target), hash(samples, step(CONVERT_RAW, source, target)));

            if (!registered) {
                List<double[]> targetSamples = samples(target);
                put(lines, key(CONVERT, target, source), hash(targetSamples, step(CONVERT, target, source)));
                put(lines, key(CONVERT_RAW, target, source), hash(targetSamples, step(CONVERT_RAW, target, source)));
            }
        }

        put(lines, key(TO_PARENT, source, parent), hash(samples, source::toParent));

        if (parent != null) {
            put(lines, key(FROM_PARENT, source, parent), hash(samples(parent), source::fromParent));
        }

        return lines;
    }

    /**
     * Every registered space and every variant, in a fixed order.
     *
     * @return snapshot spaces
     */
    public static List<ColorSpace> snapshotSpaces() {
        List<ColorSpace> spaces = new ArrayList<>(ColorSpaceRegistry.INSTANCE.getEntries());
        spaces.addAll(variants());
        return spaces;
    }

    /**
     * Variants with a non-default parent: for every registered space whose
     * accepted parent type has a public static factory, one variant per
     * registered space of that type other than its default parent.
     *
     * @return variants, in registry order of the space and then of the parent
     */
    public static List<ColorSpace> variants() {
        List<ColorSpace> registered = ColorSpaceRegistry.INSTANCE.getEntries();
        List<ColorSpace> variants = new ArrayList<>();

        for (ColorSpace space : registered) {
            Method factory = parentFactory(space);

            if (factory == null) {
                continue;
            }

            for (ColorSpace parent : registered) {
                if (space.acceptedParentType().isInstance(parent) && parent != space.parentSpace()) {
                    variants.add(create(factory, parent));
                }
            }
        }

        return variants;
    }

    /**
     * Registered spaces that declare an accepted parent type but have no
     * public static factory taking it.
     *
     * @return spaces skipped by {@link #variants()}
     */
    public static List<ColorSpace> spacesWithoutParentFactory() {
        List<ColorSpace> spaces = new ArrayList<>();

        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            if (space.acceptedParentType() != null && parentFactory(space) == null) {
                spaces.add(space);
            }
        }

        return spaces;
    }

    /**
     * Public metadata of a space as text, one entry per line. Doubles are
     * written as their bits; readable adds the decimal value.
     *
     * @param space color space
     * @param readable whether to add decimal values
     * @return metadata text
     */
    public static String metadata(ColorSpace space, boolean readable) {
        StringBuilder text = new StringBuilder();
        int count = space.componentCount();

        entry(text, "displayName", space::displayName, readable);
        entry(text, "componentCount", space::componentCount, readable);

        for (int i = 0; i < count; i++) {
            int channel = i;
            entry(text, "componentName(" + i + ", true)", () -> space.componentName(channel, true), readable);
            entry(text, "componentName(" + i + ", false)", () -> space.componentName(channel, false), readable);
            entry(text, "componentMin(" + i + ")", () -> space.componentMin(channel), readable);
            entry(text, "componentMax(" + i + ")", () -> space.componentMax(channel), readable);
            entry(text, "isChannelBounded(" + i + ")", () -> space.isChannelBounded(channel), readable);
        }

        entry(text, "componentNames(true)", () -> String.join(",", space.componentNames(true)), readable);
        entry(text, "componentNames(false)", () -> String.join(",", space.componentNames(false)), readable);
        entry(text, "isBounded", space::isBounded, readable);
        entry(text, "getMidPoint", space::getMidPoint, readable);
        entry(text, "isCylindrical", space::isCylindrical, readable);
        entry(text, "hueChannel", space::hueChannel, readable);
        entry(text, "radialChannel", space::radialChannel, readable);
        entry(text, "acceptedParentType", space::acceptedParentType, readable);
        entry(text, "parentSpace", space::parentSpace, readable);

        if (space instanceof RgbLike) {
            RgbLike rgb = (RgbLike) space;
            entry(text, "lumaCoefficients", rgb::lumaCoefficients, readable);
            entry(text, "linear", rgb::linear, readable);
            entry(text, "gamma", rgb::gamma, readable);
        }

        if (space instanceof XyzLike) {
            entry(text, "referenceWhite", ((XyzLike) space)::referenceWhite, readable);
        }

        return text.toString();
    }

    /**
     * The role of every channel of a space as text, one channel per line.
     *
     * @param space color space
     * @return roles text
     */
    public static String channelRoles(ColorSpace space) {
        StringBuilder text = new StringBuilder();

        for (int i = 0; i < space.componentCount(); i++) {
            int channel = i;
            entry(text, "channelRole(" + i + ")", () -> space.channelRole(channel), false);
        }

        return text.toString();
    }

    /**
     * Every snapshot line of every registered space.
     *
     * @return hash per key
     */
    public static Map<String, String> allLines() {
        List<ColorSpace> registered = ColorSpaceRegistry.INSTANCE.getEntries();
        Map<String, String> lines = new LinkedHashMap<>();

        for (ColorSpace source : snapshotSpaces()) {
            for (Map.Entry<String, String> line : lines(source, registered).entrySet()) {
                put(lines, line.getKey(), line.getValue());
            }
        }

        return lines;
    }

    /**
     * Reads the snapshot resource.
     *
     * @return hash per key, in file order
     * @throws IOException if the resource is missing or unreadable
     */
    public static Map<String, String> readResource() throws IOException {
        Map<String, String> lines = new LinkedHashMap<>();

        for (String line : contentLines(RESOURCE)) {
            int last = line.lastIndexOf('\t');
            lines.put(line.substring(0, last), line.substring(last + 1));
        }

        return lines;
    }

    /**
     * Classpath resource of the entries of one release.
     *
     * @param release release in {@link #ENTRY_RELEASES}
     * @return resource path
     */
    public static String entriesResource(String release) {
        return "/golden/entries-" + release + ".txt";
    }

    /**
     * Reads section CHANGED of the entries of one release.
     *
     * @param release release in {@link #ENTRY_RELEASES}
     * @return hash per key, in file order
     * @throws IOException if the resource is missing, unreadable, or an
     *         entry has no reason
     */
    public static Map<String, String> readChanged(String release) throws IOException {
        Map<String, String> hashes = new LinkedHashMap<>();

        for (Map.Entry<String, String[]> entry : changedEntries(release).entrySet()) {
            hashes.put(entry.getKey(), entry.getValue()[0]);
        }

        return hashes;
    }

    /**
     * Reads section ADDED of the entries of one release.
     *
     * @param release release in {@link #ENTRY_RELEASES}
     * @return hash per key, in file order
     * @throws IOException if the resource is missing, unreadable, or an
     *         entry has neither 4 nor 5 fields
     */
    public static Map<String, String> readAdded(String release) throws IOException {
        Map<String, String> hashes = new LinkedHashMap<>();

        for (Map.Entry<String, String[]> entry : addedEntries(release).entrySet()) {
            hashes.put(entry.getKey(), entry.getValue()[0]);
        }

        return hashes;
    }

    /**
     * Reads section REMOVED of the entries of one release.
     *
     * @param release release in {@link #ENTRY_RELEASES}
     * @return reason per removed key, in file order
     * @throws IOException if the resource is missing, unreadable, or an
     *         entry has no reason
     */
    public static Map<String, String> readRemoved(String release) throws IOException {
        Map<String, String> reasons = new LinkedHashMap<>();

        for (String line : section(release, REMOVED_SECTION)) {
            String[] parts = line.split("\t", -1);

            if (parts.length != 4 || parts[3].trim().isEmpty()) {
                throw new IOException("Removed entry needs operation, source, target and reason: " + line);
            }

            reasons.put(parts[0] + "\t" + parts[1] + "\t" + parts[2], parts[3]);
        }

        return reasons;
    }

    /**
     * Expected hash per key before a release: the v3.0.1 snapshot with the
     * entries of every earlier release applied in order.
     *
     * @param release release in {@link #ENTRY_RELEASES}, or null for after
     *        the last one
     * @return hash per key
     * @throws IOException if a resource is missing or unreadable
     */
    public static Map<String, String> expectedBefore(String release) throws IOException {
        Map<String, String> expected = readResource();

        for (String applied : ENTRY_RELEASES) {
            if (applied.equals(release)) {
                break;
            }

            expected.putAll(readChanged(applied));
            expected.putAll(readAdded(applied));
            expected.keySet().removeAll(readRemoved(applied).keySet());
        }

        return expected;
    }

    /**
     * Key of one snapshot line.
     *
     * @param operation operation name
     * @param source source space
     * @param target target space, or null
     * @return "operation TAB source TAB target"
     */
    public static String key(String operation, ColorSpace source, ColorSpace target) {
        return operation + "\t" + source.displayName() + "\t" + (target == null ? NONE : target.displayName());
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 2 && args[0].equals("write")) {
            write(Paths.get(args[1]));
            return;
        }

        if (args.length == 2 && args[0].equals("entries")) {
            writeEntries(Paths.get(args[1]));
            return;
        }

        if (args.length == 4 && args[0].equals("dump")) {
            dump(args[1], args[2], args[3], System.out);
            return;
        }

        System.err.println("usage: write FILE | entries FILE | dump OPERATION SOURCE TARGET");
        System.exit(2);
    }

    private static void write(Path file) throws IOException {
        StringBuilder out = new StringBuilder();
        out.append("# Golden conversion snapshot, generated by GoldenConversionSnapshot\n");
        out.append("# operation\tsource\ttarget\tSHA-256 of the result bits and exceptions, or of the metadata text\n");

        for (Map.Entry<String, String> line : allLines().entrySet()) {
            out.append(line.getKey()).append('\t').append(line.getValue()).append('\n');
        }

        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.write(file, out.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void writeEntries(Path file) throws IOException {
        String release = ENTRY_RELEASES.get(ENTRY_RELEASES.size() - 1);
        Map<String, String> before = expectedBefore(release);
        Map<String, String[]> current = changedEntries(release);
        Map<String, String> currentRemoved = readRemoved(release);
        Map<String, String[]> currentAdded = addedEntries(release);
        Map<String, String> lines = allLines();
        StringBuilder changed = new StringBuilder();
        StringBuilder added = new StringBuilder();
        StringBuilder removed = new StringBuilder();
        List<String> unexplained = new ArrayList<>();

        for (String key : before.keySet()) {
            if (lines.containsKey(key)) {
                continue;
            }

            if (currentRemoved.containsKey(key)) {
                removed.append(key).append('\t').append(currentRemoved.get(key)).append('\n');
            } else {
                unexplained.add(key.replace('\t', ' ') + " (removed)");
            }
        }

        for (Map.Entry<String, String> line : lines.entrySet()) {
            String key = line.getKey();
            String hash = line.getValue();

            if (!before.containsKey(key)) {
                added.append(key).append('\t').append(hash);

                if (currentAdded.containsKey(key) && currentAdded.get(key)[1] != null) {
                    added.append('\t').append(currentAdded.get(key)[1]);
                }

                added.append('\n');
            } else if (!before.get(key).equals(hash)) {
                if (current.containsKey(key)) {
                    changed.append(key).append('\t').append(hash).append('\t').append(current.get(key)[1]).append('\n');
                } else {
                    unexplained.add(key.replace('\t', ' '));
                }
            }
        }

        if (!unexplained.isEmpty()) {
            throw new IllegalStateException("Changed lines without a reason in " + entriesResource(release) + ": " + unexplained);
        }

        StringBuilder out = new StringBuilder();
        out.append("# Golden entries of ").append(release).append(", generated by GoldenConversionSnapshot entries; relative to ")
            .append(RESOURCE).append(" and the entries of the earlier releases\n");
        out.append("# CHANGED: key in that state, new hash: operation\tsource\ttarget\thash\treason\n");
        out.append("# ADDED: key not in that state: operation\tsource\ttarget\thash[\treason]\n");
        out.append("# REMOVED: key of that state no longer produced: operation\tsource\ttarget\treason\n");
        out.append(CHANGED_SECTION).append('\n').append(changed);
        out.append(ADDED_SECTION).append('\n').append(added);
        out.append(REMOVED_SECTION).append('\n').append(removed);

        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.write(file, out.toString().getBytes(StandardCharsets.UTF_8));
    }

    // Hash and reason per key of section CHANGED
    private static Map<String, String[]> changedEntries(String release) throws IOException {
        Map<String, String[]> entries = new LinkedHashMap<>();

        for (String line : section(release, CHANGED_SECTION)) {
            int reasonStart = line.lastIndexOf('\t');
            String reason = line.substring(reasonStart + 1);
            String rest = line.substring(0, reasonStart);
            int hashStart = rest.lastIndexOf('\t');

            if (reason.trim().isEmpty() || rest.split("\t").length != 4) {
                throw new IOException("Changed entry needs operation, source, target, hash and reason: " + line);
            }

            entries.put(rest.substring(0, hashStart), new String[] {rest.substring(hashStart + 1), reason});
        }

        return entries;
    }

    // Hash and reason (null when there is none) per key of section ADDED
    private static Map<String, String[]> addedEntries(String release) throws IOException {
        Map<String, String[]> entries = new LinkedHashMap<>();

        for (String line : section(release, ADDED_SECTION)) {
            String[] parts = line.split("\t", -1);

            if (parts.length == 4) {
                entries.put(parts[0] + "\t" + parts[1] + "\t" + parts[2], new String[] {parts[3], null});
            } else if (parts.length == 5 && !parts[4].trim().isEmpty()) {
                entries.put(parts[0] + "\t" + parts[1] + "\t" + parts[2], new String[] {parts[3], parts[4]});
            } else {
                throw new IOException("Added entry needs operation, source, target, hash and an optional reason: " + line);
            }
        }

        return entries;
    }

    // Lines of one section of the entries of a release, comments and blank lines left out
    private static List<String> section(String release, String name) throws IOException {
        List<String> lines = new ArrayList<>();
        String current = null;
        String resource = entriesResource(release);

        for (String line : contentLines(resource)) {
            if (line.equals(CHANGED_SECTION) || line.equals(ADDED_SECTION) || line.equals(REMOVED_SECTION)) {
                current = line;
            } else if (name.equals(current)) {
                lines.add(line);
            } else if (current == null) {
                throw new IOException("Entry before any section in " + resource + ": " + line);
            }
        }

        return lines;
    }

    // Lines of a classpath resource, comments and blank lines left out
    private static List<String> contentLines(String resource) throws IOException {
        List<String> lines = new ArrayList<>();

        try (InputStream in = GoldenConversionSnapshot.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Missing resource " + resource);
            }

            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (!line.isEmpty() && !line.startsWith("#")) {
                    lines.add(line);
                }
            }
        }

        return lines;
    }

    private static void dump(String operation, String sourceName, String targetName, PrintStream out) {
        ColorSpace source = byName(sourceName);
        ColorSpace target = targetName.equals(NONE) ? null : byName(targetName);

        if (operation.equals(METADATA)) {
            out.print(metadata(source, true));
            return;
        }

        if (operation.equals(CHANNEL_ROLES)) {
            out.print(channelRoles(source));
            return;
        }

        Function<double[], double[]> step = step(operation, source, target);

        for (double[] input : inputs(operation, source, target)) {
            out.println(Arrays.toString(input) + " -> " + describe(step, input));
        }
    }

    private static ColorSpace byName(String name) {
        for (ColorSpace space : snapshotSpaces()) {
            if (space.displayName().equals(name)) {
                return space;
            }
        }

        throw new IllegalArgumentException("No snapshot space named " + name);
    }

    private static List<double[]> inputs(String operation, ColorSpace source, ColorSpace target) {
        if (operation.equals(FROM_PARENT)) {
            return samples(target);
        }

        List<double[]> inputs = samples(source);

        if (operation.equals(FORMAT_RAW)) {
            inputs.add(FORMAT_VALUES.clone());
        }

        return inputs;
    }

    private static Method parentFactory(ColorSpace space) {
        Class<? extends ColorSpace> parentType = space.acceptedParentType();

        if (parentType == null) {
            return null;
        }

        for (Method method : space.getClass().getMethods()) {
            boolean isStatic = Modifier.isStatic(method.getModifiers());
            boolean takesParent = method.getParameterCount() == 1 && method.getParameterTypes()[0] == parentType;

            if (isStatic && takesParent && space.getClass().isAssignableFrom(method.getReturnType())) {
                return method;
            }
        }

        return null;
    }

    private static ColorSpace create(Method factory, ColorSpace parent) {
        try {
            return (ColorSpace) factory.invoke(null, parent);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Cannot create a variant with parent " + parent.displayName(), e);
        }
    }

    private static void put(Map<String, String> lines, String key, String hash) {
        if (lines.put(key, hash) != null) {
            throw new IllegalStateException("Duplicate snapshot line " + key);
        }
    }

    private static void entry(StringBuilder text, String label, Supplier<Object> value, boolean readable) {
        text.append(label).append('=');

        try {
            text.append(format(value.get(), readable));
        } catch (RuntimeException e) {
            text.append("! ").append(e.getClass().getName()).append(": ").append(e.getMessage());
        }

        text.append('\n');
    }

    private static String format(Object value, boolean readable) {
        if (value == null) {
            return "null";
        }

        if (value instanceof Double) {
            double number = (Double) value;
            String bits = Long.toHexString(Double.doubleToLongBits(number));
            return readable ? bits + " (" + number + ")" : bits;
        }

        if (value instanceof double[]) {
            StringBuilder text = new StringBuilder("[");

            for (double number : (double[]) value) {
                text.append(format(number, readable)).append(' ');
            }

            return text.toString().trim() + "]";
        }

        if (value instanceof int[]) {
            return Arrays.toString((int[]) value);
        }

        if (value instanceof Class) {
            return ((Class<?>) value).getName();
        }

        if (value instanceof ColorSpace) {
            return ((ColorSpace) value).displayName();
        }

        return value.toString();
    }

    private static Function<double[], double[]> step(String operation, ColorSpace source, ColorSpace target) {
        switch (operation) {
            case SAMPLES:
                return sample -> sample;
            case CONVERT:
                return sample -> ColorConverter.convert(source, target, sample);
            case CONVERT_RAW:
                return sample -> ColorConverter.convertRaw(source, target, sample);
            case TO_PARENT:
                return source::toParent;
            case FROM_PARENT:
                return source::fromParent;
            case NORMALIZE:
                return source::normalize;
            case DENORMALIZE:
                return source::denormalize;
            case DENORMALIZE_OF_NORMALIZE:
                return sample -> source.denormalize(source.normalize(sample));
            case FORMAT_RAW:
                return sample -> formatEach(source, sample);
            default:
                throw new IllegalArgumentException("Unknown operation " + operation);
        }
    }

    private static String describe(Function<double[], double[]> step, double[] input) {
        try {
            double[] result = step.apply(input.clone());
            StringBuilder text = new StringBuilder();

            for (double value : result) {
                text.append(value).append(" (").append(Long.toHexString(Double.doubleToLongBits(value))).append(") ");
            }

            return text.toString().trim();
        } catch (RuntimeException e) {
            return "! " + e.getClass().getName() + ": " + e.getMessage();
        }
    }

    private static String hash(List<double[]> inputs, Function<double[], double[]> step) {
        MessageDigest digest = sha256();

        for (double[] input : inputs) {
            try {
                double[] result = step.apply(input.clone());
                digest.update((byte) 'v');

                for (double value : result) {
                    digest.update(longBytes(Double.doubleToLongBits(value)));
                }
            } catch (RuntimeException e) {
                digest.update((byte) 'e');
                digest.update((e.getClass().getName() + ": " + e.getMessage()).getBytes(StandardCharsets.UTF_8));
            }

            digest.update((byte) ';');
        }

        return hex(digest.digest());
    }

    private static String hex(byte[] bytes) {
        StringBuilder hex = new StringBuilder();

        for (byte b : bytes) {
            hex.append(String.format("%02x", b));
        }

        return hex.toString();
    }

    private static double[] formatEach(ColorSpace space, double[] values) {
        double[] formatted = new double[values.length];

        for (int i = 0; i < values.length; i++) {
            formatted[i] = space.formatRaw(values[i]);
        }

        return formatted;
    }

    private static String hashText(String text) {
        return hex(sha256().digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    private static double at(ColorSpace space, int channel, double fraction) {
        double min = space.componentMin(channel);
        double max = space.componentMax(channel);

        return min + fraction * (max - min);
    }

    private static byte[] longBytes(long bits) {
        byte[] bytes = new byte[8];

        for (int i = 0; i < 8; i++) {
            bytes[i] = (byte) (bits >>> (56 - 8 * i));
        }

        return bytes;
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
