package colorimetry_test.unit;

import colorimetry_test.utils.JavaSource;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Code style rules that can be read from the sources as text. A braced
 * body never shares the line of its declaration or condition; an empty
 * body is the only exception (CODE_STYLE, Braces and bodies). Array
 * initializers are not bodies and may stay on one line.
 */
class CodeStyleTests {
    private static final Path MAIN = Paths.get("src", "main", "java");
    private static final Path TEST = Paths.get("src", "test", "java");

    @Test
    void noBracedBodyOnOneLine() {
        List<String> violations = new ArrayList<>();

        for (Path root : List.of(MAIN, TEST)) {
            for (Path file : JavaSource.files(root)) {
                violations.addAll(oneLineBodies(file, JavaSource.code(JavaSource.read(file))));
            }
        }

        assertTrue(violations.isEmpty(), "braced body on the line of its declaration:\n" + String.join("\n", violations));
    }

    /**
     * @param file the file, for the messages
     * @param code its code view
     * @return one "file:line: text" message per opening body brace followed
     *         on its line by anything but the closing brace of an empty body
     */
    static List<String> oneLineBodies(Path file, String code) {
        List<String> violations = new ArrayList<>();
        String[] lines = code.split("\n", -1);

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];

            for (int at = line.indexOf('{'); at >= 0; at = line.indexOf('{', at + 1)) {
                if (opensBody(line.substring(0, at)) && !emptyOrEnding(line.substring(at + 1))) {
                    violations.add(file + ":" + (i + 1) + ": " + line.trim());
                }
            }
        }

        return violations;
    }

    // A brace after '=', ',', '{', '(', '[' or ']' starts an array
    // initializer or an annotation array; any other brace starts a body
    // (after ')', '->', a keyword such as else or try, or a type name)
    private static boolean opensBody(String before) {
        String text = before.trim();

        if (text.isEmpty()) {
            return false;
        }

        return "=,{([]".indexOf(text.charAt(text.length() - 1)) < 0;
    }

    private static boolean emptyOrEnding(String after) {
        String text = after.trim();

        return text.isEmpty() || text.startsWith("}");
    }
}
