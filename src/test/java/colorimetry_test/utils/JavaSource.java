package colorimetry_test.utils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Java source files read as text, for the checks that read the code
 * itself (code style, package cycles). The code view blanks comments,
 * string literals and character literals with spaces, keeping every line
 * break and every column, so a position in it is a position in the file.
 * The comment spans and the view with literals masked serve the checks of
 * comments and of spacing.
 */
public final class JavaSource {
    private static final int COMMENT = 0;
    private static final int LITERAL = 1;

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
        StringBuilder out = new StringBuilder(text);

        for (int[] span : spans(text)) {
            fill(out, span[1], span[2], ' ');
        }

        return out.toString();
    }

    /**
     * @param text source text
     * @return the [start, end) offsets of every comment, its delimiters
     *         included, in order
     */
    public static List<int[]> comments(String text) {
        List<int[]> comments = new ArrayList<>();

        for (int[] span : spans(text)) {
            if (span[0] == COMMENT) {
                comments.add(new int[] {span[1], span[2]});
            }
        }

        return comments;
    }

    /**
     * Replaces the characters of string and character literals, quotes
     * included, with 'x', and keeps comments and code, so a run of spaces
     * in the result is never inside a literal.
     *
     * @param text source text
     * @return the text with literals masked, same lines and columns
     */
    public static String literalsMasked(String text) {
        StringBuilder out = new StringBuilder(text);

        for (int[] span : spans(text)) {
            if (span[0] == LITERAL) {
                fill(out, span[1], span[2], 'x');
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

    /**
     * Splits the text into comments and literals: a // comment runs to the
     * end of its line, a block comment to its closing delimiter, and a
     * string or character literal to its closing quote or the end of the
     * line, past escaped characters.
     *
     * @param text source text
     * @return one {kind, start, end} per comment (COMMENT) or literal
     *         (LITERAL), in order
     */
    private static List<int[]> spans(String text) {
        List<int[]> spans = new ArrayList<>();
        int i = 0;

        while (i < text.length()) {
            char c = text.charAt(i);
            char next = i + 1 < text.length() ? text.charAt(i + 1) : '\0';
            int end;

            if (c == '/' && next == '/') {
                int newline = text.indexOf('\n', i);
                end = newline < 0 ? text.length() : newline;
                spans.add(new int[] {COMMENT, i, end});
            } else if (c == '/' && next == '*') {
                int close = text.indexOf("*/", i + 2);
                end = close < 0 ? text.length() : close + 2;
                spans.add(new int[] {COMMENT, i, end});
            } else if (c == '"' || c == '\'') {
                int j = i + 1;

                while (j < text.length() && text.charAt(j) != c && text.charAt(j) != '\n') {
                    j += text.charAt(j) == '\\' ? 2 : 1;
                }

                end = Math.min(j + 1, text.length());
                spans.add(new int[] {LITERAL, i, end});
            } else {
                end = i + 1;
            }

            i = end;
        }

        return spans;
    }

    // Sets out[from, to) to the filler, keeping line breaks
    private static void fill(StringBuilder out, int from, int to, char filler) {
        for (int i = from; i < to; i++) {
            if (out.charAt(i) != '\n') {
                out.setCharAt(i, filler);
            }
        }
    }
}
