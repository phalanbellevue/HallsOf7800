package edu.towson.cosc442.halls7800.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.entity.Player;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;
import edu.towson.cosc442.halls7800.item.Armor;
import edu.towson.cosc442.halls7800.item.Item;
import edu.towson.cosc442.halls7800.item.Weapon;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests for {@link Shop}, including the regression for issue #3 (BUGS.md #2). */
class ShopTest {

    private GameSession game;
    private Player player;
    private Shop shop;

    @BeforeEach
    void setUp() {
        game = new GameSession(3L, new FixedFloorSource().add("Room", "#####", "#@..#", "#####"), "Tester");
        player = game.player();
        player.addGold(10_000);
        shop = game.shop();
    }

    private int armorIndex() {
        for (int i = 0; i < shop.stock().size(); i++) {
            if (shop.stock().get(i) instanceof Armor) {
                return i;
            }
        }
        throw new AssertionError("shop has no armor");
    }

    @Test
    void buyingWithAFullPackKeepsGoldAndStock() {
        while (!player.inventory().isFull()) {
            player.inventory().add(new Weapon(Weapon.Kind.DAGGER, 0, true));
        }
        int index = armorIndex();
        Item armor = shop.stock().get(index);
        int gold = player.gold();
        int stockSize = shop.stock().size();

        String message = shop.buy(index, player, game.identification());

        assertTrue(message.contains("pack's full"));
        assertEquals(gold, player.gold());
        assertEquals(stockSize, shop.stock().size());
        assertTrue(shop.stock().contains(armor));
        assertFalse(player.inventory().contains(armor));
    }

    @Test
    void buyingWithRoomChargesThePriceAndAddsTheItem() {
        int index = armorIndex();
        Item armor = shop.stock().get(index);
        int price = Shop.buyPrice(armor);
        int gold = player.gold();

        shop.buy(index, player, game.identification());

        assertEquals(gold - price, player.gold());
        assertTrue(player.inventory().contains(armor));
        assertFalse(shop.stock().contains(armor));
    }

    @Test
    void cannotBuyWithoutEnoughGold() {
        player.spendGold(player.gold());
        int index = armorIndex();
        Item armor = shop.stock().get(index);

        shop.buy(index, player, game.identification());

        assertEquals(0, player.gold());
        assertTrue(shop.stock().contains(armor));
    }
}
