package edu.towson.cosc442.halls7800.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.util.RandomStream;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Boundary tests for hit chance, critical hits, armor and damage modifiers (issue #11). The player
 * here is unarmed (punch: 1-4 damage, 5% crit) and the goblin has armor 1.
 */
class CombatMathTest {

    private final Player player = new Player("Tester", new Position(1, 1));
    private final Monster goblin = new Monster(MonsterType.OFF_BY_ONE_GOBLIN, new Position(2, 1), false);

    private int chance() {
        return CombatResolver.hitChance(player.accuracy() + player.effects().accuracyModifier(), goblin.evasion());
    }

    @ParameterizedTest(name = "accuracy {0} vs evasion {1} -> {2}%")
    @CsvSource({
        "5, 5, 70",
        "6, 5, 75",
        "10, 5, 95",
        "11, 5, 95",
        "5, 17, 10",
        "5, 18, 5",
        "5, 30, 5"
    })
    void hitChanceIsSeventyPlusFivePerPointWithinFiveToNinetyFive(int accuracy, int evasion, int expected) {
        assertEquals(expected, CombatResolver.hitChance(accuracy, evasion));
    }

    @Test
    void rollEqualToHitChanceMisses() {
        AttackResult result = CombatResolver.resolve(player, goblin, player.meleeAttack(), new ScriptedRng(chance()));

        assertFalse(result.hit());
        assertEquals(goblin.maxHp(), goblin.hp());
    }

    @Test
    void rollJustBelowHitChanceHits() {
        AttackResult result = CombatResolver.resolve(player, goblin, player.meleeAttack(),
                new ScriptedRng(chance() - 1, 99, 0, 0));

        assertTrue(result.hit());
        assertEquals(1, result.damage());
    }

    @Test
    void critRollBelowCritPercentIsACriticalHit() {
        AttackResult result = CombatResolver.resolve(player, goblin, player.meleeAttack(), new ScriptedRng(0, 4, 3));

        assertTrue(result.critical());
        assertEquals((4 * 3 + 1) / 2, result.damage());
    }

    @Test
    void critRollAtCritPercentIsNormal() {
        AttackResult result = CombatResolver.resolve(player, goblin, player.meleeAttack(), new ScriptedRng(0, 5, 3, 0));

        assertFalse(result.critical());
        assertEquals(4, result.damage());
    }

    @Test
    void sleepingTargetIsAlwaysHitAndCrit() {
        Monster sleeper = new Monster(MonsterType.OFF_BY_ONE_GOBLIN, new Position(2, 1), true);

        AttackResult result = CombatResolver.resolve(player, sleeper, player.meleeAttack(), new ScriptedRng(3));

        assertTrue(result.hit());
        assertTrue(result.critical());
        assertEquals(sleeper.maxHp() - 6, sleeper.hp());
    }

    @Test
    void armorReducesDamageButNeverBelowZero() {
        AttackResult reduced = CombatResolver.resolve(player, goblin, player.meleeAttack(), new ScriptedRng(0, 99, 3, 1));
        assertEquals(3, reduced.damage());

        AttackResult blocked = CombatResolver.resolve(player, goblin, player.meleeAttack(), new ScriptedRng(0, 99, 0, 1));
        assertTrue(blocked.hit());
        assertEquals(0, blocked.damage());
    }

    @Test
    void weakenedAttackerDealsTwoThirds() {
        player.applyEffect(EffectType.WEAKENED, 5, 0);

        AttackResult result = CombatResolver.resolve(player, goblin, player.meleeAttack(), new ScriptedRng(0, 99, 3, 0));

        assertEquals(4 * 67 / 100, result.damage());
    }

    @Test
    void blindnessLowersHitChance() {
        int seeing = chance();
        player.applyEffect(EffectType.BLINDED, 5, 0);
        int blind = chance();

        AttackResult result = CombatResolver.resolve(player, goblin, player.meleeAttack(), new ScriptedRng(blind));

        assertEquals(seeing - 20, blind);
        assertFalse(result.hit());
    }

    // ----- Combat: what an attack does to the game -----

    private static GameSession arena() {
        return new GameSession(4L, new FixedFloorSource().add("Arena", "######", "#@...#", "######"), "Tester");
    }

    @Test
    void killingAMonsterRemovesItAndCountsTheKill() {
        GameSession game = arena();
        Monster target = new Monster(MonsterType.OFF_BY_ONE_GOBLIN, new Position(2, 1), false);
        game.addMonster(target);
        target.takeDamage(target.maxHp() - 1);
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 99, 0, 0, 0, 0));

        AttackResult result = Combat.attack(game, game.player(), target, false);

        assertTrue(result.killed());
        assertFalse(game.monsters().contains(target));
        assertEquals(1, game.player().kills());
        assertTrue(game.player().experience() > 0);
        assertTrue(game.stats().damageDealt() > 0);
    }

    @Test
    void hittingASleepingMonsterWakesIt() {
        GameSession game = arena();
        Monster target = new Monster(MonsterType.MEMORY_LEAK_OOZE, new Position(2, 1), true);
        game.addMonster(target);
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 0, 0, 0, 0, 0));

        Combat.attack(game, game.player(), target, false);

        assertEquals(Monster.State.HUNTING, target.state());
        assertEquals(game.player().position(), target.lastKnownPlayerPosition());
    }

    @Test
    void damageTakenIsRecorded() {
        GameSession game = arena();
        Monster rat = new Monster(MonsterType.GIANT_RAT, new Position(2, 1), false);
        game.addMonster(rat);
        game.setRng(RandomStream.COMBAT, new ScriptedRng(0, 99, 0, 0, 0, 0));
        int hp = game.player().hp();

        Combat.attack(game, rat, game.player(), false);

        assertEquals(hp - game.player().hp(), game.stats().damageTaken());
        assertTrue(game.stats().damageTaken() > 0);
    }
}
