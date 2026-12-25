package colorimetry_test.utils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Java source files read as text, for the checks that read the code
 * itself (code style, package cycles). The code view blanks comments,
 * string literals and character literals with spaces, keeping every line
 * break and every column, so a position in it is a position in the file.
 */
public final class JavaSource {
    private JavaSource() {}

    /**
     * @param root a source root, such as src/main/java
     * @return every .java file under it, in path order
     */
    public static List<Path> files(Path root) {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(path -> path.toString().endsWith(".java")).sorted().collect(Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * @param file a source file
     * @return its text
     */
    public static String read(Path file) {
        try {
            return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Blanks comments, string literals and character literals with spaces,
     * keeping line breaks, so the result has the same lines and columns.
     *
     * @param text source text
     * @return the code view
     */
    public static String code(String text) {
        StringBuilder out = new StringBuilder(text.length());
        int i = 0;

        while (i < text.length()) {
            char c = text.charAt(i);
            char next = i + 1 < text.length() ? text.charAt(i + 1) : '\0';

            if (c == '/' && next == '/') {
                while (i < text.length() && text.charAt(i) != '\n') {
                    out.append(' ');
                    i++;
                }
            } else if (c == '/' && next == '*') {
                int end = text.indexOf("*/", i + 2);
                int stop = end < 0 ? text.length() : end + 2;

                i = blank(text, i, stop, out);
            } else if (c == '"' || c == '\'') {
                int j = i + 1;

                while (j < text.length() && text.charAt(j) != c && text.charAt(j) != '\n') {
                    j += text.charAt(j) == '\\' ? 2 : 1;
                }

                i = blank(text, i, Math.min(j + 1, text.length()), out);
            } else {
                out.append(c);
                i++;
            }
        }

        return out.toString();
    }

    /**
     * @param code a code view
     * @param position a position in it
     * @return the 1-based line of the position
     */
    public static int lineOf(String code, int position) {
        int line = 1;

        for (int i = 0; i < position; i++) {
            if (code.charAt(i) == '\n') {
                line++;
            }
        }

        return line;
    }

    // Appends spaces for text[from, to), keeping line breaks; returns to
    private static int blank(String text, int from, int to, StringBuilder out) {
        for (int i = from; i < to; i++) {
            out.append(text.charAt(i) == '\n' ? '\n' : ' ');
        }

        return to;
    }
}
