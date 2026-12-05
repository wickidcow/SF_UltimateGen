package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.Capacitor;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.generators.SolarGenerator;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Registration-only setup. The core owns energy storage and solar generation. */
final class StorageSetup {
    private static final String UNIT = "SFUG_ELECTRICITY_STORAGE_UNIT";
    private static final String ADVANCED_BATTERY = "SFUG_ADVANCED_BATTERY";
    private static final String ALPHA_BATTERY = "SFUG_ALPHA_BATTERY";
    private static final String BETA_BATTERY = "SFUG_BETA_BATTERY";
    private static final String GAMMA_BATTERY = "SFUG_GAMMA_BATTERY";
    private static final String TRANSMITTER = "SFUG_GLASS_ELECTRICITY_TRANSMITTER";
    private static final String SOLAR = "SFUG_QUANTUM_SOLAR_GENERATOR";
    private static final int DAY_OUTPUT = 512;
    private static final int NIGHT_OUTPUT = 256;

    private StorageSetup() {}

    static List<String> itemIds() {
        List<String> ids = new ArrayList<>(List.of(
                UNIT, ADVANCED_BATTERY, ALPHA_BATTERY, BETA_BATTERY, GAMMA_BATTERY, SOLAR, TRANSMITTER));
        for (StorageTier tier : StorageTier.values()) {
            ids.add(tier.itemId());
        }
        return List.copyOf(ids);
    }

    static void register(UltimateGenerators addon, GuideGroups groups) {
        SlimefunItemStack advanced = component(addon, groups.components(), ADVANCED_BATTERY, Material.IRON_INGOT,
                "Advanced Battery", SlimefunItems.BATTERY, SlimefunItems.STEEL_PLATE);
        SlimefunItemStack alpha = component(addon, groups.components(), ALPHA_BATTERY, Material.GOLD_INGOT,
                "Alpha Battery", advanced, SlimefunItems.GOLD_24K);
        SlimefunItemStack beta = component(addon, groups.components(), BETA_BATTERY, Material.DIAMOND,
                "Beta Battery", alpha, SlimefunItems.SYNTHETIC_DIAMOND);
        SlimefunItemStack gamma = component(addon, groups.components(), GAMMA_BATTERY, Material.AMETHYST_SHARD,
                "Gamma Battery", beta, SlimefunItems.CARBONADO);

        SlimefunItemStack unit = new SlimefunItemStack(UNIT, Material.QUARTZ,
                "&bElectricity Storage Unit", "&7Crafting component for energy storage");
        new SlimefunItem(groups.components(), unit, RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                SlimefunItems.REINFORCED_PLATE, advanced, SlimefunItems.REINFORCED_PLATE,
                SlimefunItems.REDSTONE_ALLOY, SlimefunItems.ADVANCED_CIRCUIT_BOARD, SlimefunItems.REDSTONE_ALLOY,
                SlimefunItems.REINFORCED_PLATE, advanced, SlimefunItems.REINFORCED_PLATE
        }).register(addon);

        SlimefunItemStack transmitter = new SlimefunItemStack(TRANSMITTER, Material.CYAN_STAINED_GLASS,
                "&bGlass Electricity Transmitter", "&7Extends a Slimefun energy network",
                "&7Energy capacity: &e16 J", "&7No independent generation");
        Capacitor glass = new Capacitor(groups.storage(), 16, transmitter,
                RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                    null, SlimefunItems.ALUMINUM_INGOT, null,
                    SlimefunItems.ALUMINUM_INGOT, unit, SlimefunItems.ALUMINUM_INGOT,
                    null, SlimefunItems.ALUMINUM_INGOT, null
                });
        ItemStack transmitterOutput = transmitter.clone();
        transmitterOutput.setAmount(4);
        glass.setRecipeOutput(transmitterOutput);
        glass.register(addon);

        SlimefunItemStack[] batteries = {advanced, advanced, alpha, beta, gamma, gamma, gamma, gamma};
        Material[] shells = {Material.IRON_BLOCK, Material.COPPER_BLOCK, Material.GOLD_BLOCK,
                Material.DIAMOND_BLOCK, Material.AMETHYST_BLOCK, Material.EMERALD_BLOCK,
                Material.NETHERITE_BLOCK, Material.CRYING_OBSIDIAN};
        ItemStack previous = SlimefunItems.ENERGIZED_CAPACITOR;
        SlimefunItemStack alphaStorage = null;
        for (StorageTier tier : StorageTier.values()) {
            int index = tier.ordinal();
            SlimefunItemStack storage = new SlimefunItemStack(tier.itemId(), shells[index],
                    "&b" + tier.title() + " Electricity Storage",
                    "&7Energy capacity: &e" + tier.capacity() + " J",
                    "&7Connect to a Slimefun energy network");
            ItemStack[] recipe = {
                    SlimefunItems.REINFORCED_PLATE, batteries[index], SlimefunItems.REINFORCED_PLATE,
                    unit, previous, unit,
                    SlimefunItems.REINFORCED_PLATE, batteries[index], SlimefunItems.REINFORCED_PLATE
            };
            new StorageCapacitor(groups.storage(), tier, storage, recipe).register(addon);
            if (tier == StorageTier.ALPHA) {
                alphaStorage = storage;
            }
            previous = storage;
        }

        SlimefunItemStack solar = new SlimefunItemStack(SOLAR, Material.DAYLIGHT_DETECTOR,
                "&eQuantum Solar Generator",
                "&7Nominal daylight generation: &e" + (DAY_OUTPUT * 2L) + " J/s",
                "&7Nominal night generation: &e" + (NIGHT_OUTPUT * 2L) + " J/s",
                "&7Requires clear sky access in the Overworld",
                "&7Other dimensions: disabled by default",
                "&7No fuel required");
        new SolarGenerator(groups.generators(), DAY_OUTPUT, NIGHT_OUTPUT, solar,
                RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                    SlimefunItems.SOLAR_GENERATOR_4, gamma, SlimefunItems.SOLAR_GENERATOR_4,
                    SlimefunItems.ADVANCED_CIRCUIT_BOARD, alphaStorage, SlimefunItems.ADVANCED_CIRCUIT_BOARD,
                    SlimefunItems.SOLAR_GENERATOR_4, gamma, SlimefunItems.SOLAR_GENERATOR_4
                }).register(addon);
    }

    private static SlimefunItemStack component(UltimateGenerators addon, ItemGroup group, String id,
                                              Material material, String title, ItemStack previous,
                                              ItemStack conductor) {
        SlimefunItemStack stack = new SlimefunItemStack(id, material, "&6" + title,
                "&7Crafting component for advanced energy equipment",
                "&7Not a rechargeable handheld battery");
        new SlimefunItem(group, stack, RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                conductor, SlimefunItems.REDSTONE_ALLOY, conductor,
                previous, SlimefunItems.ADVANCED_CIRCUIT_BOARD, previous,
                conductor, SlimefunItems.REDSTONE_ALLOY, conductor
        }).register(addon);
        return stack;
    }
}
