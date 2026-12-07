package edu.towson.cosc442.halls7800.engine;

import edu.towson.cosc442.halls7800.world.Terrain;

/**
 * A small hidden surprise (issue #17). Searching seven times in a row (one for each "7" in 7800...
 * roughly) while standing on the Atrium's up staircase turns up a note left by the testers.
 *
 * <p>It only adds a message, once per run, and draws no random numbers, so it can't change how a
 * run plays out or how a save replays.
 */
public final class EasterEgg {

    /** Searches in a row needed to find the note. */
    public static final int SEARCHES_NEEDED = 7;
    /** The note's text. */
    public static final String NOTE = "Taped under the staircase railing you find a sticky note: "
            + "\"If you can read this, the tests passed. Go Tigers! -- the testers of YR 7800\"";

    private int searches;
    private boolean found;

    /**
     * Updates the search count after the player acts.
     *
     * @param session the game
     * @param command what the player did
     * @param result how it went; rejected commands are ignored
     */
    void afterCommand(GameSession session, Command command, CommandResult result) {
        if (!result.performed()) {
            return;
        }
        boolean onAtriumStairs = session.depth() == GameRules.HUB_DEPTH
                && session.floor().terrainAt(session.player().position()) == Terrain.STAIRS_UP;
        if (command instanceof SearchCommand && onAtriumStairs) {
            searches++;
            if (searches == SEARCHES_NEEDED && !found) {
                found = true;
                session.message(NOTE);
            }
        } else {
            searches = 0;
        }
    }

    /** @return {@code true} once the note has been found this run */
    public boolean found() {
        return found;
    }
}
