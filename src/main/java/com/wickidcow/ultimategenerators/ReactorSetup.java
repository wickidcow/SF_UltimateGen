package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.items.misc.CoolantCell;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

/** Registers the fuel chain before any reactor constructor can access its coolant. */
final class ReactorSetup {
    private static final String REACTION = "SFUG_REACTION_GENERATOR";
    private static final String HEAVY_WATER = "SFUG_HEAVY_WATER_CANISTER";
    private static final String REFINERY = "SFUG_HEAVY_WATER_REFINING_MACHINE";
    private static final String MODERATOR = "SFUG_NEUTRON_MODERATOR";
    static final String COOLANT = "SFUG_THERMAL_NEUTRON_REACTOR_COOLANT_CELL";
    private static final String THERMAL = "SFUG_THERMAL_NEUTRON_REACTOR";

    private ReactorSetup() {}

    static List<String> itemIds() {
        return List.of(REACTION, HEAVY_WATER, REFINERY, MODERATOR, COOLANT, THERMAL);
    }

    static void register(UltimateGenerators addon, GuideGroups groups) {
        SlimefunItemStack reaction = new SlimefunItemStack(REACTION, Material.GREEN_TERRACOTTA,
                "&aReaction Generator",
                "&7Energy buffer: &e" + ReactorBalance.REACTION_CAPACITY + " J",
                "&7Nominal generation: &e" + (2L * ReactorBalance.REACTION_OUTPUT) + " J/s",
                "&7Fuel: Tiny Uranium, Small Uranium or Uranium",
                "&7No coolant required");
        ReactionGenerator.create(groups.generators(), reaction, new ItemStack[] {
                SlimefunItems.LEAD_INGOT, SlimefunItems.ELECTRIC_MOTOR, SlimefunItems.LEAD_INGOT,
                SlimefunItems.HEATING_COIL, SlimefunItems.HARDENED_GLASS, SlimefunItems.HEATING_COIL,
                SlimefunItems.BASIC_CIRCUIT_BOARD, SlimefunItems.MEDIUM_CAPACITOR, SlimefunItems.BASIC_CIRCUIT_BOARD
        }).register(addon);

        SlimefunItemStack refinery = new SlimefunItemStack(REFINERY, Material.LIGHT_BLUE_TERRACOTTA,
                "&bHeavy Water Refining Machine",
                "&7Energy buffer: &e" + ReactorBalance.HEAVY_WATER_CAPACITY + " J",
                "&7Nominal consumption: &e" + (2L * ReactorBalance.HEAVY_WATER_CONSUMPTION) + " J/s",
                "&7Input: Water Bucket",
                "&7Output: Heavy Water Canister");
        SlimefunItemStack water = new SlimefunItemStack(HEAVY_WATER, Material.PRISMARINE_CRYSTALS,
                "&bHeavy Water Canister",
                "&7Refined coolant ingredient",
                "&7The original bucket is consumed in refining");
        ItemStack waterBucket = new ItemStack(Material.WATER_BUCKET);
        ItemStack[] waterRecipe = new ItemStack[9];
        waterRecipe[4] = waterBucket.clone();
        new SlimefunItem(groups.components(), water,
                new RecipeType(new NamespacedKey(addon, "heavy_water_refining"), refinery),
                waterRecipe).register(addon);
        new FuelRefinery(groups.machines(), refinery, new ItemStack[] {
                SlimefunItems.HARDENED_GLASS, null, SlimefunItems.HARDENED_GLASS,
                SlimefunItems.HEATING_COIL, SlimefunItems.ELECTRIC_DUST_WASHER_2, SlimefunItems.HEATING_COIL,
                SlimefunItems.BASIC_CIRCUIT_BOARD, SlimefunItems.MEDIUM_CAPACITOR, SlimefunItems.BASIC_CIRCUIT_BOARD
        }, ReactorBalance.HEAVY_WATER_CAPACITY, ReactorBalance.HEAVY_WATER_CONSUMPTION,
                ReactorBalance.HEAVY_WATER_SECONDS, waterBucket, water).register(addon);

        SlimefunItemStack moderator = new SlimefunItemStack(MODERATOR, Material.ECHO_SHARD,
                "&bNeutron Moderator", "&7Crafting component for the Thermal Neutron Reactor");
        new SlimefunItem(groups.components(), moderator, RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                SlimefunItems.HARDENED_GLASS, water, SlimefunItems.HARDENED_GLASS,
                water, SlimefunItems.CARBON_CHUNK, water,
                SlimefunItems.HARDENED_GLASS, water, SlimefunItems.HARDENED_GLASS
        }).register(addon);

        SlimefunItemStack coolant = new SlimefunItemStack(COOLANT, Material.PACKED_ICE,
                "&bThermal Neutron Reactor Coolant Cell",
                "&7Consumed during reactor operation",
                "&7Keep the reactor supplied with coolant");
        SlimefunItem registeredCoolant = new CoolantCell(groups.components(), coolant,
                RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                    null, water, null,
                    null, SlimefunItems.REACTOR_COOLANT_CELL, null,
                    null, water, null
                });
        registeredCoolant.register(addon);
        if (SlimefunItem.getById(COOLANT) != registeredCoolant || registeredCoolant.isDisabled()) {
            addon.getLogger().warning("Thermal coolant is unavailable; Thermal Neutron Reactor was not registered.");
            return;
        }

        SlimefunItemStack thermal = new SlimefunItemStack(THERMAL, Material.PURPLE_TERRACOTTA,
                "&dThermal Neutron Reactor",
                "&7Energy buffer: &e" + ReactorBalance.THERMAL_CAPACITY + " J",
                "&7Nominal generation: &e" + (2L * ReactorBalance.THERMAL_OUTPUT) + " J/s",
                "&7Fuel: Uranium | Byproduct: Neptunium",
                "&7Requires Thermal Neutron Reactor Coolant Cells",
                "&cKeep water around all eight adjacent horizontal blocks",
                "&cMissing water or coolant can cause an explosion",
                "&7Use the native Reactor Access Port for automation",
                "&ePaused on regionized servers pending native reactor validation");
        new ThermalNeutronReactor(groups.modular(), thermal, new ItemStack[] {
                SlimefunItems.BLISTERING_INGOT_3, SlimefunItems.CARBONADO_EDGED_CAPACITOR,
                SlimefunItems.BLISTERING_INGOT_3,
                SlimefunItems.REINFORCED_PLATE, moderator, SlimefunItems.REINFORCED_PLATE,
                moderator, SlimefunItems.REINFORCED_PLATE, moderator
        }, registeredCoolant.getItem()).register(addon);
        if (Slimefun.getSchedulerService().isFolia()) {
            addon.getLogger().warning("Thermal Neutron Reactor fuel processing is paused on regionized servers pending Legacy reactor validation. Stored items are preserved.");
        }
    }
}
