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

/** Original guarded dispatch for older cores, structures and variable-output machines. */
class FuelGenerator extends RegisteredFuelGenerator {

    FuelGenerator(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
                  GeneratorSpec spec, ItemStack fuel, ItemStack byproduct) {
        super(group, item, recipe, spec, fuel, byproduct);
    }

    static AGenerator standard(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
                               GeneratorSpec spec, ItemStack fuel, ItemStack byproduct) {
        return GeneratorGuard.NATIVE_ADMISSION
                ? new FixedRate(group, item, recipe, spec, fuel, byproduct)
                : new FuelGenerator(group, item, recipe, spec, fuel, byproduct);
    }

    private static final class FixedRate extends RegisteredFuelGenerator {
        FixedRate(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
                  GeneratorSpec spec, ItemStack fuel, ItemStack byproduct) {
            super(group, item, recipe, spec, fuel, byproduct);
        }

        // Also compiled against Legacy 4.1.83, which predates this protected hook.
        protected boolean permitsNativeFuelTick(Location location, ASlimefunDataContainer data) {
            return GeneratorGuard.allows(this, location, data);
        }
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
}

/** Delegates fuel processing, menus, cargo and energy accounting to Slimefun Legacy. */
abstract class RegisteredFuelGenerator extends AGenerator {

    RegisteredFuelGenerator(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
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
    protected void registerDefaultFuelTypes() {
        // The constructor registers exactly one configured fuel after super returns.
    }

    @Override
    public ItemStack getProgressBar() {
        return new ItemStack(Material.BLAZE_POWDER);
    }
}
