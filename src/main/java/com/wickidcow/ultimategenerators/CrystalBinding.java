package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.persistence.PersistentDataType;

/** Bounded live crystal association. No entity discovery, spawning or periodic work. */
final class CrystalBinding {
    static final String DATA_KEY = "sfug-crystal-link";
    private final NamespacedKey tokenKey;

    CrystalBinding(UltimateGenerators addon) {
        tokenKey = new NamespacedKey(addon, "crystal_binding_token");
    }

    enum Result { BOUND, ALREADY_BOUND, OCCUPIED, INVALID }

    static Location generatorBelow(Location crystal) {
        return new Location(crystal.getWorld(), crystal.getBlockX(), crystal.getBlockY() - 2,
                crystal.getBlockZ());
    }

    boolean isActive(Location generator, ASlimefunDataContainer data) {
        if (!ready(data)) {
            return false;
        }
        CrystalLink link = CrystalLink.decode(data.getData(DATA_KEY));
        if (link == null || !Slimefun.getSchedulerService().isOwnedByCurrentRegion(generator)) {
            return false;
        }
        if (!(Bukkit.getEntity(link.crystalId()) instanceof EnderCrystal crystal)
                || !eligible(generator, crystal)) {
            return false;
        }
        return link.token().toString().equals(
                crystal.getPersistentDataContainer().get(tokenKey, PersistentDataType.STRING));
    }

    Result bind(Location generator, ASlimefunDataContainer data, EnderCrystal crystal) {
        if (!ready(data) || !eligible(generator, crystal)) {
            return Result.INVALID;
        }
        CrystalLink old = CrystalLink.decode(data.getData(DATA_KEY));
        if (old != null && isActive(generator, data)) {
            return old.crystalId().equals(crystal.getUniqueId()) ? Result.ALREADY_BOUND : Result.OCCUPIED;
        }
        CrystalLink link = new CrystalLink(crystal.getUniqueId(), UUID.randomUUID());
        var pdc = crystal.getPersistentDataContainer();
        String previous = pdc.get(tokenKey, PersistentDataType.STRING);
        pdc.set(tokenKey, PersistentDataType.STRING, link.token().toString());
        boolean committed = false;
        try {
            data.setData(DATA_KEY, link.encode());
            committed = link.encode().equals(data.getData(DATA_KEY));
            return committed ? Result.BOUND : Result.INVALID;
        } finally {
            if (!committed) {
                if (previous == null) {
                    pdc.remove(tokenKey);
                } else {
                    pdc.set(tokenKey, PersistentDataType.STRING, previous);
                }
            }
        }
    }

    private static boolean ready(ASlimefunDataContainer data) {
        return data != null && data.isDataLoaded() && !data.isPendingRemove();
    }

    private static boolean eligible(Location generator, EnderCrystal crystal) {
        var scheduler = Slimefun.getSchedulerService();
        if (!scheduler.isOwnedByCurrentRegion(generator) || !scheduler.isOwnedByCurrentRegion(crystal)) {
            return false;
        }
        World world = generator.getWorld();
        if (world == null || world.getEnvironment() == World.Environment.THE_END
                || !world.isChunkLoaded(generator.getBlockX() >> 4, generator.getBlockZ() >> 4)
                || generator.getBlockY() + 2 >= world.getMaxHeight()
                || generator.getBlockY() < world.getMinHeight()
                || !crystal.isValid() || crystal.isDead() || crystal.getWorld() != world) {
            return false;
        }
        Location location = crystal.getLocation();
        if (location.getBlockY() != generator.getBlockY() + 2
                || Math.abs(location.getX() - (generator.getBlockX() + 0.5)) > 0.49
                || Math.abs(location.getZ() - (generator.getBlockZ() + 0.5)) > 0.49) {
            return false;
        }
        return world.getBlockAt(generator.getBlockX(), generator.getBlockY() + 1,
                generator.getBlockZ()).getType() == Material.OBSIDIAN;
    }
}
