package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.core.attributes.RecipeDisplayItem;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AContainer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Single-stage fuel processing backed by the core's machine operation, cargo,
 * inventory and energy implementation. No independent ticker or world scans.
 */
final class FuelRefinery extends AContainer implements RecipeDisplayItem {

    private final String identifier;
    private final int seconds;
    private final ItemStack input;
    private final ItemStack output;

    FuelRefinery(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
                 int capacity, int consumption, int seconds, ItemStack input, ItemStack output) {
        super(group, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        this.identifier = item.getItemId();
        this.seconds = seconds;
        this.input = input.clone();
        this.output = output.clone();
        setCapacity(capacity);
        setEnergyConsumption(consumption);
        setProcessingSpeed(1);
    }

    @Override
    public String getMachineIdentifier() {
        return identifier;
    }

    @Override
    public ItemStack getProgressBar() {
        return new ItemStack(Material.BLAZE_POWDER);
    }

    @Override
    protected void registerDefaultRecipes() {
        // The core may invoke this on registration and on re-enable.
        // Never append the same recipe twice to its mutable recipe list.
        if (recipes.isEmpty()) {
            registerRecipe(seconds, input.clone(), output.clone());
        }
    }
}
