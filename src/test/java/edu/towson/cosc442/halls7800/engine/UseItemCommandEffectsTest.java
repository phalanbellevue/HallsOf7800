package edu.towson.cosc442.halls7800.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.Food;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Input-space tests for {@link UseItemCommand} (issue #8), partitioned by item category:
 * nothing, weapon, armor, potion (each kind), scroll (each kind), food, quest items and keys.
 */
class UseItemCommandEffectsTest {

    private GameSession game;
    private Player player;

    @BeforeEach
    void setUp() {
        FixedFloorSource source = new FixedFloorSource()
                .add("Room",
                        "##############",
                        "#@...........#",
                        "#............#",
                        "#............#",
                        "##############")
                .add("Below", "#####", "#<..#", "#####");
        game = new GameSession(11L, source, "Tester");
        player = game.player();
        // start from an empty pack so test items don't merge into the starting kit
        player.setWeapon(null);
        player.setWornArmor(null);
        for (Item item : List.copyOf(player.inventory().items())) {
            player.inventory().remove(item, item.quantity());
        }
    }

    private <T extends Item> T equipped(T item) {
        give(item);
        if (item instanceof Weapon weapon) {
            player.setWeapon(weapon);
        } else if (item instanceof Armor armor) {
            player.setWornArmor(armor);
        }
        return item;
    }

    private int give(Item item) {
        player.inventory().add(item);
        return player.inventory().indexOf(item);
    }

    private CommandResult use(Item item) {
        return game.submit(new UseItemCommand(give(item)));
    }

    @Test
    void emptySlotIsRejectedAndTakesNoTime() {
        CommandResult result = game.submit(new UseItemCommand(17));

        assertFalse(result.performed());
        assertEquals(0, game.turn());
    }

    @Nested
    class Potions {

        @ParameterizedTest
        @CsvSource({
            "HASTE, HASTED",
            "SHIELDING, SHIELDED",
            "REGENERATION, REGENERATING",
            "POISON, POISONED",
            "CONFUSION, CONFUSED",
            "BLINDNESS, BLINDED",
            "LIQUID_FIRE, BURNING"
        })
        void potionAppliesItsEffectAndIsIdentified(Potion.Kind kind, EffectType effect) {
            CommandResult result = use(new Potion(kind, 1));

            assertTrue(result.performed());
            assertTrue(player.effects().has(effect));
            assertTrue(game.identification().isKnown(kind));
            assertTrue(result.message().startsWith("It was a potion of"));
        }

        @Test
        void drinkingOneFromAStackLeavesTheRest() {
            Potion stack = new Potion(Potion.Kind.HASTE, 3);
            give(stack);

            game.submit(new UseItemCommand(player.inventory().indexOf(stack)));

            assertEquals(2, stack.quantity());
        }

        @Test
        void knownPotionHasNoIdentifyMessage() {
            game.identification().learn(Potion.Kind.HASTE);

            CommandResult result = use(new Potion(Potion.Kind.HASTE, 1));

            assertFalse(result.message().startsWith("It was"));
        }

        @Test
        void healingRestoresHealthAndCuresPoison() {
            player.takeDamage(20);
            player.applyEffect(EffectType.POISONED, 10, 1);
            int before = player.hp();

            use(new Potion(Potion.Kind.HEALING, 1));

            assertTrue(player.hp() >= Math.min(player.maxHp(), before + Math.max(10, player.maxHp() / 2)));
            assertFalse(player.effects().has(EffectType.POISONED));
        }

        @Test
        void healingNeverGoesAboveMaxHp() {
            use(new Potion(Potion.Kind.HEALING, 1));

            assertEquals(player.maxHp(), player.hp());
        }

        @Test
        void vitalityRaisesMaxHpByFiveAndHealsFully() {
            int maxBefore = player.maxHp();
            player.takeDamage(10);

            use(new Potion(Potion.Kind.VITALITY, 1));

            assertEquals(maxBefore + 5, player.maxHp());
            assertEquals(player.maxHp(), player.hp());
        }

        @Test
        void cleansingCuresHarmfulEffects() {
            player.applyEffect(EffectType.POISONED, 10, 1);
            player.applyEffect(EffectType.CONFUSED, 10, 0);

            CommandResult result = use(new Potion(Potion.Kind.CLEANSING, 1));

            assertFalse(player.effects().has(EffectType.POISONED));
            assertFalse(player.effects().has(EffectType.CONFUSED));
            assertTrue(result.message().contains("afflictions"));
        }

        @Test
        void cleansingWithNothingToCure() {
            CommandResult result = use(new Potion(Potion.Kind.CLEANSING, 1));

            assertTrue(result.message().contains("refreshed"));
        }
    }

    @Nested
    class Scrolls {

        @Test
        void cannotReadWhileBlind() {
            player.applyEffect(EffectType.BLINDED, 10, 0);
            Scroll scroll = new Scroll(Scroll.Kind.DOCUMENTATION, 1);

            CommandResult result = use(scroll);

            assertFalse(result.performed());
            assertTrue(player.inventory().contains(scroll));
            assertEquals(0, game.turn());
        }

        @Test
        void documentationRevealsTheWholeFloor() {
            use(new Scroll(Scroll.Kind.DOCUMENTATION, 1));

            assertTrue(game.floor().isExplored(new Position(12, 3)));
            assertTrue(game.identification().isKnown(Scroll.Kind.DOCUMENTATION));
        }

        @Test
        void refactoringUpgradesTheWieldedWeapon() {
            Weapon sword = equipped(new Weapon(Weapon.Kind.SHORT_SWORD, 0, false));

            use(new Scroll(Scroll.Kind.REFACTORING, 1));

            assertEquals(1, sword.upgrade());
            assertTrue(sword.isKnown());
        }

        @Test
        void refactoringLiftsACurse() {
            Weapon cursed = equipped(new Weapon(Weapon.Kind.SHORT_SWORD, -3, false));

            CommandResult result = use(new Scroll(Scroll.Kind.REFACTORING, 1));

            assertFalse(cursed.isCursed());
            assertEquals(0, cursed.upgrade());
            assertTrue(result.message().contains("curse is lifted"));
        }

        @Test
        void refactoringUsesArmorWhenNoWeapon() {
            Armor armor = equipped(new Armor(Armor.Kind.values()[0], 0, true));

            use(new Scroll(Scroll.Kind.REFACTORING, 1));

            assertEquals(1, armor.upgrade());
        }

        @Test
        void refactoringWithNothingEquipped() {
            player.setWeapon(null);
            player.setWornArmor(null);

            CommandResult result = use(new Scroll(Scroll.Kind.REFACTORING, 1));

            assertTrue(result.message().contains("nothing to improve"));
        }

        @Test
        void debuggingLiftsCursesInThePack() {
            Weapon cursed = new Weapon(Weapon.Kind.MACE, -2, false);
            give(cursed);

            use(new Scroll(Scroll.Kind.DEBUGGING, 1));

            assertFalse(cursed.isCursed());
            assertTrue(cursed.isKnown());
        }

        @Test
        void introspectionIdentifiesAnUnknownItem() {
            Potion unknown = new Potion(Potion.Kind.VITALITY, 1);
            give(unknown);

            use(new Scroll(Scroll.Kind.INTROSPECTION, 1));

            assertTrue(game.identification().isIdentified(unknown));
        }

        @Test
        void contextSwitchingTeleportsThePlayerFarAway() {
            Position start = player.position();

            use(new Scroll(Scroll.Kind.CONTEXT_SWITCHING, 1));

            assertTrue(start.distanceTo(player.position()) > 5);
        }

        @Test
        void codeReviewFrightensVisibleMonsters() {
            Monster goblin = new Monster(MonsterType.OFF_BY_ONE_GOBLIN, new Position(5, 2), false);
            game.addMonster(goblin);
            game.refreshVisibility();

            CommandResult result = use(new Scroll(Scroll.Kind.CODE_REVIEW, 1));

            assertTrue(goblin.fearTurns() > 0);
            assertTrue(result.message().contains("fleeing"));
        }

        @Test
        void codeReviewInAnEmptyRoom() {
            CommandResult result = use(new Scroll(Scroll.Kind.CODE_REVIEW, 1));

            assertTrue(result.message().contains("no comment"));
        }
    }

    @Nested
    class Equipment {

        @Test
        void usingAWeaponWieldsItAndUsingItAgainPutsItAway() {
            Weapon dagger = new Weapon(Weapon.Kind.DAGGER, 0, true);
            int slot = give(dagger);

            game.submit(new UseItemCommand(slot));
            assertSame(dagger, player.weapon());

            game.submit(new UseItemCommand(slot));
            assertNull(player.weapon());
        }

        @Test
        void cursedWeaponCannotBeSwapped() {
            Weapon cursed = equipped(new Weapon(Weapon.Kind.MACE, -1, false));

            CommandResult result = use(new Weapon(Weapon.Kind.DAGGER, 0, true));

            assertFalse(result.performed());
            assertSame(cursed, player.weapon());
        }

        @Test
        void wieldingACursedWeaponRevealsTheCurse() {
            player.setWeapon(null);
            Weapon cursed = new Weapon(Weapon.Kind.MACE, -1, false);

            CommandResult result = use(cursed);

            assertTrue(cursed.isKnown());
            assertTrue(result.message().contains("cursed"));
        }

        @Test
        void wearingArmorTakesTwiceAsLong() {
            player.setWornArmor(null);
            Armor armor = new Armor(Armor.Kind.values()[0], 0, true);

            CommandResult result = use(armor);

            assertSame(armor, player.wornArmor());
            assertEquals(player.actionCost() * 2, result.timeCost());
        }

        @Test
        void cursedArmorCannotBeRemoved() {
            Armor cursed = equipped(new Armor(Armor.Kind.values()[0], -1, true));

            CommandResult result = game.submit(new UseItemCommand(player.inventory().indexOf(cursed)));

            assertFalse(result.performed());
            assertSame(cursed, player.wornArmor());
        }
    }

    @Nested
    class OtherItems {

        @Test
        void eatingFoodRestoresSatietyAndUsesTheFood() {
            Food ration = new Food(Food.Kind.TRAIL_RATION, 1);
            int before = player.satiety();

            use(ration);

            assertTrue(player.satiety() > before);
            assertFalse(player.inventory().contains(ration));
        }

        @Test
        void diplomaReturnsThePlayerToTheAtrium() {
            game.changeFloor(1);

            CommandResult result = use(new QuestItem(QuestItem.Kind.DIPLOMA, 1));

            assertTrue(result.performed());
            assertEquals(GameRules.HUB_DEPTH, game.depth());
        }

        @Test
        void diplomaInTheAtriumIsRejected() {
            CommandResult result = use(new QuestItem(QuestItem.Kind.DIPLOMA, 1));

            assertFalse(result.performed());
        }

        @Test
        void keysAreUsedByWalkingIntoDoors() {
            CommandResult result = use(new KeyItem(1));

            assertFalse(result.performed());
            assertTrue(result.message().contains("locked door"));
        }

        @Test
        void otherQuestItemsCannotBeUsed() {
            CommandResult result = use(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 1));

            assertFalse(result.performed());
        }
    }
}
