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
                case 190, 230, 300 -> new ItemStack(Material.DRAGON_BREATH);
                case 210, 250 -> new ItemStack(Material.LAVA_BUCKET);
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

        Location at(World world, int offset) { return new Location(world, 4104 + offset, y, 4108); }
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
        final SlimefunBlockData owner;
        final SlimefunBlockData storage;
        final BlockMenu menu;
        final int[] outputs;
        final boolean restarting;
        int last;
        int wait;
        boolean freed;
        boolean replaced;
        long withdrawn;
        boolean done;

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
            require(dest > Integer.MAX_VALUE && dest + buffer + withdrawn == initial + (long) last * spec.rate(),
                    "Energy mismatch at " + source + " progress=" + last + " phi=" + dest + " generator=" + buffer);
        }

        void sample() {
            var op = generator.getMachineProcessor().getOperation(source);
            require(new ItemStack(Material.AMETHYST_SHARD, 3).equals(menu.getItemInSlot(20)), "Adjacent item changed");
            if (!restarting) require(owner.getData("live-fuel-checkpoint") == null, "Per-tick checkpoint write");
            if (op != null) {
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
                if (!restarting && spec.blocked() && !freed) {
                    for (int slot : outputs) menu.replaceExistingItem(slot, new ItemStack(Material.STONE, 64));
                    freed = true;
                }
                if (!restarting && !done && last == spec.paid() && (!(spec.blocked() || spec.pressure()) || ++wait >= 40)) {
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
                if (++wait >= 40) done = true;
            } else if (!restarting && last != 0) {
                throw new IllegalStateException("Operation vanished before pause at " + source);
            }
            checkBalance();
        }
    }

    static void observe(RuntimeProbe plugin, World world, boolean restart, Runnable pass, Consumer<Throwable> fail) {
        try {
            require(Boolean.getBoolean("sfug.runtime.probe") && Bukkit.getOnlinePlayers().isEmpty()
                    && world.getName().equals("smoke-world") && Bukkit.isPrimaryThread(), "Non-fixture server");
            var tests = CASES.stream().map(test -> new Observation(world, test, restart)).toList();
            var ticker = Slimefun.getTickerTask();
            // Keep the independent long-energy/cargo fixture at its exact earlier baseline.
            ticker.pauseMachineTicker(new Location(world, 8194, 72, 8194));
            require(ticker.resumeItemTicker(REGULATOR), "Regulator was not paused");
            new BukkitRunnable() {
                int age;

                @Override public void run() {
                    try {
                        for (var test : tests) test.sample();
                        if (++age % 200 == 0) plugin.getLogger().info("SFUG_LIVE_PROGRESS "
                                + tests.stream().map(t -> t.spec.y + "=" + t.last).toList());
                        require(age < 1900, "Scheduled EnergyNet timeout");
                        if (tests.stream().allMatch(t -> t.done)) {
                            cancel();
                            ticker.pauseItemTicker(REGULATOR);
                            for (var test : tests) plugin.getLogger().info("SFUG_LIVE_CASE y=" + test.spec.y
                                    + " ticks=" + test.last + " joules=" + (test.last * test.spec.rate())
                                    + " withdrawn=" + test.withdrawn);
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
