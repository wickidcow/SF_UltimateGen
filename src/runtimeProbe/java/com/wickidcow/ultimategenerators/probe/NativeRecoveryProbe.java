package com.wickidcow.ultimategenerators.probe;

import static com.xzavier0722.mc.plugin.slimefun4.storage.common.FuelCheckpointBatch.*;

import com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlite.SqliteAdapter;
import com.xzavier0722.mc.plugin.slimefun4.storage.adapter.sqlite.SqliteConfig;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.DataType;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.FuelCheckpointBatch;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.ItemStackDataCodec;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelCheckpointHandoff;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelCheckpointPlanner;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelCheckpointPlanner.Machine;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelOperation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

/**
 * Disposable Paper diagnostic only. Native menus, generator calls and server
 * restarts are real. An independent SQLite fixture holds the checkpoints.
 * The probe drives claims, installation and settlement explicitly. This is
 * never a live controller, crash recovery mechanism or production listener.
 */
final class NativeRecoveryProbe {
    private static final String IDENTITY = "sfug-probe-generation";
    private static final Path DB = Path.of("fixture-fuel.sqlite").toAbsolutePath();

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

    static boolean ready(World world) {
        for (var test : CASES) {
            var owner = StorageCacheUtils.getBlock(test.location(world));
            if (owner == null || owner.isPendingRemove()) return false;
            if (!owner.isDataLoaded()) {
                StorageCacheUtils.requestLoad(owner);
                return false;
            }
            if (owner.getBlockMenu() == null) return false;
        }
        return true;
    }

    static void run(World world, boolean restart) throws Exception {
        require(Boolean.getBoolean("sfug.runtime.probe") && Bukkit.getOnlinePlayers().isEmpty()
                && world.getName().equals("smoke-world") && Bukkit.isPrimaryThread(), "non-fixture server");
        require(restart == Files.isRegularFile(DB) && !Files.isSymbolicLink(DB), "unexpected fixture DB");
        var sql = new SqliteAdapter();
        sql.prepare(new SqliteConfig(DB.toString(), 1));
        try {
            if (!restart) sql.initStorage(DataType.BLOCK_STORAGE);
            for (var test : CASES) exercise(world, test, restart, sql);
        } finally {
            sql.shutdown();
        }
        Bukkit.getLogger().info("SFUG_CHECKPOINT_FIXTURE " + (restart ? "restart" : "first") + " PASS cases=4");
    }

    private static void exercise(World world, Case test, boolean restart, SqliteAdapter sql) throws Exception {
        var pos = test.location(world);
        var generator = (AGenerator) Objects.requireNonNull(SlimefunItem.getById(test.id()));
        var recipe = test.recipe();
        var preset = BlockMenuPreset.getPreset(test.id());
        require(generator.getEnergyProduction() == test.rate() && generator.isRegisteredCheckpointRecipe(recipe)
                && generator.ownsNativeFuelPreset(preset), "unqualified native recipe or preset " + test);
        String key = world.getName() + ";" + pos.getBlockX() + ":" + pos.getBlockY() + ":" + pos.getBlockZ();
        String chunk = world.getName() + ";" + (pos.getBlockX() >> 4) + ":" + (pos.getBlockZ() >> 4);
        var owner = StorageCacheUtils.getBlock(pos);
        if (!restart) {
            require(owner == null, "occupied fixture");
            pos.getBlock().setType(generator.getItem().getType(), false);
            owner = Slimefun.getDatabaseManager().getBlockDataController().createBlock(pos, test.id());
            owner.setData(IDENTITY, UUID.randomUUID().toString());
        }
        require(owner != null && owner.isDataLoaded() && owner.getSfId().equals(test.id())
                && !owner.isPendingRemove() && StorageCacheUtils.getBlock(pos) == owner, "stale owner");
        var menu = Objects.requireNonNull(owner.getBlockMenu());
        var machine = new Machine(world.getName(), world.getUID(), pos.getBlockX(), pos.getBlockY(),
                pos.getBlockZ(), test.id(), UUID.fromString(owner.getData(IDENTITY)), false, test.rate(),
                Arrays.stream(generator.getInputSlots()).boxed().toList(),
                Arrays.stream(generator.getOutputSlots()).boxed().toList());
        var processor = generator.getMachineProcessor();
        require(processor.getOperation(pos) == null && menu.getPreset() == preset, "occupied processor or wrong preset");
        if (!restart) {
            menu.replaceExistingItem(test.input(), recipe.getIngredient().clone());
            menu.replaceExistingItem(20, new ItemStack(Material.AMETHYST_SHARD, 3));
            var initial = new HashMap<Integer, byte[]>();
            initial.put(test.input(), ItemStackDataCodec.serialize(menu.getItemInSlot(test.input())));
            initial.put(20, ItemStackDataCodec.serialize(menu.getItemInSlot(20)));
            seedTables(key, chunk, test.id(), initial);
            var provision = FuelCheckpointBatch.provisionIdle(key, chunk, test.id(), Map.of(), initial, 0, false,
                    machine.generationId(), UUID.randomUUID());
            commit(sql, provision);
            var start = FuelCheckpointPlanner.start(machine, provision.after(), UUID.randomUUID(),
                    UUID.randomUUID(), test.input(), recipe);
            require(tick(generator, pos, owner) == 0, "admission paid energy");
            commit(sql, start);
            var operation = Objects.requireNonNull(processor.getOperation(pos));
            verifyContents(machine, menu, start.after());
            for (int n = 0; n < test.paid(); n++) require(tick(generator, pos, owner) == test.rate(), "bad first rate");
            require(operation.getProgress() == test.paid() && operation.isFinished() == test.blocked(), "bad first burn");
            var progress = FuelCheckpointPlanner.progress(machine, start.after(), UUID.randomUUID(),
                    recipe, operation, test.paid(), 0);
            commit(sql, progress);
            var saved = progress.after();
            if (test.blocked()) {
                var filled = saved.inventory();
                for (int slot : machine.outputs()) {
                    var stone = new ItemStack(Material.STONE, 64);
                    menu.replaceExistingItem(slot, stone);
                    filled.put(slot, ItemStackDataCodec.serialize(stone));
                }
                var change = inventoryChange(key, chunk, test.id(), saved, filled);
                commit(sql, change);
                saved = change.after();
                require(tick(generator, pos, owner) == 0 && processor.getOperation(pos) == operation,
                        "blocked operation vanished before stop");
            }
            verifyContents(machine, menu, saved);
            return;
        }

        var saved = sql.readFuelCheckpoint(key, chunk, test.id());
        require(!saved.isRestoreClaimed(), "stale claim");
        verifyContents(machine, menu, saved);
        var registered = FuelCheckpointHandoff.heldRegistration(generator, preset, pos, machine, recipe);
        require(registered.getAsBoolean(), "registration changed on restart");
        var claim = FuelCheckpointPlanner.claimRestore(machine, saved, recipe);
        commit(sql, claim);
        require(sql.commitFuelCheckpoint(claim) == CommitResult.ALREADY_COMMITTED, "replay got a new claim");
        var prepared = BlockMenu.prepareFuelRestore(preset, pos, machine.inputs(), machine.outputs(),
                FuelCheckpointPlanner.restoreInventory(saved));
        require(prepared != menu && prepared.locked() && !prepared.hasViewer()
                && prepared.toInventory().getSize() == (test.lava() ? 54 : 45), "prepared menu leaked");
        verifyContents(machine, prepared, saved);
        var restored = FuelCheckpointPlanner.restore(machine, saved, recipe);
        require(restored != null && restored.getProgress() == test.paid() && registered.getAsBoolean(),
                "wrong restart position");
        // Deliberate test injection into the matching ordinary reloaded fixture.
        // A production owner must instead be admitted through the controller.
        require(processor.startOperation(pos, restored), "native installation rejected");
        require(!registered.getAsBoolean(), "occupied processor allowed a second installation");
        int remaining = test.total() - test.paid();
        long resumed = 0;
        for (int n = 0; n < remaining; n++) {
            long amount = tick(generator, pos, owner);
            require(amount == test.rate(), "bad resumed rate");
            resumed += amount;
        }
        require(restored.isFinished() && resumed == (long) remaining * test.rate(), "incorrect remaining output");
        var progress = FuelCheckpointPlanner.progress(machine, saved, UUID.randomUUID(), recipe, restored, remaining, 0);
        var settlement = claim.settleRestore(progress);
        commit(sql, settlement);
        var finished = settlement.after();
        if (test.blocked()) {
            for (int n = 0; n < 3; n++) require(tick(generator, pos, owner) == 0
                    && processor.getOperation(pos) == restored, "blocked result replayed");
            verifyContents(machine, menu, finished);
            var freed = finished.inventory();
            for (int slot : machine.outputs()) {
                menu.replaceExistingItem(slot, null);
                freed.remove(slot);
            }
            var change = inventoryChange(key, chunk, test.id(), finished, freed);
            commit(sql, change);
            finished = change.after();
        }
        var completed = FuelCheckpointPlanner.complete(machine, finished, UUID.randomUUID(), recipe);
        require(tick(generator, pos, owner) == 0 && processor.getOperation(pos) == null, "bad completion");
        commit(sql, completed);
        require(sql.commitFuelCheckpoint(completed) == CommitResult.ALREADY_COMMITTED, "duplicate completion");
        require(tick(generator, pos, owner) == 0 && processor.getOperation(pos) == null, "ghost progress");
        var finalState = sql.readFuelCheckpoint(key, chunk, test.id());
        require(!finalState.isRestoreClaimed() && !finalState.data().containsKey(OPERATION)
                && !finalState.data().containsKey(CHECKPOINT), "active receipt remains");
        verifyContents(machine, menu, finalState);
        require(recipe.getResult().equals(menu.getItemInSlot(machine.outputs().getFirst()))
                && menu.getItemInSlot(test.input()) == null && finalState.inventory().size() == 2,
                "unexpected byproduct or extra fuel");
        Bukkit.getLogger().info("SFUG_CONSERVED " + test.id() + " paid=" + test.paid() + " resumed=" + remaining
                + " joules=" + resumed + " result=" + recipe.getResult().getType() + " count=1");
    }

    private static void verifyContents(Machine machine, BlockMenu menu, State state) {
        var expected = FuelCheckpointPlanner.restoreInventory(state);
        for (int slot : menu.getPreset().getInventorySlots()) {
            ItemStack actual = menu.getItemInSlot(slot);
            if (actual != null && actual.getType().isAir()) actual = null;
            require(Objects.equals(expected[slot], actual), "slot " + slot + " changed for " + machine.slimefunId());
        }
    }

    private static FuelCheckpointBatch inventoryChange(
            String key, String chunk, String id, State state, Map<Integer, byte[]> inventory) {
        // Only the controlled insert/extract of the fixture's stone blockers.
        var fields = new HashMap<>(state.data());
        fields.put(REVISION, UUID.randomUUID().toString());
        return new FuelCheckpointBatch(key, chunk, id, state, new State(fields, inventory));
    }

    private static void seedTables(String key, String chunk, String id, Map<Integer, byte[]> inventory) throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + DB);
                var parent = db.prepareStatement("INSERT INTO block_record(loc,chunk,sf_id) VALUES(?,?,?)");
                var slot = db.prepareStatement("INSERT INTO block_inventory(loc,i_slot,i_item) VALUES(?,?,?)")) {
            parent.setString(1, key);
            parent.setString(2, chunk);
            parent.setString(3, id);
            parent.executeUpdate();
            for (var entry : inventory.entrySet()) {
                slot.setString(1, key);
                slot.setInt(2, entry.getKey());
                slot.setBytes(3, entry.getValue());
                slot.executeUpdate();
            }
        }
    }

    private static void commit(SqliteAdapter sql, FuelCheckpointBatch plan) {
        require(sql.commitFuelCheckpoint(plan) == CommitResult.COMMITTED, "unconfirmed fixture transition");
        var state = sql.readFuelCheckpoint(plan.location(), plan.chunk(), plan.slimefunId());
        require(plan.after().matches(state.data(), state.inventory()), "readback changed");
    }

    private static long tick(AGenerator generator, Location pos, ASlimefunDataContainer owner) {
        return generator.getGeneratedOutputLong(pos, owner);
    }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new IllegalStateException(reason);
    }
}
