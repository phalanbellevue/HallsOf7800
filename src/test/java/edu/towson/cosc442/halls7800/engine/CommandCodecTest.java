package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.world.Direction;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests for {@link CommandCodec} (issue #12). Saves are lists of these tokens, so a corrupted save
 * must be rejected with a clear {@link IllegalArgumentException} instead of being misread or
 * crashing with an unrelated exception.
 */
class CommandCodecTest {

    private static GameSession game() {
        return new GameSession(1L, new FixedFloorSource().add("Room", "#####", "#@..#", "#####"), "Tester");
    }

    @Test
    void everyCommandSurvivesARoundTrip() {
        List<Command> commands = List.of(
                new MoveCommand(Direction.NORTH), new WaitCommand(), new SearchCommand(), new PickUpCommand(),
                StairsCommand.descend(), StairsCommand.ascend(), new CloseDoorCommand(Direction.EAST),
                new CloseDoorCommand(null), new DropCommand(3), new UseItemCommand(0), new ThrowCommand(17));
        for (Command c : commands) {
            assertEquals(c.encode(), CommandCodec.decode(c.encode()).encode());
        }
    }

    @Test
    void menuTokensDecodeToNull() {
        assertNull(CommandCodec.decode("BUY:2"));
        assertNull(CommandCodec.decode("SELL:0"));
        assertNull(CommandCodec.decode("PERK:TOUGHNESS"));
        assertNull(CommandCodec.decode("SHOP:CLOSE"));
    }

    @Test
    void surroundingWhitespaceIsIgnored() {
        assertEquals("M:WEST", CommandCodec.decode("  M:WEST \n").encode());
    }

    @ParameterizedTest(name = "decode \"{0}\" is rejected")
    @NullAndEmptySource
    @ValueSource(strings = {"Q", "M", "M:UP", "U", "U:x", "R:", "T:1.5", "S", "S:Q", "X", "X:SIDEWAYS"})
    void malformedCommandTokensAreRejected(String token) {
        assertThrows(IllegalArgumentException.class, () -> CommandCodec.decode(token));
    }

    @ParameterizedTest(name = "apply \"{0}\" is rejected")
    @ValueSource(strings = {"BUY", "BUY:x", "SELL", "SELL:", "PERK", "PERK:NOPE", "SHOP", "SHOP:OPEN"})
    void malformedMenuTokensAreRejected(String token) {
        GameSession game = game();

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> CommandCodec.apply(game, token));
        assertTrue(e.getMessage().contains(token));
    }

    @Test
    void applySubmitsCommands() {
        GameSession game = game();

        CommandCodec.apply(game, "M:EAST");

        assertEquals(1, game.turn());
    }
}
