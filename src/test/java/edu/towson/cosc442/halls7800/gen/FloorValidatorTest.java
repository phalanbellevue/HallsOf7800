package edu.towson.cosc442.halls7800.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.FloorParser;
import edu.towson.cosc442.halls7800.world.Room;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link FloorValidator} (issue #11). The generator only ever produced valid floors, so
 * no test had shown that each rule actually rejects a bad one.
 */
class FloorValidatorTest {

    private final FloorValidator validator = new FloorValidator();

    private static Floor floor(String... rows) {
        return FloorParser.parse("Test", 1, rows);
    }

    private static boolean mentions(List<String> problems, String text) {
        return problems.stream().anyMatch(p -> p.contains(text));
    }

    @Test
    void goodFloorHasNoProblems() {
        assertEquals(List.of(), validator.validate(floor("#######", "#<...>#", "#######"), true));
    }

    @Test
    void entranceMustBeAnUpStaircase() {
        List<String> problems = validator.validate(floor("#######", "#@...>#", "#######"), true);

        assertEquals(List.of("entrance is not an up staircase"), problems);
    }

    @Test
    void exitIsOnlyRequiredWhenAsked() {
        Floor noExit = floor("#######", "#<....#", "#######");

        assertTrue(mentions(validator.validate(noExit, true), "exit is not a down staircase"));
        assertEquals(List.of(), validator.validate(noExit, false));
    }

    @Test
    void openTilesOnTheBorderAreRejected() {
        assertTrue(mentions(validator.validate(floor("#######", "#<...>.", "#######"), true), "border"));
        assertTrue(mentions(validator.validate(floor("###.###", "#<...>#", "#######"), true), "border"));
        assertTrue(mentions(validator.validate(floor("#######", "+<...>#", "#######"), true), "border"));
        assertTrue(mentions(validator.validate(floor("#######", "#<...>#", "#####+#"), true), "border"));
    }

    @Test
    void exitMustBeReachable() {
        List<String> problems = validator.validate(floor("#######", "#<.#.>#", "#######"), true);

        assertTrue(mentions(problems, "exit is unreachable"));
    }

    @Test
    void walledOffRoomIsRejectedUnlessItIsAVault() {
        Floor f = floor(
                "#########",
                "#<..>#..#",
                "#########");
        Room sealed = new Room(3, 6, 1, 2, 1);
        f.addRoom(sealed);

        assertTrue(mentions(validator.validate(f, true), "room 3 is unreachable"));

        sealed.setRole(Room.Role.VAULT);
        assertEquals(List.of(), validator.validate(f, true));
    }

    @Test
    void floorNeedsTwelvePercentOpenGround() {
        Floor enough = floor("##########", "#<....>###", "##########", "##########", "##########");
        Floor tooLittle = floor("##########", "#<...>####", "##########", "##########", "##########");

        assertEquals(List.of(), validator.validate(enough, true));
        assertTrue(mentions(validator.validate(tooLittle, true), "only 5 open tiles"));
    }
}
