package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.ThrownWeapon;
import edu.towson.cosc442.halls7800.world.Position;
import edu.towson.cosc442.halls7800.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Acceptance tests for Throwable Potions (issue #16, FEATURES.md Option A). Test names say which
 * acceptance criterion (AC) they check.
 */
class ThrowPotionTest {

    private static final String[] ARENA = {
        "##########",
        "#@.......#",
        "##########"
    };

    /** a chasm at x=3 stops a flight but doesn't block sight. */
    private static final String[] CHASM = {
        "##########",
        "#@.:.....#",
        "##########"
    };

    private static GameSession game(String... layout) {
        return new GameSession(8L, new FixedFloorSource().add("Test", layout), "Tester");
    }

    private static Monster monster(GameSession game, MonsterType type, int x, boolean asleep) {
        Monster m = new Monster(type, new Position(x, 1), asleep);
        game.addMonster(m);
        return m;
    }

    /** adds an item and returns its slot, even if it merged into a stack from the starting kit. */
    private static int give(GameSession game, Item item) {
        game.player().inventory().add(item);
        List<Item> items = game.player().inventory().items();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) == item || items.get(i).canStackWith(item)) {
                return i;
            }
        }
        throw new AssertionError("item not in pack");
    }

    private static CommandResult throwPotion(GameSession game, Potion.Kind kind) {
        return new ThrowCommand(give(game, new Potion(kind, 1))).execute(game);
    }

    private static boolean potionOnFloor(GameSession game) {
        return game.contents().piles().values().stream().flatMap(List::stream).anyMatch(i -> i instanceof Potion);
    }

    // ----- AC1: same command, targeting, range and refusal as darts; one turn; one potion -----

    @Test
    void ac1ThrowTakesOneTurnAndUsesExactlyOnePotion() {
        GameSession g = game(ARENA);
        monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);
        Potion stack = new Potion(Potion.Kind.POISON, 3);
        int slot = give(g, stack);

        CommandResult result = g.submit(new ThrowCommand(slot));

        assertTrue(result.performed());
        assertEquals(g.player().actionCost(), result.timeCost());
        assertEquals(1, g.turn());
        assertEquals(2, stack.quantity());
    }

    @Test
    void ac1RefusedWhenNothingIsInRange() {
        GameSession g = game(ARENA);
        Potion potion = new Potion(Potion.Kind.POISON, 1);
        int slot = give(g, potion);

        CommandResult result = g.submit(new ThrowCommand(slot));

        assertFalse(result.performed());
        assertTrue(g.player().inventory().contains(potion));
        assertEquals(0, g.turn());
    }

    @Test
    void ac1RefusedWhenTheTargetIsOutOfDartRange() {
        GameSession g = game("############", "#@.........#", "############");
        monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 1 + ThrownWeapon.RANGE + 1, false);

        assertFalse(throwPotion(g, Potion.Kind.POISON).performed());
    }

    @Test
    void ac1PicksTheNearestMonsterLikeADart() {
        GameSession g = game(ARENA);
        Monster near = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 3, false);
        Monster far = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 6, false);

        throwPotion(g, Potion.Kind.POISON);

        assertTrue(near.effects().has(EffectType.POISONED));
        assertFalse(far.effects().has(EffectType.POISONED));
    }

    // ----- AC2: never misses, always shatters, falls short if blocked -----

    @Test
    void ac2PotionShattersAndIsNotLeftOnTheFloor() {
        GameSession g = game(ARENA);
        monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);

        throwPotion(g, Potion.Kind.POISON);

        assertFalse(potionOnFloor(g));
    }

    @Test
    void ac2BlockedPotionFallsShortWithoutAffectingAnyone() {
        GameSession g = game(CHASM);
        Monster goblin = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 6, true);
        Potion stack = new Potion(Potion.Kind.POISON, 2);
        int slot = give(g, stack);

        CommandResult result = new ThrowCommand(slot).execute(g);

        assertTrue(result.performed());
        assertEquals(1, stack.quantity());
        assertFalse(goblin.effects().has(EffectType.POISONED));
        assertFalse(potionOnFloor(g));
        assertTrue(messagesContain(g, "falls short"));
    }

    private static boolean messagesContain(GameSession g, String text) {
        return g.messages().recent(10).stream().anyMatch(e -> e.text().contains(text));
    }

    // ----- AC3: effects of each kind -----

    @Test
    void ac3PoisonIsSixTurnsAtStrengthTwo() {
        GameSession g = game(ARENA);
        Monster goblin = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);

        throwPotion(g, Potion.Kind.POISON);

        assertEquals(6, goblin.effects().remaining(EffectType.POISONED));
        assertEquals(2, goblin.effects().magnitude(EffectType.POISONED));
    }

    @Test
    void ac3ConfusionIsEightTurns() {
        GameSession g = game(ARENA);
        Monster goblin = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);

        throwPotion(g, Potion.Kind.CONFUSION);

        assertEquals(8, goblin.effects().remaining(EffectType.CONFUSED));
    }

    @Test
    void ac3BlindnessIsTenTurns() {
        GameSession g = game(ARENA);
        Monster goblin = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);

        throwPotion(g, Potion.Kind.BLINDNESS);

        assertEquals(10, goblin.effects().remaining(EffectType.BLINDED));
    }

    @Test
    void ac3LiquidFireSetsTheMonsterOnFire() {
        GameSession g = game(ARENA);
        Monster goblin = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);

        throwPotion(g, Potion.Kind.LIQUID_FIRE);

        assertTrue(goblin.effects().has(EffectType.BURNING));
    }

    @ParameterizedTest
    @EnumSource(value = Potion.Kind.class, names = {"HEALING", "VITALITY", "HASTE", "SHIELDING", "CLEANSING", "REGENERATION"})
    void ac3OtherKindsAreWasted(Potion.Kind kind) {
        GameSession g = game(ARENA);
        Monster goblin = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);
        goblin.takeDamage(3);
        int hp = goblin.hp();

        throwPotion(g, kind);

        assertTrue(goblin.effects().isEmpty());
        assertEquals(hp, goblin.hp());
        assertTrue(messagesContain(g, "wasted"));
    }

    // ----- AC4: existing effect rules still apply -----

    @Test
    void ac4PoisonImmuneMonsterIsUnaffected() {
        GameSession g = game(ARENA);
        Monster ooze = monster(g, MonsterType.MEMORY_LEAK_OOZE, 5, false);

        throwPotion(g, Potion.Kind.POISON);

        assertFalse(ooze.effects().has(EffectType.POISONED));
    }

    @Test
    void ac4FireImmuneMonsterIsUnaffected() {
        GameSession g = game(ARENA);
        Monster elemental = monster(g, MonsterType.FIREWALL_ELEMENTAL, 5, false);

        throwPotion(g, Potion.Kind.LIQUID_FIRE);

        assertFalse(elemental.effects().has(EffectType.BURNING));
    }

    @Test
    void ac4WetMonsterCannotBeSetOnFire() {
        GameSession g = game(ARENA);
        Monster goblin = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);
        goblin.applyEffect(EffectType.WET, 5, 0);

        throwPotion(g, Potion.Kind.LIQUID_FIRE);

        assertFalse(goblin.effects().has(EffectType.BURNING));
    }

    @Test
    void ac4RepeatedPoisonStacksAsToday() {
        GameSession g = game(ARENA);
        Monster goblin = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);
        goblin.applyEffect(EffectType.POISONED, 3, 1);

        throwPotion(g, Potion.Kind.POISON);

        assertEquals(3, goblin.effects().magnitude(EffectType.POISONED));
        assertEquals(6, goblin.effects().remaining(EffectType.POISONED));
    }

    // ----- AC5: liquid fire ignites tall grass where it shatters -----

    @Test
    void ac5LiquidFireIgnitesGrassUnderTheTarget() {
        GameSession g = game(ARENA);
        monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);
        g.floor().setTerrain(new Position(5, 1), Terrain.TALL_GRASS);

        throwPotion(g, Potion.Kind.LIQUID_FIRE);

        assertTrue(g.contents().fireAt(new Position(5, 1)) > 0);
    }

    @Test
    void ac5LiquidFireIgnitesGrassWhereItFallsShort() {
        GameSession g = game("##########", "#@:......#", "##########");
        monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);
        Position feet = g.player().position();
        g.floor().setTerrain(feet, Terrain.TALL_GRASS);

        throwPotion(g, Potion.Kind.LIQUID_FIRE);

        assertTrue(g.contents().fireAt(feet) > 0);
    }

    // ----- AC6: identification -----

    @Test
    void ac6HarmfulPotionThatAffectsTheTargetIsIdentified() {
        GameSession g = game(ARENA);
        monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);

        throwPotion(g, Potion.Kind.CONFUSION);

        assertTrue(g.identification().isKnown(Potion.Kind.CONFUSION));
    }

    @Test
    void ac6BeneficialPotionIsNotIdentified() {
        GameSession g = game(ARENA);
        monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);

        throwPotion(g, Potion.Kind.HASTE);

        assertFalse(g.identification().isKnown(Potion.Kind.HASTE));
    }

    @Test
    void ac6PotionWithNoEffectIsNotIdentified() {
        GameSession g = game(ARENA);
        monster(g, MonsterType.MEMORY_LEAK_OOZE, 5, false);

        throwPotion(g, Potion.Kind.POISON);

        assertFalse(g.identification().isKnown(Potion.Kind.POISON));
    }

    @Test
    void ac6PotionThatFallsShortIsNotIdentified() {
        GameSession g = game(CHASM);
        monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 6, false);

        throwPotion(g, Potion.Kind.POISON);

        assertFalse(g.identification().isKnown(Potion.Kind.POISON));
    }

    // ----- AC7: the target wakes up and turns hostile -----

    @Test
    void ac7HitMonsterWakesAndHuntsEvenIfThePotionWasWasted() {
        GameSession g = game(ARENA);
        Monster goblin = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, true);

        throwPotion(g, Potion.Kind.HEALING);

        assertEquals(Monster.State.HUNTING, goblin.state());
        assertEquals(g.player().position(), goblin.lastKnownPlayerPosition());
    }

    @Test
    void ac7MonsterIsNotWokenWhenThePotionFallsShort() {
        GameSession g = game(CHASM);
        Monster goblin = monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 6, true);

        throwPotion(g, Potion.Kind.POISON);

        assertEquals(Monster.State.SLEEPING, goblin.state());
    }

    // ----- AC8: darts unchanged, replays identical -----

    @Test
    void ac8DartsStillLandUnderTheTarget() {
        GameSession g = game(ARENA);
        monster(g, MonsterType.TRAINING_DUMMY, 5, false);
        int slot = give(g, new ThrownWeapon(ThrownWeapon.Kind.DART, 3));

        new ThrowCommand(slot).execute(g);

        assertTrue(g.itemsAt(new Position(5, 1)).stream().anyMatch(i -> i instanceof ThrownWeapon));
    }

    @Test
    void ac8NonThrowableItemsAreStillRefused() {
        GameSession g = game(ARENA);
        monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 5, false);
        int slot = give(g, new edu.towson.cosc442.halls7800.item.Food(edu.towson.cosc442.halls7800.item.Food.Kind.ENERGY_BAR, 1));

        CommandResult result = new ThrowCommand(slot).execute(g);

        assertFalse(result.performed());
    }

    private static GameSession replayable() {
        GameSession g = game(ARENA);
        monster(g, MonsterType.OFF_BY_ONE_GOBLIN, 6, false);
        g.player().inventory().add(new Potion(Potion.Kind.POISON, 2));
        g.player().inventory().add(new Potion(Potion.Kind.LIQUID_FIRE, 1));
        return g;
    }

    @Test
    void ac8RunWithPotionThrowsReplaysIdentically() {
        GameSession original = replayable();
        int poison = indexOf(original, Potion.Kind.POISON);
        original.submit(new ThrowCommand(poison));
        original.submit(new WaitCommand());
        original.submit(new ThrowCommand(indexOf(original, Potion.Kind.LIQUID_FIRE)));
        original.submit(new WaitCommand());

        GameSession restored = replayable();
        for (String token : original.recording()) {
            CommandCodec.apply(restored, token);
        }

        assertEquals(original.turn(), restored.turn());
        assertEquals(original.render(), restored.render());
        assertEquals(state(original), state(restored));
    }

    private static int indexOf(GameSession g, Potion.Kind kind) {
        List<Item> items = g.player().inventory().items();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) instanceof Potion p && p.kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    private static String state(GameSession g) {
        StringBuilder s = new StringBuilder();
        for (Monster m : g.monsters()) {
            s.append(m.position()).append(' ').append(m.hp()).append(' ').append(m.effects().active()).append('\n');
        }
        s.append(g.identification().isKnown(Potion.Kind.POISON)).append(g.player().inventory().size());
        return s.toString();
    }
}
