package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class StorageTierTest {
    @Test
    void stableUniqueIdsAndIncreasingCapacity() {
        var ids = new HashSet<String>();
        long previous = 524_288L;
        for (StorageTier tier : StorageTier.values()) {
            assertTrue(ids.add(tier.itemId()));
            assertTrue(tier.itemId().startsWith("SFUG_"));
            assertTrue(tier.capacity() > previous);
            assertTrue(tier.legacyCapacity() > 0);
            assertEquals(Math.min(tier.capacity(), Integer.MAX_VALUE), (long) tier.legacyCapacity());
            previous = tier.capacity();
        }
        assertEquals(8, ids.size());
    }

    @Test
    void capacitiesBeyondIntegerRangeRemainExact() {
        assertEquals(2_147_483_648L, StorageTier.KAPPA.capacity());
        assertEquals(4_294_967_296L, StorageTier.PHI.capacity());
        assertEquals(Integer.MAX_VALUE, StorageTier.KAPPA.legacyCapacity());
        assertEquals(Integer.MAX_VALUE, StorageTier.PHI.legacyCapacity());
        assertEquals(1_073_741_824, StorageTier.LAMBDA.legacyCapacity());
    }
}
