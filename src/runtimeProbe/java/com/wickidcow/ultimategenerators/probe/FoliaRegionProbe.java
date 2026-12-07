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
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;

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
    private static final String BIO_REFINERY = "SFUG_BIOFUEL_REFINERY";
    private static final String RAINBOW = "SFUG_RAINBOW_REACTOR";
    private static final String GLASS = "SFUG_REINFORCED_RAINBOW_GLASS";
    private static final String ALLOY = "SFUG_RAINBOW_ALLOY";
    private static final String THERMAL = "SFUG_THERMAL_NEUTRON_REACTOR";
    private static final String COOLANT = "SFUG_THERMAL_NEUTRON_REACTOR_COOLANT_CELL";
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
        FuelChainProbe.pauseTickers();
        Slimefun.getTickerTask().pauseItemTicker("ENERGY_REGULATOR");
        Slimefun.getTickerTask().pauseItemTicker("CARGO_MANAGER");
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
                            long initialRainbowOutput = verifyRainbow(anchor, otherCx, label);
                            seedPausedThermal(anchor, label);
                            Location origin = fixtureOrigin(anchor);
                            RuntimeProbe.verifyEnergyNetwork(origin);
                            FuelChainProbe.run(origin);
                            ExpandedFuelProbe.run(origin);
                            plugin.getLogger().info("SFUG_FOLIA_EXPANDED_FUEL first " + label + " PASS");
                            SolarStorageProbe.seed(origin);
                            RefineryRestartProbe.seed(origin);
                            IdleFuelProbe.seed(origin);
                            ReplacementProbe.run(origin);
                            plugin.getLogger().info("SFUG_FOLIA_REPLACEMENT first " + label + " PASS");
                            plugin.getLogger().info("SFUG_FOLIA_IDLE_FUEL first " + label + " PASS");
                            plugin.getLogger().info("SFUG_FOLIA_REFINERY_RESTART first " + label + " PASS");
                            plugin.getLogger().info("SFUG_FOLIA_FUEL_CHAIN first " + label + " PASS");
                            ModularCycleProbe.start(plugin, anchor, rainbowAt(anchor), initialRainbowOutput, () -> {
                                verifyRainbowInventory(menu(StorageCacheUtils.getBlock(rainbowAt(anchor))));
                                plugin.getLogger().info("SFUG_FOLIA_RAINBOW first " + label + " PASS");
                                plugin.getLogger().info("SFUG_FOLIA_MODULAR_CYCLE first " + label + " PASS");
                                driveCargo(anchor, otherCx, label, RuntimeProbe.prepareCargo(origin), 0, false);
                            }, error -> fail("first", error));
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
        SlimefunBlockData unrelatedEnder = place(anchor.clone().add(4, 12, 0), ENDER);
        check(ender.getGeneratedOutputLong(anchor, (ASlimefunDataContainer) unrelatedEnder) == 0
                && amount(enderMenu, 19) == 1, "Owned Ender accepted another block's data");
        // Explicit negative control: no world read is allowed for the non-owned target.
        Location remote = new Location(anchor.getWorld(), (otherCx << 4) + 8, 72, (otherCx << 4) + 8);
        check(ender.getGeneratedOutputLong(remote, (ASlimefunDataContainer) enderData) == 0 && amount(enderMenu, 19) == 1,
                "Modular generator crossed a region boundary");
        IdleFuelProbe.assertIdleFull((AGenerator) ender, anchor, enderData, 19);
        ender.setCharge(anchor, 0L, enderData);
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

    private static Location thermalAt(Location anchor) {
        return anchor.clone().add(0, 100, 0);
    }

    private void seedPausedThermal(Location anchor, String label) {
        Location location = thermalAt(anchor);
        SlimefunBlockData data = place(location, THERMAL);
        SlimefunBlockData port = place(location.clone().add(0, 3, 0), "REACTOR_ACCESS_PORT");
        ItemStack uranium = item("URANIUM").getItem().clone();
        uranium.setAmount(2);
        menu(data).replaceExistingItem(19, uranium);
        ItemStack coolant = item(COOLANT).getItem().clone();
        coolant.setAmount(3);
        menu(port).replaceExistingItem(25, coolant);
        ((EnergyNetComponent) item(THERMAL)).setCharge(location, 1024L, data);
        verifyPausedThermal(location, data, port);
        plugin.getLogger().info("SFUG_FOLIA_THERMAL_PAUSED first " + label + " PASS");
    }

    private static void verifyPausedThermal(Location location, SlimefunBlockData data, SlimefunBlockData port) {
        var reactor = (io.github.thebusybiscuit.slimefun4.implementation.items.electric.reactors.Reactor) item(THERMAL);
        ASlimefunDataContainer nativeData = data;
        for (int i = 0; i < 60; i++) {
            check(reactor.getGeneratedOutputLong(location, nativeData) == 0
                    && !reactor.willExplode(location, nativeData),
                    "Unvalidated regionized thermal reactor produced power or queued an explosion");
        }
        check(reactor.getMachineProcessor().getOperation(location) == null,
                "Paused regionized thermal reactor started fuel processing");
        check(RuntimeProbe.countCanonical(menu(data), "URANIUM", new int[] {19}) == 2
                && RuntimeProbe.countCanonical(menu(port), COOLANT, new int[] {25}) == 3
                && amount(menu(data), 40) == 0 && amount(menu(port), 40) == 0
                && reactor.getChargeLong(location, nativeData) == 1024L,
                "Paused regionized thermal reactor changed stored state");
    }

    private static Location fixtureOrigin(Location anchor) {
        // Keep every shared native network position inside the exact owned chunk.
        return new Location(anchor.getWorld(), anchor.getBlockX() - 8, 40, anchor.getBlockZ() - 8);
    }

    private static Location rainbowAt(Location anchor) {
        return anchor.clone().add(0, 24, 0);
    }

    private long verifyRainbow(Location anchor, int otherCx, String label) {
        Location core = rainbowAt(anchor);
        SlimefunBlockData data = place(core, RAINBOW);
        ASlimefunDataContainer nativeData = data;
        BlockMenu menu = menu(data);
        AGenerator generator = (AGenerator) item(RAINBOW);
        ItemStack fuel = item(ALLOY).getItem().clone();
        fuel.setAmount(2);
        menu.replaceExistingItem(19, fuel);
        check(generator.getGeneratedOutputLong(core, nativeData) == 0 && amount(menu, 19) == 2,
                "Incomplete owned Rainbow reactor consumed fuel");
        int modules = 0;
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    if (x == 0 && z == 0 && y >= 0) continue;
                    place(core.clone().add(x, y, z), GLASS);
                    modules++;
                }
            }
        }
        check(modules == 122, "Owned Rainbow enclosure was incomplete");
        SlimefunBlockData unrelatedRainbow = place(core.clone().add(0, 8, 4), RAINBOW);
        check(generator.getGeneratedOutputLong(core, (ASlimefunDataContainer) unrelatedRainbow) == 0
                && amount(menu, 19) == 2, "Owned Rainbow accepted another block's data");
        Location remote = new Location(anchor.getWorld(), (otherCx << 4) + 8, core.getBlockY(), (otherCx << 4) + 8);
        check(!Bukkit.isOwnedByCurrentRegion(remote)
                && generator.getGeneratedOutputLong(remote, nativeData) == 0
                && amount(menu, 19) == 2, "Rainbow reactor accessed a non-owned location");
        IdleFuelProbe.assertIdleFull(generator, core, data, 19);
        generator.setCharge(core, 0L, nativeData);
        check(generator.getGeneratedOutputLong(core, nativeData) == 0 && amount(menu, 19) == 1,
                "Complete owned Rainbow reactor did not start");
        var operation = Objects.requireNonNull(generator.getMachineProcessor().getOperation(core));
        int expectedOutput = anchor.getWorld().isThundering() ? 1152 : 768;
        check(generator.getGeneratedOutputLong(core, nativeData) == expectedOutput && operation.getProgress() == 1,
                "Owned Rainbow reactor generated incorrect output");
        Location missing = core.clone().add(-1, 0, 0);
        missing.getBlock().setType(Material.STONE, false);
        check(generator.getGeneratedOutputLong(core, nativeData) == 0 && operation.getProgress() == 1,
                "Owned Rainbow reactor accepted stale physical material");
        missing.getBlock().setType(item(GLASS).getItem().getType(), false);
        generator.setCharge(core, generator.getCapacityLong(), nativeData);
        check(generator.getGeneratedOutputLong(core, nativeData) == 0 && operation.getProgress() == 1,
                "Owned Rainbow reactor advanced with full buffer");
        generator.setCharge(core, 0L, nativeData);
        // Finish every remaining native fuel tick in the shared bounded owner fixture.
        // Do not edit the native operation's progress.
        return expectedOutput;
    }

    private static void verifyRainbowInventory(BlockMenu menu) {
        check(amount(menu, 19) == 1 && menu.getItemInSlot(19).isSimilar(item(ALLOY).getItem()),
                "Rainbow remaining fuel was not preserved");
        check(RuntimeProbe.countCanonical(menu, "MAGNESIUM_DUST", new int[] {24, 25}) == 1,
                "Rainbow byproduct was not preserved");
    }

    private void driveCargo(Location anchor, int otherCx, String label, RuntimeProbe.CargoFixture fixture,
                            int attempt, boolean unblocked) {
        try {
            requireOwner(anchor, otherCx);
            check(Bukkit.isOwnedByCurrentRegion(fixture.manager()), "Cargo manager left its owning region");
            if (!unblocked) {
                verifyBiomass(fixture.source());
                check(amount(fixture.destination(), 19) == 64 && amount(fixture.destination(), 20) == 64,
                        "Owned full cargo destination was overwritten");
                if (attempt >= 24) {
                    check(fixture.network().getSize() >= 3, "Owned cargo topology not discovered");
                    fixture.destination().replaceExistingItem(19, null);
                    fixture.destination().replaceExistingItem(20, null);
                    attempt = 0;
                    unblocked = true;
                }
            } else {
                int sourceCount = RuntimeProbe.countCanonical(fixture.source(), BIOMASS, new int[] {24, 25});
                int destinationCount = RuntimeProbe.countCanonical(fixture.destination(), BIOMASS, new int[] {19, 20});
                check(sourceCount + destinationCount == 1, "Owned Cargo lost or duplicated biomass");
                if (destinationCount == 1) {
                    check(sourceCount == 0, "Owned Cargo left a duplicate");
                    SolarStorageProbe.verify(fixtureOrigin(anchor), false,
                            new Location(anchor.getWorld(), (otherCx << 4) + 8, 295, (otherCx << 4) + 8));
                    plugin.getLogger().info("SFUG_FOLIA_SOLAR_STORAGE first " + label + " PASS");
                    plugin.getLogger().info("SFUG_FOLIA_NETWORK first " + label + " PASS");
                    ExpandedCargoProbe.start(plugin, fixtureOrigin(anchor), () -> {
                        plugin.getLogger().info("SFUG_FOLIA_EXPANDED_CARGO first " + label + " PASS");
                        pass("first", label);
                    }, error -> fail("first", error));
                    return;
                }
                check(attempt < 120, "Owned Cargo did not deliver biomass");
            }
            fixture.network().tick(fixture.manager().getBlock(), fixture.managerData());
            int next = attempt + 1;
            boolean nextPhase = unblocked;
            Bukkit.getRegionScheduler().runDelayed(plugin, anchor,
                    task -> driveCargo(anchor, otherCx, label, fixture, next, nextPhase), 2L);
        } catch (Throwable error) {
            fail("first", error);
        }
    }

    private static SlimefunBlockData fixtureData(Location origin, int x, int y, int z) {
        return StorageCacheUtils.getBlock(RuntimeProbe.fixtureAt(origin, x, y, z));
    }

    private static long fixtureCharge(Location origin, int x, int y, int z, String id, SlimefunBlockData data) {
        return ((EnergyNetComponent) item(id)).getChargeLong(RuntimeProbe.fixtureAt(origin, x, y, z),
                (ASlimefunDataContainer) data);
    }

    private void verifyRestart(Location anchor, int otherCx, String label, int attempt) {
        try {
            requireOwner(anchor, otherCx);
            Location phi = at(anchor, -6, 0), lava = at(anchor, -4, 0), extractor = at(anchor, -2, 0);
            SlimefunBlockData phiData = StorageCacheUtils.getBlock(phi);
            SlimefunBlockData lavaData = StorageCacheUtils.getBlock(lava);
            SlimefunBlockData extractorData = StorageCacheUtils.getBlock(extractor);
            SlimefunBlockData enderData = StorageCacheUtils.getBlock(anchor);
            Location origin = fixtureOrigin(anchor);
            SlimefunBlockData networkStorage = fixtureData(origin, 13, 72, 2);
            SlimefunBlockData networkGlass = fixtureData(origin, 8, 72, 2);
            SlimefunBlockData networkConsumer = fixtureData(origin, 13, 72, 5);
            SlimefunBlockData networkGenerator = fixtureData(origin, 2, 72, 5);
            SlimefunBlockData cargoSource = fixtureData(origin, 2, 100, 8);
            SlimefunBlockData cargoDestination = fixtureData(origin, 10, 100, 8);
            SlimefunBlockData rainbowData = StorageCacheUtils.getBlock(rainbowAt(anchor));
            SlimefunBlockData thermal = StorageCacheUtils.getBlock(thermalAt(anchor));
            SlimefunBlockData thermalPort = StorageCacheUtils.getBlock(thermalAt(anchor).add(0, 3, 0));
            if (!ReplacementProbe.ready(origin) || !ExpandedCargoProbe.ready(origin) || !IdleFuelProbe.ready(origin) || !RefineryRestartProbe.ready(origin) || !ModularCycleProbe.ready(anchor, rainbowAt(anchor)) || !ExpandedFuelProbe.ready(origin) || !SolarStorageProbe.ready(origin) || !FuelChainProbe.ready(origin) || !ready(networkStorage) || !ready(networkGlass) || !ready(networkConsumer)
                    || !ready(networkGenerator) || !ready(cargoSource) || !ready(cargoDestination)
                    || !ready(rainbowData) || !ready(thermal) || !ready(thermalPort) || !ready(phiData) || !ready(lavaData) || !ready(extractorData) || !ready(enderData)
                    || StorageCacheUtils.getBlock(at(anchor, 0, -1)) == null
                    || StorageCacheUtils.getBlock(at(anchor, 0, -2)) == null
                    || !activeCrystal(anchor, enderData)) {
                check(attempt < 120, "Region fixture did not restore; replacement readiness: "
                        + ReplacementProbe.describeReadiness(origin));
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
            verifyPausedThermal(thermalAt(anchor), thermal, thermalPort);
            plugin.getLogger().info("SFUG_FOLIA_THERMAL_PAUSED restart " + label + " PASS");
            verifyRainbowInventory(menu(rainbowData));
            ModularCycleProbe.verifyPersisted(anchor, rainbowAt(anchor));
            plugin.getLogger().info("SFUG_FOLIA_MODULAR_CYCLE restart " + label + " PASS");
            FuelChainProbe.verifyPersisted(origin);
            RefineryRestartProbe.verifyRestart(origin);
            IdleFuelProbe.verifyRestart(origin);
            plugin.getLogger().info("SFUG_FOLIA_IDLE_FUEL restart " + label + " PASS");
            plugin.getLogger().info("SFUG_FOLIA_REFINERY_RESTART restart " + label + " PASS");
            ExpandedFuelProbe.verifyPersisted(origin);
            ExpandedCargoProbe.verifyPersisted(origin);
            ReplacementProbe.verifyPersisted(origin);
            plugin.getLogger().info("SFUG_FOLIA_REPLACEMENT restart " + label + " PASS");
            plugin.getLogger().info("SFUG_FOLIA_EXPANDED_CARGO restart " + label + " PASS");
            plugin.getLogger().info("SFUG_FOLIA_EXPANDED_FUEL restart " + label + " PASS");
            SolarStorageProbe.verify(origin, false,
                    new Location(anchor.getWorld(), (otherCx << 4) + 8, 295, (otherCx << 4) + 8));
            plugin.getLogger().info("SFUG_FOLIA_SOLAR_STORAGE restart " + label + " PASS");
            plugin.getLogger().info("SFUG_FOLIA_FUEL_CHAIN restart " + label + " PASS");
            plugin.getLogger().info("SFUG_FOLIA_RAINBOW restart " + label + " PASS");
            long total = fixtureCharge(origin, 13, 72, 2, PHI, networkStorage)
                    + fixtureCharge(origin, 8, 72, 2, "SFUG_GLASS_ELECTRICITY_TRANSMITTER", networkGlass)
                    + fixtureCharge(origin, 13, 72, 5, EXTRACTOR, networkConsumer)
                    + fixtureCharge(origin, 2, 72, 5, "SFUG_DRAGON_BREATH_GENERATOR", networkGenerator);
            check(total == RuntimeProbe.NETWORK_INITIAL - 80L + 720L,
                    "Owned native network energy changed on restart");
            check(RuntimeProbe.countCanonical(menu(cargoSource), BIOMASS, new int[] {24, 25}) == 0
                    && RuntimeProbe.countCanonical(menu(cargoDestination), BIOMASS, new int[] {19, 20}) == 1,
                    "Owned Cargo state changed on restart");
            plugin.getLogger().info("SFUG_FOLIA_NETWORK restart " + label + " PASS");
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
