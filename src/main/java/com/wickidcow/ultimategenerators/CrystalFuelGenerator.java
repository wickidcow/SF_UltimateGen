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
        if (!hasLiveStructure(location, data)) {
            return CrystalBinding.Result.INVALID;
        }
        return binding.bind(location, data, crystal);
    }

    boolean hasActiveCrystal(Location location, ASlimefunDataContainer data) {
        return hasLiveStructure(location, data) && binding.isActive(location, data);
    }

    @Override
    protected int generateFromLiveBlock(Location location, ASlimefunDataContainer data) {
        // Read the fixed capacity before advancing fuel. Native progression must
        // never lose its already-paid base output to an optional crystal lookup
        // or a malformed stored charge after that progression has happened.
        long capacity = getCapacityLong();
        int base = super.generateFromLiveBlock(location, data);
        return FuelAdmission.withOptionalBonus(base, CRYSTAL_BONUS, capacity,
                () -> getChargeLong(location, data), () -> binding.isActive(location, data));
    }
}
