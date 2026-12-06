package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetProvider;
import io.github.thebusybiscuit.slimefun4.core.networks.energy.EnergyNet;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.RedstoneWire;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Extra disposable boots with an actual config opt-in, followed by restoring
 * the original default-off config. Never changes production server settings.
 */
final class CreativeProbe {
    private static final String ID = "SFUG_ENDLESS_GENERATOR";
    private static final String PHI = "SFUG_PHI_ELECTRICITY_STORAGE";
    private static final long EXPECTED_CHARGE = 7_680L;
    private final JavaPlugin plugin;
    private final String phase;
    private final boolean enabled;
    private final boolean regionized;
    private final AtomicBoolean failed = new AtomicBoolean();
    private final AtomicInteger completed = new AtomicInteger();

    private CreativeProbe(JavaPlugin plugin, String phase) {
        this.plugin = plugin;
        this.phase = phase;
        enabled = "creative-enabled".equals(phase);
        regionized = Slimefun.getSchedulerService().isFolia();
    }

    static void start(JavaPlugin plugin, World world, String phase) {
        CreativeProbe probe = new CreativeProbe(plugin, phase);
        try {
            probe.run(world);
        } catch (Throwable error) {
            probe.fail(error);
        }
    }

    private void run(World world) {
        String expected = System.getProperty("sfug.runtime.platform", "");
        String actual = (Bukkit.getName() + " " + Bukkit.getVersion()).toLowerCase(java.util.Locale.ROOT);
        check((regionized && "folia".equals(expected) && Bukkit.getName().equalsIgnoreCase("Folia")
                        && Bukkit.getVersion().startsWith("26.3-3-"))
                || (!regionized && (("paper".equals(expected) && actual.contains("paper")
                        && !actual.contains("purpur") && !actual.contains("leaf"))
                        || ("purpur".equals(expected) && actual.contains("purpur"))
                        || ("leaf".equals(expected) && actual.contains("leaf")))),
                "Unexpected creative runtime platform");
        SlimefunItem item = item(ID);
        check(item.isHidden() && item.getRecipeType() == RecipeType.NULL
                && Arrays.stream(item.getRecipe()).allMatch(stack -> stack == null || stack.getType().isAir()),
                "Creative generator became survival-craftable");
        Slimefun.getTickerTask().pauseItemTicker("ENERGY_REGULATOR");
        plugin.getLogger().info("SFUG_PLATFORM_PROBE " + expected + " PASS");
        launch(world, 768, 768, regionized ? "east" : "single");
        if (regionized) launch(world, -768, -768, "west");
    }

    private void launch(World world, int cx, int cz, String label) {
        Location origin = new Location(world, (cx << 4) + 4, 72, (cz << 4) + 4);
        if (regionized) {
            world.getChunkAtAsync(cx, cz, true).whenComplete((chunk, failure) -> {
                if (failure != null) {
                    fail(failure);
                    return;
                }
                try {
                    Bukkit.getRegionScheduler().run(plugin, origin, task -> {
                        try {
                            check(world.isChunkLoaded(cx, cz), "Creative fixture chunk unloaded");
                            chunk.addPluginChunkTicket(plugin);
                            Slimefun.getDatabaseManager().getBlockDataController().getChunkData(chunk);
                            execute(origin, label, 0);
                        } catch (Throwable error) {
                            fail(error);
                        }
                    });
                } catch (Throwable error) {
                    fail(error);
                }
            });
        } else {
            var chunk = world.getChunkAt(cx, cz);
            chunk.addPluginChunkTicket(plugin);
            Slimefun.getDatabaseManager().getBlockDataController().getChunkData(chunk);
            execute(origin, label, 0);
        }
    }

    private void execute(Location origin, String label, int attempt) {
        try {
            check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(origin), "Creative fixture not owned");
            Location generator = origin.clone();
            Location unrelated = origin.clone().add(0, 20, 0);
            Location regulator = origin.clone().add(4, 0, 0);
            Location storage = origin.clone().add(6, 0, 0);
            SlimefunBlockData generatorData;
            SlimefunBlockData unrelatedData;
            SlimefunBlockData regulatorData;
            SlimefunBlockData storageData;
            if (enabled) {
                generatorData = place(generator, ID);
                unrelatedData = place(unrelated, ID);
                regulatorData = place(regulator, "ENERGY_REGULATOR");
                storageData = place(storage, PHI);
            } else {
                generatorData = StorageCacheUtils.getBlock(generator);
                unrelatedData = StorageCacheUtils.getBlock(unrelated);
                regulatorData = StorageCacheUtils.getBlock(regulator);
                storageData = StorageCacheUtils.getBlock(storage);
                if (!ready(generatorData) || !ready(unrelatedData) || !ready(regulatorData) || !ready(storageData)) {
                    check(attempt < 120, "Creative persisted state did not hydrate");
                    if (regionized) {
                        Bukkit.getRegionScheduler().runDelayed(plugin, origin,
                                task -> execute(origin, label, attempt + 1), 2L);
                    } else {
                        Bukkit.getScheduler().runTaskLater(plugin, () -> execute(origin, label, attempt + 1), 2L);
                    }
                    return;
                }
            }
            EnergyNetProvider provider = (EnergyNetProvider) item(ID);
            EnergyNetComponent capacitor = (EnergyNetComponent) item(PHI);
            ASlimefunDataContainer data = generatorData;
            check(provider.getCapacityLong() == 3840L, "Creative native buffer changed");
            check(generator.getBlock().getType() == Material.OBSIDIAN
                    && !generator.getBlock().isBlockIndirectlyPowered()
                    && output(provider, generator, data) == 0,
                    "Unpowered creative generator produced energy");
            Location power = generator.clone().add(0, 1, 0);
            power.getBlock().setType(Material.REDSTONE_BLOCK, false);
            try {
                check(generator.getBlock().getBlockPower() == 15, "Missing real redstone block signal");
                check(output(provider, generator, data) == (enabled ? 3840L : 0L),
                        "Creative opt-in/opt-out power mismatch");
                check(output(provider, generator, unrelatedData) == 0, "Creative accepted foreign block data");
                if (regionized) {
                    Location remote = new Location(origin.getWorld(), -origin.getBlockX(), 72, -origin.getBlockZ());
                    check(!Slimefun.getSchedulerService().isOwnedByCurrentRegion(remote)
                            && output(provider, remote, data) == 0, "Creative crossed a region boundary");
                }
                generator.getBlock().setType(Material.STONE, false);
                try {
                    check(output(provider, generator, data) == 0, "Creative accepted stale physical block");
                } finally {
                    generator.getBlock().setType(Material.OBSIDIAN, false);
                }
            } finally {
                power.getBlock().setType(Material.AIR, false);
            }

            // Native wire block-data controls give exact intermediate neighbor
            // signal levels; this is not a claim about piston/wire propagation.
            Location wire = generator.clone().add(1, 0, 0);
            wire.clone().add(0, -1, 0).getBlock().setType(Material.STONE, false);
            try {
                for (int level : new int[] {1, 7, 14}) {
                    RedstoneWire state = (RedstoneWire) Bukkit.createBlockData(Material.REDSTONE_WIRE);
                    state.setFace(BlockFace.WEST, RedstoneWire.Connection.SIDE);
                    state.setFace(BlockFace.EAST, RedstoneWire.Connection.SIDE);
                    state.setPower(level);
                    wire.getBlock().setBlockData(state, false);
                    int nativePower = generator.getBlock().getBlockPower();
                    check(nativePower == level, "Native wire signal expected " + level + " got " + nativePower);
                    check(output(provider, generator, data) == (enabled ? 256L * level : 0L),
                            "Creative output disagrees with native analog signal");
                }
            } finally {
                wire.getBlock().setType(Material.AIR, false);
            }
            check(generator.getBlock().getBlockPower() == 0 && output(provider, generator, data) == 0,
                    "Creative generator continued after removing power");

            // Real EnergyNet, no manufactured charge for the enabled case.
            // Rediscover the topology with no source signal so discovery cannot
            // contribute extra energy to the expected two powered ticks.
            EnergyNet network = EnergyNet.getNetworkFromLocationOrCreate(regulator);
            for (int i = 0; i < 32 && !(network.getGenerators().containsKey(generator)
                    && network.getCapacitors().containsKey(storage)); i++) {
                network.tick(regulator.getBlock(), regulatorData);
            }
            check(network.getGenerators().size() == 1 && network.getGenerators().containsKey(generator)
                    && network.getCapacitors().size() == 1 && network.getCapacitors().containsKey(storage)
                    && network.getConsumers().isEmpty(), "Creative native topology mismatch");
            long starting = capacitor.getChargeLong(storage, (ASlimefunDataContainer) storageData)
                    + provider.getChargeLong(generator, data);
            check(starting == (enabled ? 0L : EXPECTED_CHARGE), "Creative pre-tick charge did not persist");
            power.getBlock().setType(Material.REDSTONE_BLOCK, false);
            try {
                for (int i = 1; i <= 2; i++) {
                    network.tick(regulator.getBlock(), regulatorData);
                    long total = capacitor.getChargeLong(storage, (ASlimefunDataContainer) storageData)
                            + provider.getChargeLong(generator, data);
                    check(total == (enabled ? i * 3840L : EXPECTED_CHARGE),
                            "Creative native network energy conservation mismatch");
                }
            } finally {
                power.getBlock().setType(Material.AIR, false);
            }
            network.tick(regulator.getBlock(), regulatorData);
            check(capacitor.getChargeLong(storage, (ASlimefunDataContainer) storageData)
                    + provider.getChargeLong(generator, data) == EXPECTED_CHARGE,
                    "Removing redstone changed stored energy");
            plugin.getLogger().info("SFUG_CREATIVE " + phase + " " + label + " PASS");
            if (completed.incrementAndGet() == (regionized ? 2 : 1) && !failed.get()) {
                plugin.getLogger().info("SFUG_NATIVE_PROBE " + phase + " PASS");
            }
        } catch (Throwable error) {
            fail(error);
        }
    }

    private static long output(EnergyNetProvider provider, Location location, ASlimefunDataContainer data) {
        return provider.getGeneratedOutputLong(location, data);
    }

    private static SlimefunItem item(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        check(item != null && !item.isDisabled(), "Missing creative fixture item " + id);
        return item;
    }

    private static SlimefunBlockData place(Location location, String id) {
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)
                && location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                && StorageCacheUtils.getBlock(location) == null, "Creative fixture not live, owned and empty");
        location.getBlock().setType(item(id).getItem().getType(), false);
        return Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, id);
    }

    private static boolean ready(SlimefunBlockData data) {
        if (data == null || data.isPendingRemove()) return false;
        if (!data.isDataLoaded()) {
            StorageCacheUtils.requestLoad(data);
            return false;
        }
        return true;
    }

    private static void check(boolean value, String message) {
        if (!value) throw new IllegalStateException(message);
    }

    private void fail(Throwable error) {
        if (failed.compareAndSet(false, true)) {
            plugin.getLogger().log(Level.SEVERE, "SFUG_NATIVE_PROBE " + phase + " FAIL", error);
        }
    }
}
