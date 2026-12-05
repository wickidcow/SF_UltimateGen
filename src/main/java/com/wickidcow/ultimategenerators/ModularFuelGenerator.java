package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

/** Validates only the fixed column of cached Slimefun blocks before progressing native fuel. */
final class ModularFuelGenerator extends FuelGenerator {
    private final ModuleLayout layout;

    ModularFuelGenerator(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
                         GeneratorSpec spec, ItemStack fuel, ItemStack byproduct, ModuleLayout layout) {
        super(group, item, recipe, spec, fuel, byproduct);
        this.layout = layout;
    }

    @Override
    public int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
        var scheduler = Slimefun.getSchedulerService();
        if (!scheduler.isOwnedByCurrentRegion(location)) {
            return 0;
        }
        var world = location.getWorld();
        if (world == null || !world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return 0;
        }
        // All offsets stay in the same loaded X/Z chunk. Compare actual block material
        // as well as cached identity, without loading chunks or scheduling extra work.
        Location probe = location.clone();
        int baseY = location.getBlockY();
        if (!layout.isComplete(offset -> {
            int y = baseY + offset;
            if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                return null;
            }
            probe.setY(y);
            var module = StorageCacheUtils.getBlock(probe);
            if (module == null || !module.isDataLoaded() || module.isPendingRemove()) {
                return null;
            }
            String id = module.getSfId();
            SlimefunItem item = SlimefunItem.getById(id);
            return item != null && !item.isDisabled()
                    && probe.getBlock().getType() == item.getItem().getType() ? id : null;
        })) {
            return 0;
        }
        return super.getGeneratedOutput(location, data);
    }
}
