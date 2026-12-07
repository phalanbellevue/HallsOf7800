package edu.towson.cosc442.halls7800.architecture;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.EvaluationResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Package cycles (issue #15). The inherited code already has cycles, for example
 * engine -> combat -> engine. Fixing them all is out of scope, so the known ones are listed in
 * src/test/resources/known-package-cycles.txt. This test fails if a change adds a new cycle, and
 * also if a listed cycle no longer exists, so the list only ever shrinks.
 *
 * <p>Only the slice names of each cycle are compared, not ArchUnit's full violation text. The full
 * text depends on the compiler (javac and the Eclipse compiler used by VS Code name generated
 * members differently), which made an earlier frozen-rule version fail for no real reason.
 */
class PackageCycleTest {

    private static final Path KNOWN = Path.of("src/test/resources/known-package-cycles.txt");
    private static final Pattern SLICE = Pattern.compile("Slice (\\w+)");

    private static Set<String> current;
    private static Set<String> known;

    @BeforeAll
    static void findCycles() throws IOException {
        JavaClasses classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("edu.towson.cosc442.halls7800");
        EvaluationResult result = slices().matching("edu.towson.cosc442.halls7800.(*)..")
                .should().beFreeOfCycles().evaluate(classes);
        current = new TreeSet<>();
        for (String detail : result.getFailureReport().getDetails()) {
            current.add(cycleName(detail));
        }
        known = new TreeSet<>();
        for (String line : Files.readAllLines(KNOWN)) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                known.add(trimmed);
            }
        }
    }

    /** turns ArchUnit's cycle description into "a -> b -> c -> a", starting at the alphabetically first slice. */
    static String cycleName(String detail) {
        StringBuilder header = new StringBuilder();
        for (String line : detail.split("\n")) {
            if (line.trim().matches("^\\d+\\..*")) {
                break;
            }
            header.append(line).append(' ');
        }
        List<String> names = new ArrayList<>();
        Matcher m = SLICE.matcher(header);
        while (m.find()) {
            names.add(m.group(1));
        }
        names.remove(names.size() - 1);
        Collections.rotate(names, -names.indexOf(Collections.min(names)));
        names.add(names.get(0));
        return String.join(" -> ", names);
    }

    @Test
    void noNewPackageCycles() {
        Set<String> added = new TreeSet<>(current);
        added.removeAll(known);
        assertTrue(added.isEmpty(), "New package cycles: " + added);
    }

    @Test
    void fixedCyclesAreRemovedFromTheKnownList() {
        Set<String> fixed = new TreeSet<>(known);
        fixed.removeAll(current);
        assertTrue(fixed.isEmpty(), "These cycles are gone; delete them from " + KNOWN + ": " + fixed);
    }
}
