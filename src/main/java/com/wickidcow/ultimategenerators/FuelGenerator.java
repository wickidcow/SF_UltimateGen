package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.MachineFuel;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Delegates fuel processing, menus, cargo and energy accounting to Slimefun Legacy. */
class FuelGenerator extends AGenerator {

    FuelGenerator(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
                  GeneratorSpec spec, ItemStack fuel, ItemStack byproduct) {
        super(group, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        // AGenerator invokes registerDefaultFuelTypes in its constructor. Register our
        // configured recipe here instead of reading uninitialized subclass fields.
        registerFuel(new MachineFuel(spec.fuelSeconds(), fuel.clone(),
                byproduct == null ? null : byproduct.clone()));
        setCapacity(spec.capacity());
        setEnergyProduction(spec.energyPerTick());
    }

    @Override
    public final int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
        if (!GeneratorGuard.allows(this, location, data)) return 0;
        return generateFromLiveBlock(location, data);
    }

    /** Called only after live block ownership and idle fuel admission have passed. */
    protected int generateFromLiveBlock(Location location, ASlimefunDataContainer data) {
        return super.getGeneratedOutput(location, data);
    }

    @Override
    protected void registerDefaultFuelTypes() {
        // The constructor registers exactly one configured fuel after super returns.
    }

    @Override
    public ItemStack getProgressBar() {
        return new ItemStack(Material.BLAZE_POWDER);
    }
}
