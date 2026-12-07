package edu.towson.cosc442.halls7800.util;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Golden-value tests for {@link SplitMixRng} (issue #11). Every seed in the game depends on this
 * exact sequence, so a change to it breaks all saves. The other tests compare two runs that use
 * the same generator, which is why PIT's mutants here survived before.
 */
class SplitMixRngTest {

    @Test
    void seedZeroMatchesTheSplitMix64Reference() {
        SplitMixRng rng = new SplitMixRng(0);

        assertEquals(0xE220A8397B1DCDAFL, rng.nextLong());
        assertEquals(7960286522194355700L, rng.nextLong());
    }

    @Test
    void seed42LongSequence() {
        SplitMixRng rng = new SplitMixRng(42);

        assertArrayEquals(new long[] {-4767286540954276203L, 2949826092126892291L, 5139283748462763858L},
                new long[] {rng.nextLong(), rng.nextLong(), rng.nextLong()});
    }

    @Test
    void seed42IntSequence() {
        SplitMixRng rng = new SplitMixRng(42);
        int[] rolls = new int[8];
        for (int i = 0; i < rolls.length; i++) {
            rolls[i] = rng.nextInt(100);
        }

        assertArrayEquals(new int[] {6, 45, 29, 82, 25, 31, 62, 54}, rolls);
    }

    @Test
    void seed7800DieRolls() {
        SplitMixRng rng = new SplitMixRng(7800);
        int[] rolls = new int[8];
        for (int i = 0; i < rolls.length; i++) {
            rolls[i] = rng.nextInt(6);
        }

        assertArrayEquals(new int[] {1, 5, 4, 1, 2, 4, 0, 5}, rolls);
    }

    @Test
    void seed42Double() {
        assertEquals(0.7415648787718233, new SplitMixRng(42).nextDouble(), 1e-15);
    }

    @Test
    void nextIntStaysInBounds() {
        SplitMixRng rng = new SplitMixRng(1);
        for (int i = 0; i < 10_000; i++) {
            int v = rng.nextInt(7);
            assertTrue(v >= 0 && v < 7);
        }
        assertEquals(0, rng.nextInt(1));
    }

    @Test
    void nonPositiveBoundIsRejected() {
        SplitMixRng rng = new SplitMixRng(1);

        assertThrows(IllegalArgumentException.class, () -> rng.nextInt(0));
        assertThrows(IllegalArgumentException.class, () -> rng.nextInt(-5));
    }

    @Test
    void nextDoubleStaysInUnitInterval() {
        SplitMixRng rng = new SplitMixRng(3);
        for (int i = 0; i < 10_000; i++) {
            double d = rng.nextDouble();
            assertTrue(d >= 0.0 && d < 1.0);
        }
    }

    @Test
    void savedStateResumesTheSameSequence() {
        SplitMixRng rng = new SplitMixRng(99);
        rng.nextLong();
        long saved = rng.state();
        long next = rng.nextLong();

        SplitMixRng copy = new SplitMixRng(0);
        copy.setState(saved);

        assertEquals(next, copy.nextLong());
    }

    @Test
    void rangeIsInclusiveOnBothEnds() {
        assertEquals(3, new ScriptedRng(0).nextInt(3, 7));
        assertEquals(7, new ScriptedRng(4).nextInt(3, 7));
        assertThrows(IllegalArgumentException.class, () -> new ScriptedRng(0).nextInt(5, 4));
    }

    @Test
    void percentBoundaries() {
        assertFalse(new ScriptedRng(0).percent(0));
        assertTrue(new ScriptedRng(99).percent(100));
        assertTrue(new ScriptedRng(29).percent(30));
        assertFalse(new ScriptedRng(30).percent(30));
    }

    @Test
    void pickUsesTheRolledIndex() {
        assertEquals("c", new ScriptedRng(2).pick(List.of("a", "b", "c")));
        assertThrows(IllegalArgumentException.class, () -> new ScriptedRng(0).pick(List.of()));
    }
}
