package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AContainer;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Bukkit;
import org.bukkit.ExplosionResult;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Item;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Loaded, owned native explosion-listener removal and same-coordinate replacement.
 * Dispatches a synthetic event (no actual explosion or blast simulation).
 */
final class ReplacementProbe {
    private static final String REFINERY = "SFUG_BIOMASS_EXTRACTOR";
    private static final String BIOMASS = "SFUG_BIOMASS_BRIQUETTE";
    private static final String LAVA = "SFUG_ENLARGED_LAVA_GENERATOR";
    private static final String ENDER = "SFUG_ENDER_CRYSTAL_GENERATOR";
    private static final String BASE = "SFUG_ENDER_CRYSTAL_GENERATOR_BASE";
    private static final String STABILIZER = "SFUG_ENDER_CRYSTAL_GENERATOR_STABILIZER";
    private static final String RUNE = "SFUG_RUNE_COMPLEX_ENDER";
    private static final String MARKER = "sfug-replacement-probe";
    private static final int[] REFINERY_INPUT = {19, 20};
    private static final int[] REFINERY_OUTPUT = {24, 25};
    private static final int[] EXPANDED_INPUT = {19, 20, 45, 46, 47, 48};
    private static final int[] EXPANDED_OUTPUT = {24, 25, 50, 51, 52, 53};

    private ReplacementProbe() {}

    static void run(Location origin) {
        Location refinery = at(origin, 4);
        Location lava = at(origin, 11);
        SlimefunBlockData oldRefinery = place(refinery, REFINERY);
        AContainer consumer = (AContainer) item(REFINERY);
        BlockMenu refineryMenu = menu(oldRefinery);
        ASlimefunDataContainer refineryData = oldRefinery;
        consumer.setCharge(refinery, 128L, refineryData);
        refineryMenu.replaceExistingItem(19, new ItemStack(Material.DRIED_KELP_BLOCK, 4));
        for (int i = 0; i < 22; i++) tick(consumer, refinery, oldRefinery);
        check(RuntimeProbe.countCanonical(refineryMenu, BIOMASS, REFINERY_OUTPUT) == 1,
                "Replacement fixture requires one previously completed refinery product");
        refineryMenu.replaceExistingItem(19, new ItemStack(Material.DRIED_KELP_BLOCK, 4));
        tick(consumer, refinery, oldRefinery);
        for (int i = 0; i < 3; i++) tick(consumer, refinery, oldRefinery);
        var refining = consumer.getMachineProcessor().getOperation(refinery);
        check(refining != null && refining.getProgress() == 3
                && amount(refineryMenu, 19) == 4
                && consumer.getChargeLong(refinery, refineryData) == 36L,
                "Unfinished refinery fixture is not in the expected paid state");
        destroy(refinery, Map.of(REFINERY, 1, BIOMASS, 1, "minecraft:dried_kelp_block", 4));
        check(consumer.getMachineProcessor().getOperation(refinery) == null,
                "Native refinery removal retained an active operation");

        SlimefunBlockData newRefinery = place(refinery, REFINERY);
        check(newRefinery != oldRefinery, "Refinery replacement reused removed data");
        BlockMenu freshRefinery = menu(newRefinery);
        check(emptySlots(freshRefinery, REFINERY_INPUT) && emptySlots(freshRefinery, REFINERY_OUTPUT)
                && consumer.getChargeLong(refinery, (ASlimefunDataContainer) newRefinery) == 0,
                "Refinery replacement inherited old menu or charge");
        tick(consumer, refinery, newRefinery);
        check(consumer.getMachineProcessor().getOperation(refinery) == null
                && emptySlots(freshRefinery, REFINERY_OUTPUT), "Replacement refinery inherited old work");
        freshRefinery.replaceExistingItem(20, new ItemStack(Material.DRIED_KELP_BLOCK, 8));
        // Deliberately seed a detached old inventory to exercise a stale ticker
        // even if native removal left it empty/locked. These are test-only items,
        // never player drops or replacement-machine contents.
        refineryMenu.toInventory().setItem(19, new ItemStack(Material.DRIED_KELP_BLOCK, 4));
        try {
            tick(consumer, refinery, oldRefinery);
            check(consumer.getMachineProcessor().getOperation(refinery) == null
                    && amount(freshRefinery, 20) == 8
                    && emptySlots(freshRefinery, REFINERY_OUTPUT)
                    && consumer.getChargeLong(refinery, (ASlimefunDataContainer) newRefinery) == 0,
                    "Stale refinery ticker started replacement operation");
            tick(consumer, refinery, newRefinery);
            var current = consumer.getMachineProcessor().getOperation(refinery);
            check(current != null && current.getProgress() == 0,
                    "Live replacement refinery did not start native operation");
            tick(consumer, refinery, oldRefinery);
            check(consumer.getMachineProcessor().getOperation(refinery) == current
                    && current.getProgress() == 0 && amount(freshRefinery, 20) == 8
                    && consumer.getChargeLong(refinery, (ASlimefunDataContainer) newRefinery) == 0,
                    "Stale refinery ticker changed replacement operation");
            consumer.getMachineProcessor().endOperation(refinery);
        } finally {
            refineryMenu.toInventory().setItem(19, null);
        }
        newRefinery.setData(MARKER, "new-refinery");

        SlimefunBlockData oldLava = place(lava, LAVA);
        AGenerator generator = (AGenerator) item(LAVA);
        BlockMenu oldExpanded = menu(oldLava);
        ASlimefunDataContainer lavaData = oldLava;
        oldExpanded.replaceExistingItem(48, new ItemStack(Material.LAVA_BUCKET));
        check(generator.getGeneratedOutputLong(lava, lavaData) == 0 && amount(oldExpanded, 48) == 0,
                "Replacement generator fixture did not start first fuel");
        long produced = 0;
        for (int i = 0; i < 80; i++) produced += generator.getGeneratedOutputLong(lava, lavaData);
        check(produced == 800L && generator.getGeneratedOutputLong(lava, lavaData) == 0
                && countVanilla(oldExpanded, EXPANDED_OUTPUT, Material.BUCKET) == 1,
                "Replacement fixture requires one previously paid bucket");
        // Deliberately use both extra input slots: only one fuel is consumed
        // for the second, unfinished operation, leaving one to be dropped.
        oldExpanded.replaceExistingItem(47, new ItemStack(Material.LAVA_BUCKET));
        oldExpanded.replaceExistingItem(48, new ItemStack(Material.LAVA_BUCKET));
        check(generator.getGeneratedOutputLong(lava, lavaData) == 0
                && generator.getGeneratedOutputLong(lava, lavaData) == 10L
                && generator.getGeneratedOutputLong(lava, lavaData) == 10L,
                "Second fuel operation did not progress");
        var burning = generator.getMachineProcessor().getOperation(lava);
        check(burning != null && burning.getProgress() == 2
                && countVanilla(oldExpanded, EXPANDED_INPUT, Material.LAVA_BUCKET) == 1,
                "Unfinished fuel fixture consumed wrong quantity");
        destroy(lava, Map.of(LAVA, 1, "minecraft:lava_bucket", 1, "minecraft:bucket", 1));
        check(generator.getMachineProcessor().getOperation(lava) == null,
                "Native expanded removal retained old active fuel");
        SlimefunBlockData newLava = place(lava, LAVA);
        check(newLava != oldLava, "Expanded replacement reused removed data");
        BlockMenu freshExpanded = menu(newLava);
        ASlimefunDataContainer freshData = newLava;
        check(freshExpanded.toInventory().getSize() == 54
                && emptySlots(freshExpanded, EXPANDED_INPUT) && emptySlots(freshExpanded, EXPANDED_OUTPUT)
                && generator.getChargeLong(lava, freshData) == 0,
                "Replacement expanded generator inherited old contents");
        // The stale data must not consume a newly placed block's fuel.
        freshExpanded.replaceExistingItem(48, new ItemStack(Material.LAVA_BUCKET));
        check(generator.getGeneratedOutputLong(lava, lavaData) == 0
                && generator.getMachineProcessor().getOperation(lava) == null
                && amount(freshExpanded, 48) == 1,
                "Removed generator data operated on replacement");
        generator.setCharge(lava, generator.getCapacityLong(), freshData);
        check(generator.getGeneratedOutputLong(lava, freshData) == 0
                && generator.getMachineProcessor().getOperation(lava) == null
                && amount(freshExpanded, 48) == 1,
                "Replacement generator consumed fuel while full");
        newLava.setData(MARKER, "new-lava");
        verifyModularReplacement(origin);
        verifyPersisted(origin);
    }

    /**
     * Exercise the real native owner retirement/relocation boundary for a modular
     * generator. This deliberately leaves the first fuel cycle unfinished;
     * no fake energy payment or operation progress is introduced by the fixture.
     */
    private static void verifyModularReplacement(Location origin) {
        Location ender = at(origin, 7);
        place(ender.clone().add(0, -1, 0), BASE);
        place(ender.clone().add(0, -2, 0), STABILIZER);
        SlimefunBlockData obsolete = place(ender, ENDER);
        AGenerator generator = (AGenerator) item(ENDER);
        BlockMenu oldMenu = menu(obsolete);
        oldMenu.replaceExistingItem(19, item(RUNE).getItem().clone());
        check(generator.getGeneratedOutputLong(ender, (ASlimefunDataContainer) obsolete) == 0
                        && amount(oldMenu, 19) == 0,
                "Modular replacement fixture did not consume exactly one rune");
        var first = generator.getMachineProcessor().getOperation(ender);
        check(first != null && first.getProgress() == 0
                        && generator.getGeneratedOutputLong(ender, (ASlimefunDataContainer) obsolete) == 256
                        && first.getProgress() == 1,
                "Modular replacement fixture did not progress exactly one tick");
        destroy(ender, Map.of(ENDER, 1));
        check(generator.getMachineProcessor().getOperation(ender) == null,
                "Native modular removal retained its first operation");
        SlimefunBlockData replacement = place(ender, ENDER);
        check(replacement != obsolete, "Modular replacement reused the old owner");
        BlockMenu menu = menu(replacement);
        check(emptySlots(menu, new int[] {19, 20, 24, 25})
                        && generator.getChargeLong(ender, (ASlimefunDataContainer) replacement) == 0,
                "Modular replacement inherited fuel, charge or output");
        menu.replaceExistingItem(19, item(RUNE).getItem().clone());
        check(generator.getGeneratedOutputLong(ender, (ASlimefunDataContainer) obsolete) == 0
                        && amount(menu, 19) == 1
                        && generator.getMachineProcessor().getOperation(ender) == null,
                "Retired modular owner consumed the replacement's fuel");
        check(generator.getGeneratedOutputLong(ender, (ASlimefunDataContainer) replacement) == 0
                        && amount(menu, 19) == 0,
                "Modular replacement failed its independent fuel admission");
        var current = generator.getMachineProcessor().getOperation(ender);
        check(current != null && current.getProgress() == 0,
                "Modular replacement did not start its own operation");
        check(generator.getGeneratedOutputLong(ender, (ASlimefunDataContainer) obsolete) == 0
                        && generator.getMachineProcessor().getOperation(ender) == current
                        && current.getProgress() == 0
                        && emptySlots(menu, new int[] {24, 25}),
                "Retired modular owner changed the active replacement");
        check(generator.getMachineProcessor().endOperation(ender),
                "Could not retire the replacement operation during fixture cleanup");
        replacement.setData(MARKER, "new-ender");
    }

    private static void destroy(Location location, Map<String, Integer> expected) {
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location),
                "Replacement removal lost owner");
        Location center = location.clone().add(0.5, 0.5, 0.5);
        var world = location.getWorld();
        // Query only this bounded, already owned area; both test positions
        // are well within a single held chunk and separated horizontally.
        check(world.getNearbyEntities(center, 1.5, 1.5, 1.5, e -> e instanceof Item).isEmpty(),
                "Replacement fixture has unrelated drops");
        EnderCrystal source = world.spawn(center.clone().add(0, 2, 0), EnderCrystal.class);
        try {
            List<Block> affected = new ArrayList<>(List.of(location.getBlock()));
            EntityExplodeEvent event = new EntityExplodeEvent(source, center, affected,
                    1.0F, ExplosionResult.DESTROY);
            Bukkit.getPluginManager().callEvent(event);
            check(!event.isCancelled() && event.blockList().isEmpty()
                    && location.getBlock().getType().isAir()
                    && StorageCacheUtils.getBlock(location) == null,
                    "Native loaded-block removal did not clear block/data");
            Map<String, Integer> actual = new HashMap<>();
            for (var entity : world.getNearbyEntities(center, 1.5, 1.5, 1.5, e -> e instanceof Item)) {
                Item drop = (Item) entity;
                ItemStack stack = drop.getItemStack();
                SlimefunItem sf = SlimefunItem.getByItem(stack);
                String identity = sf == null ? stack.getType().getKey().toString() : sf.getId();
                if (sf != null) check(stack.isSimilar(sf.getItem()), "Removal changed canonical drop " + identity);
                actual.merge(identity, stack.getAmount(), Integer::sum);
                drop.remove();
            }
            check(actual.equals(expected), "Native removal drop mismatch: expected " + expected + " got " + actual);
        } finally {
            source.remove();
        }
    }

    static boolean ready(Location origin) {
        for (int x : new int[] {4, 7, 11}) {
            var data = StorageCacheUtils.getBlock(at(origin, x));
            if (data == null || data.isPendingRemove()) return false;
            if (!data.isDataLoaded()) {
                StorageCacheUtils.requestLoad(data);
                return false;
            }
        }
        return true;
    }

    static String describeReadiness(Location origin) {
        List<String> states = new ArrayList<>();
        for (int x : new int[] {4, 7, 11}) {
            Location location = at(origin, x);
            var data = StorageCacheUtils.getBlock(location);
            states.add(location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ()
                    + " physical=" + location.getBlock().getType()
                    + " data=" + (data == null ? "missing" : data.getSfId()
                            + ",loaded=" + data.isDataLoaded() + ",pendingRemove=" + data.isPendingRemove()));
        }
        return String.join("; ", states);
    }

    static void verifyPersisted(Location origin) {
        Location refinery = at(origin, 4), lava = at(origin, 11);
        SlimefunBlockData refineryData = StorageCacheUtils.getBlock(refinery), lavaData = StorageCacheUtils.getBlock(lava);
        check(refineryData != null && REFINERY.equals(refineryData.getSfId())
                && "new-refinery".equals(refineryData.getData(MARKER))
                && lavaData != null && LAVA.equals(lavaData.getSfId())
                && "new-lava".equals(lavaData.getData(MARKER)), "Replacement data generation did not persist");
        AContainer consumer = (AContainer) item(REFINERY);
        AGenerator generator = (AGenerator) item(LAVA);
        BlockMenu refineryMenu = menu(refineryData), lavaMenu = menu(lavaData);
        check(consumer.getMachineProcessor().getOperation(refinery) == null
                && consumer.getChargeLong(refinery, (ASlimefunDataContainer) refineryData) == 0
                && amount(refineryMenu, 19) == 0 && amount(refineryMenu, 20) == 8
                && refineryMenu.getItemInSlot(20).getType() == Material.DRIED_KELP_BLOCK
                && emptySlots(refineryMenu, REFINERY_OUTPUT), "Replacement refinery state changed");
        check(generator.getMachineProcessor().getOperation(lava) == null
                && generator.getChargeLong(lava, (ASlimefunDataContainer) lavaData) == generator.getCapacityLong()
                && lavaMenu.toInventory().getSize() == 54
                && amount(lavaMenu, 48) == 1
                && countVanilla(lavaMenu, EXPANDED_INPUT, Material.LAVA_BUCKET) == 1
                && emptySlots(lavaMenu, EXPANDED_OUTPUT), "Replacement expanded state changed");

        Location ender = at(origin, 7);
        SlimefunBlockData modularOwner = StorageCacheUtils.getBlock(ender);
        check(modularOwner != null && ENDER.equals(modularOwner.getSfId())
                        && "new-ender".equals(modularOwner.getData(MARKER)),
                "Modular replacement generation did not persist");
        AGenerator modular = (AGenerator) item(ENDER);
        check(modular.getMachineProcessor().getOperation(ender) == null
                        && modular.getChargeLong(ender, (ASlimefunDataContainer) modularOwner) == 0
                        && emptySlots(menu(modularOwner), new int[] {19, 20, 24, 25}),
                "Modular replacement inherited obsolete fuel, charge or byproduct");
        Location base = ender.clone().add(0, -1, 0), stabilizer = ender.clone().add(0, -2, 0);
        check(base.getBlock().getType() == item(BASE).getItem().getType()
                        && stabilizer.getBlock().getType() == item(STABILIZER).getItem().getType(),
                "Modular replacement lost its physical structure");
    }

    private static Location at(Location origin, int x) {
        return origin.clone().add(x, 170, 4);
    }

    private static SlimefunItem item(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        check(item != null && !item.isDisabled(), "Missing " + id);
        return item;
    }

    private static SlimefunBlockData place(Location location, String id) {
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)
                && location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                && StorageCacheUtils.getBlock(location) == null, "Replacement fixture not owned/loaded/empty");
        location.getBlock().setType(item(id).getItem().getType(), false);
        return Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, id);
    }

    private static BlockMenu menu(SlimefunBlockData data) {
        check(data != null && data.isDataLoaded() && data.getBlockMenu() != null, "Replacement menu unavailable");
        return data.getBlockMenu();
    }

    private static void tick(AContainer machine, Location location, SlimefunBlockData data) {
        machine.getBlockTicker().tick(location.getBlock(), machine, data);
    }

    private static int amount(BlockMenu menu, int slot) {
        ItemStack stack = menu.getItemInSlot(slot);
        return stack == null || stack.getType().isAir() ? 0 : stack.getAmount();
    }

    private static int countVanilla(BlockMenu menu, int[] slots, Material material) {
        int count = 0;
        for (int slot : slots) {
            if (amount(menu, slot) == 0) continue;
            ItemStack stack = menu.getItemInSlot(slot);
            check(stack.getType() == material && SlimefunItem.getByItem(stack) == null,
                    "Unexpected replacement inventory item");
            count += stack.getAmount();
        }
        return count;
    }

    private static boolean emptySlots(BlockMenu menu, int[] slots) {
        for (int slot : slots) if (amount(menu, slot) != 0) return false;
        return true;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
