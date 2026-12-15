package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class ExpandedSlotsTest {
    @Test
    void allTwelveSlotsAreUniqueAndOutsideDecorations() {
        var occupied = new HashSet<Integer>();
        for (int[] group : new int[][] {ExpandedSlots.inputs(), ExpandedSlots.outputs()}) {
            assertEquals(6, group.length);
            for (int slot : group) {
                assertTrue(slot >= 0 && slot < ExpandedSlots.SIZE);
                assertTrue(slot == 19 || slot == 20 || slot == 24 || slot == 25
                        || slot >= 45 && slot != ExpandedSlots.DIVIDER);
                assertTrue(occupied.add(slot), "Overlapping slot " + slot);
            }
        }
        assertEquals(12, occupied.size());
        assertEquals(54, ExpandedSlots.SIZE);
    }

    @Test
    void callersCannotMutateTheSharedLayout() {
        int[] input = ExpandedSlots.inputs();
        int[] output = ExpandedSlots.outputs();
        input[0] = -1;
        output[0] = -1;
        assertEquals(19, ExpandedSlots.inputs()[0]);
        assertEquals(24, ExpandedSlots.outputs()[0]);
    }
}
