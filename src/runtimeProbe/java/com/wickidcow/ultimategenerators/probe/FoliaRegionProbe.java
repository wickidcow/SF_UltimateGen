package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.diagnostics.AddonDoctor;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetProvider;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Test-only Folia cases. Each callback owns its exact fixture chunk. */
final class FoliaRegionProbe {
    private static final String PHI = "SFUG_PHI_ELECTRICITY_STORAGE";
    private static final String LAVA = "SFUG_ENLARGED_LAVA_GENERATOR";
    private static final String EXTRACTOR = "SFUG_BIOMASS_EXTRACTOR";
    private static final String BIOMASS = "SFUG_BIOMASS_BRIQUETTE";
    private static final String ENDER = "SFUG_ENDER_CRYSTAL_GENERATOR";
    private static final String BASE = "SFUG_ENDER_CRYSTAL_GENERATOR_BASE";
    private static final String STABILIZER = "SFUG_ENDER_CRYSTAL_GENERATOR_STABILIZER";
    private static final String RUNE = "SFUG_RUNE_COMPLEX_ENDER";
    private final JavaPlugin plugin;
    private final AtomicBoolean failed = new AtomicBoolean();
    private final AtomicInteger completed = new AtomicInteger();

    FoliaRegionProbe(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    void start(World world, String phase) {
        check("folia".equals(System.getProperty("sfug.runtime.platform"))
                && Bukkit.getName().equalsIgnoreCase("Folia")
                && Bukkit.getMinecraftVersion().equals("26.3")
                && Bukkit.getVersion().startsWith("26.3-3-"),
                "Unexpected Folia runtime identity");
        // No global invocation may inspect native detached inventories in regionized mode.
        AddonDoctor doctor = Bukkit.getServicesManager().getRegistrations(AddonDoctor.class).stream()
                .filter(registration -> registration.getPlugin().getName().equals("UltimateGenerators"))
                .map(registration -> registration.getProvider()).findFirst().orElseThrow();
        var report = doctor.runDoctor(true);
        check(report.getScannedEntries() == 0 && report.getFailures() == 1
                && report.getRepairedEntries() == 0, "Doctor did not defer regionized execution");
        Slimefun.getTickerTask().pauseItemTicker(EXTRACTOR);
        plugin.getLogger().info("SFUG_PLATFORM_PROBE folia PASS");
        launch(world, phase, -256, 256, "west");
        launch(world, phase, 256, -256, "east");
    }

    private void launch(World world, String phase, int cx, int otherCx, String label) {
        // Loading is intentional in this disposable test, never performed by addon tickers.
        world.getChunkAtAsync(cx, cx, true).whenComplete((chunk, failure) -> {
            if (failure != null) {
                fail(phase, failure);
                return;
            }
            Location anchor = new Location(world, (cx << 4) + 8, 72, (cx << 4) + 8);
            try {
                Bukkit.getRegionScheduler().run(plugin, anchor, task -> {
                    try {
                        requireOwner(anchor, otherCx);
                        check(world.isChunkLoaded(cx, cx), "Fixture chunk did not remain loaded");
                        chunk.addPluginChunkTicket(plugin);
                        Slimefun.getDatabaseManager().getBlockDataController().getChunkData(chunk);
                        if ("first".equals(phase)) {
                            exercise(anchor, otherCx);
                            pass(phase, label);
                        } else {
                            verifyRestart(anchor, otherCx, label, 0);
                        }
                    } catch (Throwable error) {
                        fail(phase, error);
                    }
                });
            } catch (Throwable error) {
                fail(phase, error);
            }
        });
    }

    private static void requireOwner(Location location, int otherCx) {
        check(Bukkit.isOwnedByCurrentRegion(location)
                && Slimefun.getSchedulerService().isOwnedByCurrentRegion(location),
                "Fixture executed without region ownership");
        Location remote = new Location(location.getWorld(), (otherCx << 4) + 8, 72, (otherCx << 4) + 8);
        check(!Bukkit.isOwnedByCurrentRegion(remote)
                && !Slimefun.getSchedulerService().isOwnedByCurrentRegion(remote),
                "Independent fixture unexpectedly shared region ownership");
    }

    private static Location at(Location anchor, int dx, int dy) {
        return anchor.clone().add(dx, dy, 0);
    }

    private static void exercise(Location anchor, int otherCx) throws Exception {
        Location phi = at(anchor, -6, 0);
        SlimefunBlockData phiData = place(phi, PHI);
        EnergyNetComponent storage = (EnergyNetComponent) item(PHI);
        storage.setCharge(phi, 3_000_000_000L, phiData);
        storage.addCharge(phi, 2_000_000_000L, phiData);
        check(storage.getChargeLong(phi, (ASlimefunDataContainer) phiData) == 4_294_967_296L, "Long storage clamp mismatch");
        storage.removeCharge(phi, 1_000_000_000L, phiData);

        Location lava = at(anchor, -4, 0);
        SlimefunBlockData lavaData = place(lava, LAVA);
        BlockMenu lavaMenu = menu(lavaData);
        check(lavaMenu.toInventory().getSize() == 54, "Expanded menu size mismatch");
        EnergyNetProvider provider = (EnergyNetProvider) item(LAVA);
        lavaMenu.replaceExistingItem(48, new ItemStack(Material.LAVA_BUCKET));
        for (int slot : new int[] {24, 25, 50, 51, 52, 53}) {
            lavaMenu.replaceExistingItem(slot, new ItemStack(Material.COBBLESTONE, 64));
        }
        check(provider.getGeneratedOutputLong(lava, (ASlimefunDataContainer) lavaData) == 0 && amount(lavaMenu, 48) == 1,
                "Full output consumed region-owned fuel");
        lavaMenu.replaceExistingItem(53, null);
        check(provider.getGeneratedOutputLong(lava, (ASlimefunDataContainer) lavaData) == 0 && amount(lavaMenu, 48) == 0,
                "Region-owned fuel did not start");
        long energy = 0;
        for (int i = 0; i < 80; i++) {
            energy += provider.getGeneratedOutputLong(lava, (ASlimefunDataContainer) lavaData);
        }
        check(energy == 800L && provider.getGeneratedOutputLong(lava, (ASlimefunDataContainer) lavaData) == 0,
                "Region-owned fuel output mismatch");
        check(amount(lavaMenu, 53) == 1 && lavaMenu.getItemInSlot(53).getType() == Material.BUCKET,
                "Region-owned bucket conservation failed");
        lavaMenu.replaceExistingItem(47, new ItemStack(Material.LAVA_BUCKET));

        Location extractor = at(anchor, -2, 0);
        SlimefunBlockData extractorData = place(extractor, EXTRACTOR);
        SlimefunItem extractorItem = item(EXTRACTOR);
        EnergyNetComponent consumer = (EnergyNetComponent) extractorItem;
        BlockMenu refinery = menu(extractorData);
        consumer.setCharge(extractor, 128L, extractorData);
        refinery.replaceExistingItem(19, new ItemStack(Material.DRIED_KELP_BLOCK, 4));
        for (int i = 0; i < 22; i++) {
            extractorItem.getBlockTicker().tick(extractor.getBlock(), extractorItem, extractorData);
        }
        check(consumer.getChargeLong(extractor, (ASlimefunDataContainer) extractorData) == 48L, "Region-owned refinery charge mismatch");
        verifyBiomass(refinery);

        SlimefunBlockData enderData = place(anchor, ENDER);
        EnergyNetProvider ender = (EnergyNetProvider) item(ENDER);
        BlockMenu enderMenu = menu(enderData);
        enderMenu.replaceExistingItem(19, item(RUNE).getItem().clone());
        check(ender.getGeneratedOutputLong(anchor, (ASlimefunDataContainer) enderData) == 0 && amount(enderMenu, 19) == 1,
                "Incomplete region-owned module consumed fuel");
        place(at(anchor, 0, -1), BASE);
        place(at(anchor, 0, -2), STABILIZER);
        // Explicit negative control: no world read is allowed for the non-owned target.
        Location remote = new Location(anchor.getWorld(), (otherCx << 4) + 8, 72, (otherCx << 4) + 8);
        check(ender.getGeneratedOutputLong(remote, (ASlimefunDataContainer) enderData) == 0 && amount(enderMenu, 19) == 1,
                "Modular generator crossed a region boundary");
        check(ender.getGeneratedOutputLong(anchor, (ASlimefunDataContainer) enderData) == 0 && amount(enderMenu, 19) == 0,
                "Complete owned structure did not start");
        at(anchor, 0, 1).getBlock().setType(Material.OBSIDIAN, false);
        EnderCrystal crystal = anchor.getWorld().spawn(anchor.clone().add(0.5, 2, 0.5), EnderCrystal.class);
        check(Bukkit.isOwnedByCurrentRegion(crystal), "Crystal was not owned by the fixture region");
        var bind = ender.getClass().getDeclaredMethod("bindCrystal", Location.class,
                ASlimefunDataContainer.class, EnderCrystal.class);
        bind.setAccessible(true);
        check("BOUND".equals(bind.invoke(ender, anchor, enderData, crystal).toString()),
                "Owned crystal binding failed");
        check(ender.getGeneratedOutputLong(anchor, (ASlimefunDataContainer) enderData) == 512,
                "Owned crystal bonus mismatch");
        at(anchor, 0, -1).getBlock().setType(Material.STONE, false);
        check(ender.getGeneratedOutputLong(anchor, (ASlimefunDataContainer) enderData) == 0,
                "Invalid physical module generated power");
        at(anchor, 0, -1).getBlock().setType(item(BASE).getItem().getType(), false);
        check(ender.getGeneratedOutputLong(anchor, (ASlimefunDataContainer) enderData) == 512, "Restored owned module failed");
    }

    private void verifyRestart(Location anchor, int otherCx, String label, int attempt) {
        try {
            requireOwner(anchor, otherCx);
            Location phi = at(anchor, -6, 0), lava = at(anchor, -4, 0), extractor = at(anchor, -2, 0);
            SlimefunBlockData phiData = StorageCacheUtils.getBlock(phi);
            SlimefunBlockData lavaData = StorageCacheUtils.getBlock(lava);
            SlimefunBlockData extractorData = StorageCacheUtils.getBlock(extractor);
            SlimefunBlockData enderData = StorageCacheUtils.getBlock(anchor);
            if (!ready(phiData) || !ready(lavaData) || !ready(extractorData) || !ready(enderData)
                    || StorageCacheUtils.getBlock(at(anchor, 0, -1)) == null
                    || StorageCacheUtils.getBlock(at(anchor, 0, -2)) == null
                    || !activeCrystal(anchor, enderData)) {
                check(attempt < 120, "Region fixture did not restore");
                Bukkit.getRegionScheduler().runDelayed(plugin, anchor,
                        task -> verifyRestart(anchor, otherCx, label, attempt + 1), 2L);
                return;
            }
            check(((EnergyNetComponent) item(PHI)).getChargeLong(phi, (ASlimefunDataContainer) phiData) == 3_294_967_296L,
                    "Owned long charge was not preserved");
            BlockMenu lavaMenu = menu(lavaData);
            check(lavaMenu.toInventory().getSize() == 54 && amount(lavaMenu, 47) == 1
                    && lavaMenu.getItemInSlot(47).getType() == Material.LAVA_BUCKET
                    && amount(lavaMenu, 53) == 1 && lavaMenu.getItemInSlot(53).getType() == Material.BUCKET,
                    "Owned expanded inventory was not preserved");
            check(((EnergyNetComponent) item(EXTRACTOR)).getChargeLong(extractor, (ASlimefunDataContainer) extractorData) == 48L,
                    "Owned consumer charge changed after restart");
            verifyBiomass(menu(extractorData));
            pass("restart", label);
        } catch (Throwable error) {
            fail("restart", error);
        }
    }

    private static boolean activeCrystal(Location location, SlimefunBlockData data) throws Exception {
        var generator = item(ENDER);
        var method = generator.getClass().getDeclaredMethod("hasActiveCrystal", Location.class,
                ASlimefunDataContainer.class);
        method.setAccessible(true);
        return (boolean) method.invoke(generator, location, data);
    }

    private static boolean ready(SlimefunBlockData data) {
        if (data == null || data.isPendingRemove()) return false;
        if (!data.isDataLoaded()) {
            StorageCacheUtils.requestLoad(data);
            return false;
        }
        return true;
    }

    private static SlimefunItem item(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        check(item != null && !item.isDisabled(), "Missing item " + id);
        return item;
    }

    private static SlimefunBlockData place(Location location, String id) {
        check(Bukkit.isOwnedByCurrentRegion(location), "Fixture placement crossed a region");
        check(StorageCacheUtils.getBlock(location) == null, "Fixture location already occupied");
        location.getBlock().setType(item(id).getItem().getType(), false);
        SlimefunBlockData data = Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, id);
        check(data.isDataLoaded(), "Fixture data not loaded");
        return data;
    }

    private static BlockMenu menu(SlimefunBlockData data) {
        return Objects.requireNonNull(data.getBlockMenu(), "Missing native menu");
    }

    private static int amount(BlockMenu menu, int slot) {
        ItemStack stack = menu.getItemInSlot(slot);
        return stack == null || stack.getType().isAir() ? 0 : stack.getAmount();
    }

    private static void verifyBiomass(BlockMenu menu) {
        check(amount(menu, 24) + amount(menu, 25) == 1, "Biomass quantity changed");
        for (int slot : new int[] {24, 25}) {
            ItemStack stack = menu.getItemInSlot(slot);
            if (stack != null && !stack.getType().isAir()) {
                check(SlimefunItem.getByItem(stack) == item(BIOMASS) && stack.isSimilar(item(BIOMASS).getItem()),
                        "Biomass identity changed");
            }
        }
    }

    private static void check(boolean value, String message) {
        if (!value) throw new IllegalStateException(message);
    }

    private void pass(String phase, String label) {
        plugin.getLogger().info("SFUG_FOLIA_REGION " + phase + " " + label + " PASS");
        if (completed.incrementAndGet() == 2 && !failed.get()) {
            plugin.getLogger().info("SFUG_NATIVE_PROBE " + phase + " PASS");
        }
    }

    private void fail(String phase, Throwable error) {
        if (failed.compareAndSet(false, true)) {
            plugin.getLogger().log(Level.SEVERE, "SFUG_NATIVE_PROBE " + phase + " FAIL", error);
        }
    }
}
