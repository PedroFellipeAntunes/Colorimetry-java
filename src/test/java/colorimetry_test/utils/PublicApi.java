package colorimetry_test.utils;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The public API of the library as text: one line per public type, then
 * one line per public or protected constructor, method and field it
 * declares, indented by two spaces and sorted. Each line is the
 * reflective generic string of the element, with the supertypes added to
 * the type line. The baseline in src/test/resources/api/public-api.txt is
 * the API of the last release; PublicApiTests compares the build with it.
 *
 * <pre>
 * mvn exec:java -Dexec.mainClass=colorimetry_test.utils.PublicApi -Dexec.args="src/test/resources/api/public-api.txt 3.3.0"
 * </pre>
 */
public final class PublicApi {
    /** The baseline file, relative to the project directory. */
    public static final Path BASELINE = Paths.get("src", "test", "resources", "api", "public-api.txt");

    private static final Path MAIN = Paths.get("src", "main", "java");

    private PublicApi() {}

    /**
     * Writes the baseline.
     *
     * @param args the output file and the release it describes
     * @throws IOException if the file cannot be written
     */
    public static void main(String[] args) throws IOException {
        List<String> out = new ArrayList<>();

        out.add("# Public API of v" + args[1] + ": one line per public type, then its public and protected members.");
        out.add("# Regenerate with colorimetry_test.utils.PublicApi only for an intended API change.");
        out.addAll(lines());
        Files.write(Paths.get(args[0]), out, StandardCharsets.UTF_8);
    }

    /**
     * @return the API lines of every public type under src/main/java, types
     *         in name order
     */
    public static List<String> lines() {
        List<String> lines = new ArrayList<>();

        for (Path file : JavaSource.files(MAIN)) {
            Class<?> type = load(className(file));

            if (Modifier.isPublic(type.getModifiers())) {
                lines.add(typeLine(type));
                lines.addAll(memberLines(type));
            }
        }

        return lines;
    }

    /**
     * @param file a file under src/main/java
     * @return the name of the class it declares
     */
    public static String className(Path file) {
        String relative = MAIN.relativize(file).toString();

        return relative.substring(0, relative.length() - ".java".length()).replace(file.getFileSystem().getSeparator(), ".");
    }

    /**
     * @param className a class name
     * @return the source file that declares it
     */
    public static Path sourceOf(String className) {
        return MAIN.resolve(className.replace(".", MAIN.getFileSystem().getSeparator()) + ".java");
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name, false, PublicApi.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(name, e);
        }
    }

    private static String typeLine(Class<?> type) {
        StringBuilder line = new StringBuilder(type.toGenericString());
        Type parent = type.getGenericSuperclass();

        if (parent != null && parent != Object.class) {
            line.append(" extends ").append(parent.getTypeName());
        }

        if (type.getGenericInterfaces().length > 0) {
            line.append(type.isInterface() ? " extends " : " implements ");
            line.append(Arrays.stream(type.getGenericInterfaces()).map(Type::getTypeName).collect(Collectors.joining(", ")));
        }

        return line.toString();
    }

    private static List<String> memberLines(Class<?> type) {
        List<String> members = new ArrayList<>();

        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            if (visible(constructor.getModifiers()) && !constructor.isSynthetic()) {
                members.add("  " + constructor.toGenericString());
            }
        }

        for (Method method : type.getDeclaredMethods()) {
            if (visible(method.getModifiers()) && !method.isSynthetic() && !method.isBridge()) {
                members.add("  " + method.toGenericString());
            }
        }

        for (Field field : type.getDeclaredFields()) {
            if (visible(field.getModifiers()) && !field.isSynthetic()) {
                members.add("  " + field.toGenericString());
            }
        }

        members.sort(null);

        return members;
    }

    private static boolean visible(int modifiers) {
        return Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers);
    }
}
