package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.reactors.Reactor;
import java.util.Objects;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.MachineFuel;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Native reactor mechanics, including coolant consumption, access port and explosion checks. */
final class ThermalNeutronReactor extends Reactor {
    private final ItemStack coolant;

    ThermalNeutronReactor(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe, ItemStack coolant) {
        super(group, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        this.coolant = coolant;
    }

    @Override
    protected void registerDefaultFuelTypes() {
        registerFuel(new MachineFuel(ReactorBalance.THERMAL_FUEL_SECONDS,
                SlimefunItems.URANIUM, SlimefunItems.NEPTUNIUM));
    }

    @Override
    public ItemStack getCoolant() {
        // Reactor builds its menu inside super(); the canonical coolant is registered first.
        return coolant != null ? coolant : Objects.requireNonNull(
                SlimefunItem.getById(ReactorSetup.COOLANT), "Thermal coolant must be registered first").getItem();
    }

    @Override
    public ItemStack getFuelIcon() {
        return SlimefunItems.URANIUM;
    }

    @Override
    public ItemStack getProgressBar() {
        return new ItemStack(Material.FLINT_AND_STEEL);
    }

    @Override
    public int getCapacity() {
        return ReactorBalance.THERMAL_CAPACITY;
    }

    @Override
    public int getEnergyProduction() {
        return ReactorBalance.THERMAL_OUTPUT;
    }

    @Override
    public void extraTick(Location location) {
        // No additional effects, world scans or asynchronous tasks.
    }
}
