package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import org.bukkit.Location;

/** Owner/live-state and idle fuel admission; the core still owns the native operation. */
final class GeneratorGuard {
    private GeneratorGuard() {}

    // Resolve once at registration. A missing or incompatible method must
    // always select the original guarded output override on older cores.
    static final boolean NATIVE_ADMISSION = supportsNativeAdmission();

    private static boolean supportsNativeAdmission() {
        try {
            var method = AGenerator.class.getDeclaredMethod(
                    "permitsNativeFuelTick", Location.class, ASlimefunDataContainer.class);
            int flags = method.getModifiers();
            return method.getReturnType() == boolean.class
                    && java.lang.reflect.Modifier.isProtected(flags)
                    && !java.lang.reflect.Modifier.isStatic(flags)
                    && !java.lang.reflect.Modifier.isFinal(flags);
        } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
            return false;
        }
    }

    static boolean isLive(AGenerator generator, Location location, ASlimefunDataContainer data) {
        if (location == null || data == null || !data.isDataLoaded() || data.isPendingRemove()
                || !generator.getId().equals(data.getSfId())
                || !Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)) {
            return false;
        }
        var world = location.getWorld();
        return world != null && location.getBlockY() >= world.getMinHeight()
                && location.getBlockY() < world.getMaxHeight()
                && world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                && StorageCacheUtils.getBlock(location) == data
                && location.getBlock().getType() == generator.getItem().getType();
    }

    static boolean allows(AGenerator generator, Location location, ASlimefunDataContainer data) {
        if (!isLive(generator, location, data)) return false;
        // Do not block an existing operation's native completion/byproduct just
        // because the energy buffer is full. Its native progression gate remains authoritative.
        if (generator.getMachineProcessor().getOperation(location) != null) return true;
        long capacity = generator.getCapacityLong();
        if (capacity <= 0L) return true;
        try {
            return FuelAdmission.hasRoom(capacity, generator.getChargeLong(location, data),
                    generator.getEnergyProduction());
        } catch (NumberFormatException invalidCharge) {
            // A malformed stored charge is not an empty buffer. Retain the
            // original data and ingredient for explicit storage recovery.
            return false;
        }
    }
}
