package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.diagnostics.AddonDoctor;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetProvider;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.reactors.Reactor;
import io.github.thebusybiscuit.slimefun4.implementation.items.misc.CoolantCell;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun4.core.networks.energy.EnergyNet;
import io.github.thebusybiscuit.slimefun4.core.networks.cargo.CargoNet;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import java.util.Arrays;
import java.util.Objects;
import java.util.logging.Level;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import me.mrCookieSlime.Slimefun.api.item_transport.ItemTransportFlow;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.ExplosionResult;
import org.bukkit.block.Block;
import org.bukkit.event.entity.EntityExplodeEvent;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.plugin.java.JavaPlugin;

/** Disposable non-regionized Paper-family probe. Never packaged inside the addon. */
public final class RuntimeProbe extends JavaPlugin {
    private static final String EXPANDED_LAVA = "SFUG_ENLARGED_LAVA_GENERATOR";
    private static final int[] EXPANDED_INPUTS = {19, 20, 45, 46, 47, 48};
    private static final int[] EXPANDED_OUTPUTS = {24, 25, 50, 51, 52, 53};
    private static final String PHI = "SFUG_PHI_ELECTRICITY_STORAGE";
    private static final String DRAGON = "SFUG_DRAGON_BREATH_GENERATOR";
    private static final String EXTRACTOR = "SFUG_BIOMASS_EXTRACTOR";
    private static final String BIOMASS = "SFUG_BIOMASS_BRIQUETTE";
    private static final String ENDER = "SFUG_ENDER_CRYSTAL_GENERATOR";
    private static final String BASE = "SFUG_ENDER_CRYSTAL_GENERATOR_BASE";
    private static final String STABILIZER = "SFUG_ENDER_CRYSTAL_GENERATOR_STABILIZER";
    private static final String RUNE = "SFUG_RUNE_COMPLEX_ENDER";
    private static final long RESTART_CHARGE = 3_294_967_296L;
    private Chunk heldChunk;
    private Chunk lifecycleChunk;
    private Chunk networkChunk;
    static final long NETWORK_INITIAL = 3_000_000_016L;
    private static final String BIO_REFINERY = "SFUG_BIOFUEL_REFINERY";
    private boolean started;

    private void verifyFuelDispatch() throws ReflectiveOperationException {
        boolean nativeAdmission;
        try {
            AGenerator.class.getDeclaredMethod("permitsNativeFuelTick", Location.class, ASlimefunDataContainer.class);
            nativeAdmission = true;
        } catch (NoSuchMethodException legacy) {
            nativeAdmission = false;
        }
        var fixed = List.of(DRAGON, "SFUG_BIOFUEL_GENERATOR", "SFUG_DIESEL_GENERATOR",
                "SFUG_NETHER_STAR_GENERATOR", "SFUG_ENLARGED_COAL_GENERATOR", "SFUG_ENLARGED_BIO_REACTOR",
                EXPANDED_LAVA, "SFUG_ENLARGED_COMBUSTION_REACTOR", "SFUG_REACTION_GENERATOR");
        for (String id : fixed) {
            Class<?> type = item(id).getClass();
            var dispatch = type.getMethod("getGeneratedOutput", Location.class, ASlimefunDataContainer.class);
            check((dispatch.getDeclaringClass() == AGenerator.class) == nativeAdmission, "Wrong fuel path: " + id);
            if (nativeAdmission) {
                check(type.getDeclaredMethod("permitsNativeFuelTick", Location.class, ASlimefunDataContainer.class)
                        .getReturnType() == boolean.class, "Missing live guard: " + id);
            }
        }
        for (String id : List.of(ENDER, "SFUG_RAINBOW_REACTOR")) {
            var dispatch = item(id).getClass().getMethod(
                    "getGeneratedOutput", Location.class, ASlimefunDataContainer.class);
            check(dispatch.getDeclaringClass() != AGenerator.class, "Bonus logic bypassed: " + id);
        }
        getLogger().info("SFUG_GUARD_PATH_PASS native=" + nativeAdmission + " fixed=9 variable=2");
    }

    @Override
    public void onEnable() {
        if (Boolean.getBoolean("sfug.connected.craft.probe")) {
            Bukkit.getPluginManager().registerEvents(new ConnectedCraftProbe(this), this);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof ConsoleCommandSender) || !Boolean.getBoolean("sfug.runtime.probe")
                || args.length != 1 || !java.util.Set.of("first", "restart", "creative-enabled", "creative-disabled",
                        "crash-cut", "crash-recover", "crash-recheck").contains(args[0]) || started) {
            return true;
        }
        started = true;
        String phase = args[0];
        try {
            World world = Objects.requireNonNull(Bukkit.getWorld("smoke-world"), "Disposable world missing");
            check(Bukkit.getOnlinePlayers().isEmpty(), "Probe requires an empty disposable server");
            if (phase.equals("first")) verifyFuelDispatch();
            if (phase.startsWith("creative-")) {
                CreativeProbe.start(this, world, phase);
                return true;
            }
            if (Slimefun.getSchedulerService().isFolia()) {
                new FoliaRegionProbe(this).start(world, phase);
                return true;
            }
            String expectedPlatform = System.getProperty("sfug.runtime.platform", "");
            String platform = (Bukkit.getName() + " " + Bukkit.getVersion()).toLowerCase(java.util.Locale.ROOT);
            check(("paper".equals(expectedPlatform) && platform.contains("paper") && !platform.contains("purpur") && !platform.contains("leaf"))
                    || ("purpur".equals(expectedPlatform) && platform.contains("purpur"))
                    || ("leaf".equals(expectedPlatform) && platform.contains("leaf")),
                    "Unexpected native server platform: " + platform);
            getLogger().info("SFUG_PLATFORM_PROBE " + expectedPlatform + " PASS");
            Slimefun.getTickerTask().pauseItemTicker(EXTRACTOR);
            FuelChainProbe.pauseTickers();
            Slimefun.getTickerTask().pauseItemTicker("ENERGY_REGULATOR");
            Slimefun.getTickerTask().pauseItemTicker("CARGO_MANAGER");
            if (phase.startsWith("crash-")) {
                heldChunk = world.getChunkAt(256, 256);
                heldChunk.addPluginChunkTicket(this);
                Slimefun.getDatabaseManager().getBlockDataController().getChunkData(heldChunk);
                new CrashFuelProbe(this, world, phase, () -> pass(phase),
                        failure -> fail(phase, failure)).runTaskTimer(this, 1L, 1L);
                return true;
            }
            lifecycleChunk = world.getChunkAt(768, 768);
            lifecycleChunk.addPluginChunkTicket(this);
            Slimefun.getDatabaseManager().getBlockDataController().getChunkData(lifecycleChunk);
            heldChunk = world.getChunkAt(256, 256);
            heldChunk.addPluginChunkTicket(this);
            Slimefun.getDatabaseManager().getBlockDataController().getChunkData(heldChunk);
            networkChunk = world.getChunkAt(512, 512);
            networkChunk.addPluginChunkTicket(this);
            Slimefun.getDatabaseManager().getBlockDataController().getChunkData(networkChunk);
            if ("first".equals(phase)) {
                verifyDoctor();
                verifyDoctorRecipeControls();
                exercise(world);
                verifyEnergyNetwork(networkOrigin(world));
                FuelChainProbe.run(networkOrigin(world));
                ExpandedFuelProbe.run(networkOrigin(world));
                getLogger().info("SFUG_EXPANDED_FUEL first PASS");
                SolarStorageProbe.seed(networkOrigin(world));
                RefineryRestartProbe.seed(networkOrigin(world));
                IdleFuelProbe.seed(networkOrigin(world));
                ReplacementProbe.run(networkOrigin(world));
                getLogger().info("SFUG_REPLACEMENT first PASS");
                getLogger().info("SFUG_IDLE_FUEL first PASS");
                getLogger().info("SFUG_REFINERY_RESTART first PASS");
                getLogger().info("SFUG_FUEL_CHAIN first PASS");
                verifyThermalReactor(world);
            } else {
                verifyRestart(world, 0);
            }
        } catch (Throwable failure) {
            fail(phase, failure);
        }
        return true;
    }

    @Override
    public void onDisable() {
        if (networkChunk != null) {
            networkChunk.removePluginChunkTicket(this);
        }
        if (lifecycleChunk != null) {
            lifecycleChunk.getWorld().removePluginChunkTicket(768, 768, this);
        }
        if (heldChunk != null) {
            heldChunk.removePluginChunkTicket(this);
        }
    }

    private void exercise(World world) throws Exception {
        Location storage = at(world, 0, 72);
        SlimefunBlockData storageData = place(storage, PHI);
        EnergyNetComponent capacitor = (EnergyNetComponent) item(PHI);
        check(capacitor.getCapacityLong() == 4_294_967_296L, "Phi long capacity mismatch");
        check(capacitor.getCapacity() == Integer.MAX_VALUE, "Phi legacy capacity must saturate");
        capacitor.setCharge(storage, 3_000_000_000L, storageData);
        capacitor.addCharge(storage, 2_000_000_000L, storageData);
        check(charge(capacitor, storage, storageData) == 4_294_967_296L, "Long charge did not clamp");
        capacitor.removeCharge(storage, 1_000_000_000L, storageData);
        check(charge(capacitor, storage, storageData) == RESTART_CHARGE, "Long discharge mismatch");

        // Drive the real registered generator provider, not a substitute fuel simulator.
        Location dragon = at(world, 2, 72);
        SlimefunBlockData dragonData = place(dragon, DRAGON);
        BlockMenu dragonMenu = menu(dragonData);
        EnergyNetProvider provider = (EnergyNetProvider) item(DRAGON);
        dragonMenu.replaceExistingItem(19, new ItemStack(Material.DRAGON_BREATH, 2));
        blockOutputs(dragonMenu);
        check(output(provider, dragon, dragonData) == 0 && amount(dragonMenu, 19) == 2,
                "Blocked output consumed fuel");
        clearOutputs(dragonMenu);
        check(output(provider, dragon, dragonData) == 0 && amount(dragonMenu, 19) == 1,
                "Starting one fuel operation must consume exactly one breath");
        provider.setCharge(dragon, 512L, dragonData);
        for (int i = 0; i < 4; i++) {
            check(output(provider, dragon, dragonData) == 0, "Full generator buffer advanced fuel");
        }
        provider.setCharge(dragon, 0L, dragonData);
        long generated = 0;
        for (int i = 0; i < 40; i++) {
            generated += output(provider, dragon, dragonData);
        }
        check(generated == 720L, "Dragon fuel produced incorrect total energy: " + generated);
        blockOutputs(dragonMenu);
        for (int i = 0; i < 3; i++) {
            check(output(provider, dragon, dragonData) == 0 && amount(dragonMenu, 19) == 1,
                    "Finished blocked operation consumed or generated extra fuel");
        }
        clearOutputs(dragonMenu);
        check(output(provider, dragon, dragonData) == 0, "Completing fuel generated extra energy");
        check(quantity(dragonMenu, Material.GLASS_BOTTLE) == 1 && amount(dragonMenu, 19) == 1,
                "Dragon Breath must return exactly one bottle and retain the second fuel");

        // Tick the native AContainer handler while its automatic ticker is paused.
        Location extractor = at(world, 4, 72);
        SlimefunBlockData extractorData = place(extractor, EXTRACTOR);
        SlimefunItem extractorItem = item(EXTRACTOR);
        BlockMenu extractorMenu = menu(extractorData);
        EnergyNetComponent machine = (EnergyNetComponent) extractorItem;
        machine.setCharge(extractor, 128L, extractorData);
        extractorMenu.replaceExistingItem(19, new ItemStack(Material.DRIED_KELP_BLOCK, 4));
        blockOutputs(extractorMenu);
        tick(extractorItem, extractor, extractorData);
        check(amount(extractorMenu, 19) == 4 && charge(machine, extractor, extractorData) == 128L,
                "Blocked refinery start consumed input or energy");
        clearOutputs(extractorMenu);
        tick(extractorItem, extractor, extractorData);
        check(amount(extractorMenu, 19) == 4, "Refinery removed input before completion");
        for (int i = 0; i < 20; i++) {
            tick(extractorItem, extractor, extractorData);
        }
        check(charge(machine, extractor, extractorData) == 48L, "Refinery energy cost mismatch");
        blockOutputs(extractorMenu);
        for (int i = 0; i < 3; i++) {
            tick(extractorItem, extractor, extractorData);
        }
        check(charge(machine, extractor, extractorData) == 48L && amount(extractorMenu, 19) == 4,
                "Completed refinery charged or consumed ingredients while blocked");
        clearOutputs(extractorMenu);
        tick(extractorItem, extractor, extractorData);
        check(amount(extractorMenu, 19) == 0, "Refinery did not consume exactly four kelp blocks on commit");
        verifyBiomass(extractorMenu);
        tick(extractorItem, extractor, extractorData);
        verifyBiomass(extractorMenu);

        // Real module placement data and physical material checks.
        Location ender = at(world, 6, 72);
        SlimefunBlockData enderData = place(ender, ENDER);
        BlockMenu enderMenu = menu(enderData);
        EnergyNetProvider modular = (EnergyNetProvider) item(ENDER);
        enderMenu.replaceExistingItem(19, item(RUNE).getItem().clone());
        check(output(modular, ender, enderData) == 0 && amount(enderMenu, 19) == 1,
                "Incomplete module column consumed a rune");
        Location base = at(world, 6, 71);
        place(base, BASE);
        place(at(world, 6, 70), STABILIZER);
        SlimefunBlockData unrelatedEnder = place(ender.clone().add(0, 20, 0), ENDER);
        check(output(modular, ender, unrelatedEnder) == 0 && amount(enderMenu, 19) == 1,
                "Ender generator accepted another block's data");
        IdleFuelProbe.assertIdleFull((me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator) modular, ender, enderData, 19);
        modular.setCharge(ender, 0L, enderData);
        check(output(modular, ender, enderData) == 0 && amount(enderMenu, 19) == 0,
                "Valid column did not start exactly one rune");
        check(output(modular, ender, enderData) == 256, "Valid module generation mismatch");
        base.getBlock().setType(Material.STONE, false);
        for (int i = 0; i < 3; i++) {
            check(output(modular, ender, enderData) == 0, "Stale cache identity generated power");
        }
        base.getBlock().setType(item(BASE).getItem().getType(), false);
        check(output(modular, ender, enderData) == 256, "Restored module failed to resume");
        at(world, 6, 73).getBlock().setType(Material.OBSIDIAN, false);
        Location socket = new Location(world, 4102.5, 74, 4096.5);
        EnderCrystal firstCrystal = world.spawn(socket, EnderCrystal.class);
        check(output(modular, ender, enderData) == 256, "Unlinked crystal provided a bonus");
        check("BOUND".equals(bindCrystal(modular, ender, enderData, firstCrystal)),
                "Live crystal association failed");
        check("ALREADY_BOUND".equals(bindCrystal(modular, ender, enderData, firstCrystal)),
                "Repeated binding was not idempotent");
        check(output(modular, ender, enderData) == 512, "Bound crystal failed to double generation");
        modular.setCharge(ender, 14_080L, enderData);
        check(output(modular, ender, enderData) == 256, "Crystal bonus exceeded buffer room");
        modular.setCharge(ender, 14_336L, enderData);
        check(output(modular, ender, enderData) == 0, "Full buffer produced a crystal bonus");
        modular.setCharge(ender, 0L, enderData);
        EnderCrystal replacement = world.spawn(socket, EnderCrystal.class);
        check("OCCUPIED".equals(bindCrystal(modular, ender, enderData, replacement)),
                "Multiple active crystals were accepted");
        firstCrystal.remove();
        check(output(modular, ender, enderData) == 256, "Removed crystal still provided a bonus");
        check("BOUND".equals(bindCrystal(modular, ender, enderData, replacement)),
                "Stale association prevented replacement");
        check(output(modular, ender, enderData) == 512, "Replacement crystal bonus missing");
        enderData.setData("sfug-crystal-link", "invalid");
        check(output(modular, ender, enderData) == 256, "Malformed link provided a bonus");
        check("BOUND".equals(bindCrystal(modular, ender, enderData, replacement)),
                "Malformed link prevented explicit replacement");
        check(activeCrystal(modular, ender, enderData), "Replacement binding is not active");
        verifyRainbow(world, replacement);

        Location star = at(world, 8, 72);
        SlimefunBlockData starData = place(star, "SFUG_NETHER_STAR_GENERATOR");
        BlockMenu starMenu = menu(starData);
        EnergyNetProvider starProvider = (EnergyNetProvider) item("SFUG_NETHER_STAR_GENERATOR");
        starMenu.replaceExistingItem(19, new ItemStack(Material.NETHER_STAR, 2));
        check(output(starProvider, star, starData) == 0 && amount(starMenu, 19) == 1,
                "Nether Star Generator must start one fuel operation");
        long starEnergy = 0;
        for (int i = 0; i < 240; i++) {
            starEnergy += output(starProvider, star, starData);
        }
        check(starEnergy == 15_360L && amount(starMenu, 19) == 1,
                "Nether Star Generator nominal fuel budget mismatch");
        check(output(starProvider, star, starData) == 0, "Nether Star completion produced extra energy");

        Location transmitter = at(world, 12, 72);
        SlimefunItem glassItem = item("SFUG_GLASS_ELECTRICITY_TRANSMITTER");
        SlimefunBlockData glassData = place(transmitter, glassItem.getId());
        EnergyNetComponent glass = (EnergyNetComponent) glassItem;
        check(glass.getCapacityLong() == 16 && glass.getEnergyComponentType()
                == io.github.thebusybiscuit.slimefun4.core.networks.energy.EnergyNetComponentType.CAPACITOR,
                "Glass transmitter is not a native 16 J capacitor");
        ItemStack recipeOutput = glassItem.getRecipeOutput();
        check(recipeOutput.getAmount() == 4 && SlimefunItem.getByItem(recipeOutput) == glassItem,
                "Glass transmitter recipe must output four canonical items");
        glass.setCharge(transmitter, 100L, glassData);
        check(charge(glass, transmitter, glassData) == 16L, "Glass transmitter capacity exceeded");

        verifyExpandedPresets();
        Location lava = at(world, 14, 72);
        SlimefunBlockData lavaData = place(lava, EXPANDED_LAVA);
        BlockMenu lavaMenu = menu(lavaData);
        EnergyNetProvider lavaProvider = (EnergyNetProvider) item(EXPANDED_LAVA);
        check(lavaMenu.toInventory().getSize() == 54, "Expanded lava menu has incorrect size");
        lavaMenu.replaceExistingItem(48, new ItemStack(Material.LAVA_BUCKET));
        for (int slot : EXPANDED_OUTPUTS) {
            lavaMenu.replaceExistingItem(slot, new ItemStack(Material.COBBLESTONE, 64));
        }
        check(output(lavaProvider, lava, lavaData) == 0 && amount(lavaMenu, 48) == 1,
                "Full expanded outputs consumed a lava bucket");
        lavaMenu.replaceExistingItem(53, null);
        check(output(lavaProvider, lava, lavaData) == 0 && amount(lavaMenu, 48) == 0,
                "Extra input slot did not start native fuel");
        long lavaEnergy = 0;
        for (int i = 0; i < 80; i++) {
            lavaEnergy += output(lavaProvider, lava, lavaData);
        }
        check(lavaEnergy == 800L, "Expanded lava changed native energy yield");
        lavaMenu.replaceExistingItem(53, new ItemStack(Material.COBBLESTONE, 64));
        check(output(lavaProvider, lava, lavaData) == 0 && amount(lavaMenu, 53) == 64,
                "Completed operation overwrote blocked extra output");
        lavaMenu.replaceExistingItem(53, null);
        check(output(lavaProvider, lava, lavaData) == 0
                && lavaMenu.getItemInSlot(53).getType() == Material.BUCKET
                && amount(lavaMenu, 53) == 1, "Expanded output did not return exactly one bucket");
        lavaMenu.replaceExistingItem(47, new ItemStack(Material.LAVA_BUCKET));

        Location endless = at(world, 10, 72);
        SlimefunBlockData endlessData = place(endless, "SFUG_ENDLESS_GENERATOR");
        at(world, 11, 72).getBlock().setType(Material.REDSTONE_BLOCK, false);
        check(output((EnergyNetProvider) item("SFUG_ENDLESS_GENERATOR"), endless, endlessData) == 0,
                "Creative generator produced power with default configuration disabled");
    }

    private static void verifyExpandedPresets() {
        for (String id : new String[] {"SFUG_ENLARGED_COAL_GENERATOR", "SFUG_ENLARGED_BIO_REACTOR",
                EXPANDED_LAVA, "SFUG_ENLARGED_COMBUSTION_REACTOR"}) {
            BlockMenuPreset preset = Objects.requireNonNull(BlockMenuPreset.getPreset(id), "Missing " + id);
            check(preset.getSize() == 54 && preset.getInventorySlots().size() == 12,
                    "Expanded physical menu contract failed: " + id);
            check(Arrays.equals(EXPANDED_INPUTS, preset.getSlotsAccessedByItemTransport(ItemTransportFlow.INSERT)),
                    "Expanded cargo insertion mapping failed: " + id);
            check(Arrays.equals(EXPANDED_OUTPUTS, preset.getSlotsAccessedByItemTransport(ItemTransportFlow.WITHDRAW)),
                    "Expanded cargo withdrawal mapping failed: " + id);
            for (int slot : EXPANDED_OUTPUTS) {
                check(preset.getInventorySlots().contains(slot) && preset.getMenuClickHandler(slot) != null,
                        "Expanded output slot not protected: " + id + "/" + slot);
            }
            for (int slot : EXPANDED_INPUTS) {
                check(preset.getInventorySlots().contains(slot), "Expanded input slot unavailable: " + id);
            }
        }
    }

    private static void verifyRainbow(World world, EnderCrystal explosionSource) {
        String rainbowId = "SFUG_RAINBOW_REACTOR";
        String glassId = "SFUG_REINFORCED_RAINBOW_GLASS";
        Location core = new Location(world, 4104, 88, 4104);
        SlimefunBlockData data = place(core, rainbowId);
        BlockMenu menu = menu(data);
        EnergyNetProvider provider = (EnergyNetProvider) item(rainbowId);
        menu.replaceExistingItem(19, item("SFUG_RAINBOW_ALLOY").getItem().clone());
        check(output(provider, core, data) == 0 && amount(menu, 19) == 1,
                "Incomplete Rainbow structure consumed fuel");
        int glassCount = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx == 0 && dz == 0 && dy >= 0) continue;
                    place(core.clone().add(dx, dy, dz), glassId);
                    glassCount++;
                }
            }
        }
        check(glassCount == 122, "Rainbow fixture must use 122 modules");
        SlimefunBlockData unrelatedRainbow = place(core.clone().add(0, 20, 0), rainbowId);
        check(output(provider, core, unrelatedRainbow) == 0 && amount(menu, 19) == 1,
                "Rainbow accepted another block's data");
        world.setStorm(false);
        world.setThundering(false);
        IdleFuelProbe.assertIdleFull((me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator) provider, core, data, 19);
        provider.setCharge(core, 0L, data);
        check(output(provider, core, data) == 0 && amount(menu, 19) == 0,
                "Complete Rainbow structure did not start native fuel");
        check(output(provider, core, data) == 768, "Rainbow clear-weather output mismatch");
        Location missing = core.clone().add(-1, 0, 0);
        missing.getBlock().setType(Material.STONE, false);
        check(output(provider, core, data) == 0, "Rainbow accepted a stale physical glass block");
        missing.getBlock().setType(item(glassId).getItem().getType(), false);
        world.setStorm(true);
        world.setThundering(true);
        check(world.isThundering(), "Could not establish thunder fixture");
        check(output(provider, core, data) == 1152, "Rainbow thunder boost mismatch");
        provider.setCharge(core, 32768L - 768L, data);
        check(output(provider, core, data) == 768, "Rainbow thunder boost exceeded buffer room");
        provider.setCharge(core, 0L, data);
        world.setThundering(false);
        world.setStorm(false);

        check(item(glassId) instanceof io.github.thebusybiscuit.slimefun4.core.attributes.WitherProof,
                "Glass did not inherit native WitherProof behavior");
        check(item(glassId).getRecipeOutput().getAmount() == 8, "Glass recipe output mismatch");
        Block registered = missing.getBlock();
        Block vanilla = core.clone().add(3, 0, 0).getBlock();
        vanilla.setType(Material.LIGHT_BLUE_STAINED_GLASS, false);
        List<Block> affected = new ArrayList<>(List.of(registered, vanilla));
        EntityExplodeEvent event = new EntityExplodeEvent(explosionSource, core, affected,
                1.0F, ExplosionResult.DESTROY);
        Bukkit.getPluginManager().callEvent(event);
        check(!event.blockList().contains(registered) && event.blockList().contains(vanilla)
                && registered.getType() == item(glassId).getItem().getType(),
                "Native explosion handling did not protect only registered rainbow glass");
    }

    private static String bindCrystal(EnergyNetProvider provider, Location location,
                                      ASlimefunDataContainer data, EnderCrystal crystal) throws Exception {
        var method = provider.getClass().getDeclaredMethod("bindCrystal", Location.class,
                ASlimefunDataContainer.class, EnderCrystal.class);
        method.setAccessible(true);
        return method.invoke(provider, location, data, crystal).toString();
    }

    private static boolean activeCrystal(EnergyNetProvider provider, Location location,
                                         ASlimefunDataContainer data) throws Exception {
        var method = provider.getClass().getDeclaredMethod("hasActiveCrystal", Location.class,
                ASlimefunDataContainer.class);
        method.setAccessible(true);
        return (boolean) method.invoke(provider, location, data);
    }

    private void verifyRestart(World world, int attempt) {
        try {
            Location storage = at(world, 0, 72);
            Location dragon = at(world, 2, 72);
            Location extractor = at(world, 4, 72);
            SlimefunBlockData storageData = StorageCacheUtils.getBlock(storage);
            SlimefunBlockData dragonData = StorageCacheUtils.getBlock(dragon);
            SlimefunBlockData extractorData = StorageCacheUtils.getBlock(extractor);
            SlimefunBlockData lavaData = StorageCacheUtils.getBlock(at(world, 14, 72));
            Location ender = at(world, 6, 72);
            SlimefunBlockData enderData = StorageCacheUtils.getBlock(ender);
            SlimefunBlockData baseData = StorageCacheUtils.getBlock(at(world, 6, 71));
            SlimefunBlockData stabilizerData = StorageCacheUtils.getBlock(at(world, 6, 70));
            SlimefunBlockData networkStorage = StorageCacheUtils.getBlock(netAt(world, 13, 72, 2));
            SlimefunBlockData networkGlass = StorageCacheUtils.getBlock(netAt(world, 8, 72, 2));
            SlimefunBlockData networkConsumer = StorageCacheUtils.getBlock(netAt(world, 13, 72, 5));
            SlimefunBlockData networkGenerator = StorageCacheUtils.getBlock(netAt(world, 2, 72, 5));
            SlimefunBlockData cargoSource = StorageCacheUtils.getBlock(netAt(world, 2, 100, 8));
            SlimefunBlockData cargoDestination = StorageCacheUtils.getBlock(netAt(world, 10, 100, 8));
            SlimefunBlockData thermalData = StorageCacheUtils.getBlock(netAt(world, 8, 120, 8));
            SlimefunBlockData thermalPort = StorageCacheUtils.getBlock(netAt(world, 8, 123, 8));
            if (!NativeRecoveryProbe.ready(world) || !ReplacementProbe.ready(networkOrigin(world)) || !ExpandedCargoProbe.ready(networkOrigin(world)) || !IdleFuelProbe.ready(networkOrigin(world)) || !RefineryRestartProbe.ready(networkOrigin(world))
                    || !ModularCycleProbe.ready(ender, new Location(world, 4104, 88, 4104))
                    || !ExpandedFuelProbe.ready(networkOrigin(world)) || !SolarStorageProbe.ready(networkOrigin(world)) || !FuelChainProbe.ready(networkOrigin(world)) || !ready(networkStorage) || !ready(networkGlass) || !ready(networkConsumer)
                    || !ready(networkGenerator) || !ready(cargoSource) || !ready(cargoDestination)
                    || !ready(thermalData) || !ready(thermalPort)
                    || !ready(storageData) || !ready(dragonData) || !ready(extractorData) || !ready(lavaData)
                    || !ready(enderData) || baseData == null || stabilizerData == null
                    || !activeCrystal((EnergyNetProvider) item(ENDER), ender, enderData)) {
                check(attempt < 100, "Persisted fixture data did not finish loading; replacement readiness: "
                        + ReplacementProbe.describeReadiness(networkOrigin(world)));
                Bukkit.getScheduler().runTaskLater(this, () -> verifyRestart(world, attempt + 1), 2L);
                return;
            }
            check(PHI.equals(storageData.getSfId()) && DRAGON.equals(dragonData.getSfId())
                    && EXTRACTOR.equals(extractorData.getSfId()), "Restart changed registered block identity");
            check(charge((EnergyNetComponent) item(PHI), storage, storageData) == RESTART_CHARGE,
                    "Restart lost or truncated stored long energy");
            BlockMenu dragonMenu = menu(dragonData);
            check(quantity(dragonMenu, Material.GLASS_BOTTLE) == 1 && amount(dragonMenu, 19) == 1,
                    "Restart changed completed generator inventory");
            verifyBiomass(menu(extractorData));
            check(charge((EnergyNetComponent) item(EXTRACTOR), extractor, extractorData) == 48L,
                    "Restart changed refinery charge");
            BlockMenu lavaMenu = menu(lavaData);
            check(EXPANDED_LAVA.equals(lavaData.getSfId()) && lavaMenu.toInventory().getSize() == 54,
                    "Restart changed expanded machine identity or size");
            check(amount(lavaMenu, 47) == 1 && lavaMenu.getItemInSlot(47).getType() == Material.LAVA_BUCKET,
                    "Restart lost extra-slot fuel");
            check(amount(lavaMenu, 53) == 1 && lavaMenu.getItemInSlot(53).getType() == Material.BUCKET,
                    "Restart lost extra-slot byproduct");
            check(activeCrystal((EnergyNetProvider) item(ENDER), ender, enderData),
                    "Persisted crystal association was not restored");
            long persistedEnergy = charge((EnergyNetComponent) item(PHI), netAt(world, 13, 72, 2), networkStorage)
                    + charge((EnergyNetComponent) item("SFUG_GLASS_ELECTRICITY_TRANSMITTER"),
                        netAt(world, 8, 72, 2), networkGlass)
                    + charge((EnergyNetComponent) item(EXTRACTOR), netAt(world, 13, 72, 5), networkConsumer)
                    + charge((EnergyNetComponent) item(DRAGON), netAt(world, 2, 72, 5), networkGenerator);
            check(persistedEnergy == NETWORK_INITIAL - 80L + 720L, "Network charge changed after restart");
            check(countCanonical(menu(cargoSource), BIOMASS, new int[] {24, 25}) == 0
                    && countCanonical(menu(cargoDestination), BIOMASS, new int[] {19, 20}) == 1,
                    "Cargo destination identity or source quantity changed after restart");
            ItemStack thermalProduct = menu(thermalPort).getItemInSlot(40);
            check(thermalProduct != null && thermalProduct.getAmount() == 1
                    && thermalProduct.isSimilar(SlimefunItems.NEPTUNIUM)
                    && SlimefunItem.getByItem(thermalProduct) == item("NEPTUNIUM"),
                    "Thermal port byproduct did not survive restart");
            check(amount(menu(thermalData), 25) + amount(menu(thermalPort), 25) == 0,
                    "Thermal coolant balance changed after restart");
            check(amount(menu(thermalData), 19) + amount(menu(thermalPort), 19) == 1,
                    "Thermal fuel balance changed after restart");
            FuelChainProbe.verifyPersisted(networkOrigin(world));
            RefineryRestartProbe.verifyRestart(networkOrigin(world));
            IdleFuelProbe.verifyRestart(networkOrigin(world));
            getLogger().info("SFUG_IDLE_FUEL restart PASS");
            getLogger().info("SFUG_REFINERY_RESTART restart PASS");
            ExpandedFuelProbe.verifyPersisted(networkOrigin(world));
            ExpandedCargoProbe.verifyPersisted(networkOrigin(world));
            ReplacementProbe.verifyPersisted(networkOrigin(world));
            getLogger().info("SFUG_REPLACEMENT restart PASS");
            getLogger().info("SFUG_EXPANDED_CARGO restart PASS");
            getLogger().info("SFUG_EXPANDED_FUEL restart PASS");
            ModularCycleProbe.verifyPersisted(ender, new Location(world, 4104, 88, 4104));
            getLogger().info("SFUG_MODULAR_CYCLE restart PASS");
            SolarStorageProbe.verify(networkOrigin(world), true, null);
            getLogger().info("SFUG_SOLAR_STORAGE restart PASS");
            getLogger().info("SFUG_FUEL_CHAIN restart PASS");
            verifyDoctor();
            NativeRecoveryProbe.observe(this, world, true, () -> pass("restart"), failure -> fail("restart", failure));
        } catch (Throwable failure) {
            fail("restart", failure);
        }
    }

    /** Native regulator discovery and distribution, including a connector outside direct reach. */
    /** Real native reactor and access-port transactions, including every progressing fuel tick. */
    private void verifyThermalReactor(World world) {
        String thermalId = "SFUG_THERMAL_NEUTRON_REACTOR";
        String coolantId = "SFUG_THERMAL_NEUTRON_REACTOR_COOLANT_CELL";
        Location location = netAt(world, 8, 120, 8);
        Location portLocation = location.clone().add(0, 3, 0);
        SlimefunBlockData data = place(location, thermalId);
        SlimefunBlockData portData = place(portLocation, "REACTOR_ACCESS_PORT");
        Reactor reactor = (Reactor) item(thermalId);
        ASlimefunDataContainer nativeData = data;
        BlockMenu menu = menu(data);
        BlockMenu port = menu(portData);
        check(item(coolantId) instanceof CoolantCell, "Thermal coolant is not recognized by the native port");
        ItemStack coolant = item(coolantId).getItem().clone();
        coolant.setAmount(48);
        int[] cargoSlots = port.getPreset().getSlotsAccessedByItemTransport(port,
                ItemTransportFlow.INSERT, coolant);
        check(Arrays.equals(cargoSlots, reactor.getCoolantSlots()), "Native cargo sent coolant to fuel slots");
        check(Arrays.equals(port.getPreset().getSlotsAccessedByItemTransport(port,
                ItemTransportFlow.INSERT, SlimefunItems.URANIUM), reactor.getFuelSlots()),
                "Native cargo failed uranium fuel-slot routing");

        // Keep every native water-check location valid, including after scheduled callbacks.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                location.clone().add(dx, -1, dz).getBlock().setType(Material.STONE, false);
                location.clone().add(dx, 0, dz).getBlock().setType(Material.WATER, false);
            }
        }
        ItemStack uranium = SlimefunItems.URANIUM.clone();
        uranium.setAmount(2);
        port.replaceExistingItem(19, uranium);
        port.replaceExistingItem(25, coolant);
        menu.replaceExistingItem(40, new ItemStack(Material.COBBLESTONE, 64));
        port.replaceExistingItem(40, new ItemStack(Material.COBBLESTONE, 64));
        check(reactor.getGeneratedOutputLong(location, nativeData) == 0
                && reactor.getMachineProcessor().getOperation(location) == null
                && amount(menu, 19) + amount(port, 19) == 2,
                "Blocked reactor and port outputs consumed fuel");
        port.replaceExistingItem(40, null);
        // Idle Generator mode must leave all fuel untouched when the
        // buffer is full or one joule short of a complete paid tick.
        nativeData.setData("reactor-mode", "generator");
        long capacity = reactor.getCapacityLong();
        for (long charge : new long[] {capacity, capacity - reactor.getEnergyProduction() + 1L}) {
            reactor.setCharge(location, charge, nativeData);
            check(reactor.getGeneratedOutputLong(location, nativeData) == 0
                    && reactor.getMachineProcessor().getOperation(location) == null
                    && amount(menu, 19) + amount(port, 19) == 2
                    && amount(menu, 25) + amount(port, 25) == 48
                    && reactor.getChargeLong(location, nativeData) == charge,
                    "Idle Generator-mode thermal reactor consumed fuel with insufficient buffer room");
        }
        String validCharge = nativeData.getData("energy-charge");
        try {
            for (String invalid : new String[] {"not-a-number", "-1", Long.toString(capacity + 1L)}) {
                nativeData.setData("energy-charge", invalid);
                check(reactor.getGeneratedOutputLong(location, nativeData) == 0
                        && reactor.getMachineProcessor().getOperation(location) == null
                        && amount(menu, 19) + amount(port, 19) == 2
                        && amount(menu, 25) + amount(port, 25) == 48
                        && invalid.equals(nativeData.getData("energy-charge")),
                        "Invalid thermal charge consumed idle fuel or rewrote stored state");
            }
        } finally {
            nativeData.setData("energy-charge", validCharge);
        }
        // Production mode intentionally permits starting a fuel cycle
        // with a full energy buffer. Preserve that native distinction.
        reactor.setCharge(location, capacity, nativeData);
        nativeData.setData("reactor-mode", "production");
        check(reactor.getGeneratedOutputLong(location, nativeData) == 0
                && amount(menu, 19) + amount(port, 19) == 1,
                "Full Production-mode port-fed reactor did not start exactly one uranium");
        nativeData.setData("reactor-mode", "generator");
        var operation = Objects.requireNonNull(reactor.getMachineProcessor().getOperation(location));
        check(operation.getTotalTicks() == 2400 && operation.getProgress() == 0,
                "Native thermal fuel operation duration mismatch");
        reactor.setCharge(location, reactor.getCapacityLong(), nativeData);
        for (int i = 0; i < 5; i++) {
            check(reactor.getGeneratedOutputLong(location, nativeData) == 0,
                    "Full thermal buffer produced power");
        }
        check(operation.getProgress() == 0 && amount(menu, 25) + amount(port, 25) == 48,
                "Full buffer advanced fuel or consumed coolant");
        // Exactly one tick of free buffer room must admit native progression.
        reactor.setCharge(location, capacity - reactor.getEnergyProduction(), nativeData);
        // Check a stale physical port does not expose its cached menu or take fuel.
        Material portMaterial = portLocation.getBlock().getType();
        portLocation.getBlock().setType(Material.STONE, false);
        check(reactor.getGeneratedOutputLong(location, nativeData) == 448
                && operation.getProgress() == 1 && amount(port, 25) == 48,
                "Stale access-port material did not fail closed");
        portLocation.getBlock().setType(portMaterial, false);
        reactor.setCharge(location, 0L, nativeData);
        driveThermal(world, location, data, reactor, menu, port, operation, 448L);
    }

    private void driveThermal(World world, Location location, SlimefunBlockData data, Reactor reactor,
                              BlockMenu menu, BlockMenu port,
                              io.github.thebusybiscuit.slimefun4.implementation.operations.FuelOperation operation,
                              long generated) {
        try {
            ASlimefunDataContainer nativeData = data;
            check(!reactor.willExplode(location, nativeData), "Watered and cooled reactor queued an explosion");
            int before = operation.getProgress();
            int batch = Math.min(50, operation.getTotalTicks() - before);
            for (int i = 0; i < batch; i++) {
                generated += reactor.getGeneratedOutputLong(location, nativeData);
            }
            int progress = operation.getProgress();
            check(progress == before + batch && generated == 448L * progress,
                    "Thermal generation or native fuel progression mismatch");
            check(amount(menu, 25) + amount(port, 25) == 48 - progress / 50,
                    "Thermal coolant conservation mismatch");
            long nextEnergy = generated;
            if (!operation.isFinished()) {
                Bukkit.getScheduler().runTaskLater(this,
                        () -> driveThermal(world, location, data, reactor, menu, port, operation, nextEnergy), 2L);
                return;
            }
            check(progress == 2400 && generated == 1_075_200L,
                    "Full native thermal fuel cycle did not generate exactly 1,075,200 J");
            // Let every scheduled native water check complete before testing completion.
            Bukkit.getScheduler().runTaskLater(this,
                    () -> finishThermal(world, location, data, reactor, menu, port, operation), 2L);
        } catch (Throwable failure) {
            fail("first", failure);
        }
    }

    private void finishThermal(World world, Location location, SlimefunBlockData data, Reactor reactor,
                               BlockMenu menu, BlockMenu port,
                               io.github.thebusybiscuit.slimefun4.implementation.operations.FuelOperation operation) {
        try {
            ASlimefunDataContainer nativeData = data;
            check(!reactor.willExplode(location, nativeData), "Full watered fuel cycle queued an explosion");
        port.replaceExistingItem(40, new ItemStack(Material.COBBLESTONE, 64));
        for (int i = 0; i < 3; i++) {
            check(reactor.getGeneratedOutputLong(location, nativeData) == 0
                    && reactor.getMachineProcessor().getOperation(location) == operation
                    && amount(menu, 40) == 64 && amount(port, 40) == 64,
                    "Blocked thermal byproduct was lost, duplicated or advanced");
        }
        port.replaceExistingItem(40, null);
        // Clear reactor output too: the core first transfers any existing output to the port.
        menu.replaceExistingItem(40, null);
        check(reactor.getGeneratedOutputLong(location, nativeData) == 0
                && reactor.getMachineProcessor().getOperation(location) == null,
                "Thermal completion did not end the native operation");
        ItemStack result = port.getItemInSlot(40);
        check(result != null && result.getAmount() == 1
                && result.isSimilar(SlimefunItems.NEPTUNIUM)
                && SlimefunItem.getByItem(result) == item("NEPTUNIUM"),
                "Thermal access port lost the canonical neptunium byproduct");
        check(amount(menu, 19) + amount(port, 19) == 1,
                "Thermal completion consumed additional uranium");

        // Do not run this reactor in a power network; this is a disposable direct
        // provider fixture. Only the real native hazard flag is observed here.
        check(!reactor.willExplode(location, nativeData), "Cooled completion queued an explosion");
        getLogger().info("SFUG_THERMAL_PROBE PASS: all 2400 native ticks, 48 coolant cells, exact energy and output conservation");
        SolarStorageProbe.verify(networkOrigin(world), true, null);
        getLogger().info("SFUG_SOLAR_STORAGE first PASS");
        ModularCycleProbe.start(this, at(world, 6, 72), new Location(world, 4104, 88, 4104), 0L, () -> {
            getLogger().info("SFUG_MODULAR_CYCLE first PASS");
            beginCargo(world);
        }, failure -> fail("first", failure));
        } catch (Throwable failure) {
            fail("first", failure);
        }
    }

    static void verifyEnergyNetwork(Location origin) {
        Location regulator = fixtureAt(origin, 2, 72, 2);
        Location transmitter = fixtureAt(origin, 8, 72, 2);
        Location storage = fixtureAt(origin, 13, 72, 2);
        Location consumer = fixtureAt(origin, 13, 72, 5);
        Location generator = fixtureAt(origin, 2, 72, 5);
        SlimefunBlockData regulatorData = place(regulator, "ENERGY_REGULATOR");
        SlimefunBlockData glassData = place(transmitter, "SFUG_GLASS_ELECTRICITY_TRANSMITTER");
        SlimefunBlockData storageData = place(storage, PHI);
        SlimefunBlockData consumerData = place(consumer, EXTRACTOR);
        SlimefunBlockData generatorData = place(generator, DRAGON);
        EnergyNet network = EnergyNet.getNetworkFromLocationOrCreate(regulator);

        for (int i = 0; i < 32 && !(network.getGenerators().containsKey(generator)
                && network.getCapacitors().containsKey(transmitter)
                && network.getCapacitors().containsKey(storage)
                && network.getConsumers().containsKey(consumer)); i++) {
            network.tick(regulator.getBlock(), regulatorData);
        }
        check(network.getGenerators().size() == 1 && network.getGenerators().containsKey(generator),
                "Native EnergyNet did not discover the addon generator");
        check(network.getCapacitors().size() == 2 && network.getCapacitors().containsKey(transmitter)
                && network.getCapacitors().containsKey(storage),
                "Native EnergyNet did not discover glass-linked storage");
        check(network.getConsumers().size() == 1 && network.getConsumers().containsKey(consumer),
                "Native EnergyNet did not discover the addon consumer beyond the regulator's direct reach");

        EnergyNetComponent glass = (EnergyNetComponent) item("SFUG_GLASS_ELECTRICITY_TRANSMITTER");
        EnergyNetComponent phi = (EnergyNetComponent) item(PHI);
        EnergyNetComponent extractor = (EnergyNetComponent) item(EXTRACTOR);
        EnergyNetProvider dragon = (EnergyNetProvider) item(DRAGON);
        glass.setCharge(transmitter, 16L, glassData);
        phi.setCharge(storage, 3_000_000_000L, storageData);
        network.tick(regulator.getBlock(), regulatorData);
        check(charge(extractor, consumer, consumerData) == 128L, "Native network failed to fill consumer");
        check(charge(phi, storage, storageData) > Integer.MAX_VALUE,
                "Native network truncated long-capacity storage");
        long balance = networkCharge(network);
        check(balance == NETWORK_INITIAL, "Native network initial energy was not conserved: " + balance);

        // Spend one authentic recipe's worth of energy and observe replenishment through the real network.
        BlockMenu consumerMenu = menu(consumerData);
        consumerMenu.replaceExistingItem(19, new ItemStack(Material.DRIED_KELP_BLOCK, 4));
        tick(item(EXTRACTOR), consumer, consumerData);
        for (int i = 0; i < 20; i++) {
            tick(item(EXTRACTOR), consumer, consumerData);
        }
        tick(item(EXTRACTOR), consumer, consumerData);
        verifyBiomass(consumerMenu);
        check(networkCharge(network) == NETWORK_INITIAL - 80L, "Native consumer debit mismatch");
        network.tick(regulator.getBlock(), regulatorData);
        check(charge(extractor, consumer, consumerData) == 128L
                && networkCharge(network) == NETWORK_INITIAL - 80L,
                "Native network replenishment did not conserve charge");

        // A real fuel cycle deposits 720 J into the same network.
        BlockMenu generatorMenu = menu(generatorData);
        generatorMenu.replaceExistingItem(19, new ItemStack(Material.DRAGON_BREATH));
        network.tick(regulator.getBlock(), regulatorData);
        check(amount(generatorMenu, 19) == 0 && networkCharge(network) == NETWORK_INITIAL - 80L,
                "Native network fuel start changed the energy balance");
        for (int i = 0; i < 40; i++) {
            network.tick(regulator.getBlock(), regulatorData);
        }
        network.tick(regulator.getBlock(), regulatorData);
        check(networkCharge(network) == NETWORK_INITIAL - 80L + 720L,
                "Native network did not conserve generated power");
        check(quantity(generatorMenu, Material.GLASS_BOTTLE) == 1,
                "Network-driven generator did not return exactly one bottle");
        check(charge(dragon, generator, generatorData) <= dragon.getCapacityLong(),
                "Generator buffer exceeded capacity");
        check(charge(glass, transmitter, glassData) <= 16L, "Glass transmitter exceeded capacity");
        check(charge(phi, storage, storageData) > Integer.MAX_VALUE, "Long storage lost high bits");
    }

    private static long networkCharge(EnergyNet network) {
        long total = 0;
        for (var components : List.of(network.getGenerators(), network.getCapacitors(), network.getConsumers())) {
            for (var entry : components.entrySet()) {
                var data = StorageCacheUtils.getBlock(entry.getKey());
                check(data != null && data.isDataLoaded(), "Network component lost loaded storage");
                total = Math.addExact(total, entry.getValue().getChargeLong(entry.getKey(), data));
            }
        }
        return total;
    }

    private static Location networkOrigin(World world) {
        return new Location(world, 8192, 0, 8192);
    }

    static Location fixtureAt(Location origin, int x, int y, int z) {
        return origin.clone().add(x, y, z);
    }

    private static Location netAt(World world, int x, int y, int z) {
        return fixtureAt(networkOrigin(world), x, y, z);
    }

    record CargoFixture(CargoNet network, Location manager, SlimefunBlockData managerData,
                                BlockMenu source, BlockMenu destination) {}

    /** Actual native CargoNet routes an authentic producer output to a refinery. */
    private void beginCargo(World world) {
        driveCargo(prepareCargo(networkOrigin(world)), 0, false);
    }

    static CargoFixture prepareCargo(Location origin) {
        Location source = fixtureAt(origin, 2, 100, 8);
        Location destination = fixtureAt(origin, 10, 100, 8);
        Location input = fixtureAt(origin, 3, 100, 8);
        Location output = fixtureAt(origin, 9, 100, 8);
        Location manager = fixtureAt(origin, 6, 100, 8);
        SlimefunBlockData sourceData = place(source, EXTRACTOR);
        SlimefunBlockData destinationData = place(destination, BIO_REFINERY);
        SlimefunBlockData managerData = place(manager, "CARGO_MANAGER");
        cargoNode(input, "CARGO_NODE_INPUT", BlockFace.EAST);
        cargoNode(output, "CARGO_NODE_OUTPUT", BlockFace.WEST);
        BlockMenu sourceMenu = menu(sourceData);
        BlockMenu destinationMenu = menu(destinationData);

        // Generate the actual canonical biomass stack, instead of inserting a fabricated output.
        EnergyNetComponent extractor = (EnergyNetComponent) item(EXTRACTOR);
        extractor.setCharge(source, 128L, sourceData);
        sourceMenu.replaceExistingItem(19, new ItemStack(Material.DRIED_KELP_BLOCK, 4));
        tick(item(EXTRACTOR), source, sourceData);
        for (int i = 0; i < 20; i++) {
            tick(item(EXTRACTOR), source, sourceData);
        }
        tick(item(EXTRACTOR), source, sourceData);
        verifyBiomass(sourceMenu);

        // A full refinery must not lose the withdrawn producer stack.
        for (int slot : new int[] {19, 20}) {
            destinationMenu.replaceExistingItem(slot, new ItemStack(Material.COBBLESTONE, 64));
        }
        return new CargoFixture(CargoNet.getNetworkFromLocationOrCreate(manager),
                manager, managerData, sourceMenu, destinationMenu);
    }

    private static void cargoNode(Location location, String id, BlockFace facing) {
        cargoNode(location, id, facing, 5);
    }

    static void cargoNode(Location location, String id, BlockFace facing, int frequency) {
        SlimefunBlockData data = place(location, id);
        location.getBlock().setType(Material.PLAYER_WALL_HEAD, false);
        Directional blockData = (Directional) location.getBlock().getBlockData();
        blockData.setFacing(facing);
        location.getBlock().setBlockData(blockData, false);
        data.setData("frequency", Integer.toString(frequency));
        data.setData("filter-type", "blacklist");
        data.setData("filter-lore", "true");
        data.setData("round-robin", "false");
        data.setData("smart-fill", "false");
    }

    private void driveCargo(CargoFixture fixture, int attempt, boolean unblocked) {
        try {
            // Cargo schedules its actual transport task on the owning main thread.
            // Wait for those scheduled callbacks between ticks rather than invoking a mock.
            if (!unblocked) {
                verifyBiomass(fixture.source());
                check(amount(fixture.destination(), 19) == 64 && amount(fixture.destination(), 20) == 64,
                        "Full cargo destination was overwritten");
                if (attempt >= 24) {
                    check(fixture.network().getSize() >= 3, "Native cargo topology was not discovered");
                    fixture.destination().replaceExistingItem(19, null);
                    fixture.destination().replaceExistingItem(20, null);
                    attempt = 0;
                    unblocked = true;
                }
            } else {
                int sourceCount = countCanonical(fixture.source(), BIOMASS, new int[] {24, 25});
                int destinationCount = countCanonical(fixture.destination(), BIOMASS, new int[] {19, 20});
                check(sourceCount + destinationCount == 1, "Native cargo lost or duplicated biomass");
                if (destinationCount == 1) {
                    check(sourceCount == 0, "Cargo left a duplicate in the source");
                    verifyDoctor();
                    getLogger().info("SFUG_NETWORK_PROBE PASS: native long-energy distribution and cargo identity");
                    ExpandedCargoProbe.start(this, fixture.manager().clone().add(-6, -100, -8), () -> {
                        getLogger().info("SFUG_EXPANDED_CARGO first PASS");
                        NativeRecoveryProbe.observe(this, fixture.manager().getWorld(), false,
                                () -> pass("first"), failure -> fail("first", failure));
                    }, failure -> fail("first", failure));
                    return;
                }
                check(attempt < 120, "Native CargoNet did not deliver the canonical biomass");
            }
            fixture.network().tick(fixture.manager().getBlock(), fixture.managerData());
            int next = attempt + 1;
            boolean nextPhase = unblocked;
            Bukkit.getScheduler().runTaskLater(this, () -> driveCargo(fixture, next, nextPhase), 2L);
        } catch (Throwable failure) {
            fail("first", failure);
        }
    }

    static int countCanonical(BlockMenu menu, String id, int[] slots) {
        SlimefunItem expected = item(id);
        int count = 0;
        for (int slot : slots) {
            ItemStack stack = menu.getItemInSlot(slot);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            check(SlimefunItem.getByItem(stack) == expected && stack.isSimilar(expected.getItem()),
                    "Cargo changed canonical identity or inserted into the wrong slot");
            count += stack.getAmount();
        }
        return count;
    }

    /** Test-only negative controls, restoring the exact native registry state in finally. */
    private static void verifyDoctorRecipeControls() {
        AddonDoctor doctor = Bukkit.getServicesManager().getRegistrations(AddonDoctor.class).stream()
                .filter(registration -> registration.getPlugin().getName().equals("UltimateGenerators"))
                .map(registration -> registration.getProvider()).findFirst().orElseThrow();
        SlimefunItem creative = item("SFUG_ENDLESS_GENERATOR");
        var visible = creative.getItemGroup().getItems();
        check(!visible.contains(creative), "Creative item was visible before the negative control");
        visible.add(creative);
        try {
            var report = doctor.runDoctor(false);
            check(report.getIssuesFound() > 0 && report.getRepairedEntries() == 0,
                    "Doctor missed a hidden creative guide entry");
        } finally {
            visible.remove(creative);
        }

        SlimefunItem pellet = item("SFUG_BIOFUEL_PELLET");
        var group = pellet.getItemGroup().getItems();
        int position = group.indexOf(pellet);
        check(position >= 0, "Survival guide entry missing before negative control");
        group.remove(position);
        try {
            var report = doctor.runDoctor(true);
            check(report.getIssuesFound() > 0 && report.getRepairedEntries() == 0 && !group.contains(pellet),
                    "Doctor missed a removed guide entry or changed the native registry");
        } finally {
            group.add(position, pellet);
        }
        var crafting = (io.github.thebusybiscuit.slimefun4.core.multiblocks.MultiBlockMachine)
                io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType.ENHANCED_CRAFTING_TABLE.getMachine();
        var recipes = crafting.getRecipes();
        int target = -1;
        for (int n = 1; n < recipes.size(); n += 2) {
            ItemStack[] outputs = recipes.get(n);
            if (outputs.length == 1 && SlimefunItem.getByItem(outputs[0]) == pellet) {
                target = n - 1;
                break;
            }
        }
        check(target >= 0, "Missing native pellet crafting recipe before negative control");
        ItemStack[] input = recipes.get(target);
        ItemStack[] output = recipes.get(target + 1);
        int size = recipes.size();
        recipes.add(input);
        recipes.add(output);
        try {
            var report = doctor.runDoctor(false);
            check(report.getIssuesFound() > 0 && report.getRepairedEntries() == 0,
                    "Doctor missed a duplicate native crafting recipe");
        } finally {
            recipes.remove(size + 1);
            recipes.remove(size);
        }
        verifyDoctor();
    }

    private static void verifyDoctor() {
        var provider = Bukkit.getServicesManager().getRegistrations(AddonDoctor.class).stream()
                .filter(registration -> registration.getPlugin().getName().equals("UltimateGenerators"))
                .map(registration -> registration.getProvider()).findFirst()
                .orElseThrow(() -> new IllegalStateException("Addon Doctor provider missing"));
        byte[] before = item(PHI).getItem().serializeAsBytes();
        for (boolean repair : new boolean[] {false, true}) {
            var report = provider.runDoctor(repair);
            check(report.getScannedEntries() == 48 && report.isRepairMode() == repair,
                    "Doctor catalogue scan count or mode mismatch");
            check(report.getIssuesFound() == 0 && report.getFailures() == 0,
                    "Doctor catalogue identity issues: " + report.getDetails());
            check(report.getRepairedEntries() == 0,
                    "Doctor provider must remain read-only even with repair requested");
        }
        check(Arrays.equals(before, item(PHI).getItem().serializeAsBytes()),
                "Doctor changed registered capacitor template");
    }

    private static boolean ready(SlimefunBlockData data) {
        if (data == null || data.isPendingRemove()) {
            return false;
        }
        if (!data.isDataLoaded()) {
            StorageCacheUtils.requestLoad(data);
            return false;
        }
        return true;
    }

    private static SlimefunItem item(String id) {
        SlimefunItem found = SlimefunItem.getById(id);
        check(found != null && !found.isDisabled(), "Registered item missing or disabled: " + id);
        return found;
    }

    private static Location at(World world, int x, int y) {
        return new Location(world, 4096 + x, y, 4096);
    }

    private static SlimefunBlockData place(Location location, String id) {
        check(StorageCacheUtils.getBlock(location) == null, "Fixture location already occupied");
        location.getBlock().setType(item(id).getItem().getType(), false);
        SlimefunBlockData data = Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, id);
        check(data.isDataLoaded(), "New fixture storage not loaded: " + id);
        return data;
    }

    private static BlockMenu menu(SlimefunBlockData data) {
        return Objects.requireNonNull(data.getBlockMenu(), "Native machine menu missing: " + data.getSfId());
    }

    private static long output(EnergyNetProvider provider, Location location, ASlimefunDataContainer data) {
        return provider.getGeneratedOutputLong(location, data);
    }

    private static long charge(EnergyNetComponent component, Location location, ASlimefunDataContainer data) {
        return component.getChargeLong(location, data);
    }

    private static void tick(SlimefunItem item, Location location, SlimefunBlockData data) {
        Objects.requireNonNull(item.getBlockTicker(), "Missing real ticker").tick(location.getBlock(), item, data);
    }

    private static void blockOutputs(BlockMenu menu) {
        for (int slot : new int[] {24, 25}) {
            menu.replaceExistingItem(slot, new ItemStack(Material.COBBLESTONE, 64));
        }
    }

    private static void clearOutputs(BlockMenu menu) {
        menu.replaceExistingItem(24, null);
        menu.replaceExistingItem(25, null);
    }

    private static int amount(BlockMenu menu, int slot) {
        ItemStack stack = menu.getItemInSlot(slot);
        return stack == null || stack.getType().isAir() ? 0 : stack.getAmount();
    }

    private static int quantity(BlockMenu menu, Material material) {
        int count = 0;
        for (int slot : new int[] {24, 25}) {
            ItemStack stack = menu.getItemInSlot(slot);
            if (stack != null && stack.getType() == material) {
                count += stack.getAmount();
            }
        }
        return count;
    }

    private static void verifyBiomass(BlockMenu menu) {
        int count = 0;
        SlimefunItem canonical = item(BIOMASS);
        for (int slot : new int[] {24, 25}) {
            ItemStack stack = menu.getItemInSlot(slot);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            check(SlimefunItem.getByItem(stack) == canonical && stack.isSimilar(canonical.getItem()),
                    "Refinery output did not retain canonical identity");
            count += stack.getAmount();
        }
        check(count == 1, "Refinery output quantity must remain exactly one");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private void pass(String phase) {
        getLogger().info("SFUG_NATIVE_PROBE " + phase + " PASS");
    }

    private void fail(String phase, Throwable failure) {
        getLogger().log(Level.SEVERE, "SFUG_NATIVE_PROBE " + phase + " FAIL", failure);
    }
}
