package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.world.Direction;
import org.junit.jupiter.api.Test;

/**
 * Tests for the Easter egg (issue #17): seven searches in a row on the Atrium's up staircase
 * reveal a note. It must trigger only then, only once, and change nothing else.
 */
class EasterEggTest {

    private static GameSession atrium() {
        return new GameSession(2L, new FixedFloorSource()
                .add("Atrium", "#######", "#<...>#", "#######")
                .add("Below", "#####", "#<..#", "#####"), "Tester");
    }

    private static void search(GameSession game, int times) {
        for (int i = 0; i < times; i++) {
            game.submit(new SearchCommand());
        }
    }

    private static long noteCount(GameSession game) {
        return game.messages().all().stream().filter(e -> e.text().equals(EasterEgg.NOTE)).count();
    }

    @Test
    void sevenSearchesOnTheAtriumStairsRevealTheNote() {
        GameSession game = atrium();

        search(game, EasterEgg.SEARCHES_NEEDED);

        assertTrue(game.easterEgg().found());
        assertEquals(1, noteCount(game));
    }

    @Test
    void sixSearchesAreNotEnough() {
        GameSession game = atrium();

        search(game, EasterEgg.SEARCHES_NEEDED - 1);

        assertFalse(game.easterEgg().found());
    }

    @Test
    void anyOtherActionResetsTheCount() {
        GameSession game = atrium();
        search(game, 4);
        game.submit(new WaitCommand());
        search(game, 4);

        assertFalse(game.easterEgg().found());
    }

    @Test
    void searchingElsewhereDoesNotCount() {
        GameSession game = atrium();
        game.submit(new MoveCommand(Direction.EAST));

        search(game, 10);

        assertFalse(game.easterEgg().found());
    }

    @Test
    void theNoteAppearsOnlyOncePerRun() {
        GameSession game = atrium();

        search(game, 3 * EasterEgg.SEARCHES_NEEDED);

        assertEquals(1, noteCount(game));
    }

    @Test
    void theEasterEggChangesNothingElse() {
        GameSession withEgg = atrium();
        GameSession without = atrium();
        search(withEgg, EasterEgg.SEARCHES_NEEDED);
        search(without, 3);
        without.submit(new WaitCommand());
        search(without, 3);

        assertEquals(without.turn(), withEgg.turn());
        assertEquals(without.player().hp(), withEgg.player().hp());
        assertEquals(without.player().gold(), withEgg.player().gold());
        assertEquals(without.player().inventory().size(), withEgg.player().inventory().size());
        assertEquals(without.render(), withEgg.render());
    }

    @Test
    void theEasterEggReplaysFromASave() {
        GameSession original = atrium();
        search(original, EasterEgg.SEARCHES_NEEDED);

        GameSession restored = atrium();
        for (String token : original.recording()) {
            CommandCodec.apply(restored, token);
        }

        assertTrue(restored.easterEgg().found());
    }
}
