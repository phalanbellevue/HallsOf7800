package edu.towson.cosc442.halls7800.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.util.ScriptedRng;
import edu.towson.cosc442.halls7800.world.Position;
import org.junit.jupiter.api.Test;

/** Regression tests for issue #5 (BUGS.md #1): a fully absorbed hit must not apply its on-hit effect. */
class ShieldOnHitEffectTest {

    private final Player player = new Player("Tester", new Position(1, 1));
    private final Monster centipede = new Monster(MonsterType.LINKED_LIST_CENTIPEDE, new Position(2, 1), false);

    // hit roll 0, no crit (99), lowest damage roll, no armor reduction, on-hit roll 0 (always procs)
    private ScriptedRng rolls() {
        return new ScriptedRng(0, 99, 0, 0, 0, 0);
    }

    @Test
    void fullyAbsorbedHitDoesNotPoison() {
        player.applyEffect(EffectType.SHIELDED, 10, 100);
        int hp = player.hp();

        AttackResult result = CombatResolver.resolve(centipede, player, centipede.meleeAttack(), rolls());

        assertTrue(result.hit());
        assertEquals(0, result.damage());
        assertTrue(result.absorbed() > 0);
        assertNull(result.inflicted());
        assertFalse(player.effects().has(EffectType.POISONED));
        assertEquals(hp, player.hp());
    }

    @Test
    void unshieldedHitStillPoisons() {
        AttackResult result = CombatResolver.resolve(centipede, player, centipede.meleeAttack(), rolls());

        assertTrue(result.damage() > 0);
        assertEquals(EffectType.POISONED, result.inflicted());
        assertTrue(player.effects().has(EffectType.POISONED));
    }
}
