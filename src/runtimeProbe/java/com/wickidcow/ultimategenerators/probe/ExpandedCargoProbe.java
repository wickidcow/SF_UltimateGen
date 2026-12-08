package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.core.networks.cargo.CargoNet;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import java.util.function.Consumer;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Real native cargo insertion and withdrawal through the expanded inventory row. */
final class ExpandedCargoProbe {
    private static final String SOURCE = "SFUG_BIOMASS_EXTRACTOR";
    private static final String LAVA = "SFUG_ENLARGED_LAVA_GENERATOR";
    private static final String SINK = "SFUG_BIOFUEL_REFINERY";
    private static final int[] INPUTS = {19, 20, 45, 46, 47, 48};
    private static final int[] OUTPUTS = {24, 25, 50, 51, 52, 53};
    private static final int MAX_ATTEMPTS = 120;
    private final JavaPlugin plugin;
    private final Location origin;
    private final Runnable complete;
    private final Consumer<Throwable> failure;
    private final Location manager;
    private final Location lava;
    private final SlimefunBlockData managerData;
    private final SlimefunBlockData lavaData;
    private final BlockMenu source;
    private final BlockMenu expanded;
    private final BlockMenu sink;
    private final CargoNet network;

    private enum Stage { INPUT_BLOCKED, INSERT, OUTPUT_BLOCKED, WITHDRAW }

    private ExpandedCargoProbe(JavaPlugin plugin, Location origin, Runnable complete,
                               Consumer<Throwable> failure) {
        this.plugin = plugin;
        this.origin = origin;
        this.complete = complete;
        this.failure = failure;
        this.manager = at(origin, 6);
        this.lava = at(origin, 10);
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(manager),
                "Expanded cargo manager not owned");
        source = menu(place(at(origin, 2), SOURCE));
        lavaData = place(lava, LAVA);
        expanded = menu(lavaData);
        sink = menu(place(at(origin, 14), SINK));
        managerData = place(manager, "CARGO_MANAGER");
        // A native connector extends discovery to the second output. Both
        // directions stay in one chunk and use distinct real cargo frequencies.
        place(at(origin, 8), "CARGO_NODE");
        RuntimeProbe.cargoNode(at(origin, 3), "CARGO_NODE_INPUT", BlockFace.EAST, 6);
        RuntimeProbe.cargoNode(at(origin, 9), "CARGO_NODE_OUTPUT", BlockFace.WEST, 6);
        RuntimeProbe.cargoNode(at(origin, 11), "CARGO_NODE_INPUT", BlockFace.EAST, 7);
        RuntimeProbe.cargoNode(at(origin, 13), "CARGO_NODE_OUTPUT", BlockFace.WEST, 7);
        // Seed one vanilla fuel in a real native output inventory. This is
        // a cargo fixture, not a claim that an extractor produces lava.
        source.replaceExistingItem(24, new ItemStack(Material.LAVA_BUCKET));
        for (int slot : INPUTS) fill(expanded, slot);
        fill(sink, 19);
        fill(sink, 20);
        check(expanded.toInventory().getSize() == 54, "Expanded cargo inventory size changed");
        network = CargoNet.getNetworkFromLocationOrCreate(manager);
    }

    static void start(JavaPlugin plugin, Location origin, Runnable complete, Consumer<Throwable> failure) {
        try {
            new ExpandedCargoProbe(plugin, origin, complete, failure).drive(Stage.INPUT_BLOCKED, 0);
        } catch (Throwable error) {
            failure.accept(error);
        }
    }

    private void drive(Stage stage, int attempt) {
        try {
            check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(manager),
                    "Expanded cargo lost region ownership");
            check(attempt < MAX_ATTEMPTS, "Expanded cargo timed out in " + stage);
            Stage next = stage;
            int nextAttempt = attempt + 1;
            switch (stage) {
                case INPUT_BLOCKED -> {
                    check(isStack(source, 24, Material.LAVA_BUCKET, 1)
                            && empty(source, 25), "Full expanded input lost source fuel");
                    for (int slot : INPUTS) requireFiller(expanded, slot);
                    if (attempt >= 24) {
                        check(network.getSize() >= 6, "Expanded cargo topology not discovered");
                        expanded.replaceExistingItem(48, null);
                        next = Stage.INSERT;
                        nextAttempt = 0;
                    }
                }
                case INSERT -> {
                    for (int slot : INPUTS) if (slot != 48) requireFiller(expanded, slot);
                    check(empty(expanded, 48) || isStack(expanded, 48, Material.LAVA_BUCKET, 1),
                            "Cargo inserted wrong fuel into expanded row");
                    check(count(source, new int[] {24, 25}, Material.LAVA_BUCKET)
                            + count(expanded, new int[] {48}, Material.LAVA_BUCKET) == 1,
                            "Cargo lost or duplicated lava bucket");
                    if (isStack(expanded, 48, Material.LAVA_BUCKET, 1)) {
                        check(empty(source, 24) && empty(source, 25), "Source retained delivered fuel");
                        burn();
                        next = Stage.OUTPUT_BLOCKED;
                        nextAttempt = 0;
                    }
                }
                case OUTPUT_BLOCKED -> {
                    requireFiller(sink, 19);
                    requireFiller(sink, 20);
                    check(isStack(expanded, 53, Material.BUCKET, 1),
                            "Full sink lost generated bucket");
                    if (attempt >= 24) {
                        sink.replaceExistingItem(20, null);
                        next = Stage.WITHDRAW;
                        nextAttempt = 0;
                    }
                }
                case WITHDRAW -> {
                    requireFiller(sink, 19);
                    check(empty(sink, 20) || isStack(sink, 20, Material.BUCKET, 1),
                            "Cargo changed returned bucket identity");
                    check(count(expanded, OUTPUTS, Material.BUCKET)
                            + count(sink, new int[] {20}, Material.BUCKET) == 1,
                            "Cargo lost or duplicated returned bucket");
                    if (isStack(sink, 20, Material.BUCKET, 1)) {
                        verifyPersisted(origin);
                        complete.run();
                        return;
                    }
                }
            }
            network.tick(manager.getBlock(), managerData);
            Stage scheduled = next;
            int scheduledAttempt = nextAttempt;
            if (Slimefun.getSchedulerService().isFolia()) {
                Bukkit.getRegionScheduler().runDelayed(plugin, manager,
                        task -> drive(scheduled, scheduledAttempt), 2L);
            } else {
                Bukkit.getScheduler().runTaskLater(plugin, () -> drive(scheduled, scheduledAttempt), 2L);
            }
        } catch (Throwable error) {
            failure.accept(error);
        }
    }

    private void burn() {
        AGenerator generator = (AGenerator) item(LAVA);
        ASlimefunDataContainer data = lavaData;
        generator.setCharge(lava, 0L, data);
        for (int slot : OUTPUTS) if (slot != 53) fill(expanded, slot);
        check(generator.getGeneratedOutputLong(lava, data) == 0 && empty(expanded, 48),
                "Expanded generator did not consume the delivered fuel");
        long produced = 0;
        for (int i = 0; i < 80; i++) produced += generator.getGeneratedOutputLong(lava, data);
        check(produced == 800L && generator.getMachineProcessor().getOperation(lava).isFinished(),
                "Cargo-fed expanded generator fuel budget changed");
        check(generator.getGeneratedOutputLong(lava, data) == 0
                && generator.getMachineProcessor().getOperation(lava) == null
                && isStack(expanded, 53, Material.BUCKET, 1), "Expanded generator failed to return the bucket");
        // Remove only the deliberate incompatible fixture fillers. This
        // leaves the real byproduct in the extra output slot for CargoNet.
        for (int slot : OUTPUTS) {
            if (slot != 53) {
                requireFiller(expanded, slot);
                expanded.replaceExistingItem(slot, null);
            }
        }
    }

    static boolean ready(Location origin) {
        for (int x : new int[] {2, 10, 14}) {
            var data = StorageCacheUtils.getBlock(at(origin, x));
            if (data == null || data.isPendingRemove()) return false;
            if (!data.isDataLoaded()) {
                StorageCacheUtils.requestLoad(data);
                return false;
            }
        }
        return true;
    }

    static void verifyPersisted(Location origin) {
        SlimefunBlockData sourceData = StorageCacheUtils.getBlock(at(origin, 2));
        SlimefunBlockData expandedData = StorageCacheUtils.getBlock(at(origin, 10));
        SlimefunBlockData sinkData = StorageCacheUtils.getBlock(at(origin, 14));
        check(SOURCE.equals(sourceData.getSfId()) && LAVA.equals(expandedData.getSfId())
                && SINK.equals(sinkData.getSfId()), "Expanded cargo block identity changed");
        BlockMenu source = menu(sourceData), expanded = menu(expandedData), sink = menu(sinkData);
        check(empty(source, 24) && empty(source, 25) && expanded.toInventory().getSize() == 54,
                "Expanded cargo source or inventory size changed");
        for (int slot : INPUTS) {
            if (slot == 48) check(empty(expanded, slot), "Delivered lava fuel was duplicated");
            else requireFiller(expanded, slot);
        }
        for (int slot : OUTPUTS) check(empty(expanded, slot), "Expanded withdrawal left output behind");
        requireFiller(sink, 19);
        check(isStack(sink, 20, Material.BUCKET, 1), "Cargo-returned bucket did not persist");
    }

    private static Location at(Location origin, int x) {
        // Separate from the original cargo fixture, energy/thermal fixture,
        // and the higher native fuel/solar/storage planes.
        return origin.clone().add(x, 150, 8);
    }

    private static SlimefunItem item(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        check(item != null && !item.isDisabled(), "Missing " + id);
        return item;
    }

    private static SlimefunBlockData place(Location location, String id) {
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)
                && location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                && StorageCacheUtils.getBlock(location) == null, "Expanded cargo fixture not owned/loaded/empty");
        location.getBlock().setType(item(id).getItem().getType(), false);
        return Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, id);
    }

    private static BlockMenu menu(SlimefunBlockData data) {
        check(data != null && data.isDataLoaded() && data.getBlockMenu() != null,
                "Expanded cargo menu unavailable");
        return data.getBlockMenu();
    }

    private static void fill(BlockMenu menu, int slot) {
        menu.replaceExistingItem(slot, new ItemStack(Material.COBBLESTONE, 64));
    }

    private static void requireFiller(BlockMenu menu, int slot) {
        check(isStack(menu, slot, Material.COBBLESTONE, 64), "Cargo overwrote fixture filler at slot " + slot);
    }

    private static boolean empty(BlockMenu menu, int slot) {
        ItemStack stack = menu.getItemInSlot(slot);
        return stack == null || stack.getType().isAir();
    }

    private static boolean isStack(BlockMenu menu, int slot, Material material, int amount) {
        ItemStack stack = menu.getItemInSlot(slot);
        return stack != null && stack.getType() == material && stack.getAmount() == amount
                && SlimefunItem.getByItem(stack) == null;
    }

    private static int count(BlockMenu menu, int[] slots, Material material) {
        int amount = 0;
        for (int slot : slots) {
            if (empty(menu, slot)) continue;
            ItemStack stack = menu.getItemInSlot(slot);
            check(stack.getType() == material && SlimefunItem.getByItem(stack) == null,
                    "Cargo changed vanilla identity at slot " + slot);
            amount += stack.getAmount();
        }
        return amount;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
