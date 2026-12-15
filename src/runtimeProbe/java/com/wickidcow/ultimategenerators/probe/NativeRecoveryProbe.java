package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.common.FuelCheckpointBatch;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ControllerPaymentFixture;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.NativeFuelRecovery;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.ItemStackDataCodec;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelCheckpointPlanner;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelCheckpointPlanner.Machine;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelOperation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

/**
 * Disposable isolated server only. The first boot writes fixture metadata
 * through the ordinary cache with all networks paused. No direct SQL, second
 * database, manual processor installation or restored ticks in this probe.
 */
final class NativeRecoveryProbe {
    private static final Path IDENTITIES = Path.of("expected-fuel.tsv");
    private static final Path SUSPENDED = Path.of("suspended-fuel.tsv");
    private static final long CHARGE = 73L;
    private static final String PHI = "SFUG_PHI_ELECTRICITY_STORAGE";
    private static final long START = 3_000_000_000L;
    private static final Path MEASURED = Path.of("measured-fuel.tsv");
    // Only the main thread of this disposable single-restart plugin touches these.
    private static int lookups;
    private static int writeAttempts;

    private record Case(boolean lava, boolean blocked) {
        String id() { return lava ? "SFUG_ENLARGED_LAVA_GENERATOR" : "SFUG_DRAGON_BREATH_GENERATOR"; }
        int total() { return lava ? 80 : 40; }
        int paid() { return blocked ? total() : lava ? 26 : 13; }
        int rate() { return lava ? 10 : 18; }
        int input() { return lava ? 48 : 19; }
        Location location(World world) {
            return new Location(world, lava ? 4109 : 4098, blocked ? 197 : 194, 4108);
        }
        FuelOperation recipe() {
            return new FuelOperation(new ItemStack(lava ? Material.LAVA_BUCKET : Material.DRAGON_BREATH),
                    new ItemStack(lava ? Material.BUCKET : Material.GLASS_BOTTLE), total());
        }
    }

    private static final Case[] CASES = {
        new Case(false, false), new Case(true, false), new Case(false, true), new Case(true, true)
    };

    private record Pending(Case test, SlimefunBlockData owner, AGenerator generator,
            NativeFuelRecovery.Expected expected, CompletableFuture<NativeFuelRecovery.Suspended> outcome) {}

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static void requireFixture(World world) {
        require(Boolean.getBoolean("sfug.runtime.probe") && Bukkit.getOnlinePlayers().isEmpty()
                && world.getName().equals("smoke-world") && Bukkit.isPrimaryThread(), "non-fixture server");
    }

    private static AGenerator generator(Case test) {
        var item = (AGenerator) Objects.requireNonNull(SlimefunItem.getById(test.id()));
        require(item.isRegisteredCheckpointRecipe(test.recipe()) && item.getEnergyProduction() == test.rate()
                && item.ownsNativeFuelPreset(BlockMenuPreset.getPreset(test.id())), "registration changed");
        return item;
    }

    static void seed(World world) throws Exception {
        requireFixture(world);
        List<String> records = new ArrayList<>();
        List<String> payments = new ArrayList<>();
        for (int index = 0; index < CASES.length + 2; index++) {
            var test = CASES[index % CASES.length];
            var pos = test.location(world);
            boolean payment = index >= CASES.length;
            if (payment) pos.add(0, 6, 0);
            var generator = generator(test);
            var recipe = test.recipe();
            require(StorageCacheUtils.getBlock(pos) == null, "occupied fixture");
            pos.getBlock().setType(generator.getItem().getType(), false);
            var owner = Slimefun.getDatabaseManager().getBlockDataController().createBlock(pos, test.id());
            var menu = Objects.requireNonNull(owner.getBlockMenu());
            var data = (ASlimefunDataContainer) owner;
            generator.setCharge(pos, CHARGE, data);
            require(generator.getChargeLong(pos, data) == CHARGE, "nonzero buffer missing");
            var generation = UUID.randomUUID();
            var operation = UUID.randomUUID();
            var revision = UUID.randomUUID();
            var machine = new Machine(world.getName(), world.getUID(), pos.getBlockX(), pos.getBlockY(),
                    pos.getBlockZ(), test.id(), generation, false, test.rate(),
                    Arrays.stream(generator.getInputSlots()).boxed().toList(),
                    Arrays.stream(generator.getOutputSlots()).boxed().toList());
            String chunk = world.getName() + ";" + (pos.getBlockX() >> 4) + ":" + (pos.getBlockZ() >> 4);
            menu.replaceExistingItem(test.input(), recipe.getIngredient().clone());
            menu.replaceExistingItem(20, new ItemStack(Material.AMETHYST_SHARD, 3));
            var inputs = new HashMap<Integer, byte[]>();
            inputs.put(test.input(), ItemStackDataCodec.serialize(menu.getItemInSlot(test.input())));
            inputs.put(20, ItemStackDataCodec.serialize(menu.getItemInSlot(20)));
            // Detached fixture plan only. The server controls Base64 encoding on save.
            var idle = FuelCheckpointBatch.provisionIdle(owner.getKey(), chunk, test.id(),
                    Map.of(FuelCheckpointBatch.CHARGE, Long.toString(CHARGE)), inputs, CHARGE, false,
                    generation, UUID.randomUUID()).after();
            var active = FuelCheckpointPlanner.start(machine, idle, UUID.randomUUID(), operation,
                    test.input(), recipe).after();
            require(generator.getGeneratedOutputLong(pos, data) == 0, "energy at ignition");
            require(menu.getItemInSlot(test.input()) == null, "fuel was not consumed");
            var nativeOperation = Objects.requireNonNull(generator.getMachineProcessor().getOperation(pos));
            for (int step = 0; step < test.paid(); step++) {
                require(generator.getGeneratedOutputLong(pos, data) == test.rate(), "unexpected energy rate");
            }
            if (test.blocked()) {
                for (int output : machine.outputs()) {
                    menu.replaceExistingItem(output, new ItemStack(Material.STONE, 64));
                }
                require(generator.getGeneratedOutputLong(pos, data) == 0
                        && generator.getMachineProcessor().getOperation(pos) == nativeOperation,
                        "blocked operation vanished");
            }
            require(generator.getChargeLong(pos, data) == CHARGE && nativeOperation.getProgress() == test.paid(),
                    "progress or stored charge changed");
            var envelope = FuelCheckpointPlanner.progress(machine, active, revision,
                    recipe, nativeOperation, test.paid(), CHARGE).after();
            for (var entry : envelope.data().entrySet()) {
                if (!entry.getKey().equals(FuelCheckpointBatch.CHARGE)) {
                    owner.setData(entry.getKey(), entry.getValue());
                }
            }
            owner.setData("sfug-fuel-fixture", "retain-" + generation);
            String identity = String.join("\t", owner.getKey(), test.id(), generation.toString(), revision.toString(),
                    operation.toString(), Long.toString(CHARGE));
            if (!payment) {
                records.add(identity);
                continue;
            }
            // Separate test owners. Measure the exact unallocated interval from
            // real native provider calls after the saved progress boundary.
            long joules = 0;
            int steps = 0;
            while (!nativeOperation.isFinished()) {
                require(++steps <= test.total(), "provider did not finish");
                long produced = generator.getGeneratedOutputLong(pos, data);
                require(produced == test.rate(), "provider rate drifted");
                joules = Math.addExact(joules, produced);
            }
            require(steps == test.total() - test.paid() && generator.getChargeLong(pos, data) == CHARGE
                    && menu.getItemInSlot(24) == null, "generation changed balances or completed a result");
            var dest = pos.clone().add(0, 3, 0);
            var item = Objects.requireNonNull(SlimefunItem.getById(PHI));
            var storage = (EnergyNetComponent) item;
            require(StorageCacheUtils.getBlock(dest) == null, "occupied storage");
            dest.getBlock().setType(item.getItem().getType(), false);
            var receiver = Slimefun.getDatabaseManager().getBlockDataController().createBlock(dest, PHI);
            var account = UUID.randomUUID();
            receiver.setData("energy-settlement-generation", account.toString());
            storage.setCharge(dest, START, (ASlimefunDataContainer) receiver);
            require(storage.getChargeLong(dest, (ASlimefunDataContainer) receiver) == START, "starting Phi balance");
            payments.add(String.join("\t", identity, receiver.getKey(), account.toString(),
                    Integer.toString(steps), Long.toString(joules)));
            Bukkit.getLogger().info("SFUG_PAYMENT_MEASURE " + test.id() + " ticks=" + steps + " joules=" + joules);
        }
        Files.write(MEASURED, payments, StandardOpenOption.CREATE_NEW);
        Files.write(IDENTITIES, records, StandardOpenOption.CREATE_NEW);
        Bukkit.getLogger().info("SFUG_CONTROLLER_SEED PASS cases=4 charge=73");
    }

    static boolean ready(World world) {
        requireFixture(world);
        boolean ready = true;
        var controller = Slimefun.getDatabaseManager().getBlockDataController();
        for (var test : CASES) {
            var pos = test.location(world);
            var owner = StorageCacheUtils.getBlock(pos);
            if (owner == null) {
                ready = false;
            } else if (test.blocked() && !controller.isInventoryMutationBlocked(pos)) {
                // Discover these two owners through normal cache misses. The
                // other two take the lazy controller path at recovery time.
                require(StorageCacheUtils.getMenu(pos) == null, "menu exposed before recovery");
                ready = false;
            }
        }
        for (int index = 0; index < 2; index++) {
            var pos = CASES[index].location(world).add(0, 6, 0);
            if (StorageCacheUtils.getBlock(pos) == null
                    || StorageCacheUtils.getBlock(pos.clone().add(0, 3, 0)) == null) return false;
        }
        return ready;
    }

    private static void exerciseCache(AGenerator generator, Location pos, SlimefunBlockData owner) {
        // Public location lookups must never expose the held balance or a menu.
        for (int i = 0; i < 256; i++) {
            require(generator.getChargeLong(pos) == 0, "offline charge became spendable");
            require(StorageCacheUtils.getMenu(pos) == null, "offline menu became available");
            lookups += 2;
        }
        generator.setCharge(pos, 0L);
        generator.addCharge(pos, 7L);
        generator.removeCharge(pos, 3L);
        writeAttempts += 3;
        require(StorageCacheUtils.getBlock(pos) == owner && !owner.isDataLoaded() && owner.getBlockMenu() == null
                && generator.getMachineProcessor().getOperation(pos) == null, "cache access published an owner");
    }

    static void recover(RuntimeProbe plugin, World world, Runnable success,
            java.util.function.Consumer<Throwable> failure) throws Exception {
        requireFixture(world);
        List<String> records = Files.readAllLines(IDENTITIES);
        require(records.size() == CASES.length, "wrong number of identities");
        List<Pending> pending = new ArrayList<>();
        for (var test : CASES) {
            var fields = records.get(pending.size()).split("\t", -1);
            var pos = test.location(world);
            var owner = Objects.requireNonNull(StorageCacheUtils.getBlock(pos));
            var generator = generator(test);
            require(owner.getKey().equals(fields[0]) && fields[1].equals(test.id())
                    && owner.getSfId().equals(test.id()) && Long.parseLong(fields[5]) == CHARGE
                    && !owner.isDataLoaded() && owner.getBlockMenu() == null
                    && generator.getMachineProcessor().getOperation(pos) == null, "unexpected live owner " + test);
            var expected = new NativeFuelRecovery.Expected(UUID.fromString(fields[2]), UUID.fromString(fields[3]),
                    UUID.fromString(fields[4]), CHARGE);
            var outcome = NativeFuelRecovery.restoreAndSuspend(owner, generator, test.recipe(), expected);
            exerciseCache(generator, pos, owner);
            pending.add(new Pending(test, owner, generator, expected, outcome));
        }
        CompletableFuture.allOf(pending.stream().map(Pending::outcome).toArray(CompletableFuture[]::new))
                .whenComplete((ignored, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null) {
                        failure.accept(error);
                        return;
                    }
                    try {
                        verify(world, pending);
                        rejectStaleReplays(plugin, pending, success, failure);
                    } catch (Throwable problem) {
                        failure.accept(problem);
                    }
                }));
    }

    private static void rejectStaleReplays(RuntimeProbe plugin, List<Pending> pending, Runnable success,
            java.util.function.Consumer<Throwable> failure) {
        List<CompletableFuture<?>> replays = new ArrayList<>();
        for (var request : pending) {
            replays.add(NativeFuelRecovery.restoreAndSuspend(request.owner(), request.generator(),
                    request.test().recipe(), request.expected()).handle((value, error) -> {
                while (error instanceof java.util.concurrent.CompletionException && error.getCause() != null) {
                    error = error.getCause();
                }
                require(value == null && error instanceof IllegalStateException
                        && "Fuel ownership, progress revision or charge changed".equals(error.getMessage()),
                        "stale revision was accepted or failed for an unrelated reason " + error);
                return null;
            }));
        }
        CompletableFuture.allOf(replays.toArray(CompletableFuture[]::new))
                .whenComplete((ignored, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null) {
                        failure.accept(error);
                        return;
                    }
                    try {
                        for (var request : pending) {
                            var pos = request.owner().getLocation();
                            require(!request.owner().isDataLoaded() && StorageCacheUtils.getBlock(pos) == request.owner()
                                    && request.owner().getBlockMenu() == null
                                    && Slimefun.getDatabaseManager().getBlockDataController()
                                            .isInventoryMutationBlocked(pos)
                                    && request.generator().getMachineProcessor().getOperation(pos) == null,
                                    "replay lifted a hold");
                        }
                        Bukkit.getLogger().info("SFUG_CACHE_GUARD PASS cases=" + pending.size()
                                + " lookups=" + lookups + " writes=" + writeAttempts + " stale=" + replays.size());
                        verifyPayments(plugin, pending.get(0).owner().getLocation().getWorld(), success, failure);
                    } catch (Throwable problem) {
                        failure.accept(problem);
                    }
                }));
    }

    private record Transfer(SlimefunBlockData source, SlimefunBlockData receiver, long joules,
            CompletableFuture<UUID> result) {}

    private static void verifyPayments(RuntimeProbe plugin, World world, Runnable success,
            java.util.function.Consumer<Throwable> failure) throws Exception {
        requireFixture(world);
        var evidence = Files.readAllLines(MEASURED);
        require(evidence.size() == 2, "missing provider observations");
        List<Transfer> transfers = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            var fields = evidence.get(i).split("\t", -1);
            var test = CASES[i];
            var pos = test.location(world).add(0, 6, 0);
            var block = Objects.requireNonNull(StorageCacheUtils.getBlock(pos));
            var dest = Objects.requireNonNull(StorageCacheUtils.getBlock(pos.clone().add(0, 3, 0)));
            require(fields.length == 10 && block.getKey().equals(fields[0]) && test.id().equals(fields[1])
                    && fields[5].equals("73") && dest.getKey().equals(fields[6]), "fixture identity conflict");
            var expected = new NativeFuelRecovery.Expected(UUID.fromString(fields[2]), UUID.fromString(fields[3]),
                    UUID.fromString(fields[4]), CHARGE);
            long joules = Long.parseLong(fields[9]);
            var result = ControllerPaymentFixture.apply(block, dest, generator(test), test.recipe(), expected,
                    UUID.fromString(fields[7]), Integer.parseInt(fields[8]), joules);
            transfers.add(new Transfer(block, dest, joules, result));
        }
        CompletableFuture.allOf(transfers.stream().map(Transfer::result).toArray(CompletableFuture[]::new))
                .whenComplete((ignored, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null) failure.accept(error);
                    else verifyHydration(plugin, transfers, 0, success, failure);
                }));
    }

    private static void verifyHydration(RuntimeProbe plugin, List<Transfer> transfers, int attempt,
            Runnable success, java.util.function.Consumer<Throwable> failure) {
        try {
            if (transfers.stream().anyMatch(transfer -> !transfer.receiver().isDataLoaded())) {
                require(attempt < 80, "Phi hydration timed out");
                Bukkit.getScheduler().runTaskLater(plugin,
                        () -> verifyHydration(plugin, transfers, attempt + 1, success, failure), 2L);
                return;
            }
            List<String> reports = new ArrayList<>();
            for (var transfer : transfers) {
                var dest = transfer.receiver().getLocation();
                long stored = ((EnergyNetComponent) SlimefunItem.getById(PHI)).getChargeLong(dest);
                require(StorageCacheUtils.getBlock(dest) == transfer.receiver() && stored == START + transfer.joules()
                        && !transfer.source().isDataLoaded() && transfer.source().getBlockMenu() == null,
                        "incorrect hydrated payment");
                reports.add(String.join("\t", transfer.source().getKey(), transfer.result().getNow(null).toString(),
                        transfer.receiver().getKey(), Long.toString(stored)));
            }
            Files.write(Path.of("credited-fuel.tsv"), reports, StandardOpenOption.CREATE_NEW);
            Bukkit.getLogger().info("SFUG_PAYMENT_PASS dragon=486 lava=540 receivers=2 stale=2");
            success.run();
        } catch (Throwable problem) {
            failure.accept(problem);
        }
    }

    private static void verify(World world, List<Pending> pending) throws Exception {
        requireFixture(world);
        List<String> reports = new ArrayList<>();
        for (var request : pending) {
            var test = request.test();
            var pos = test.location(world);
            var owner = request.owner();
            var result = Objects.requireNonNull(request.outcome().getNow(null));
            exerciseCache(request.generator(), pos, owner);
            var observation = result.observed();
            require(!result.revision().equals(request.expected().revision()), "stale revision");
            require(observation.progress() == test.paid() && observation.remainingTicks() == test.total() - test.paid(),
                    "wrong recovered progress " + test);
            require(observation.amount() == 1 && observation.result() == test.recipe().getResult().getType()
                    && observation.blocked() == test.blocked(), "wrong pending return " + test);
            require(observation.menuSize() == (test.lava() ? 54 : 45), "wrong menu size");
            require(StorageCacheUtils.getBlock(pos) == owner && !owner.isDataLoaded() && owner.getBlockMenu() == null
                    && Slimefun.getDatabaseManager().getBlockDataController().isInventoryMutationBlocked(pos)
                    && request.generator().getMachineProcessor().getOperation(pos) == null, "unsafe handoff");
            reports.add(String.join("\t", owner.getKey(), result.revision().toString(),
                    Integer.toString(observation.progress()), Integer.toString(observation.remainingTicks()),
                    observation.result().name(), Boolean.toString(observation.blocked())));
            Bukkit.getLogger().info("SFUG_CONTROLLER_SUSPEND " + test.id() + " progress=" + observation.progress()
                    + " remaining=" + observation.remainingTicks() + " blocked=" + observation.blocked());
        }
        Files.write(SUSPENDED, reports, StandardOpenOption.CREATE_NEW);
        Bukkit.getLogger().info("SFUG_CONTROLLER_SUSPEND PASS cases=4");
    }
}
