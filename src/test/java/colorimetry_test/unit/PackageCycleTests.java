package colorimetry_test.unit;

import colorimetry_test.utils.JavaSource;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The packages of src/main depend on each other without cycles. A package
 * depends on another when one of its files names a class of the other,
 * through an import, a static import or a qualified name in the code.
 * Comments and Javadoc links are not dependencies.
 */
class PackageCycleTests {
    private static final Path MAIN = Paths.get("src", "main", "java");
    private static final Pattern PACKAGE = Pattern.compile("(?m)^\\s*package\\s+([\\w.]+)\\s*;");
    private static final Pattern REFERENCE = Pattern.compile("\\b(colorimetry(?:\\.[a-z_]\\w*)*)\\.[A-Z]");

    @Test
    void noPackageCycles() {
        List<String> cycles = cycles(dependencies(JavaSource.files(MAIN)));

        assertTrue(cycles.isEmpty(), "package cycles:\n" + String.join("\n", cycles));
    }

    /**
     * @param files the source files
     * @return for each package, each package it depends on with the first
     *         "file:line" that names it
     */
    static Map<String, Map<String, String>> dependencies(List<Path> files) {
        Map<String, Map<String, String>> edges = new TreeMap<>();

        for (Path file : files) {
            String code = JavaSource.code(JavaSource.read(file));
            Matcher declared = PACKAGE.matcher(code);
            String from = declared.find() ? declared.group(1) : "";
            Matcher reference = REFERENCE.matcher(code);

            while (reference.find()) {
                String to = reference.group(1);

                if (!to.equals(from)) {
                    String where = file + ":" + JavaSource.lineOf(code, reference.start());

                    edges.computeIfAbsent(from, key -> new TreeMap<>()).putIfAbsent(to, where);
                }
            }
        }

        return edges;
    }

    /**
     * @param edges the dependencies, as given by dependencies
     * @return one message per dependency that closes a cycle: the file and
     *         line of the dependency, then the path back to its package
     */
    static List<String> cycles(Map<String, Map<String, String>> edges) {
        List<String> messages = new ArrayList<>();

        for (Map.Entry<String, Map<String, String>> from : edges.entrySet()) {
            for (Map.Entry<String, String> to : from.getValue().entrySet()) {
                List<String> back = path(edges, to.getKey(), from.getKey());

                if (!back.isEmpty()) {
                    messages.add(to.getValue() + ": " + from.getKey() + " -> " + String.join(" -> ", back));
                }
            }
        }

        return messages;
    }

    // Shortest path of packages from start to goal, both included; empty
    // when goal cannot be reached
    private static List<String> path(Map<String, Map<String, String>> edges, String start, String goal) {
        Map<String, String> previous = new LinkedHashMap<>();
        Deque<String> queue = new ArrayDeque<>();
        Set<String> seen = new TreeSet<>();

        queue.add(start);
        seen.add(start);

        while (!queue.isEmpty()) {
            String current = queue.poll();

            if (current.equals(goal)) {
                List<String> path = new ArrayList<>();

                for (String step = goal; step != null; step = previous.get(step)) {
                    path.add(0, step);
                }

                return path;
            }

            for (String next : edges.getOrDefault(current, Map.of()).keySet()) {
                if (seen.add(next)) {
                    previous.put(next, current);
                    queue.add(next);
                }
            }
        }

        return List.of();
    }
}
