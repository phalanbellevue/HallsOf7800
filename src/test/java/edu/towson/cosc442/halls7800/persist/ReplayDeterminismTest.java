package edu.towson.cosc442.halls7800.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import edu.towson.cosc442.halls7800.engine.CloseDoorCommand;
import edu.towson.cosc442.halls7800.engine.Command;
import edu.towson.cosc442.halls7800.engine.Difficulty;
import edu.towson.cosc442.halls7800.engine.DropCommand;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.engine.MoveCommand;
import edu.towson.cosc442.halls7800.engine.PickUpCommand;
import edu.towson.cosc442.halls7800.engine.SearchCommand;
import edu.towson.cosc442.halls7800.engine.StairsCommand;
import edu.towson.cosc442.halls7800.engine.ThrowCommand;
import edu.towson.cosc442.halls7800.engine.UseItemCommand;
import edu.towson.cosc442.halls7800.engine.WaitCommand;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.gen.GameFactory;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.world.Direction;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Regression tests for issue #7: a save is a list of actions, so replaying it must rebuild exactly
 * the same game. Runs use many kinds of commands chosen by a test-only random generator.
 */
class ReplayDeterminismTest {

    private static final int ACTIONS = 400;

    /** picks a varied but repeatable command. */
    private static Command randomCommand(Random choice) {
        int roll = choice.nextInt(100);
        Direction[] directions = Direction.values();
        if (roll < 55) {
            return new MoveCommand(directions[choice.nextInt(directions.length)]);
        } else if (roll < 62) {
            return new WaitCommand();
        } else if (roll < 68) {
            return new SearchCommand();
        } else if (roll < 73) {
            return new PickUpCommand();
        } else if (roll < 78) {
            return StairsCommand.descend();
        } else if (roll < 80) {
            return StairsCommand.ascend();
        } else if (roll < 86) {
            return new UseItemCommand(choice.nextInt(6));
        } else if (roll < 91) {
            return new ThrowCommand(choice.nextInt(6));
        } else if (roll < 94) {
            return new DropCommand(choice.nextInt(6));
        } else {
            return CloseDoorCommand.nearest();
        }
    }

    private static GameSession play(long seed, Difficulty difficulty, int actions) {
        GameSession game = GameFactory.newGame(seed, "Ada", difficulty);
        Random choice = new Random(seed * 31 + 7);
        for (int i = 0; i < actions; i++) {
            game.submit(randomCommand(choice));
        }
        return game;
    }

    /** everything a player could notice after loading a save. */
    static String snapshot(GameSession game) {
        StringBuilder s = new StringBuilder();
        s.append("phase=").append(game.phase())
                .append(" turn=").append(game.turn())
                .append(" depth=").append(game.depth())
                .append(" pos=").append(game.player().position())
                .append(" hp=").append(game.player().hp()).append('/').append(game.player().maxHp())
                .append(" gold=").append(game.player().gold())
                .append('\n');
        for (Item item : game.player().inventory().items()) {
            s.append("item ").append(item.describe(game.identification())).append('\n');
        }
        for (Monster m : game.monsters()) {
            s.append("monster ").append(m.name()).append(' ').append(m.position()).append(' ').append(m.hp()).append('\n');
        }
        s.append(game.render());
        return s.toString();
    }

    private static GameSession saveAndLoad(GameSession game) {
        return ReplayRunner.replay(RunRecord.parse(RunRecord.of(game).toText()));
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 4, 42, 61, 2024, 7800})
    void longMixedRunReplaysToTheSameState(long seed) {
        GameSession original = play(seed, Difficulty.GRADUATE, ACTIONS);

        assertEquals(snapshot(original), snapshot(saveAndLoad(original)));
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void everyDifficultyReplaysToTheSameState(Difficulty difficulty) {
        GameSession original = play(99, difficulty, ACTIONS);

        assertEquals(snapshot(original), snapshot(saveAndLoad(original)));
    }

    @Test
    void continuingAfterALoadMatchesNeverHavingSaved() {
        GameSession original = GameFactory.newGame(61, "Ada", Difficulty.GRADUATE);
        Random choice = new Random(12345);
        for (int i = 0; i < 200; i++) {
            original.submit(randomCommand(choice));
        }
        GameSession continued = saveAndLoad(original);

        for (int i = 0; i < 200; i++) {
            Command next = randomCommand(choice);
            original.submit(next);
            continued.submit(next);
        }

        assertEquals(snapshot(original), snapshot(continued));
        assertEquals(original.recording(), continued.recording());
    }

    @Test
    void replayingPartOfARecordMatchesTheGameAtThatPoint() {
        GameSession first150 = play(2024, Difficulty.GRADUATE, 150);
        GameSession full = play(2024, Difficulty.GRADUATE, ACTIONS);

        GameSession partial = ReplayRunner.replay(RunRecord.of(full), first150.recording().size());

        assertEquals(snapshot(first150), snapshot(partial));
    }

    @Test
    void sameSeedBuildsTheSameDungeon() {
        assertEquals(GameFactory.newGame(4, "Ada", Difficulty.GRADUATE).render(),
                GameFactory.newGame(4, "Ada", Difficulty.GRADUATE).render());
    }

    @Test
    void differentSeedsBuildDifferentRuns() {
        assertNotEquals(snapshot(play(1, Difficulty.GRADUATE, 50)), snapshot(play(2, Difficulty.GRADUATE, 50)));
    }
}
