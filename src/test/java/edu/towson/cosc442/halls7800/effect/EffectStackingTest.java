package edu.towson.cosc442.halls7800.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests for effect stacking, ticking, shields and modifiers in {@link EffectManager} (issue #11). */
class EffectStackingTest {

    private final EffectManager effects = new EffectManager();
    private final Player owner = new Player("Tester", new Position(1, 1));

    @Test
    void newEffectIsApplied() {
        assertEquals(EffectManager.Outcome.APPLIED, effects.apply(EffectType.HASTED, 5, 0));
        assertEquals(5, effects.remaining(EffectType.HASTED));
    }

    @Test
    void durationMustBePositiveAndIsCapped() {
        assertThrows(IllegalArgumentException.class, () -> effects.apply(EffectType.HASTED, 0, 0));
        effects.apply(EffectType.HASTED, 80, 0);
        assertEquals(EffectType.MAX_DURATION, effects.remaining(EffectType.HASTED));
    }

    @Test
    void refreshKeepsTheLongerDurationAndStrongerMagnitude() {
        effects.apply(EffectType.WEAKENED, 5, 2);

        assertEquals(EffectManager.Outcome.STACKED, effects.apply(EffectType.WEAKENED, 3, 1));
        assertEquals(5, effects.remaining(EffectType.WEAKENED));
        assertEquals(2, effects.magnitude(EffectType.WEAKENED));

        effects.apply(EffectType.WEAKENED, 8, 4);
        assertEquals(8, effects.remaining(EffectType.WEAKENED));
        assertEquals(4, effects.magnitude(EffectType.WEAKENED));
    }

    @Test
    void extendAddsDurations() {
        effects.apply(EffectType.HASTED, 5, 0);
        effects.apply(EffectType.HASTED, 4, 0);

        assertEquals(9, effects.remaining(EffectType.HASTED));
    }

    @Test
    void intensifyAddsMagnitudes() {
        effects.apply(EffectType.POISONED, 4, 1);
        effects.apply(EffectType.POISONED, 6, 2);

        assertEquals(3, effects.magnitude(EffectType.POISONED));
        assertEquals(6, effects.remaining(EffectType.POISONED));
    }

    @Test
    void stunDoesNotStack() {
        effects.apply(EffectType.STUNNED, 2, 0);

        assertEquals(EffectManager.Outcome.RESISTED, effects.apply(EffectType.STUNNED, 5, 0));
        assertEquals(2, effects.remaining(EffectType.STUNNED));
    }

    @Test
    void wetCreaturesCannotBurnAndWaterPutsOutFire() {
        effects.apply(EffectType.BURNING, 3, 2);
        effects.apply(EffectType.WET, 3, 0);
        assertFalse(effects.has(EffectType.BURNING));

        assertEquals(EffectManager.Outcome.RESISTED, effects.apply(EffectType.BURNING, 3, 2));
    }

    @Test
    void hasteAndSlowCancelEachOther() {
        effects.apply(EffectType.SLOWED, 5, 0);
        effects.apply(EffectType.HASTED, 5, 0);
        assertFalse(effects.has(EffectType.SLOWED));

        effects.apply(EffectType.SLOWED, 5, 0);
        assertFalse(effects.has(EffectType.HASTED));
    }

    @Test
    void poisonDealsItsMagnitudeEachTurnUntilItEnds() {
        int hp = owner.hp();
        effects.apply(EffectType.POISONED, 2, 3);

        effects.tick(owner, Terrain.FLOOR);
        assertEquals(hp - 3, owner.hp());
        assertEquals(1, effects.remaining(EffectType.POISONED));

        List<String> messages = effects.tick(owner, Terrain.FLOOR);
        assertEquals(hp - 6, owner.hp());
        assertFalse(effects.has(EffectType.POISONED));
        assertTrue(messages.get(messages.size() - 1).contains("no longer poisoned"));
    }

    @Test
    void oneTurnEffectEndsAfterOneTick() {
        effects.apply(EffectType.CONFUSED, 1, 0);

        effects.tick(owner, Terrain.FLOOR);

        assertFalse(effects.has(EffectType.CONFUSED));
    }

    @Test
    void burningHurtsAndWaterDousesIt() {
        int hp = owner.hp();
        effects.apply(EffectType.BURNING, 3, 2);
        effects.tick(owner, Terrain.FLOOR);
        assertEquals(hp - 2, owner.hp());

        List<String> messages = effects.tick(owner, Terrain.WATER);
        assertFalse(effects.has(EffectType.BURNING));
        assertTrue(messages.get(0).contains("douse"));
        assertEquals(hp - 2, owner.hp());
    }

    @Test
    void regenerationHeals() {
        owner.takeDamage(10);
        int hp = owner.hp();
        effects.apply(EffectType.REGENERATING, 5, 2);

        effects.tick(owner, Terrain.FLOOR);

        assertEquals(hp + 2, owner.hp());
    }

    @Test
    void actionCostModifiers() {
        assertEquals(100, effects.modifyActionCost(100));
        effects.apply(EffectType.HASTED, 5, 0);
        assertEquals(50, effects.modifyActionCost(100));
        assertEquals(1, effects.modifyActionCost(1));
        effects.apply(EffectType.SLOWED, 5, 0);
        assertEquals(200, effects.modifyActionCost(100));
    }

    @Test
    void blindnessAndWeaknessModifiers() {
        assertEquals(0, effects.accuracyModifier());
        assertEquals(100, effects.damagePercent());
        effects.apply(EffectType.BLINDED, 5, 0);
        effects.apply(EffectType.WEAKENED, 5, 0);
        assertEquals(-4, effects.accuracyModifier());
        assertEquals(67, effects.damagePercent());
    }

    @Test
    void shieldAbsorbsUntilItBreaks() {
        assertEquals(7, effects.absorb(7));
        effects.apply(EffectType.SHIELDED, 10, 10);

        assertEquals(0, effects.absorb(0));
        assertEquals(0, effects.absorb(4));
        assertEquals(6, effects.magnitude(EffectType.SHIELDED));

        assertEquals(0, effects.absorb(6));
        assertFalse(effects.has(EffectType.SHIELDED));
    }

    @Test
    void shieldPassesThroughTheExcess() {
        effects.apply(EffectType.SHIELDED, 10, 6);

        assertEquals(3, effects.absorb(9));
        assertFalse(effects.has(EffectType.SHIELDED));
    }

    @Test
    void removeCureClearAndQueries() {
        assertFalse(effects.remove(EffectType.HASTED));
        assertTrue(effects.isEmpty());
        assertEquals(0, effects.magnitude(EffectType.POISONED));
        assertEquals(0, effects.remaining(EffectType.POISONED));

        effects.apply(EffectType.POISONED, 5, 1);
        effects.apply(EffectType.CONFUSED, 5, 0);
        effects.apply(EffectType.HASTED, 5, 0);
        assertFalse(effects.isEmpty());

        assertEquals(2, effects.cureHarmful());
        assertTrue(effects.has(EffectType.HASTED));
        assertEquals(1, effects.active().size());

        assertTrue(effects.remove(EffectType.HASTED));
        effects.apply(EffectType.WET, 5, 0);
        effects.clear();
        assertTrue(effects.isEmpty());
    }

    @Test
    void statusEffectRulesAndText() {
        assertThrows(IllegalArgumentException.class, () -> new StatusEffect(EffectType.POISONED, 0, 1));
        assertEquals(1, new StatusEffect(EffectType.POISONED, 1, 1).remaining());
        assertEquals("Poisoned(3, 2)", new StatusEffect(EffectType.POISONED, 3, 2).toString());
        assertEquals("Hasted(5)", new StatusEffect(EffectType.HASTED, 5, 0).toString());
    }
}
