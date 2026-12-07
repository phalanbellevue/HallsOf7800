package edu.towson.cosc442.halls7800.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.ACCESS_STANDARD_STREAMS;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import edu.towson.cosc442.halls7800.engine.Command;
import java.util.Random;

/**
 * Architecture rules checked with ArchUnit (issue #15). These turn design promises from the
 * README and AGENTS.md into tests, so CI fails if a change breaks them.
 */
@AnalyzeClasses(packages = "edu.towson.cosc442.halls7800", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String BASE = "edu.towson.cosc442.halls7800";

    /** every package except the JavaFX front end (ui, app). */
    private static final String[] GAME_RULES = {
        BASE + ".engine..", BASE + ".combat..", BASE + ".entity..", BASE + ".effect..",
        BASE + ".world..", BASE + ".gen..", BASE + ".item..", BASE + ".quest..",
        BASE + ".progression..", BASE + ".persist..", BASE + ".util.."
    };

    @ArchTest
    static final ArchRule gameRulesDoNotUseJavaFx = noClasses()
            .that().resideInAnyPackage(GAME_RULES)
            .should().dependOnClassesThat().resideInAnyPackage("javafx..")
            .because("the README says the game rules have no JavaFX dependency");

    @ArchTest
    static final ArchRule gameRulesDoNotDependOnTheFrontEnd = noClasses()
            .that().resideInAnyPackage(GAME_RULES)
            .should().dependOnClassesThat().resideInAnyPackage(BASE + ".ui..", BASE + ".app..")
            .because("the user interface reads game state; the game must not depend on it");

    @ArchTest
    static final ArchRule gameRulesUseOnlySeededRandomness = noClasses()
            .that().resideInAnyPackage(GAME_RULES)
            .should().dependOnClassesThat().areAssignableTo(Random.class)
            .orShould().callMethod(Math.class, "random")
            .because("all randomness must come from the seeded Rng streams or seeds stop being repeatable");

    @ArchTest
    static final ArchRule gameRulesDoNotReadTheClock = noClasses()
            .that().resideInAnyPackage(GAME_RULES)
            .should().callMethod(System.class, "currentTimeMillis")
            .orShould().callMethod(System.class, "nanoTime")
            .orShould().dependOnClassesThat().resideInAPackage("java.time..")
            .because("game results must depend only on the seed and the recorded actions");

    @ArchTest
    static final ArchRule gameRulesDoNotPrint = noClasses()
            .that().resideInAnyPackage(GAME_RULES)
            .should(ACCESS_STANDARD_STREAMS)
            .because("the game reports through the message log, not the console");

    @ArchTest
    static final ArchRule utilDependsOnNothingInTheGame = noClasses()
            .that().resideInAPackage(BASE + ".util..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    BASE + ".engine..", BASE + ".combat..", BASE + ".entity..", BASE + ".effect..",
                    BASE + ".world..", BASE + ".gen..", BASE + ".item..", BASE + ".quest..",
                    BASE + ".progression..", BASE + ".persist..", BASE + ".ui..", BASE + ".app..")
            .because("util is the bottom layer");

    @ArchTest
    static final ArchRule worldDependsOnlyOnUtil = noClasses()
            .that().resideInAPackage(BASE + ".world..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    BASE + ".engine..", BASE + ".combat..", BASE + ".entity..", BASE + ".effect..",
                    BASE + ".gen..", BASE + ".item..", BASE + ".quest..",
                    BASE + ".progression..", BASE + ".persist..", BASE + ".ui..", BASE + ".app..")
            .because("the map model sits just above util and must stay reusable and easy to test");

    @ArchTest
    static final ArchRule commandsLiveInEngine = classes()
            .that().implement(Command.class)
            .should().resideInAPackage(BASE + ".engine")
            .andShould().haveSimpleNameEndingWith("Command")
            .because("CommandCodec and the replay system expect every command in one place");
}
