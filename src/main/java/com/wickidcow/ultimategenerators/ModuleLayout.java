package com.wickidcow.ultimategenerators;

import java.util.List;
import java.util.function.IntFunction;

/** One vertical column per generator: no horizontal region crossing or shared module slots. */
enum ModuleLayout {
    ENDER(List.of("SFUG_ENDER_CRYSTAL_GENERATOR_BASE", "SFUG_ENDER_CRYSTAL_GENERATOR_STABILIZER")),
    RAINBOW(List.of("SFUG_REINFORCED_RAINBOW_GLASS", "SFUG_REINFORCED_RAINBOW_GLASS",
            "SFUG_REINFORCED_RAINBOW_GLASS", "SFUG_REINFORCED_RAINBOW_GLASS"));

    private final List<String> downward;

    ModuleLayout(List<String> downward) {
        this.downward = List.copyOf(downward);
    }

    List<String> requiredModules() {
        return downward;
    }

    /** Offset -1 is directly beneath the generator. Missing or mismatched identity fails closed. */
    boolean isComplete(IntFunction<String> loadedModuleAtOffset) {
        for (int i = 0; i < downward.size(); i++) {
            if (!downward.get(i).equals(loadedModuleAtOffset.apply(-1 - i))) {
                return false;
            }
        }
        return true;
    }
}
