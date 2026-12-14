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
class ModularFuelGenerator extends FuelGenerator {
    private final ModuleLayout layout;

    ModularFuelGenerator(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
                         GeneratorSpec spec, ItemStack fuel, ItemStack byproduct, ModuleLayout layout) {
        super(group, item, recipe, spec, fuel, byproduct);
        this.layout = layout;
    }

    @Override
    protected int generateFromLiveBlock(Location location, ASlimefunDataContainer data) {
        // Once a paid fuel operation has finished, structural damage must not
        // strand its pending byproduct. Native completion yields no more energy
        // and the outer GeneratorGuard has already verified the live block.
        var operation = getMachineProcessor().getOperation(location);
        if (operation != null && operation.isFinished()) {
            return super.generateFromLiveBlock(location, data);
        }
        // An unfinished or idle generator must still have its full structure.
        return hasStructure(location) ? super.generateFromLiveBlock(location, data) : 0;
    }

    final boolean hasLiveStructure(Location location, ASlimefunDataContainer data) {
        return GeneratorGuard.isLive(this, location, data) && hasStructure(location);
    }

    final boolean hasStructure(Location location) {
        var scheduler = Slimefun.getSchedulerService();
        if (!scheduler.isOwnedByCurrentRegion(location)) {
            return false;
        }
        var world = location.getWorld();
        if (world == null || !world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return false;
        }
        if (location.getBlock().getType() != getItem().getType()) {
            return false;
        }
        // All offsets stay in the same loaded X/Z chunk. Compare actual block material
        // as well as cached identity, without loading chunks or scheduling extra work.
        Location probe = location.clone();
        int baseY = location.getBlockY();
        return layout.isComplete(offset -> {
            int y = baseY + offset;
            if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                return null;
            }
            probe.setY(y);
            // These passive structural modules have no required per-block metadata.
            // A live cached identity and physical material suffice after chunk reload.
            var module = StorageCacheUtils.getBlock(probe);
            if (module == null || module.isPendingRemove()) {
                return null;
            }
            String id = module.getSfId();
            SlimefunItem item = SlimefunItem.getById(id);
            return item != null && !item.isDisabled()
                    && probe.getBlock().getType() == item.getItem().getType() ? id : null;
        });
    }
}
