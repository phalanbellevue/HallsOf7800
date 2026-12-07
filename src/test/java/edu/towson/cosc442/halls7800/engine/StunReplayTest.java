package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Trap;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Regression tests for issue #2 (BUGS.md #4): commands given while stunned must be recorded,
 * or replaying a save shifts every later action by one turn.
 */
class StunReplayTest {

    private static GameSession newGameWithSnare() {
        GameSession game = new GameSession(5L, new FixedFloorSource().add("Hall",
                "##########",
                "#@.......#",
                "##########"), "Tester");
        game.contents().addTrap(new Position(2, 1), new Trap(Trap.Type.SNARE, false));
        return game;
    }

    private static GameSession replay(List<String> recording) {
        GameSession restored = newGameWithSnare();
        for (String token : recording) {
            CommandCodec.apply(restored, token);
        }
        return restored;
    }

    @Test
    void commandGivenWhileStunnedIsRecorded() {
        GameSession game = newGameWithSnare();
        game.player().applyEffect(EffectType.STUNNED, 2, 0);

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(List.of("M:EAST"), game.recording());
    }

    @Test
    void runWithSnareReplaysToTheSameState() {
        GameSession original = newGameWithSnare();
        for (int i = 0; i < 5; i++) {
            original.submit(new MoveCommand(Direction.EAST));
        }

        GameSession restored = replay(original.recording());

        assertEquals(original.turn(), restored.turn());
        assertEquals(original.player().position(), restored.player().position());
        assertEquals(original.player().hp(), restored.player().hp());
        assertEquals(original.render(), restored.render());
    }
}
