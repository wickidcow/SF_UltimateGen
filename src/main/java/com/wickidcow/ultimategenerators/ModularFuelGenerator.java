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
        if (scheduler.isFolia() && !scheduler.isOwnedByCurrentRegion(location)) {
            return 0;
        }
        // All offsets stay in the same X/Z chunk. Do not touch Bukkit world state,
        // load chunks, request unloaded storage, scan entities, or schedule work here.
        Location probe = location.clone();
        int baseY = location.getBlockY();
        if (!layout.isComplete(offset -> {
            probe.setY(baseY + offset);
            var module = StorageCacheUtils.getBlock(probe);
            if (module == null || !module.isDataLoaded() || module.isPendingRemove()) {
                return null;
            }
            String id = module.getSfId();
            SlimefunItem item = SlimefunItem.getById(id);
            return item != null && !item.isDisabled() ? id : null;
        })) {
            return 0;
        }
        return super.getGeneratedOutput(location, data);
    }
}
