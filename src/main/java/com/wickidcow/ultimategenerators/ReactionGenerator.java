package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.MachineFuel;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Native three-fuel generator with the same guarded fallback used by ordinary machines. */
class ReactionGenerator extends AGenerator {
    static AGenerator create(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
        return GeneratorGuard.NATIVE_ADMISSION
                ? new ReactionGenerator(group, item, recipe)
                : new LegacyFallback(group, item, recipe);
    }

    private static final class LegacyFallback extends ReactionGenerator {
        private LegacyFallback(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
            super(group, item, recipe);
        }

        @Override
        public int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
            return GeneratorGuard.allows(this, location, data)
                    ? super.getGeneratedOutput(location, data) : 0;
        }
    }

    ReactionGenerator(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
        super(group, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        setCapacity(ReactorBalance.REACTION_CAPACITY);
        setEnergyProduction(ReactorBalance.REACTION_OUTPUT);
    }

    // Deliberately no @Override: published Legacy 4.1.83 lacks this protected hook.
    // On newer cores, native EnergyNet owns fuel progress, payment and recovery.
    protected boolean permitsNativeFuelTick(Location location, ASlimefunDataContainer data) {
        return GeneratorGuard.allows(this, location, data);
    }

    @Override
    protected void registerDefaultFuelTypes() {
        registerFuel(new MachineFuel(ReactorBalance.TINY_FUEL_SECONDS, SlimefunItems.TINY_URANIUM));
        registerFuel(new MachineFuel(ReactorBalance.SMALL_FUEL_SECONDS, SlimefunItems.SMALL_URANIUM));
        registerFuel(new MachineFuel(ReactorBalance.URANIUM_FUEL_SECONDS, SlimefunItems.URANIUM));
    }

    @Override
    public ItemStack getProgressBar() {
        return new ItemStack(Material.FLINT_AND_STEEL);
    }
}
