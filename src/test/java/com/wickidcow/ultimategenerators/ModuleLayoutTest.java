package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ModuleLayoutTest {

    @Test
    void validatesOnlyBoundedDownwardOffsetsInOrder() {
        for (ModuleLayout layout : ModuleLayout.values()) {
            List<Integer> visited = new ArrayList<>();
            assertTrue(layout.isComplete(offset -> {
                visited.add(offset);
                return layout.requiredModules().get(-offset - 1);
            }));
            assertEquals(layout.requiredModules().size(), visited.size());
            for (int i = 0; i < visited.size(); i++) {
                assertEquals(-1 - i, visited.get(i));
            }
        }
    }

    @Test
    void missingWrongOrReversedModulesFailClosed() {
        ModuleLayout ender = ModuleLayout.ENDER;
        assertFalse(ender.isComplete(offset -> null));
        assertFalse(ender.isComplete(offset -> ender.requiredModules().get(1)));
        assertFalse(ender.isComplete(offset -> ender.requiredModules().get(0)));
        assertFalse(ModuleLayout.RAINBOW.isComplete(offset -> offset == -3 ? null :
                ModuleLayout.RAINBOW.requiredModules().get(0)));
    }

    @Test
    void twoCoresCannotShareTheSameDownwardColumn() {
        for (ModuleLayout layout : ModuleLayout.values()) {
            Map<Integer, String> blocks = new HashMap<>();
            blocks.put(0, "CORE");
            for (int i = 0; i < layout.requiredModules().size(); i++) {
                blocks.put(-1 - i, layout.requiredModules().get(i));
            }
            for (int otherY = 1; otherY <= layout.requiredModules().size(); otherY++) {
                int y = otherY;
                assertFalse(layout.isComplete(offset -> blocks.get(y + offset)));
            }
        }
    }
}
