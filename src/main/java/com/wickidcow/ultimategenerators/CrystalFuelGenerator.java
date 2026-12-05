package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import org.bukkit.Location;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.inventory.ItemStack;

/** A bounded optional live-crystal bonus on a progressing native fuel tick. */
final class CrystalFuelGenerator extends ModularFuelGenerator {
    static final int CRYSTAL_BONUS = 256;
    private final CrystalBinding binding;

    CrystalFuelGenerator(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
                         GeneratorSpec spec, ItemStack fuel, ItemStack byproduct, CrystalBinding binding) {
        super(group, item, recipe, spec, fuel, byproduct, ModuleLayout.ENDER);
        this.binding = binding;
    }

    CrystalBinding.Result bindCrystal(Location location, ASlimefunDataContainer data, EnderCrystal crystal) {
        if (data == null || !data.isDataLoaded() || data.isPendingRemove()
                || !getId().equals(data.getSfId()) || !hasStructure(location)) {
            return CrystalBinding.Result.INVALID;
        }
        return binding.bind(location, data, crystal);
    }

    boolean hasActiveCrystal(Location location, ASlimefunDataContainer data) {
        return hasStructure(location) && binding.isActive(location, data);
    }

    @Override
    public int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
        int base = super.getGeneratedOutput(location, data);
        if (base <= 0) {
            return base;
        }
        // The core owns all fuel progression and final buffer accounting. No bonus
        // is emitted without a progressing fuel tick or sufficient buffer room.
        long room = getCapacityLong() - getChargeLong(location, data);
        return room >= (long) base + CRYSTAL_BONUS && binding.isActive(location, data)
                ? base + CRYSTAL_BONUS : base;
    }
}
