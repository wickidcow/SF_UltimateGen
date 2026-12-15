package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.LocationUtils;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.MachineFuel;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Native fuel progression gated by a fixed, same-chunk rainbow enclosure. */
final class RainbowFuelGenerator extends FuelGenerator {
    static final String GLASS_ID = "SFUG_REINFORCED_RAINBOW_GLASS";

    RainbowFuelGenerator(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
                         GeneratorSpec spec, ItemStack fuel, ItemStack byproduct) {
        super(group, item, recipe, spec, fuel, byproduct);
    }

    @Override
    protected int generateFromLiveBlock(Location location, ASlimefunDataContainer data) {
        // A completed operation has already paid for its byproduct. Allow the
        // native processor to deliver it once even when glass was removed,
        // redstone is powered, or the stored charge needs recovery.
        // GeneratorGuard already validated the exact current machine owner.
        var operation = getMachineProcessor().getOperation(location);
        if (operation != null && operation.isFinished()) {
            return super.generateFromLiveBlock(location, data);
        }
        var world = location.getWorld();
        int x = location.getBlockX(), y = location.getBlockY(), z = location.getBlockZ();
        if (!RainbowStructure.fitsSingleChunk(x, z)
                || y - 2 < world.getMinHeight() || y + 2 >= world.getMaxHeight()
                // Neighbor signal includes weak power (e.g. a redstone block in the shaft).
                // Direct strong-power-only checks miss that ordinary redstone control.
                || location.getBlock().isBlockIndirectlyPowered()) {
            return 0;
        }
        // A corrupt negative/over-capacity charge is not free buffer. Never
        // grant a weather bonus based on unchecked subtraction.
        long room = FuelAdmission.availableRoom(getCapacityLong(), getChargeLong(location, data));
        if (operation == null) {
            // Do not inspect a full enclosure for an idle machine.
            var menu = StorageCacheUtils.getMenu(location);
            if (menu == null) {
                return 0;
            }
            boolean hasFuel = false;
            MachineFuel fuel = getFuelTypes().iterator().next();
            for (int slot : getInputSlots()) {
                ItemStack input = menu.getItemInSlot(slot);
                if (input != null && input.getAmount() >= fuel.getInput().getAmount() && fuel.test(input)) {
                    hasFuel = true;
                    break;
                }
            }
            if (!hasFuel) {
                return 0;
            }
        } else if (!operation.isFinished() && room < getEnergyProduction()) {
            // No progressing fuel tick is possible. No need for 122 block probes.
            return 0;
        }

        SlimefunItem glass = SlimefunItem.getById(GLASS_ID);
        if (glass == null || glass.isDisabled()) {
            return 0;
        }
        Material material = glass.getItem().getType();
        String chunkKey = LocationUtils.getChunkKey(location);
        Location probe = location.clone();
        if (!RainbowStructure.complete(offset -> {
            probe.setX(x + offset.x());
            probe.setY(y + offset.y());
            probe.setZ(z + offset.z());
            if (probe.getBlock().getType() != material) {
                return false;
            }
            // Passive module identities are authoritative in the loaded chunk cache;
            // do not request unused block metadata or force chunk loads.
            var module = StorageCacheUtils.getBlock(probe, chunkKey);
            return module != null && !module.isPendingRemove() && GLASS_ID.equals(module.getSfId());
        })) {
            return 0;
        }
        // A weather-service exception must not erase energy after the native
        // operation has already progressed. Resolve optional weather first.
        boolean thunder = RainbowStructure.optionalThunder(world::isThundering);
        int base = super.generateFromLiveBlock(location, data);
        return RainbowStructure.weatherOutput(base, thunder, room);
    }
}
