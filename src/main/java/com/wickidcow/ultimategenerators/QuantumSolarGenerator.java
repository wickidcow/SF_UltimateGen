package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.generators.SolarGenerator;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

/** Retains native sunlight/dimension semantics and refuses stale or foreign block state. */
final class QuantumSolarGenerator extends SolarGenerator {
    QuantumSolarGenerator(ItemGroup group, int day, int night, SlimefunItemStack item, ItemStack[] recipe) {
        super(group, day, night, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
    }

    @Override
    public int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
        if (data == null || !data.isDataLoaded() || data.isPendingRemove()
                || !getId().equals(data.getSfId())
                || !Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)) {
            return 0;
        }
        var world = location.getWorld();
        if (world == null || !world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                || StorageCacheUtils.getBlock(location) != data
                || location.getBlock().getType() != getItem().getType()) {
            return 0;
        }
        return super.getGeneratedOutput(location, data);
    }
}
