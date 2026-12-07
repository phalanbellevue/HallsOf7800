package edu.towson.cosc442.halls7800.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Tests for hit points, message grammar, hunger and gold (issue #11). */
class CreatureAndPlayerTest {

    private final Player player = new Player("Tester", new Position(1, 1));
    private final Monster rat = new Monster(MonsterType.GIANT_RAT, new Position(2, 1), false);

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
        "hit, hits",
        "miss, misses",
        "bash, bashes",
        "catch, catches",
        "fix, fixes",
        "are, is",
        "have, has",
        "fire a bolt at, fires a bolt at"
    })
    void monsterVerbsAgreeWithTheSubject(String base, String conjugated) {
        assertEquals(conjugated, rat.verb(base));
        assertEquals(base, player.verb(base));
    }

    @Test
    void subjectAndObjectNames() {
        assertEquals("You", player.subject());
        assertEquals("you", player.object());
        assertEquals("The giant rat", rat.subject());
        assertEquals("the giant rat", rat.object());
        assertEquals("giant rat", rat.name());
        assertTrue(player.isPlayer());
        assertFalse(rat.isPlayer());
    }

    @Test
    void healAndDamageAreClamped() {
        assertEquals(0, player.heal(5));
        assertEquals(0, player.heal(-5));
        assertEquals(10, player.takeDamage(10));
        assertEquals(4, player.heal(4));
        assertEquals(player.maxHp() - 6, player.hp());
        assertEquals(player.hp(), player.takeDamage(1000));
        assertEquals(0, player.takeDamage(-3));
    }

    @Test
    void aliveUntilHpReachesZero() {
        rat.takeDamage(rat.maxHp() - 1);
        assertTrue(rat.isAlive());
        assertTrue(rat.isActive());

        rat.takeDamage(1);
        assertFalse(rat.isAlive());
        assertFalse(rat.isActive());
    }

    @Test
    void maxHpMustBePositiveAndLoweringItLowersHp() {
        assertThrows(IllegalArgumentException.class, () -> player.setMaxHp(0));
        player.setMaxHp(1);
        assertEquals(1, player.hp());
        player.setMaxHp(50);
        assertEquals(1, player.hp());
        assertEquals(50, player.maxHp());
    }

    private void burnFoodDownTo(int satiety) {
        while (player.satiety() > satiety) {
            player.tickHunger();
        }
    }

    @ParameterizedTest(name = "satiety {0} -> {1}")
    @CsvSource({
        "301, FED",
        "300, HUNGRY",
        "101, HUNGRY",
        "100, WEAK",
        "1, WEAK",
        "0, STARVING"
    })
    void hungerLevelBoundaries(int satiety, Player.Hunger expected) {
        burnFoodDownTo(satiety);

        assertEquals(expected, player.hunger());
    }

    @Test
    void weaknessCostsTwoAccuracy() {
        int fed = player.accuracy();
        burnFoodDownTo(Player.WEAK_AT);

        assertEquals(fed - 2, player.accuracy());
    }

    @Test
    void eatingIsCappedAtMaxSatiety() {
        player.eat(100_000);

        assertEquals(Player.MAX_SATIETY, player.satiety());
    }

    @Test
    void goldRules() {
        assertThrows(IllegalArgumentException.class, () -> player.addGold(-1));
        player.addGold(0);
        player.addGold(50);
        int gold = player.gold();

        assertFalse(player.spendGold(gold + 1));
        assertFalse(player.spendGold(-1));
        assertEquals(gold, player.gold());
        assertTrue(player.spendGold(gold));
        assertEquals(0, player.gold());
    }
}
