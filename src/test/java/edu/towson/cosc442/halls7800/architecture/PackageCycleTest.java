package edu.towson.cosc442.halls7800.architecture;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.freeze.FreezingArchRule;

/**
 * Package cycles (issue #15). The inherited code already has cycles, for example
 * engine -> combat -> engine. Fixing them all is out of scope, so the rule is frozen: the
 * existing cycles are recorded in src/test/resources/archunit_store and the test fails only if a
 * change adds a new one. Fixed cycles drop out of the store automatically.
 */
@AnalyzeClasses(packages = "edu.towson.cosc442.halls7800", importOptions = ImportOption.DoNotIncludeTests.class)
class PackageCycleTest {

    @ArchTest
    static final ArchRule noNewPackageCycles = FreezingArchRule.freeze(
            slices().matching("edu.towson.cosc442.halls7800.(*)..").should().beFreeOfCycles());
}
