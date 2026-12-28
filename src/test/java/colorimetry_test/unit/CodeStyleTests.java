package colorimetry_test.unit;

import colorimetry_test.utils.JavaSource;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Code style rules that can be read from the sources as text. A braced
 * body never shares the line of its declaration or condition; an empty
 * body is the only exception (CODE_STYLE, Braces and bodies). Array
 * initializers are not bodies and may stay on one line.
 *
 * Nothing is aligned in columns (CODE_STYLE, Spacing and alignment): no
 * line holds two or more spaces or tabs between two other characters, in
 * code or in comments. Exceptions: the leading indentation, which in a
 * comment line includes the spaces after its leading '*' or '//' (list
 * items and continuation lines), and the content of string and character
 * literals.
 *
 * No dash joins clauses in a comment (CODE_STYLE, Dashes). A hyphen between
 * spaces reads the same as a minus sign, so the test flags the forms a
 * connector takes: "--" between spaces anywhere in a comment, and " - "
 * after a single leading term followed by a lowercase word, as in
 * "NONE - no validation". Exceptions: a minus sign in a formula, which
 * neither form matches, and text in double quotes in a comment, such as a
 * cited source title, which keeps the source's punctuation.
 *
 * No file holds more than 400 lines of code (CODE_STYLE, Files and
 * classes). A line counts when anything but whitespace is left on it once
 * its comments are blanked: comment lines and blank lines do not count, and
 * a line of code with a trailing comment does.
 */
class CodeStyleTests {
    private static final Path MAIN = Paths.get("src", "main", "java");
    private static final Path TEST = Paths.get("src", "test", "java");

    // Two or more spaces or tabs between two other characters
    private static final Pattern PADDING = Pattern.compile("\\S[ \\t]{2,}\\S");

    // A comment line's leading indentation, its '*', '/*', '/**' or '//' marker and the spaces after it
    private static final Pattern COMMENT_INDENT = Pattern.compile("^\\s*(/\\*\\*?|\\*(?!/)|//)?\\s*");

    // "--" between spaces or at a line's edge
    private static final Pattern DOUBLE_HYPHEN = Pattern.compile("(^|\\s)--(\\s|$)");

    // A single term at the start of a comment line, " - " and a lowercase word: "NONE - no validation"
    private static final Pattern TERM_HYPHEN = Pattern.compile("^\\s*(/\\*\\*?|\\*|//)?\\s*[A-Za-z][\\w.()\\[\\]']*\\s+-\\s+[a-z]{2,}\\b");

    // Most lines of code a file may hold, comments and blank lines left out
    private static final int MAX_CODE_LINES = 400;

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

    @Test
    void noColumnAlignment() {
        List<String> violations = new ArrayList<>();

        for (Path root : List.of(MAIN, TEST)) {
            for (Path file : JavaSource.files(root)) {
                violations.addAll(alignedLines(file.toString(), JavaSource.read(file)));
            }
        }

        assertTrue(violations.isEmpty(), "spaces aligning columns:\n" + String.join("\n", violations));
    }

    @Test
    void noDashConnectorInComments() {
        List<String> violations = new ArrayList<>();

        for (Path root : List.of(MAIN, TEST)) {
            for (Path file : JavaSource.files(root)) {
                violations.addAll(dashConnectors(file.toString(), JavaSource.read(file)));
            }
        }

        assertTrue(violations.isEmpty(), "dash used as a connector in a comment:\n" + String.join("\n", violations));
    }

    // Each rule flags its planted cases and passes the allowed forms beside them
    @Test
    void noFileOverTheCodeLineLimit() {
        List<String> violations = new ArrayList<>();

        for (Path root : List.of(MAIN, TEST)) {
            for (Path file : JavaSource.files(root)) {
                int lines = codeLines(JavaSource.read(file));

                if (lines > MAX_CODE_LINES) {
                    violations.add(file + ": " + lines + " lines of code");
                }
            }
        }

        assertTrue(violations.isEmpty(), "file over " + MAX_CODE_LINES + " lines of code, comments and blank lines left out:\n" + String.join("\n", violations));
    }

    @Test
    void rulesFlagPlantedCases() {
        String aligned = String.join("\n",
                "class A {",
                "    int a = 1;  // two spaces before a comment",
                "    int bb  = 2;",
                "    String s = \"two  spaces in a literal\";",
                "    char c = ' ';",
                "    /**",
                "     *   item: indented after the star",
                "     * @param x long text",
                "     *         continued",
                "     * name()        description",
                "     */",
                "}");

        assertEquals(List.of("A:2: int a = 1;  // two spaces before a comment", "A:3: int bb  = 2;", "A:10: * name()        description"), alignedLines("A", aligned));

        String dashes = String.join("\n",
                "/**",
                " * NONE    - no validation.",
                " * ERROR - throws on invalid input.",
                " *   get(i) -- raw value",
                " * C = max - min, and 1 - Pearson correlation coefficient.",
                " * Source: \"Okhsv and Okhsl - Two new color spaces\" and \"Signal",
                " *         -- NTSC for Studio\" (a cited title).",
                " */",
                "class B {",
                "    int x = 1 - 2; // x = 1 - 2, as written",
                "    String s = \"a -- b\";",
                "    // Hue - the angle",
                "}");

        assertEquals(List.of("B:2: * NONE    - no validation.", "B:3: * ERROR - throws on invalid input.", "B:4: *   get(i) -- raw value", "B:12: // Hue - the angle"), dashConnectors("B", dashes));

        String counted = String.join("\n",
                "/** Javadoc */",
                "class C {",
                "",
                "    // a comment line",
                "    int a = 1; // code with a trailing comment",
                "    /* a block",
                "       comment */ int b = 2;",
                "    String s = \"// not a comment\";",
                "}");

        assertEquals(5, codeLines(counted));
    }

    /**
     * @param file the file name, for the messages
     * @param text its text
     * @return one "file:line: text" message per line with two or more spaces
     *         or tabs between other characters, outside the leading
     *         indentation (with a comment marker and its spaces) and
     *         outside literals
     */
    static List<String> alignedLines(String file, String text) {
        List<String> violations = new ArrayList<>();
        String[] masked = JavaSource.literalsMasked(text).split("\n", -1);
        String[] lines = text.split("\n", -1);

        for (int i = 0; i < masked.length; i++) {
            String body = COMMENT_INDENT.matcher(masked[i]).replaceFirst("");

            if (PADDING.matcher(body).find()) {
                violations.add(file + ":" + (i + 1) + ": " + lines[i].trim());
            }
        }

        return violations;
    }

    /**
     * @param file the file name, for the messages
     * @param text its text
     * @return one "file:line: text" message per comment line with "--"
     *         between spaces or a "term - description" entry, text in
     *         double quotes left out
     */
    static List<String> dashConnectors(String file, String text) {
        List<String> violations = new ArrayList<>();
        StringBuilder comments = new StringBuilder(text.replaceAll("[^\n]", " "));

        for (int[] span : JavaSource.comments(text)) {
            boolean quoted = false;

            for (int i = span[0]; i < span[1]; i++) {
                char c = text.charAt(i);
                quoted = c == '"' ? !quoted : quoted;

                if (c != '\n') {
                    comments.setCharAt(i, quoted || c == '"' ? 'x' : c);
                }
            }
        }

        String[] view = comments.toString().split("\n", -1);
        String[] lines = text.split("\n", -1);

        for (int i = 0; i < view.length; i++) {
            if (DOUBLE_HYPHEN.matcher(view[i]).find() || TERM_HYPHEN.matcher(view[i]).find()) {
                violations.add(file + ":" + (i + 1) + ": " + lines[i].trim());
            }
        }

        return violations;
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

    /**
     * @param text source text
     * @return the lines with anything but whitespace once the comments are
     *         blanked
     */
    static int codeLines(String text) {
        StringBuilder code = new StringBuilder(text);

        for (int[] span : JavaSource.comments(text)) {
            for (int i = span[0]; i < span[1]; i++) {
                if (code.charAt(i) != '\n') {
                    code.setCharAt(i, ' ');
                }
            }
        }

        int lines = 0;

        for (String line : code.toString().split("\n", -1)) {
            if (!line.isBlank()) {
                lines++;
            }
        }

        return lines;
    }
}
