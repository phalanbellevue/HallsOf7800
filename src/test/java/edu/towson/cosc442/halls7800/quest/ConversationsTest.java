package edu.towson.cosc442.halls7800.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.effect.EffectType;
import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.entity.Monster;
import edu.towson.cosc442.halls7800.entity.MonsterType;
import edu.towson.cosc442.halls7800.entity.Npc;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.KeyItem;
import edu.towson.cosc442.halls7800.item.Potion;
import edu.towson.cosc442.halls7800.item.QuestItem;
import edu.towson.cosc442.halls7800.item.Scroll;
import edu.towson.cosc442.halls7800.item.Weapon;
import edu.towson.cosc442.halls7800.world.Position;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for NPC conversations and quest rewards (issue #10). Each quest giver is tested in every
 * quest state: not started, active, ready and completed.
 */
class ConversationsTest {

    private GameSession game;
    private Player player;

    @BeforeEach
    void setUp() {
        game = new GameSession(5L, new FixedFloorSource().add("Atrium",
                "###############",
                "#@............#",
                "#.............#",
                "#.............#",
                "#.............#",
                "#.............#",
                "###############"), "Tester");
        player = game.player();
        player.spendGold(player.gold());
        player.setWeapon(null);
        player.setWornArmor(null);
        for (Item item : List.copyOf(player.inventory().items())) {
            player.inventory().remove(item, item.quantity());
        }
    }

    private String talk(Npc.Role role) {
        return Conversations.talk(game, new Npc(role, new Position(7, 3)));
    }

    private Quest quest(Quest.Id id) {
        return game.quests().get(id);
    }

    private void makeReady(Quest.Id id) {
        quest(id).start();
        quest(id).setProgress(id.goal());
    }

    private boolean packHas(Class<? extends Item> type) {
        return !player.inventory().ofType(type).isEmpty();
    }

    // ----- archivist: lost requirements -----

    @Test
    void archivistStartsTheRequirementsQuest() {
        String text = talk(Npc.Role.ARCHIVIST);

        assertEquals(Quest.State.ACTIVE, quest(Quest.Id.LOST_REQUIREMENTS).state());
        assertTrue(text.contains("Bring me all three"));
    }

    @Test
    void archivistReportsPageProgress() {
        talk(Npc.Role.ARCHIVIST);
        player.inventory().add(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 2));
        game.quests().update(game);

        assertTrue(talk(Npc.Role.ARCHIVIST).contains("You have 2 of 3"));
    }

    @Test
    void threeStackedPagesFinishTheQuestWithTheArchivist() {
        talk(Npc.Role.ARCHIVIST);
        player.inventory().add(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 3));
        game.quests().update(game);

        String text = talk(Npc.Role.ARCHIVIST);

        assertEquals(Quest.State.COMPLETED, quest(Quest.Id.LOST_REQUIREMENTS).state());
        assertEquals(Conversations.REQUIREMENTS_GOLD, player.gold());
        assertTrue(player.inventory().ofType(QuestItem.class).isEmpty());
        assertTrue(packHas(Scroll.class));
        assertTrue(game.identification().isKnown(Scroll.Kind.REFACTORING));
        assertTrue(text.contains("All three pages"));
    }

    @Test
    void archivistAfterCompletion() {
        makeReady(Quest.Id.LOST_REQUIREMENTS);
        talk(Npc.Role.ARCHIVIST);

        assertTrue(talk(Npc.Role.ARCHIVIST).contains("safe in the archive"));
    }

    // ----- loremaster: survey -----

    @Test
    void loremasterStartsAndReportsTheSurvey() {
        talk(Npc.Role.LOREMASTER);

        assertEquals(Quest.State.ACTIVE, quest(Quest.Id.CARTOGRAPHY).state());
        assertTrue(talk(Npc.Role.LOREMASTER).contains("0 of 3 floors"));
    }

    @Test
    void loremasterRewardsAFinishedSurvey() {
        makeReady(Quest.Id.CARTOGRAPHY);

        talk(Npc.Role.LOREMASTER);

        assertEquals(Quest.State.COMPLETED, quest(Quest.Id.CARTOGRAPHY).state());
        assertEquals(Conversations.SURVEY_GOLD, player.gold());
        assertTrue(packHas(Potion.class));
        assertTrue(game.identification().isKnown(Potion.Kind.VITALITY));
        assertTrue(talk(Npc.Role.LOREMASTER).contains("already on my desk"));
    }

    // ----- scribe: translation and deciphering -----

    @Test
    void scribeStartsTheTranslationQuest() {
        String text = talk(Npc.Role.SCRIBE);

        assertEquals(Quest.State.ACTIVE, quest(Quest.Id.TRANSLATION).state());
        assertTrue(text.contains(String.valueOf(Conversations.DECIPHER_PRICE)));
    }

    @Test
    void scribeDeciphersForAFee() {
        talk(Npc.Role.SCRIBE);
        Potion unknown = new Potion(Potion.Kind.HASTE, 1);
        player.inventory().add(unknown);
        player.addGold(Conversations.DECIPHER_PRICE + 5);

        talk(Npc.Role.SCRIBE);

        assertTrue(game.identification().isIdentified(unknown));
        assertEquals(5, player.gold());
    }

    @Test
    void scribeWontDecipherWithoutEnoughGold() {
        talk(Npc.Role.SCRIBE);
        Potion unknown = new Potion(Potion.Kind.HASTE, 1);
        player.inventory().add(unknown);
        player.addGold(Conversations.DECIPHER_PRICE - 1);

        String text = talk(Npc.Role.SCRIBE);

        assertFalse(game.identification().isIdentified(unknown));
        assertEquals(Conversations.DECIPHER_PRICE - 1, player.gold());
        assertTrue(text.contains("You have"));
    }

    @Test
    void scribeWithNothingToDecipher() {
        talk(Npc.Role.SCRIBE);

        assertTrue(talk(Npc.Role.SCRIBE).contains("already reads plainly"));
    }

    @Test
    void scribeRewardsTranslationAndThenDeciphersForFree() {
        makeReady(Quest.Id.TRANSLATION);
        talk(Npc.Role.SCRIBE);

        assertEquals(Quest.State.COMPLETED, quest(Quest.Id.TRANSLATION).state());
        assertEquals(Conversations.TRANSLATION_GOLD, player.gold());

        Potion unknown = new Potion(Potion.Kind.HASTE, 1);
        player.inventory().add(unknown);
        talk(Npc.Role.SCRIBE);

        assertTrue(game.identification().isIdentified(unknown));
        assertEquals(Conversations.TRANSLATION_GOLD, player.gold());
    }

    // ----- locksmith: vaults -----

    @Test
    void locksmithStartsAndReportsVaults() {
        talk(Npc.Role.LOCKSMITH);

        assertEquals(Quest.State.ACTIVE, quest(Quest.Id.SECURE_VAULTS).state());
        assertTrue(talk(Npc.Role.LOCKSMITH).contains("0 of 3 vaults"));
    }

    @Test
    void locksmithGivesAMasterKey() {
        makeReady(Quest.Id.SECURE_VAULTS);

        talk(Npc.Role.LOCKSMITH);

        assertEquals(Conversations.VAULT_GOLD, player.gold());
        assertTrue(player.inventory().ofType(KeyItem.class).get(0).isMaster());
    }

    @Test
    void rewardIsDroppedAtYourFeetWhenThePackIsFull() {
        while (!player.inventory().isFull()) {
            player.inventory().add(new Weapon(Weapon.Kind.DAGGER, 0, true));
        }
        makeReady(Quest.Id.SECURE_VAULTS);

        String text = talk(Npc.Role.LOCKSMITH);

        assertTrue(text.contains("set at your feet"));
        assertTrue(game.itemsAt(player.position()).stream().anyMatch(i -> i instanceof KeyItem));
    }

    // ----- warden: mutation trial -----

    @Test
    void wardenReleasesThreeHuntingMutants() {
        talk(Npc.Role.WARDEN);

        List<Monster> mutants = game.monsters().stream().filter(m -> m.type() == MonsterType.MUTANT).toList();
        assertEquals(3, mutants.size());
        assertTrue(mutants.stream().allMatch(m -> m.state() == Monster.State.HUNTING));
        assertEquals(Quest.State.ACTIVE, quest(Quest.Id.MUTATION_TRIAL).state());
        assertTrue(talk(Npc.Role.WARDEN).contains("3 mutants still survive"));
    }

    @Test
    void wardenUpgradesTheWieldedWeapon() {
        Weapon sword = new Weapon(Weapon.Kind.SHORT_SWORD, 0, false);
        player.inventory().add(sword);
        player.setWeapon(sword);
        makeReady(Quest.Id.MUTATION_TRIAL);

        talk(Npc.Role.WARDEN);

        assertEquals(1, sword.upgrade());
        assertTrue(sword.isKnown());
    }

    @Test
    void wardenLiftsACurseOnTheWieldedWeapon() {
        Weapon cursed = new Weapon(Weapon.Kind.SHORT_SWORD, -3, false);
        player.inventory().add(cursed);
        player.setWeapon(cursed);
        makeReady(Quest.Id.MUTATION_TRIAL);

        talk(Npc.Role.WARDEN);

        assertFalse(cursed.isCursed());
        assertEquals(0, cursed.upgrade());
    }

    @Test
    void wardenGivesAScrollWhenUnarmed() {
        makeReady(Quest.Id.MUTATION_TRIAL);

        talk(Npc.Role.WARDEN);

        assertTrue(packHas(Scroll.class));
        assertTrue(talk(Npc.Role.WARDEN).contains("Keep it that way"));
    }

    // ----- others -----

    @Test
    void tigerStatueBlessesOncePerRun() {
        player.takeDamage(10);

        talk(Npc.Role.TIGER_STATUE);

        assertEquals(player.maxHp(), player.hp());
        assertTrue(player.effects().has(EffectType.SHIELDED));
        assertNotNull(game.companion());

        player.takeDamage(10);
        String second = talk(Npc.Role.TIGER_STATUE);
        assertTrue(second.contains("polished bright"));
        assertTrue(player.hp() < player.maxHp());
    }

    @Test
    void tinkererOpensTheShop() {
        talk(Npc.Role.TINKERER);

        assertTrue(game.isShopOpen());
    }

    @Test
    void signShowsItsText() {
        assertEquals("Hello", Conversations.talk(game, new Npc(Npc.Role.SIGN, new Position(2, 2), "Hello")));
    }

    @Test
    void noticeBoardShowsANotice() {
        assertTrue(talk(Npc.Role.NOTICE_BOARD).startsWith("NOTICE BOARD"));
    }
}
