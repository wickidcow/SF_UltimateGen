package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AContainer;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Ordinary restart with unpaid inputs still in the real native inventory. */
final class RefineryRestartProbe {
    private static final String[] IDS = {"SFUG_BIOMASS_EXTRACTOR", "SFUG_BIOFUEL_REFINERY",
            "SFUG_DIESEL_REFINERY", "SFUG_HEAVY_WATER_REFINING_MACHINE"};
    private static final String[] PRODUCTS = {"SFUG_BIOMASS_BRIQUETTE", "SFUG_BIOFUEL_PELLET",
            "SFUG_DIESEL_FUEL_CELL", "SFUG_HEAVY_WATER_CANISTER"};
    private static final int[] TICKS = {20, 20, 30, 240};
    private static final int[] RATES = {4, 8, 8, 9};

    private RefineryRestartProbe() {}

    private static Location at(Location origin, int i) {
        return origin.clone().add(2 + i * 3, 235, 7);
    }

    private static ItemStack input(int i) {
        return switch (i) {
            case 0 -> new ItemStack(Material.DRIED_KELP_BLOCK, 4);
            case 1 -> item(PRODUCTS[0]).getItem().clone();
            case 2 -> SlimefunItems.OIL_BUCKET.clone();
            case 3 -> new ItemStack(Material.WATER_BUCKET);
            default -> throw new IllegalArgumentException("Unknown refinery");
        };
    }

    static void seed(Location origin) {
        for (int i = 0; i < IDS.length; i++) {
            Location location = at(origin, i);
            AContainer machine = (AContainer) item(IDS[i]);
            check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)
                    && StorageCacheUtils.getBlock(location) == null, "Refinery fixture not owned or empty");
            location.getBlock().setType(machine.getItem().getType(), false);
            SlimefunBlockData data = Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, IDS[i]);
            BlockMenu menu = menu(data);
            menu.replaceExistingItem(19, input(i));
            machine.setCharge(location, (long) RATES[i] * 5, (ASlimefunDataContainer) data);
            long startingCharge = machine.getChargeLong(location, (ASlimefunDataContainer) data);
            // The core ticker is callable with stale or mismatched context.
            // A rejected invocation must not create work or debit charge.
            machine.getBlockTicker().tick(location.getBlock(), item(PRODUCTS[i]), data);
            machine.getBlockTicker().tick(location.getBlock(), machine, (SlimefunBlockData) null);
            data.setPendingRemove(true);
            try {
                tick(machine, location, data);
            } finally {
                data.setPendingRemove(false);
            }
            check(machine.getMachineProcessor().getOperation(location) == null
                    && machine.getChargeLong(location, (ASlimefunDataContainer) data) == startingCharge
                    && sameInput(menu, i), IDS[i] + ": invalid ticker context started refinery");
            if (i > 0) {
                var foreign = StorageCacheUtils.getBlock(at(origin, i - 1));
                check(foreign != null, "Missing adjacent refinery fixture");
                tick(machine, location, foreign);
                check(machine.getMachineProcessor().getOperation(location) == null
                        && machine.getChargeLong(location, (ASlimefunDataContainer) data) == startingCharge
                        && sameInput(menu, i), IDS[i] + ": foreign ticker context started refinery");
            }
            tick(machine, location, data);
            var started = machine.getMachineProcessor().getOperation(location);
            check(started != null && started.getProgress() == 0, IDS[i] + ": valid native start failed");
            machine.getBlockTicker().tick(location.getBlock(), item(PRODUCTS[i]), data);
            data.setPendingRemove(true);
            try {
                tick(machine, location, data);
            } finally {
                data.setPendingRemove(false);
            }
            check(started.getProgress() == 0
                    && machine.getChargeLong(location, (ASlimefunDataContainer) data) == startingCharge
                    && sameInput(menu, i), IDS[i] + ": invalid ticker context progressed refinery");
            for (int n = 0; n < 3; n++) tick(machine, location, data);
            var operation = machine.getMachineProcessor().getOperation(location);
            check(operation != null && operation.getProgress() == 3
                    && machine.getChargeLong(location, (ASlimefunDataContainer) data) == RATES[i] * 2L
                    && sameInput(menu, i) && amount(menu, 24) + amount(menu, 25) == 0,
                    IDS[i] + ": unfinished operation failed to retain input");
        }
    }

    static boolean ready(Location origin) {
        for (int i = 0; i < IDS.length; i++) {
            var data = StorageCacheUtils.getBlock(at(origin, i));
            if (data == null || data.isPendingRemove()) return false;
            if (!data.isDataLoaded()) {
                StorageCacheUtils.requestLoad(data);
                return false;
            }
        }
        return true;
    }

    static void verifyRestart(Location origin) {
        for (int i = 0; i < IDS.length; i++) {
            Location location = at(origin, i);
            var data = StorageCacheUtils.getBlock(location);
            check(data != null && IDS[i].equals(data.getSfId()), "Refinery restart identity changed");
            AContainer machine = (AContainer) item(IDS[i]);
            ASlimefunDataContainer nativeData = data;
            BlockMenu menu = menu(data);
            check(machine.getMachineProcessor().getOperation(location) == null
                    && machine.getChargeLong(location, nativeData) == 2L * RATES[i]
                    && sameInput(menu, i) && amount(menu, 24) + amount(menu, 25) == 0,
                    IDS[i] + ": ordinary restart lost unfinished input or changed stored charge");
            tick(machine, location, data);
            var operation = machine.getMachineProcessor().getOperation(location);
            check(operation != null && operation.getProgress() == 0,
                    IDS[i] + ": unfinished recipe did not safely restart");
            long paid = 0;
            for (int n = 0; n < TICKS[i]; n++) {
                machine.setCharge(location, RATES[i], nativeData);
                tick(machine, location, data);
                paid += RATES[i] - machine.getChargeLong(location, nativeData);
                check(operation.getProgress() == n + 1 && sameInput(menu, i),
                        IDS[i] + ": rerun failed to retain input");
            }
            check(paid == (long) TICKS[i] * RATES[i] && operation.isFinished(),
                    IDS[i] + ": rerun energy cost mismatch");
            tick(machine, location, data);
            check(amount(menu, 19) + amount(menu, 20) == 0
                    && machine.getMachineProcessor().getOperation(location) == null
                    && RuntimeProbe.countCanonical(menu, PRODUCTS[i], new int[] {24, 25}) == 1,
                    IDS[i] + ": rerun lost or duplicated canonical output");
            tick(machine, location, data);
            check(RuntimeProbe.countCanonical(menu, PRODUCTS[i], new int[] {24, 25}) == 1,
                    IDS[i] + ": duplicate output after rerun");
        }
    }

    private static boolean sameInput(BlockMenu menu, int i) {
        ItemStack expected = input(i), current = menu.getItemInSlot(19);
        return current != null && current.getAmount() == expected.getAmount()
                && current.isSimilar(expected) && amount(menu, 20) == 0;
    }

    private static SlimefunItem item(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        check(item != null && !item.isDisabled(), "Missing " + id);
        return item;
    }

    private static BlockMenu menu(SlimefunBlockData data) {
        check(data != null && data.isDataLoaded() && data.getBlockMenu() != null, "Refinery menu unavailable");
        return data.getBlockMenu();
    }

    private static void tick(AContainer machine, Location location, SlimefunBlockData data) {
        machine.getBlockTicker().tick(location.getBlock(), machine, data);
    }

    private static int amount(BlockMenu menu, int slot) {
        ItemStack stack = menu.getItemInSlot(slot);
        return stack == null || stack.getType().isAir() ? 0 : stack.getAmount();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
