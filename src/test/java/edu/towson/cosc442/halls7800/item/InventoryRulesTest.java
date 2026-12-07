package edu.towson.cosc442.halls7800.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tests for pack capacity, stacking, removing and slot letters (issue #11). */
class InventoryRulesTest {

    @Test
    void capacityMustBeOneToTwentySix() {
        assertThrows(IllegalArgumentException.class, () -> new Inventory(0));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(27));
        assertEquals(1, new Inventory(1).capacity());
        assertEquals(26, new Inventory(26).capacity());
        assertEquals(Inventory.DEFAULT_CAPACITY, new Inventory().capacity());
    }

    @Test
    void stackingDoesNotUseASlotEvenWhenFull() {
        Inventory pack = new Inventory(1);
        assertTrue(pack.add(new Potion(Potion.Kind.HEALING, 1)));
        assertTrue(pack.isFull());

        assertTrue(pack.add(new Potion(Potion.Kind.HEALING, 2)));
        assertEquals(3, pack.get(0).quantity());
        assertFalse(pack.add(new Weapon(Weapon.Kind.DAGGER, 0, true)));
    }

    @Test
    void goldCannotGoInThePack() {
        assertThrows(IllegalArgumentException.class, () -> new Inventory().add(new Gold(5)));
    }

    @Test
    void removingPartOfAStackSplitsIt() {
        Inventory pack = new Inventory();
        Potion stack = new Potion(Potion.Kind.HEALING, 5);
        pack.add(stack);

        Item two = pack.remove(stack, 2);

        assertEquals(2, two.quantity());
        assertEquals(3, stack.quantity());
        assertTrue(pack.contains(stack));
        assertEquals(1, pack.removeOne(stack).quantity());
    }

    @Test
    void removingAWholeStackReturnsIt() {
        Inventory pack = new Inventory();
        Potion stack = new Potion(Potion.Kind.HEALING, 2);
        pack.add(stack);

        assertSame(stack, pack.remove(stack, 2));
        assertFalse(pack.contains(stack));
    }

    @Test
    void badRemovesAreRejected() {
        Inventory pack = new Inventory();
        Potion stack = new Potion(Potion.Kind.HEALING, 2);

        assertThrows(IllegalArgumentException.class, () -> pack.remove(stack, 1));
        pack.add(stack);
        assertThrows(IllegalArgumentException.class, () -> pack.remove(stack, 0));
        assertThrows(IllegalArgumentException.class, () -> pack.remove(stack, 3));
    }

    @Test
    void slotLetters() {
        assertEquals('a', Inventory.letterFor(0));
        assertEquals('z', Inventory.letterFor(25));
        assertEquals(0, Inventory.indexFor('a'));
        assertEquals(25, Inventory.indexFor('Z'));
        assertEquals(-1, Inventory.indexFor('`'));
        assertEquals(-1, Inventory.indexFor('{'));
        assertEquals(-1, Inventory.indexFor('1'));
    }
}
