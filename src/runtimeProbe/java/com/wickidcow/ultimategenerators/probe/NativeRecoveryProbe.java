package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

/** No provider calls, forced network ticks, processor writes or fuel metadata writes.
 * The real regulator ticker is the only driver. Observe on the Paper primary thread.
 */
final class NativeRecoveryProbe {
    private static final String REGULATOR = "ENERGY_REGULATOR";
    private static final String PHI = "SFUG_PHI_ELECTRICITY_STORAGE";
    private static final long START = 3_000_000_073L;
    private static final long PHI_CAPACITY = 4_294_967_296L;
    private static final long WITHDRAWAL = 2_048L;
    private static final List<Case> CASES = List.of(
            new Case(120, "ENLARGED_LAVA_GENERATOR", 80, 72, 10, Material.BUCKET),
            // Three-fuel Reaction Generator: stop after five real paid ticks,
            // then require the remaining seven ticks (56 J) after a clean restart.
            new Case(130, "REACTION_GENERATOR", 12, 5, 8, null),
            new Case(145, "DRAGON_BREATH_GENERATOR", 40, 40, 18, Material.GLASS_BOTTLE),
            new Case(170, "DRAGON_BREATH_GENERATOR", 40, 9, 18, Material.GLASS_BOTTLE),
            new Case(195, "DRAGON_BREATH_GENERATOR", 40, 7, 18, Material.GLASS_BOTTLE),
            new Case(190, "DRAGON_BREATH_GENERATOR", 40, 13, 18, Material.GLASS_BOTTLE),
            new Case(210, "ENLARGED_LAVA_GENERATOR", 80, 26, 10, Material.BUCKET),
            new Case(230, "DRAGON_BREATH_GENERATOR", 40, 40, 18, Material.GLASS_BOTTLE),
            new Case(250, "ENLARGED_LAVA_GENERATOR", 80, 80, 10, Material.BUCKET),
            new Case(180, "BIOFUEL_GENERATOR", 80, 37, 12, null),
            new Case(200, "DIESEL_GENERATOR", 90, 43, 24, Material.BUCKET),
            new Case(220, "NETHER_STAR_GENERATOR", 240, 120, 64, null),
            new Case(240, "ENLARGED_COAL_GENERATOR", 16, 7, 8, null),
            new Case(260, "ENLARGED_BIO_REACTOR", 4, 2, 4, null),
            new Case(280, "ENLARGED_COMBUSTION_REACTOR", 60, 21, 12, Material.BUCKET),
            new Case(300, "DRAGON_BREATH_GENERATOR", 40, 2, 18, Material.GLASS_BOTTLE),
            new Case(310, "ENLARGED_COMBUSTION_REACTOR", 180, 90, 12, Material.BUCKET));

    private record Case(int y, String name, int total, int paid, int rate, Material product) {
        String id() { return "SFUG_" + name; }
        int input() { return name.startsWith("ENLARGED_") ? 48 : 19; }
        boolean blocked() { return total == paid; }
        boolean pressure() { return y == 300; }
        boolean replaced() { return y == 240; }

        ItemStack fuel() {
            return switch (y) {
                case 145, 170, 195, 190, 230, 300 -> new ItemStack(Material.DRAGON_BREATH);
                case 120, 210, 250 -> new ItemStack(Material.LAVA_BUCKET);
                case 130 -> SlimefunItems.TINY_URANIUM.clone();
                case 180 -> Objects.requireNonNull(SlimefunItem.getById("SFUG_BIOFUEL_PELLET")).getItem().clone();
                case 200 -> Objects.requireNonNull(SlimefunItem.getById("SFUG_DIESEL_FUEL_CELL")).getItem().clone();
                case 220 -> new ItemStack(Material.NETHER_STAR);
                case 240 -> new ItemStack(Material.COAL);
                case 260 -> new ItemStack(Material.ROTTEN_FLESH);
                case 280 -> SlimefunItems.OIL_BUCKET.clone();
                case 310 -> SlimefunItems.FUEL_BUCKET.clone();
                default -> throw new IllegalStateException("Unexpected fixture " + y);
            };
        }

        boolean lifecycle() { return y == 120 || y == 145 || y == 170 || y == 195; }
        Location at(World world, int offset) {
            return lifecycle() ? new Location(world, 12296 + offset, y, 12296)
                    : new Location(world, 4104 + offset, y, 4108);
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static SlimefunBlockData place(Location pos, String id) {
        require(StorageCacheUtils.getBlock(pos) == null, "Occupied fixture " + pos);
        pos.getBlock().setType(Objects.requireNonNull(SlimefunItem.getById(id)).getItem().getType(), false);
        return Slimefun.getDatabaseManager().getBlockDataController().createBlock(pos, id);
    }

    static boolean ready(World world) {
        boolean loaded = true;
        for (var test : CASES) {
            for (int offset = -1; offset <= 1; offset++) {
                var block = StorageCacheUtils.getBlock(test.at(world, offset));
                if (block == null || !block.isDataLoaded()) {
                    if (block != null) StorageCacheUtils.requestLoad(block);
                    loaded = false;
                } else if (offset == 1 && block.getBlockMenu() == null) {
                    loaded = false;
                }
            }
        }
        return loaded;
    }

    private static final class Observation {
        final Case spec;
        final Location source;
        final Location receiver;
        final Location regulator;
        final AGenerator generator;
        final EnergyNetComponent phi;
        SlimefunBlockData owner;
        SlimefunBlockData storage;
        BlockMenu menu;
        final int[] outputs;
        final boolean restarting;
        int last;
        int wait;
        boolean freed;
        boolean replaced;
        long withdrawn;
        boolean done;
        int retiredTicks;
        boolean reloaded;
        boolean awaitingAttach;
        String unloadedPayload;

        Observation(World world, Case test, boolean restarting) {
            this.restarting = restarting;
            spec = test;
            regulator = test.at(world, 0);
            source = test.at(world, 1);
            receiver = test.at(world, -1);
            generator = (AGenerator) Objects.requireNonNull(SlimefunItem.getById(test.id()));
            phi = (EnergyNetComponent) Objects.requireNonNull(SlimefunItem.getById(PHI));
            outputs = generator.getOutputSlots();
            if (!restarting) place(regulator, REGULATOR);
            storage = restarting ? Objects.requireNonNull(StorageCacheUtils.getBlock(receiver)) : place(receiver, PHI);
            owner = restarting ? Objects.requireNonNull(StorageCacheUtils.getBlock(source)) : place(source, test.id());
            menu = Objects.requireNonNull(owner.getBlockMenu());
            require(generator.getMachineProcessor().getOperation(source) == null, "Unexpected initial operation");
            if (restarting) {
                last = test.paid();
                if (test.y == 170) retiredTicks = 5;
                require(owner.getData("live-fuel-checkpoint") != null, "Missing automatic checkpoint");
                replaced = test.replaced();
                checkInput();
            } else {
                phi.setCharge(receiver, test.pressure() ? PHI_CAPACITY : START - 73L, (ASlimefunDataContainer) storage);
                generator.setCharge(source, test.pressure() ? 476L : 73L, (ASlimefunDataContainer) owner);
                menu.replaceExistingItem(test.input(), test.fuel());
                menu.replaceExistingItem(20, new ItemStack(Material.AMETHYST_SHARD, 3));
            }
            checkBalance();
        }

        void checkInput() {
            ItemStack input = menu.getItemInSlot(spec.input());
            require(replaced ? new ItemStack(Material.DIAMOND, 5).equals(input) : input == null,
                    "Consumed fuel or replacement item changed " + source);
        }

        void checkBalance() {
            long dest = phi.getChargeLong(receiver, (ASlimefunDataContainer) storage);
            long buffer = generator.getChargeLong(source, (ASlimefunDataContainer) owner);
            long initial = spec.pressure() ? PHI_CAPACITY + 476L : START;
            require(dest > Integer.MAX_VALUE
                    && dest + buffer + withdrawn == initial + (long) (last + retiredTicks) * spec.rate(),
                    "Energy mismatch at " + source + " progress=" + last + " phi=" + dest + " generator=" + buffer);
        }

        private void replaceBurn(boolean listener) {
            var stale = owner;
            var old = generator.getMachineProcessor().getOperation(source);
            require(old != null && !old.isFinished(), "Expected active tracked burn before replacement");
            checkBalance();
            if (listener) {
                ReplacementProbe.destroy(source, java.util.Map.of(spec.id(), 1, "minecraft:amethyst_shard", 3));
            } else {
                // Exercise a plugin removing a loaded machine without dispatching a break handler.
                require(stale.getData("live-fuel-checkpoint") != null, "Expected hydrated old checkpoint");
                Slimefun.getDatabaseManager().getBlockDataController().removeBlock(source);
                source.getBlock().setType(Material.AIR, false);
            }
            require(generator.getMachineProcessor().getOperation(source) == null, "Retained retired burn");
            owner = place(source, spec.id());
            menu = Objects.requireNonNull(owner.getBlockMenu());
            require(stale != owner && menu != stale.getBlockMenu() && owner.getDataKeys().stream()
                    .noneMatch(k -> k.startsWith("live-fuel-")) && menu.getItemInSlot(20) == null
                    && menu.getItemInSlot(spec.input()) == null
                    && generator.getChargeLong(source, (ASlimefunDataContainer) owner) == 0, "Inherited state");
            for (int slot : outputs) require(menu.getItemInSlot(slot) == null, "Inherited container");
            retiredTicks = last;
            last = 0;
            menu.replaceExistingItem(20, new ItemStack(Material.AMETHYST_SHARD, 3));
            menu.replaceExistingItem(spec.input(), spec.fuel());
            Slimefun.getNetworkManager().updateAllNetworks(source);
            Bukkit.getLogger().info("SFUG_TRACKED_REPLACE " + (listener ? "listener" : "controller")
                    + " retired=" + retiredTicks);
        }

        void sample() {
            var op = generator.getMachineProcessor().getOperation(source);
            require(new ItemStack(Material.AMETHYST_SHARD, 3).equals(menu.getItemInSlot(20)), "Adjacent item changed");
            if (!restarting) require(Objects.equals(unloadedPayload, owner.getData("live-fuel-checkpoint")),
                    "Per-tick checkpoint write");
            if (op != null) {
                if (awaitingAttach) {
                    require(!done && op.getProgress() == (spec.blocked() ? last : last + 1),
                            "Wrong first payment after reload at " + source);
                    awaitingAttach = false;
                    Bukkit.getLogger().info("SFUG_CHUNK_RESUME y=" + spec.y + " progress=" + op.getProgress());
                }
                checkInput();
                if (spec.replaced() && !replaced) {
                    menu.replaceExistingItem(spec.input(), new ItemStack(Material.DIAMOND, 5));
                    replaced = true;
                }
                if (spec.pressure() && restarting && withdrawn == 0) {
                    require(op.getProgress() == 2 && generator.getChargeLong(source, (ASlimefunDataContainer) owner) == 512L,
                            "Full restored generator advanced without room");
                    if (++wait >= 40) {
                        // Simulate an external energy consumer. The next real regulator pass must refill the gap.
                        phi.removeCharge(receiver, WITHDRAWAL, (ASlimefunDataContainer) storage);
                        withdrawn = WITHDRAWAL;
                        wait = 0;
                    }
                }
                require(op.getTotalTicks() == spec.total() && op.getProgress() >= last && op.getProgress() <= last + 1,
                        "Lost or replayed progress at " + source + " old=" + last + " current=" + op.getProgress());
                last = op.getProgress();
                if (retiredTicks == 0 && ((!restarting && spec.y == 170 && last == 5)
                        || (restarting && spec.y == 195 && last == 8))) {
                    replaceBurn(!restarting);
                    return;
                }
                if (!restarting && spec.blocked() && !freed) {
                    for (int slot : outputs) menu.replaceExistingItem(slot, new ItemStack(Material.STONE, 64));
                    freed = true;
                }
                if (!restarting && !done && last == spec.paid() && (spec.y != 145 || reloaded)
                        && (!(spec.blocked() || spec.pressure()) || ++wait >= 40)) {
                    require(Slimefun.getTickerTask().pauseMachineTicker(regulator), "Could not pause regulator");
                    done = true;
                }
                if (restarting && spec.blocked() && !freed && ++wait >= 40) {
                    require(op.isFinished(), "Blocked completion lost");
                    for (int slot : outputs) require(new ItemStack(Material.STONE, 64).equals(menu.getItemInSlot(slot)),
                            "Output overwritten");
                    menu.replaceExistingItem(outputs[0], null);
                    freed = true;
                    wait = 0;
                }
            } else if (restarting && last == spec.total() && (!spec.blocked() || freed)) {
                checkInput();
                var expected = spec.product == null ? null : new ItemStack(spec.product);
                int returns = 0;
                for (int slot : outputs) {
                    var value = menu.getItemInSlot(slot);
                    if (expected != null && expected.equals(value)) returns++;
                    else require(spec.blocked() ? new ItemStack(Material.STONE, 64).equals(value) : value == null,
                            "Unexpected output " + value);
                }
                require(returns == (expected == null ? 0 : 1), "Missing or duplicate byproduct");
                require(withdrawn == (spec.pressure() ? WITHDRAWAL : 0L), "Unexpected consumer demand");
                if (spec.y == 195) require(retiredTicks == 8, "Skipped controller retirement");
                if (++wait >= 40) done = true;
            } else if (!restarting && last != 0 && !awaitingAttach) {
                throw new IllegalStateException("Operation vanished before pause at " + source);
            }
            checkBalance();
        }
    }

    /** Observe a genuine unload without querying a block, inventory or network in the absent chunk. */
    private static final class ChunkCycle implements org.bukkit.event.Listener {
        private final RuntimeProbe plugin;
        private final World world;
        private final Observation active;
        private final Observation blocked;
        private final List<Observation> group;
        private boolean hydrating;
        private boolean requested;
        private boolean sawUnload;
        private boolean sawLoad;
        private boolean done;
        private int absent;
        private int before;
        private io.github.thebusybiscuit.slimefun4.implementation.operations.FuelOperation activeOp;
        private io.github.thebusybiscuit.slimefun4.implementation.operations.FuelOperation blockedOp;

        ChunkCycle(RuntimeProbe plugin, World world, List<Observation> tests) {
            this.plugin = plugin;
            this.world = world;
            group = tests.stream().filter(t -> t.spec.lifecycle()).toList();
            active = tests.stream().filter(t -> t.spec.y == 120).findFirst().orElseThrow();
            blocked = tests.stream().filter(t -> t.spec.y == 145).findFirst().orElseThrow();
            Bukkit.getPluginManager().registerEvents(this, plugin);
        }

        private boolean matches(org.bukkit.Chunk chunk) {
            return requested && chunk.getX() == 768 && chunk.getZ() == 768 && chunk.getWorld() == world;
        }

        @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
        public void unloaded(org.bukkit.event.world.ChunkUnloadEvent event) {
            if (matches(event.getChunk())) sawUnload = true;
        }

        @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR)
        public void loaded(org.bukkit.event.world.ChunkLoadEvent event) {
            if (sawUnload && matches(event.getChunk())) sawLoad = true;
        }

        boolean available() {
            if (done || !requested) return true;
            if (hydrating) return restoreLoadedOwners();
            if (world.isChunkLoaded(768, 768)) {
                require(absent == 0 && !sawLoad, "Unexpected chunk reload");
                return true;
            }
            require(sawUnload, "Missing unload event");
            if (++absent == 1) {
                before = activeOp.getProgress();
                require(before >= active.last && before <= active.last + 1 && before < active.spec.paid(),
                        "Chunk did not unload during an active burn");
            }
            require(activeOp.getProgress() == before && blockedOp.getProgress() == 40, "Offline tick");
            if (absent < 40) return false;
            for (var test : group) {
                require(StorageCacheUtils.getBlock(test.source) == null
                        && test.generator.getMachineProcessor().getOperation(test.source) == null,
                        "Expected cache eviction and exact processor detach at " + test.source);
            }
            var chunk = world.getChunkAt(768, 768);
            require(chunk.addPluginChunkTicket(plugin) && sawLoad, "Reload not observed");
            Slimefun.getDatabaseManager().getBlockDataController().getChunkData(chunk);
            for (var test : group) Slimefun.getTickerTask().pauseMachineTicker(test.regulator);
            hydrating = true;
            return false;
        }

        private boolean restoreLoadedOwners() {
            require(world.isChunkLoaded(768, 768), "Lost reloaded chunk");
            if (!NativeRecoveryProbe.ready(world)) return false;
            active.last = before;
            for (var test : group) {
                var fresh = Objects.requireNonNull(StorageCacheUtils.getBlock(test.source));
                var dest = Objects.requireNonNull(StorageCacheUtils.getBlock(test.receiver));
                require(fresh != test.owner && fresh.getBlockMenu() != test.menu && dest != test.storage,
                        "Expected newly hydrated owner, menu and receiver");
                test.owner = fresh;
                test.menu = Objects.requireNonNull(fresh.getBlockMenu());
                test.storage = dest;
                test.unloadedPayload = Objects.requireNonNull(fresh.getData("live-fuel-checkpoint"),
                        "Missing evicted checkpoint at " + test.source);
                test.checkInput();
                test.checkBalance();
                test.reloaded = true;
                test.awaitingAttach = true;
                if (!test.done) require(Slimefun.getTickerTask().resumeMachineTicker(test.regulator),
                        "Failed to resume loaded regulator");
            }
            done = true;
            org.bukkit.event.HandlerList.unregisterAll(this);
            plugin.getLogger().info("SFUG_CHUNK_PASS absent=" + absent + " active=" + before + " blocked=40");
            return true;
        }

        void requestWhenReady() {
            if (requested || active.last < 42 || blocked.last != 40) return;
            activeOp = Objects.requireNonNull(active.generator.getMachineProcessor().getOperation(active.source));
            blockedOp = Objects.requireNonNull(blocked.generator.getMachineProcessor().getOperation(blocked.source));
            requested = true;
            require(world.removePluginChunkTicket(768, 768, plugin), "Chunk ticket missing");
            world.unloadChunkRequest(768, 768);
            plugin.getLogger().info("SFUG_CHUNK_REQUEST active=" + active.last + " blocked=" + blocked.last);
        }
    }

    static void observe(RuntimeProbe plugin, World world, boolean restart, Runnable pass, Consumer<Throwable> fail) {
        try {
            require(Boolean.getBoolean("sfug.runtime.probe") && Bukkit.getOnlinePlayers().isEmpty()
                    && world.getName().equals("smoke-world") && Bukkit.isPrimaryThread(), "Non-fixture server");
            var tests = CASES.stream().map(test -> new Observation(world, test, restart)).toList();
            var cycle = restart ? null : new ChunkCycle(plugin, world, tests);
            var ticker = Slimefun.getTickerTask();
            // Keep the independent long-energy/cargo fixture at its exact earlier baseline.
            ticker.pauseMachineTicker(new Location(world, 8194, 72, 8194));
            require(ticker.resumeItemTicker(REGULATOR), "Regulator was not paused");
            new BukkitRunnable() {
                int age;

                @Override public void run() {
                    try {
                        boolean available = cycle == null || cycle.available();
                        for (var test : tests) {
                            if (!test.spec.lifecycle() || available) test.sample();
                        }
                        if (cycle != null) cycle.requestWhenReady();
                        if (++age % 200 == 0) plugin.getLogger().info("SFUG_LIVE_PROGRESS "
                                + tests.stream().map(t -> t.spec.y + "=" + t.last).toList());
                        require(age < 1900, "Scheduled EnergyNet timeout");
                        if ((cycle == null || cycle.done) && tests.stream().allMatch(t -> t.done)) {
                            cancel();
                            ticker.pauseItemTicker(REGULATOR);
                            for (var test : tests) plugin.getLogger().info("SFUG_LIVE_CASE y=" + test.spec.y
                                    + " ticks=" + test.last + " joules=" + (test.last * test.spec.rate())
                                    + " withdrawn=" + test.withdrawn + " retired=" + test.retiredTicks);
                            plugin.getLogger().info("SFUG_LIVE_PASS " + (restart ? "restart" : "first") + " cases=" + tests.size());
                            pass.run();
                        }
                    } catch (Throwable failure) {
                        cancel();
                        ticker.pauseItemTicker(REGULATOR);
                        fail.accept(failure);
                    }
                }
            }.runTaskTimer(plugin, 1L, 1L);
        } catch (Throwable failure) {
            fail.accept(failure);
        }
    }
}
