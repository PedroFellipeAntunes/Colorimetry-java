package colorimetry_test.unit;

import colorimetry_test.utils.JavaSource;
import colorimetry_test.utils.PublicApi;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The public API equals the baseline of the last release in
 * src/test/resources/api/public-api.txt: no public type or public or
 * protected member is added, removed or changed. An intended change
 * regenerates the baseline with PublicApi, as a change of results rewrites
 * the golden snapshot on purpose.
 */
class PublicApiTests {
    @Test
    void apiEqualsTheBaseline() throws IOException {
        List<String> baseline = Files.readAllLines(PublicApi.BASELINE, StandardCharsets.UTF_8);
        List<String> differences = differences(baseline, PublicApi.lines());

        assertTrue(differences.isEmpty(), "public API differs from " + PublicApi.BASELINE + ":\n" + String.join("\n", differences));
    }

    /**
     * @param baseline the baseline file's lines, comments included
     * @param current the build's API lines
     * @return one message per baseline line missing from the build (with
     *         its line in the baseline) and per build line missing from the
     *         baseline (with the source file and line that declares it)
     */
    static List<String> differences(List<String> baseline, List<String> current) {
        List<String> messages = new ArrayList<>();
        Set<String> currentSet = new HashSet<>(current);
        Set<String> baselineSet = new HashSet<>(baseline);
        String type = "";

        for (int i = 0; i < baseline.size(); i++) {
            String line = baseline.get(i);

            if (!line.startsWith("#") && !currentSet.contains(line)) {
                messages.add(PublicApi.BASELINE + ":" + (i + 1) + ": removed or changed: " + line.trim());
            }
        }

        for (String line : current) {
            if (!line.startsWith(" ")) {
                type = typeName(line);
            }

            if (!baselineSet.contains(line)) {
                messages.add(location(type, line) + ": not in the baseline: " + line.trim());
            }
        }

        return messages;
    }

    // The class name in a type line: the last word before extends or
    // implements, without type parameters
    private static String typeName(String typeLine) {
        String head = typeLine.split(" (extends|implements) ")[0].replaceAll("<.*", "");

        return head.substring(head.lastIndexOf(' ') + 1);
    }

    // "file:line" of the declaration: the first line of the type's source
    // that names the member (or the type), or line 1
    private static String location(String type, String line) {
        Path file = PublicApi.sourceOf(type);
        String code = JavaSource.code(JavaSource.read(file));
        String name = memberName(type, line);
        Matcher found = Pattern.compile("\\b" + Pattern.quote(name) + "\\b").matcher(code);
        int position = found.find() ? found.start() : 0;

        return file + ":" + JavaSource.lineOf(code, position);
    }

    // The simple name of the member a line declares (the type's simple
    // name for a type line or a constructor)
    private static String memberName(String type, String line) {
        if (!line.startsWith(" ")) {
            return type.substring(type.lastIndexOf('.') + 1);
        }

        String declaration = line.replaceAll("\\(.*", "");
        String qualified = declaration.substring(declaration.lastIndexOf(' ') + 1);

        return qualified.substring(qualified.lastIndexOf('.') + 1);
    }
}
