package edu.towson.cosc442.halls7800.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Inventory;
import edu.towson.cosc442.halls7800.item.QuestItem;
import org.junit.jupiter.api.Test;

/** Tests for {@link QuestLog}, including the regression for issue #4 (BUGS.md #3). */
class QuestLogTest {

    @Test
    void stackedPagesCountByQuantity() {
        Inventory pack = new Inventory();
        for (int i = 0; i < 3; i++) {
            pack.add(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 1));
        }

        assertEquals(1, pack.size());
        assertEquals(3, QuestLog.countQuestItems(pack, QuestItem.Kind.REQUIREMENTS_PAGE));
    }

    @Test
    void noPagesCountsZero() {
        assertEquals(0, QuestLog.countQuestItems(new Inventory(), QuestItem.Kind.REQUIREMENTS_PAGE));
    }

    @Test
    void threeStackedPagesMakeTheQuestReady() {
        GameSession game = new GameSession(1L, new FixedFloorSource().add("Room", "#####", "#@..#", "#####"), "Tester");
        Quest pages = game.quests().get(Quest.Id.LOST_REQUIREMENTS);
        pages.start();
        game.player().inventory().add(new QuestItem(QuestItem.Kind.REQUIREMENTS_PAGE, 3));

        game.quests().update(game);

        assertEquals(3, pages.progress());
        assertEquals(Quest.State.READY, pages.state());
    }
}
