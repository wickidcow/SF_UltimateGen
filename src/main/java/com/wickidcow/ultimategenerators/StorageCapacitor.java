package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.Capacitor;
import org.bukkit.inventory.ItemStack;

/** Uses the native Legacy energy network and persisted long charge field. */
final class StorageCapacitor extends Capacitor {
    private final long capacity;

    StorageCapacitor(ItemGroup group, StorageTier tier, SlimefunItemStack item, ItemStack[] recipe) {
        super(group, tier.legacyCapacity(), item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        this.capacity = tier.capacity();
    }

    @Override
    public long getCapacityLong() {
        return capacity;
    }
}
