package edu.towson.cosc442.halls7800.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for the {@link MonsterAi} state machine (issue #9). Each test builds a small hand-drawn
 * floor and scripts the random rolls, so every branch is reached on purpose.
 */
class MonsterAiTest {

    /** open room, player in the top-left corner. */
    private static final String[] ROOM = {
        "############",
        "#@.........#",
        "#..........#",
        "#..........#",
        "############"
    };

    private static GameSession game(String... layout) {
        return new GameSession(3L, new FixedFloorSource().add("Test", layout), "Tester");
    }

    private static Monster place(GameSession game, MonsterType type, int x, int y, boolean asleep) {
        Monster m = new Monster(type, new Position(x, y), asleep);
        game.addMonster(m);
        return m;
    }

    private static Monster hunter(GameSession game, MonsterType type, int x, int y) {
        Monster m = place(game, type, x, y, false);
        m.setState(Monster.State.HUNTING);
        m.setLastKnownPlayerPosition(game.player().position());
        return m;
    }

    /** a combat roll that always hits for minimum damage with no armor reduction. */
    private static ScriptedRng sureHit() {
        return new ScriptedRng(0, 99, 0, 0, 0, 0);
    }

    private static int distance(Monster m, GameSession game) {
        return m.position().distanceTo(game.player().position());
    }

    // ----- perception -----

    @Test
    void seesPlayerInRangeWithClearLine() {
        GameSession g = game(ROOM);
        Monster rat = place(g, MonsterType.GIANT_RAT, 5, 1, false);

        assertTrue(MonsterAi.canSee(rat, g.player(), g.floor()));
    }

    @Test
    void cannotSeeThroughWalls() {
        GameSession g = game("#########", "#@..#...#", "#########");
        Monster rat = place(g, MonsterType.GIANT_RAT, 6, 1, false);

        assertFalse(MonsterAi.canSee(rat, g.player(), g.floor()));
    }

    @Test
    void cannotSeeBeyondPerceptionRange() {
        GameSession g = game("#############", "#@..........#", "#############");
        Monster atEdge = place(g, MonsterType.GIANT_RAT, 1 + MonsterAi.PERCEPTION_RANGE, 1, false);
        Monster tooFar = place(g, MonsterType.GIANT_RAT, 2 + MonsterAi.PERCEPTION_RANGE, 1, false);

        assertTrue(MonsterAi.canSee(atEdge, g.player(), g.floor()));
        assertFalse(MonsterAi.canSee(tooFar, g.player(), g.floor()));
    }

    // ----- sleeping -----

    @ParameterizedTest(name = "distance {0}, roll {1} -> wakes {2}")
    @CsvSource({
        "3, 24, true",
        "3, 25, false",
        "2, 59, true",
        "2, 60, false"
    })
    void sleepingMonsterWakeChanceDependsOnDistance(int dist, int roll, boolean wakes) {
        GameSession g = game(ROOM);
        Monster rat = place(g, MonsterType.GIANT_RAT, 1 + dist, 1, true);
        g.setRng(RandomStream.AI, new ScriptedRng(roll));

        MonsterAi.takeTurn(rat, g);

        assertEquals(wakes ? Monster.State.HUNTING : Monster.State.SLEEPING, rat.state());
    }

    @Test
    void ambusherOnlyWakesWhenAdjacent() {
        GameSession g = game(ROOM);
        Monster lurker = place(g, MonsterType.ROOTKIT_LURKER, 3, 1, false);

        MonsterAi.takeTurn(lurker, g);
        assertEquals(Monster.State.SLEEPING, lurker.state());

        lurker.setPosition(new Position(2, 1));
        MonsterAi.takeTurn(lurker, g);
        assertEquals(Monster.State.HUNTING, lurker.state());
    }

    @Test
    void sleepingBossAlwaysWakesWhenItSeesThePlayer() {
        GameSession g = game(ROOM);
        Monster hydra = place(g, MonsterType.SPAGHETTI_HYDRA, 5, 2, true);

        MonsterAi.takeTurn(hydra, g);

        assertEquals(Monster.State.HUNTING, hydra.state());
    }

    // ----- wandering and hunting -----

    @Test
    void wanderingMonsterThatSeesPlayerStartsHuntingAndApproaches() {
        GameSession g = game(ROOM);
        Monster rat = place(g, MonsterType.GIANT_RAT, 4, 1, false);
        int before = distance(rat, g);

        MonsterAi.takeTurn(rat, g);

        assertEquals(Monster.State.HUNTING, rat.state());
        assertEquals(before - 1, distance(rat, g));
    }

    @Test
    void adjacentHunterAttacksThePlayer() {
        GameSession g = game(ROOM);
        Monster rat = hunter(g, MonsterType.GIANT_RAT, 2, 1);
        g.setRng(RandomStream.COMBAT, sureHit());
        int hp = g.player().hp();

        MonsterAi.takeTurn(rat, g);

        assertTrue(g.player().hp() < hp);
        assertEquals(new Position(2, 1), rat.position());
    }

    @Test
    void rangedMonsterShootsFromADistance() {
        GameSession g = game(ROOM);
        Monster bolter = hunter(g, MonsterType.RECURSIVE_BOLTER, 4, 1);
        g.setRng(RandomStream.COMBAT, sureHit());
        int hp = g.player().hp();

        MonsterAi.takeTurn(bolter, g);

        assertTrue(g.player().hp() < hp);
        assertEquals(new Position(4, 1), bolter.position());
    }

    @Test
    void hunterThatReachesLastKnownSpotWithoutSeeingPlayerGivesUp() {
        GameSession g = game("#########", "#@..#...#", "#########");
        Monster rat = place(g, MonsterType.GIANT_RAT, 6, 1, false);
        rat.setState(Monster.State.HUNTING);
        rat.setLastKnownPlayerPosition(new Position(6, 1));

        MonsterAi.takeTurn(rat, g);

        assertEquals(Monster.State.WANDERING, rat.state());
        assertNull(rat.lastKnownPlayerPosition());
    }

    @Test
    void hunterWithNoLeadStartsWandering() {
        GameSession g = game("#########", "#@..#...#", "#########");
        Monster rat = place(g, MonsterType.GIANT_RAT, 6, 1, false);
        rat.setState(Monster.State.HUNTING);

        MonsterAi.takeTurn(rat, g);

        assertEquals(Monster.State.WANDERING, rat.state());
    }

    // ----- doors -----

    @Test
    void monsterOpensAClosedDoorInItsWay() {
        GameSession g = game("#########", "#@..+...#", "#########");
        Monster rat = hunter(g, MonsterType.GIANT_RAT, 5, 1);

        MonsterAi.takeTurn(rat, g);

        assertEquals(Terrain.DOOR_OPEN, g.floor().terrainAt(new Position(4, 1)));
        assertEquals(new Position(5, 1), rat.position());
    }

    @Test
    void noDoorsMonsterCannotGetThroughADoor() {
        GameSession g = game("#########", "#@..+...#", "#########");
        Monster ooze = hunter(g, MonsterType.MEMORY_LEAK_OOZE, 5, 1);

        MonsterAi.takeTurn(ooze, g);

        assertEquals(Terrain.DOOR_CLOSED, g.floor().terrainAt(new Position(4, 1)));
        assertEquals(new Position(5, 1), ooze.position());
    }

    // ----- fleeing -----

    @Test
    void badlyHurtFleeingMonsterRunsAway() {
        GameSession g = game(ROOM);
        Monster sprite = hunter(g, MonsterType.SYNTAX_ERROR_SPRITE, 4, 2);
        sprite.takeDamage(sprite.maxHp() - sprite.maxHp() * MonsterAi.FLEE_HP_PERCENT / 100);
        int before = distance(sprite, g);

        MonsterAi.takeTurn(sprite, g);

        assertEquals(Monster.State.FLEEING, sprite.state());
        assertTrue(distance(sprite, g) > before);
    }

    @Test
    void monsterWithoutFleesTraitFightsOnWhenHurt() {
        GameSession g = game(ROOM);
        Monster rat = hunter(g, MonsterType.GIANT_RAT, 4, 2);
        rat.takeDamage(rat.maxHp() - 1);

        MonsterAi.takeTurn(rat, g);

        assertEquals(Monster.State.HUNTING, rat.state());
    }

    @Test
    void recoveredFleeingMonsterTurnsToFight() {
        GameSession g = game(ROOM);
        Monster sprite = hunter(g, MonsterType.SYNTAX_ERROR_SPRITE, 6, 2);
        sprite.setState(Monster.State.FLEEING);

        MonsterAi.takeTurn(sprite, g);

        assertEquals(Monster.State.HUNTING, sprite.state());
    }

    @Test
    void cornoredFleeingMonsterFightsAfterMaxFleeTurns() {
        GameSession g = game(ROOM);
        Monster sprite = hunter(g, MonsterType.SYNTAX_ERROR_SPRITE, 10, 3);
        sprite.takeDamage(sprite.maxHp() - 1);
        sprite.setState(Monster.State.FLEEING);

        for (int i = 0; i < MonsterAi.MAX_FLEE_TURNS; i++) {
            MonsterAi.takeTurn(sprite, g);
        }
        assertEquals(Monster.State.FLEEING, sprite.state());

        MonsterAi.takeTurn(sprite, g);
        assertEquals(Monster.State.HUNTING, sprite.state());
    }

    @Test
    void frightenedMonsterFleesAndFearWearsOff() {
        GameSession g = game(ROOM);
        Monster rat = hunter(g, MonsterType.GIANT_RAT, 4, 2);
        rat.frighten(10);
        int before = distance(rat, g);

        MonsterAi.takeTurn(rat, g);

        assertEquals(9, rat.fearTurns());
        assertTrue(distance(rat, g) > before);
    }

    // ----- special traits and effects -----

    @Test
    void stationaryMonsterNeverActs() {
        GameSession g = game(ROOM);
        Monster dummy = hunter(g, MonsterType.TRAINING_DUMMY, 2, 1);
        int hp = g.player().hp();

        MonsterAi.takeTurn(dummy, g);

        assertEquals(new Position(2, 1), dummy.position());
        assertEquals(hp, g.player().hp());
    }

    @Test
    void stunnedMonsterLosesItsTurn() {
        GameSession g = game(ROOM);
        Monster rat = hunter(g, MonsterType.GIANT_RAT, 2, 1);
        rat.applyEffect(EffectType.STUNNED, 3, 0);
        int hp = g.player().hp();

        MonsterAi.takeTurn(rat, g);

        assertEquals(hp, g.player().hp());
    }

    @ParameterizedTest(name = "regen roll {0} -> heals {1}")
    @CsvSource({"34, 1", "35, 0"})
    void regeneratingMonsterSometimesHeals(int roll, int healed) {
        GameSession g = game(ROOM);
        Monster ooze = hunter(g, MonsterType.MEMORY_LEAK_OOZE, 8, 3);
        ooze.takeDamage(5);
        int hp = ooze.hp();
        g.setRng(RandomStream.AI, new ScriptedRng(roll));

        MonsterAi.takeTurn(ooze, g);

        assertEquals(hp + healed, ooze.hp());
    }

    @Test
    void erraticMonsterSometimesStumbles() {
        GameSession g = game(ROOM);
        Monster wisp = hunter(g, MonsterType.RACE_CONDITION_WISP, 6, 2);
        Position start = wisp.position();
        g.setRng(RandomStream.AI, new ScriptedRng(0, 0));

        MonsterAi.takeTurn(wisp, g);

        assertNotEquals(start, wisp.position());
    }
}
