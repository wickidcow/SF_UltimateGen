package com.wickidcow.ultimategenerators;

/** Immutable balance settings. Energy is measured per Slimefun tick, not per Minecraft tick. */
record GeneratorSpec(int energyPerTick, int capacity, int fuelSeconds) {

    GeneratorSpec {
        if (energyPerTick <= 0 || capacity < energyPerTick || fuelSeconds <= 0
                || fuelSeconds > Integer.MAX_VALUE / 2) {
            throw new IllegalArgumentException("Invalid generator settings");
        }
    }

    long nominalFuelEnergy() {
        return (long) energyPerTick * (2L * fuelSeconds);
    }

    long nominalEnergyPerSecond() {
        return 2L * energyPerTick;
    }
}
