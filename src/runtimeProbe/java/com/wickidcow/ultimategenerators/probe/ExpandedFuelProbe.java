package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.MachineFuel;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.item_transport.ItemTransportFlow;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.inventory.ItemStack;

/** Real expanded native fuel operations, complete inherited catalogues and persisted extra rows. */
final class ExpandedFuelProbe {
    private static final int[] INPUT = {19, 20, 45, 46, 47, 48};
    private static final int[] OUTPUT = {24, 25, 50, 51, 52, 53};
    private static final String COAL = "SFUG_ENLARGED_COAL_GENERATOR";
    private static final String BIO = "SFUG_ENLARGED_BIO_REACTOR";
    private static final String LAVA = "SFUG_ENLARGED_LAVA_GENERATOR";
    private static final String COMBUSTION = "SFUG_ENLARGED_COMBUSTION_REACTOR";

    private record Case(String id, String base, ItemStack fuel, int ticks, int rate,
                        long capacity, boolean bucket, int x, int z) {}

    private ExpandedFuelProbe() {}

    private static List<Case> cases() {
        return List.of(
                new Case(COAL, "COAL_GENERATOR", new ItemStack(Material.COAL), 16, 8, 256, false, 2, 2),
                new Case(BIO, "BIO_REACTOR", new ItemStack(Material.ROTTEN_FLESH), 4, 4, 512, false, 5, 2),
                new Case(LAVA, "LAVA_GENERATOR", new ItemStack(Material.LAVA_BUCKET), 80, 10, 2048, true, 8, 2),
                new Case(COMBUSTION, "COMBUSTION_REACTOR", SlimefunItems.OIL_BUCKET.clone(),
                        60, 12, 1024, true, 11, 2),
                new Case(COMBUSTION, "COMBUSTION_REACTOR", SlimefunItems.FUEL_BUCKET.clone(),
                        180, 12, 1024, true, 2, 5));
    }

    static void run(Location origin) {
        for (Case test : cases()) {
            Location location = at(origin, test);
            AGenerator expanded = (AGenerator) item(test.id());
            AGenerator base = (AGenerator) item(test.base());
            verifyCatalogue(expanded, base);
            check(expanded.getEnergyProduction() == test.rate() && base.getEnergyProduction() == test.rate()
                    && expanded.getCapacityLong() == test.capacity(), test.id() + ": balance mismatch");
            SlimefunBlockData data = place(location, test.id());
            BlockMenu menu = menu(data);
            check(menu.toInventory().getSize() == 54
                    && Arrays.equals(expanded.getInputSlots(), INPUT)
                    && Arrays.equals(expanded.getOutputSlots(), OUTPUT)
                    && Arrays.equals(menu.getPreset().getSlotsAccessedByItemTransport(ItemTransportFlow.INSERT), INPUT)
                    && Arrays.equals(menu.getPreset().getSlotsAccessedByItemTransport(ItemTransportFlow.WITHDRAW), OUTPUT),
                    test.id() + ": expanded menu/cargo layout mismatch");
            ASlimefunDataContainer nativeData = data;
            menu.replaceExistingItem(48, test.fuel().clone());
            if (test.bucket()) {
                for (int slot : OUTPUT) menu.replaceExistingItem(slot, new ItemStack(Material.COBBLESTONE, 64));
                check(expanded.getGeneratedOutputLong(location, nativeData) == 0
                        && amount(menu, 48) == 1 && expanded.getMachineProcessor().getOperation(location) == null,
                        test.id() + ": blocked output consumed liquid fuel");
                menu.replaceExistingItem(53, null);
            }
            check(expanded.getGeneratedOutputLong(location, nativeData) == 0 && amount(menu, 48) == 0,
                    test.id() + ": extra input did not burn");
            var operation = expanded.getMachineProcessor().getOperation(location);
            check(operation != null && operation.getTotalTicks() == test.ticks(), test.id() + ": fuel duration");
            expanded.setCharge(location, expanded.getCapacityLong(), nativeData);
            check(expanded.getGeneratedOutputLong(location, nativeData) == 0 && operation.getProgress() == 0,
                    test.id() + ": full buffer did not pause");
            expanded.setCharge(location, 0L, nativeData);
            long generated = 0;
            for (int tick = 0; tick < test.ticks(); tick++) {
                generated += expanded.getGeneratedOutputLong(location, nativeData);
            }
            check(generated == (long) test.ticks() * test.rate() && operation.isFinished(),
                    test.id() + ": native energy not conserved");
            if (test.bucket()) {
                menu.replaceExistingItem(53, new ItemStack(Material.COBBLESTONE, 64));
                check(expanded.getGeneratedOutputLong(location, nativeData) == 0
                        && expanded.getMachineProcessor().getOperation(location) == operation,
                        test.id() + ": blocked completion lost bucket");
                menu.replaceExistingItem(53, null);
            }
            check(expanded.getGeneratedOutputLong(location, nativeData) == 0
                    && expanded.getMachineProcessor().getOperation(location) == null,
                    test.id() + ": operation did not finish");
            check(amount(menu, 53) == (test.bucket() ? 1 : 0), test.id() + ": extra output count");
            menu.replaceExistingItem(47, test.fuel().clone());
        }
        verifyPersisted(origin);
    }

    private static void verifyCatalogue(AGenerator expanded, AGenerator base) {
        var unmatched = new ArrayList<>(expanded.getFuelTypes());
        check(unmatched.size() == base.getFuelTypes().size(), expanded.getId() + ": native fuel count changed");
        for (MachineFuel fuel : base.getFuelTypes()) {
            int match = -1;
            for (int i = 0; i < unmatched.size(); i++) {
                MachineFuel candidate = unmatched.get(i);
                if (candidate.getTicks() == fuel.getTicks() && sameStack(candidate.getInput(), fuel.getInput())
                        && sameStack(candidate.getOutput(), fuel.getOutput())) {
                    match = i;
                    break;
                }
            }
            check(match >= 0, expanded.getId() + ": missing native fuel " + fuel.getInput().getType());
            unmatched.remove(match);
        }
        check(unmatched.isEmpty(), expanded.getId() + ": extra native fuel");
        // Verify current runtime wood/plant tags, not a frozen material list.
        if (expanded.getId().equals(COAL)) {
            for (Material material : Tag.PLANKS.getValues()) {
                check(expanded.getFuelTypes().stream().anyMatch(fuel -> fuel.getTicks() == 2
                        && fuel.getInput().getType() == material), "Missing plank fuel " + material);
            }
            for (Material material : Tag.LOGS.getValues()) {
                check(expanded.getFuelTypes().stream().anyMatch(fuel -> fuel.getTicks() == 8
                        && fuel.getInput().getType() == material), "Missing log fuel " + material);
            }
        }
        if (expanded.getId().equals(BIO)) {
            for (Material material : Tag.LEAVES.getValues()) {
                check(expanded.getFuelTypes().stream().anyMatch(fuel -> fuel.getTicks() == 2
                        && fuel.getInput().getType() == material), "Missing leaf fuel " + material);
            }
        }
    }

    static boolean ready(Location origin) {
        for (Case test : cases()) {
            var data = StorageCacheUtils.getBlock(at(origin, test));
            if (data == null || data.isPendingRemove()) return false;
            if (!data.isDataLoaded()) {
                StorageCacheUtils.requestLoad(data);
                return false;
            }
        }
        return true;
    }

    static void verifyPersisted(Location origin) {
        for (Case test : cases()) {
            var data = StorageCacheUtils.getBlock(at(origin, test));
            check(data != null && test.id().equals(data.getSfId()), test.id() + ": persisted identity mismatch");
            BlockMenu menu = menu(data);
            check(menu.toInventory().getSize() == 54 && sameStack(menu.getItemInSlot(47), test.fuel())
                    && amount(menu, 48) == 0, test.id() + ": extra-row fuel changed");
            for (int slot : OUTPUT) {
                if (!test.bucket()) {
                    check(amount(menu, slot) == 0, test.id() + ": unexpected byproduct");
                } else if (slot == 53) {
                    check(sameStack(menu.getItemInSlot(slot), new ItemStack(Material.BUCKET)),
                            test.id() + ": bucket lost");
                } else {
                    check(sameStack(menu.getItemInSlot(slot), new ItemStack(Material.COBBLESTONE, 64)),
                            test.id() + ": blocked output changed");
                }
            }
        }
    }

    private static Location at(Location origin, Case test) {
        return origin.clone().add(test.x(), 205, test.z());
    }

    private static SlimefunItem item(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        check(item != null && !item.isDisabled(), "Missing native " + id);
        return item;
    }

    private static SlimefunBlockData place(Location location, String id) {
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)
                && location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                && StorageCacheUtils.getBlock(location) == null, "Expanded fixture not live, owned and empty");
        location.getBlock().setType(item(id).getItem().getType(), false);
        return Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, id);
    }

    private static BlockMenu menu(SlimefunBlockData data) {
        check(data != null && data.isDataLoaded() && data.getBlockMenu() != null, "Expanded menu unavailable");
        return data.getBlockMenu();
    }

    private static boolean sameStack(ItemStack first, ItemStack second) {
        if (first == null || second == null) return first == second;
        return first.getAmount() == second.getAmount() && first.isSimilar(second);
    }

    private static int amount(BlockMenu menu, int slot) {
        ItemStack stack = menu.getItemInSlot(slot);
        return stack == null || stack.getType().isAir() ? 0 : stack.getAmount();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
