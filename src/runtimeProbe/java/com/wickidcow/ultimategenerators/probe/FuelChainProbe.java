package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetProvider;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AContainer;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Native refinery-to-generator chains, run on the owner of one disposable chunk. */
final class FuelChainProbe {
    private static final String BIO_REFINERY = "SFUG_BIOFUEL_REFINERY";
    private static final String BIO_GENERATOR = "SFUG_BIOFUEL_GENERATOR";
    private static final String DIESEL_REFINERY = "SFUG_DIESEL_REFINERY";
    private static final String DIESEL_GENERATOR = "SFUG_DIESEL_GENERATOR";
    private static final String WATER_REFINERY = "SFUG_HEAVY_WATER_REFINING_MACHINE";
    private static final String WATER = "SFUG_HEAVY_WATER_CANISTER";
    private static final String REACTION = "SFUG_REACTION_GENERATOR";
    private static final String BIOMASS = "SFUG_BIOMASS_BRIQUETTE";
    private static final String BIOFUEL = "SFUG_BIOFUEL_PELLET";
    private static final String DIESEL = "SFUG_DIESEL_FUEL_CELL";
    private static final int[] INPUT = {19, 20};
    private static final int[] OUTPUT = {24, 25};

    private FuelChainProbe() {}

    static void pauseTickers() {
        for (String id : new String[] {BIO_REFINERY, DIESEL_REFINERY, WATER_REFINERY}) {
            Slimefun.getTickerTask().pauseItemTicker(id);
        }
    }

    private static Location at(Location origin, int x, int z) {
        return origin.clone().add(x, 190, z);
    }

    static void run(Location origin) {
        // Keep all six machines in the same loaded, region-owned chunk.
        Location bioRefinery = at(origin, 2, 2);
        Location bioGenerator = at(origin, 5, 2);
        Location dieselRefinery = at(origin, 8, 2);
        Location dieselGenerator = at(origin, 11, 2);
        Location waterRefinery = at(origin, 2, 5);
        Location reaction = at(origin, 5, 5);
        SlimefunBlockData bioData = place(bioRefinery, BIO_REFINERY);
        SlimefunBlockData dieselData = place(dieselRefinery, DIESEL_REFINERY);
        SlimefunBlockData waterData = place(waterRefinery, WATER_REFINERY);

        // Authentic machine outputs, not fabricated replacement templates.
        ItemStack pellet = refine(bioRefinery, bioData, BIO_REFINERY, canonical(BIOMASS),
                BIOFUEL, 20, 8, 256);
        ItemStack cell = refine(dieselRefinery, dieselData, DIESEL_REFINERY, SlimefunItems.OIL_BUCKET.clone(),
                DIESEL, 30, 8, 256);
        ItemStack water = refine(waterRefinery, waterData, WATER_REFINERY,
                new ItemStack(Material.WATER_BUCKET), WATER, 240, 9, 128);
        check(water.isSimilar(canonical(WATER)), "Heavy-water output identity mismatch");
        // Preserve one produced canister in the actual machine for restart evidence.
        menu(waterData).replaceExistingItem(24, water);

        SlimefunBlockData bioGen = place(bioGenerator, BIO_GENERATOR);
        SlimefunBlockData dieselGen = place(dieselGenerator, DIESEL_GENERATOR);
        burn(bioGenerator, bioGen, BIO_GENERATOR, pellet, 80, 12, null);
        burn(dieselGenerator, dieselGen, DIESEL_GENERATOR, cell, 90, 24, Material.BUCKET);
        SlimefunBlockData reactionData = place(reaction, REACTION);
        check(((AGenerator) item(REACTION)).getFuelTypes().size() == 3,
                "Reaction generator must retain exactly three distinct native fuels");
        burn(reaction, reactionData, REACTION, SlimefunItems.TINY_URANIUM.clone(), 12, 8, null);
        burn(reaction, reactionData, REACTION, SlimefunItems.SMALL_URANIUM.clone(), 108, 8, null);
        burn(reaction, reactionData, REACTION, SlimefunItems.URANIUM.clone(), 432, 8, null);

        // Persist exact remaining fuel identities and the one diesel byproduct.
        menu(bioGen).replaceExistingItem(20, canonical(BIOFUEL));
        menu(dieselGen).replaceExistingItem(20, canonical(DIESEL));
        menu(reactionData).replaceExistingItem(20, SlimefunItems.SMALL_URANIUM.clone());
        verifyPersisted(origin);
    }

    private static ItemStack refine(Location location, SlimefunBlockData data, String machineId,
                                    ItemStack input, String outputId, int ticks, int rate, int capacity) {
        AContainer machine = (AContainer) item(machineId);
        ASlimefunDataContainer nativeData = data;
        BlockMenu menu = menu(data);
        check(machine.getCapacityLong() == capacity, machineId + ": capacity mismatch");
        menu.replaceExistingItem(19, new ItemStack(input.getType())); // Same material, no SF metadata.
        machine.setCharge(location, capacity, nativeData);
        if (SlimefunItem.getByItem(input) != null) {
            tick(machine, location, data);
            check(machine.getMachineProcessor().getOperation(location) == null && amount(menu, 19) == 1,
                    machineId + ": accepted a vanilla look-alike");
        }
        menu.replaceExistingItem(19, input.clone());
        fillOutputs(menu);
        tick(machine, location, data);
        check(machine.getMachineProcessor().getOperation(location) == null && amount(menu, 19) == 1,
                machineId + ": consumed input despite blocked outputs");
        clearOutputs(menu);
        tick(machine, location, data);
        var operation = machine.getMachineProcessor().getOperation(location);
        check(operation != null && operation.getTotalTicks() == ticks && operation.getProgress() == 0,
                machineId + ": wrong native recipe duration");
        check(amount(menu, 19) == input.getAmount(), machineId + ": input was removed before commit");
        machine.setCharge(location, 0L, nativeData);
        tick(machine, location, data);
        check(operation.getProgress() == 0, machineId + ": advanced without energy");
        // Input removal or a same-material replacement must pause without debit.
        menu.replaceExistingItem(19, null);
        machine.setCharge(location, rate, nativeData);
        tick(machine, location, data);
        check(operation.getProgress() == 0 && machine.getChargeLong(location, nativeData) == rate,
                machineId + ": missing input consumed energy");
        menu.replaceExistingItem(20, new ItemStack(Material.COBBLESTONE));
        tick(machine, location, data);
        check(operation.getProgress() == 0 && machine.getChargeLong(location, nativeData) == rate,
                machineId + ": wrong input consumed energy");
        menu.replaceExistingItem(20, input.clone());
        long debit = 0;
        for (int i = 0; i < ticks; i++) {
            machine.setCharge(location, rate, nativeData);
            tick(machine, location, data);
            long remainder = machine.getChargeLong(location, nativeData);
            check(remainder == 0 && operation.getProgress() == i + 1
                    && amount(menu, 20) == input.getAmount(),
                    machineId + ": wrong progressing tick debit");
            debit += rate - remainder;
        }
        check(debit == (long) rate * ticks && operation.isFinished(), machineId + ": total energy mismatch");
        fillOutputs(menu);
        tick(machine, location, data);
        check(machine.getMachineProcessor().getOperation(location) == operation
                && amount(menu, 24) == 64 && amount(menu, 25) == 64
                && amount(menu, 20) == input.getAmount(),
                machineId + ": blocked completion lost output");
        clearOutputs(menu);
        menu.replaceExistingItem(20, null);
        tick(machine, location, data);
        check(machine.getMachineProcessor().getOperation(location) == operation
                && amount(menu, 24) + amount(menu, 25) == 0,
                machineId + ": completed recipe created an unpaid output");
        menu.replaceExistingItem(19, input.clone());
        tick(machine, location, data);
        check(machine.getMachineProcessor().getOperation(location) == null && amount(menu, 19) == 0,
                machineId + ": operation failed to consume exactly one recipe input at completion");
        check(RuntimeProbe.countCanonical(menu, outputId, OUTPUT) == 1,
                machineId + ": output missing or duplicated");
        ItemStack product = menu.getItemInSlot(24);
        if (product == null || product.getType().isAir()) product = menu.getItemInSlot(25);
        check(product != null && product.getAmount() == 1 && product.isSimilar(canonical(outputId)),
                machineId + ": output cannot stack with the current template");
        ItemStack detached = ItemStack.deserializeBytes(product.serializeAsBytes());
        clearOutputs(menu);
        tick(machine, location, data);
        check(amount(menu, 24) + amount(menu, 25) == 0,
                machineId + ": duplicate output after completion");
        return detached;
    }

    private static void burn(Location location, SlimefunBlockData data, String id, ItemStack fuel,
                             int ticks, int rate, Material byproduct) {
        AGenerator machine = (AGenerator) item(id);
        ASlimefunDataContainer nativeData = data;
        BlockMenu menu = menu(data);
        check(machine.getMachineProcessor().getOperation(location) == null,
                id + ": previous operation leaked");
        menu.replaceExistingItem(19, new ItemStack(fuel.getType()));
        check(machine.getGeneratedOutputLong(location, nativeData) == 0
                && machine.getMachineProcessor().getOperation(location) == null && amount(menu, 19) == 1,
                id + ": accepted noncanonical fuel");
        menu.replaceExistingItem(19, fuel.clone());
        if (byproduct != null) {
            fillOutputs(menu);
            check(machine.getGeneratedOutputLong(location, nativeData) == 0 && amount(menu, 19) == 1,
                    id + ": consumed fuel despite full outputs");
            clearOutputs(menu);
        }
        check(machine.getGeneratedOutputLong(location, nativeData) == 0 && amount(menu, 19) == 0,
                id + ": did not consume exactly one canonical fuel");
        var operation = machine.getMachineProcessor().getOperation(location);
        check(operation != null && operation.getTotalTicks() == ticks, id + ": duration mismatch");
        machine.setCharge(location, machine.getCapacityLong(), nativeData);
        check(machine.getGeneratedOutputLong(location, nativeData) == 0 && operation.getProgress() == 0,
                id + ": advanced with full energy buffer");
        machine.setCharge(location, 0L, nativeData);
        long produced = 0;
        for (int i = 0; i < ticks; i++) {
            produced += machine.getGeneratedOutputLong(location, nativeData);
        }
        check(produced == (long) rate * ticks && operation.isFinished(),
                id + ": wrong native generated energy");
        if (byproduct != null) {
            fillOutputs(menu);
            check(machine.getGeneratedOutputLong(location, nativeData) == 0
                    && machine.getMachineProcessor().getOperation(location) == operation,
                    id + ": lost blocked byproduct");
            clearOutputs(menu);
        }
        check(machine.getGeneratedOutputLong(location, nativeData) == 0
                && machine.getMachineProcessor().getOperation(location) == null,
                id + ": fuel completion failed");
        int total = amount(menu, 24) + amount(menu, 25);
        check(total == (byproduct == null ? 0 : 1), id + ": unexpected byproduct quantity");
        if (byproduct != null) {
            ItemStack stack = menu.getItemInSlot(24);
            if (stack == null || stack.getType().isAir()) stack = menu.getItemInSlot(25);
            check(stack != null && stack.getType() == byproduct && SlimefunItem.getByItem(stack) == null,
                    id + ": byproduct must be the ordinary vanilla container");
        }
    }

    static boolean ready(Location origin) {
        for (int[] coordinate : new int[][] {{2, 2}, {5, 2}, {8, 2}, {11, 2}, {2, 5}, {5, 5}}) {
            SlimefunBlockData data = StorageCacheUtils.getBlock(at(origin, coordinate[0], coordinate[1]));
            if (data == null || data.isPendingRemove()) return false;
            if (!data.isDataLoaded()) {
                StorageCacheUtils.requestLoad(data);
                return false;
            }
        }
        return true;
    }

    static void verifyPersisted(Location origin) {
        for (int[] coordinate : new int[][] {{2, 2}, {8, 2}}) {
            BlockMenu refinery = menu(StorageCacheUtils.getBlock(at(origin, coordinate[0], coordinate[1])));
            check(amount(refinery, 19) + amount(refinery, 20) + amount(refinery, 24) + amount(refinery, 25) == 0,
                    "Refinery retained or duplicated consumed items");
        }
        BlockMenu bio = menu(StorageCacheUtils.getBlock(at(origin, 5, 2)));
        BlockMenu diesel = menu(StorageCacheUtils.getBlock(at(origin, 11, 2)));
        BlockMenu water = menu(StorageCacheUtils.getBlock(at(origin, 2, 5)));
        BlockMenu reaction = menu(StorageCacheUtils.getBlock(at(origin, 5, 5)));
        check(RuntimeProbe.countCanonical(bio, BIOFUEL, INPUT) == 1
                && RuntimeProbe.countCanonical(diesel, DIESEL, INPUT) == 1
                && RuntimeProbe.countCanonical(water, WATER, OUTPUT) == 1
                && RuntimeProbe.countCanonical(reaction, "SMALL_URANIUM", INPUT) == 1,
                "Fuel chain persisted identities or quantities changed");
        check(amount(diesel, 24) + amount(diesel, 25) == 1
                && (menuItemType(diesel, 24) == Material.BUCKET || menuItemType(diesel, 25) == Material.BUCKET),
                "Diesel bucket did not survive restart");
        check(amount(bio, 24) + amount(bio, 25) + amount(reaction, 24) + amount(reaction, 25) == 0,
                "Fuel chain produced an extra byproduct");
    }

    private static Material menuItemType(BlockMenu menu, int slot) {
        ItemStack stack = menu.getItemInSlot(slot);
        return stack == null ? Material.AIR : stack.getType();
    }

    private static SlimefunItem item(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        check(item != null && !item.isDisabled(), "Missing " + id);
        return item;
    }

    private static ItemStack canonical(String id) {
        return item(id).getItem().clone();
    }

    private static SlimefunBlockData place(Location location, String id) {
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)
                && location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4),
                "Fuel-chain fixture lost ownership");
        check(StorageCacheUtils.getBlock(location) == null, "Fuel-chain fixture occupied");
        location.getBlock().setType(item(id).getItem().getType(), false);
        return Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, id);
    }

    private static BlockMenu menu(SlimefunBlockData data) {
        check(data != null && data.isDataLoaded() && data.getBlockMenu() != null,
                "Fuel-chain menu unavailable");
        return data.getBlockMenu();
    }

    private static void tick(SlimefunItem item, Location location, SlimefunBlockData data) {
        item.getBlockTicker().tick(location.getBlock(), item, data);
    }

    private static void fillOutputs(BlockMenu menu) {
        for (int slot : OUTPUT) menu.replaceExistingItem(slot, new ItemStack(Material.COBBLESTONE, 64));
    }

    private static void clearOutputs(BlockMenu menu) {
        for (int slot : OUTPUT) menu.replaceExistingItem(slot, null);
    }

    private static int amount(BlockMenu menu, int slot) {
        ItemStack stack = menu.getItemInSlot(slot);
        return stack == null || stack.getType().isAir() ? 0 : stack.getAmount();
    }

    private static void check(boolean valid, String detail) {
        if (!valid) throw new IllegalStateException(detail);
    }
}
