package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.world.Direction;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Trap;
import org.junit.jupiter.api.Test;

/** Regression tests for issue #6 (BUGS.md #5): a trapdoor must not drop the player past a living guardian. */
class TrapdoorGuardianTest {

    private static GameSession newGameWithTrapdoor() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Guardian floor",
                        "##########",
                        "#@.....#.#",
                        "##########")
                .add("Below", "#####", "#<..#", "#####")
                .add("Bottom", "#####", "#<..#", "#####");
        GameSession game = new GameSession(9L, source, "Tester");
        game.contents().addTrap(new Position(2, 1), new Trap(Trap.Type.TRAPDOOR, true));
        return game;
    }

    @Test
    void trapdoorDoesNotOpenWhileGuardianLives() {
        GameSession game = newGameWithTrapdoor();
        game.addMonster(new Monster(MonsterType.SPAGHETTI_HYDRA, new Position(8, 1), true));

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(0, game.depth());
    }

    @Test
    void trapdoorDropsPlayerWhenNoGuardian() {
        GameSession game = newGameWithTrapdoor();

        game.submit(new MoveCommand(Direction.EAST));

        assertEquals(1, game.depth());
    }
}
