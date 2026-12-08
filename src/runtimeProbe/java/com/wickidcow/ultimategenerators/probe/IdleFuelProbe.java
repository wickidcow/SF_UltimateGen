package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import java.util.List;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Native idle fuel admission, real restart, and a fully paid post-restart fuel cycle. */
final class IdleFuelProbe {
    private record Case(String id, ItemStack fuel, int slot, int ticks, int rate, Material product) {}

    private static List<Case> cases() {
        return List.of(
                new Case("SFUG_BIOFUEL_GENERATOR", item("SFUG_BIOFUEL_PELLET").getItem().clone(), 19, 80, 12, null),
                new Case("SFUG_DIESEL_GENERATOR", item("SFUG_DIESEL_FUEL_CELL").getItem().clone(), 19, 90, 24, Material.BUCKET),
                new Case("SFUG_DRAGON_BREATH_GENERATOR", new ItemStack(Material.DRAGON_BREATH), 19, 40, 18, Material.GLASS_BOTTLE),
                new Case("SFUG_NETHER_STAR_GENERATOR", new ItemStack(Material.NETHER_STAR), 19, 240, 64, null),
                new Case("SFUG_REACTION_GENERATOR", SlimefunItems.TINY_URANIUM.clone(), 19, 12, 8, null),
                new Case("SFUG_ENLARGED_COAL_GENERATOR", new ItemStack(Material.COAL), 48, 16, 8, null),
                new Case("SFUG_ENLARGED_BIO_REACTOR", new ItemStack(Material.ROTTEN_FLESH), 48, 4, 4, null),
                new Case("SFUG_ENLARGED_LAVA_GENERATOR", new ItemStack(Material.LAVA_BUCKET), 48, 80, 10, Material.BUCKET),
                new Case("SFUG_ENLARGED_COMBUSTION_REACTOR", SlimefunItems.OIL_BUCKET.clone(), 48, 60, 12, Material.BUCKET));
    }

    private IdleFuelProbe() {}

    private static Location at(Location origin, int index) {
        // Reserve the sky above SolarStorageProbe's panels at origin Y + 255.
        // Both the main fixture and unrelated data block (+4) stay below that plane.
        return origin.clone().add(2 + (index % 3) * 4, 245, 2 + (index / 3) * 4);
    }

    static void seed(Location origin) {
        List<Case> cases = cases();
        for (int i = 0; i < cases.size(); i++) {
            Case test = cases.get(i);
            Location location = at(origin, i);
            AGenerator generator = (AGenerator) item(test.id());
            SlimefunBlockData data = place(location, test.id());
            SlimefunBlockData unrelated = place(location.clone().add(0, 4, 0), test.id());
            BlockMenu menu = menu(data);
            menu.replaceExistingItem(test.slot(), test.fuel().clone());
            ASlimefunDataContainer nativeData = data;
            // With actual free buffer space, invalid physical data still cannot burn.
            Material physical = location.getBlock().getType();
            location.getBlock().setType(Material.STONE, false);
            try {
                check(output(generator, location, data) == 0
                        && generator.getMachineProcessor().getOperation(location) == null,
                        test.id() + ": stale physical block consumed fuel");
            } finally {
                location.getBlock().setType(physical, false);
            }
            check(sameInput(menu, test), test.id() + ": stale block changed fuel");
            assertIdleFull(generator, location, data, test.slot());
            check(output(generator, location, unrelated) == 0
                    && generator.getMachineProcessor().getOperation(location) == null
                    && sameInput(menu, test), test.id() + ": accepted unrelated same-ID data");
            if (Slimefun.getSchedulerService().isFolia()) {
                Location remote = new Location(location.getWorld(), -location.getBlockX(), location.getBlockY(), -location.getBlockZ());
                check(!Slimefun.getSchedulerService().isOwnedByCurrentRegion(remote)
                        && output(generator, remote, data) == 0 && sameInput(menu, test),
                        test.id() + ": accepted foreign-region execution");
            }
            check(generator.getChargeLong(location, nativeData) == generator.getCapacityLong(),
                    test.id() + ": idle checks changed charge");
        }
    }

    /** Shared control also runs against complete modular structures before native fuel starts. */
    static void assertIdleFull(AGenerator generator, Location location, SlimefunBlockData data, int slot) {
        ASlimefunDataContainer nativeData = data;
        BlockMenu menu = menu(data);
        ItemStack before = menu.getItemInSlot(slot).clone();
        check(generator.getMachineProcessor().getOperation(location) == null,
                "Idle admission fixture already had an operation");
        long capacity = generator.getCapacityLong();
        String previousCharge = nativeData.getData("energy-charge");
        try {
            for (String invalid : new String[] {"not-a-number", "-1", Long.toString(capacity + 1L)}) {
                nativeData.setData("energy-charge", invalid);
                check(output(generator, location, data) == 0
                        && generator.getMachineProcessor().getOperation(location) == null
                        && same(menu.getItemInSlot(slot), before)
                        && invalid.equals(nativeData.getData("energy-charge")),
                        generator.getId() + ": invalid idle charge consumed fuel or rewrote storage");
            }
        } finally {
            if (previousCharge == null) nativeData.removeData("energy-charge");
            else nativeData.setData("energy-charge", previousCharge);
        }
        for (long charge : new long[] {capacity - generator.getEnergyProduction() + 1L, capacity}) {
            generator.setCharge(location, charge, nativeData);
            for (int i = 0; i < 3; i++) {
                check(output(generator, location, data) == 0
                        && generator.getMachineProcessor().getOperation(location) == null
                        && same(menu.getItemInSlot(slot), before)
                        && generator.getChargeLong(location, nativeData) == charge,
                        generator.getId() + ": idle generator consumed fuel before room was available");
            }
        }
    }

    static boolean ready(Location origin) {
        List<Case> cases = cases();
        for (int i = 0; i < cases.size(); i++) {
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
        List<Case> cases = cases();
        for (int i = 0; i < cases.size(); i++) {
            Case test = cases.get(i);
            Location location = at(origin, i);
            SlimefunBlockData data = StorageCacheUtils.getBlock(location);
            ASlimefunDataContainer nativeData = data;
            AGenerator generator = (AGenerator) item(test.id());
            BlockMenu menu = menu(data);
            check(test.id().equals(data.getSfId()) && sameInput(menu, test)
                    && generator.getMachineProcessor().getOperation(location) == null
                    && generator.getChargeLong(location, nativeData) == generator.getCapacityLong(),
                    test.id() + ": restart lost untouched idle fuel or charge");
            assertIdleFull(generator, location, data, test.slot());
            // Exactly enough room for one native advancing tick admits fuel.
            generator.setCharge(location, generator.getCapacityLong() - test.rate(), nativeData);
            check(output(generator, location, data) == 0 && empty(menu.getItemInSlot(test.slot())),
                    test.id() + ": fuel did not start once room became available");
            var operation = generator.getMachineProcessor().getOperation(location);
            check(operation != null && operation.getTotalTicks() == test.ticks()
                    && operation.getProgress() == 0, test.id() + ": native start mismatch");
            generator.setCharge(location, 0L, nativeData);
            long produced = 0;
            for (int tick = 0; tick < test.ticks(); tick++) produced += output(generator, location, data);
            check(produced == (long) test.ticks() * test.rate() && operation.isFinished(),
                    test.id() + ": incorrect post-restart energy");
            // A paid, finished operation must still deliver its byproduct even with a full buffer.
            generator.setCharge(location, generator.getCapacityLong(), nativeData);
            check(output(generator, location, data) == 0
                    && generator.getMachineProcessor().getOperation(location) == null,
                    test.id() + ": full buffer blocked paid fuel completion");
            int count = 0;
            for (int slot : generator.getOutputSlots()) {
                ItemStack product = menu.getItemInSlot(slot);
                if (empty(product)) continue;
                check(test.product() != null && product.getType() == test.product()
                        && SlimefunItem.getByItem(product) == null,
                        test.id() + ": unexpected byproduct");
                count += product.getAmount();
            }
            check(count == (test.product() == null ? 0 : 1), test.id() + ": wrong byproduct quantity");
        }
    }

    private static long output(AGenerator generator, Location location, ASlimefunDataContainer data) {
        return generator.getGeneratedOutputLong(location, data);
    }

    private static SlimefunItem item(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        check(item != null && !item.isDisabled(), "Missing " + id);
        return item;
    }

    private static SlimefunBlockData place(Location location, String id) {
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)
                && location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                && StorageCacheUtils.getBlock(location) == null, "Idle fuel fixture not owned/loaded/empty");
        location.getBlock().setType(item(id).getItem().getType(), false);
        return Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, id);
    }

    private static BlockMenu menu(SlimefunBlockData data) {
        check(data != null && data.isDataLoaded() && data.getBlockMenu() != null, "Idle fuel menu unavailable");
        return data.getBlockMenu();
    }

    private static boolean sameInput(BlockMenu menu, Case test) {
        return same(menu.getItemInSlot(test.slot()), test.fuel());
    }

    private static boolean same(ItemStack first, ItemStack second) {
        return !empty(first) && !empty(second) && first.getAmount() == second.getAmount() && first.isSimilar(second);
    }

    private static boolean empty(ItemStack stack) {
        return stack == null || stack.getType().isAir();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
