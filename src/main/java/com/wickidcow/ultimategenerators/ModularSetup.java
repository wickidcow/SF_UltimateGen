package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun4.implementation.items.blocks.WitherProofBlock;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Bounded, fuel-powered modular generator previews. */
final class ModularSetup {
    private static final String REGULATOR = "SFUG_MODULAR_GENERATOR_REGULATOR";
    private static final String ENDER_LUMP = "SFUG_ENDER_LUMP_4";
    private static final String RUNE = "SFUG_RUNE_COMPLEX_ENDER";
    private static final String BASE = "SFUG_ENDER_CRYSTAL_GENERATOR_BASE";
    private static final String STABILIZER = "SFUG_ENDER_CRYSTAL_GENERATOR_STABILIZER";
    private static final String ENDER = "SFUG_ENDER_CRYSTAL_GENERATOR";
    private static final String ALLOY = "SFUG_RAINBOW_ALLOY";
    private static final String GLASS = "SFUG_REINFORCED_RAINBOW_GLASS";
    private static final String RAINBOW = "SFUG_RAINBOW_REACTOR";
    private static final GeneratorSpec ENDER_SPEC = new GeneratorSpec(256, 14_336, 600);
    private static final GeneratorSpec RAINBOW_SPEC = new GeneratorSpec(768, 32_768, 600);

    private ModularSetup() {}

    static List<String> itemIds() {
        return List.of(ENDER_LUMP, RUNE, BASE, STABILIZER, ENDER, ALLOY, GLASS, RAINBOW,
                REGULATOR, CrystalEnhancerListener.ID);
    }

    static void register(UltimateGenerators addon, GuideGroups groups) {
        SlimefunItemStack lump = component(addon, groups.components(), ENDER_LUMP,
                Material.ECHO_SHARD, "&5Ender Lump IV", "&7Advanced Ender crafting ingredient",
                new ItemStack[] {
                    SlimefunItems.ENDER_LUMP_3, item(Material.ENDER_PEARL), SlimefunItems.ENDER_LUMP_3,
                    item(Material.ENDER_PEARL), item(Material.ENDER_EYE), item(Material.ENDER_PEARL),
                    SlimefunItems.ENDER_LUMP_3, item(Material.ENDER_PEARL), SlimefunItems.ENDER_LUMP_3
                });
        SlimefunItemStack rune = component(addon, groups.components(), RUNE,
                Material.FIREWORK_STAR, "&5Complex Ender Rune", "&7Fuel for the Ender Crystal Generator",
                new ItemStack[] {
                    lump, SlimefunItems.MAGIC_LUMP_3, lump,
                    SlimefunItems.MAGIC_LUMP_3, item(Material.END_CRYSTAL), SlimefunItems.MAGIC_LUMP_3,
                    lump, SlimefunItems.MAGIC_LUMP_3, lump
                });
        SlimefunItemStack regulator = component(addon, groups.components(), REGULATOR,
                Material.COMPARATOR, "&6Modular Generator Regulator", "&7Component for controlled crystal enhancement",
                new ItemStack[] {
                    SlimefunItems.REINFORCED_PLATE, SlimefunItems.ADVANCED_CIRCUIT_BOARD, SlimefunItems.REINFORCED_PLATE,
                    SlimefunItems.COBALT_INGOT, SlimefunItems.ENERGY_REGULATOR, SlimefunItems.COBALT_INGOT,
                    SlimefunItems.REINFORCED_PLATE, SlimefunItems.ADVANCED_CIRCUIT_BOARD, SlimefunItems.REINFORCED_PLATE
                });
        SlimefunItemStack enhancer = new SlimefunItemStack(CrystalEnhancerListener.ID, Material.AMETHYST_SHARD,
                "&dEnder Crystal Enhancer", "&7Right-click a crystal on the obsidian socket",
                "&7One active crystal per complete generator",
                "&7Adds 512 J/s while burning fuel; cannot be used in the End");
        new SlimefunItem(groups.components(), enhancer, RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                SlimefunItems.HARDENED_GLASS, lump, SlimefunItems.HARDENED_GLASS,
                lump, regulator, lump,
                SlimefunItems.HARDENED_GLASS, item(Material.AMETHYST_SHARD), SlimefunItems.HARDENED_GLASS
        }).register(addon);
        CrystalBinding binding = new CrystalBinding(addon);
        addon.getServer().getPluginManager().registerEvents(new CrystalEnhancerListener(), addon);

        SlimefunItemStack base = component(addon, groups.modular(), BASE,
                Material.END_STONE_BRICKS, "&dEnder Crystal Generator Base",
                "&7Place directly underneath the Ender Crystal Generator",
                new ItemStack[] {
                    item(Material.END_STONE_BRICKS), SlimefunItems.REINFORCED_PLATE, item(Material.END_STONE_BRICKS),
                    SlimefunItems.REINFORCED_PLATE, lump, SlimefunItems.REINFORCED_PLATE,
                    item(Material.END_STONE_BRICKS), SlimefunItems.REINFORCED_PLATE, item(Material.END_STONE_BRICKS)
                });
        SlimefunItemStack stabilizer = component(addon, groups.modular(), STABILIZER,
                Material.OBSIDIAN, "&5Ender Crystal Generator Stabilizer",
                "&7Place directly underneath the generator base",
                new ItemStack[] {
                    item(Material.OBSIDIAN), SlimefunItems.CARBONADO, item(Material.OBSIDIAN),
                    SlimefunItems.REINFORCED_PLATE, SlimefunItems.ADVANCED_CIRCUIT_BOARD, SlimefunItems.REINFORCED_PLATE,
                    item(Material.OBSIDIAN), SlimefunItems.CARBONADO, item(Material.OBSIDIAN)
                });
        SlimefunItemStack ender = generator(ENDER, Material.PURPLE_STAINED_GLASS,
                "&dEnder Crystal Generator", ENDER_SPEC, "Complex Ender Rune",
                "&7Structure: generator, base, stabilizer (top to bottom)",
                "&7Optional linked crystal doubles output to 1024 J/s; returns Stone Chunk");
        new CrystalFuelGenerator(groups.modular(), ender, new ItemStack[] {
                lump, SlimefunItems.REINFORCED_PLATE, lump,
                stabilizer, item(Material.END_CRYSTAL), stabilizer,
                SlimefunItems.ADVANCED_CIRCUIT_BOARD, base, SlimefunItems.ADVANCED_CIRCUIT_BOARD
        }, ENDER_SPEC, rune, SlimefunItems.STONE_CHUNK, binding).register(addon);

        SlimefunItemStack alloy = component(addon, groups.components(), ALLOY, Material.COPPER_INGOT,
                "&dRainbow Alloy", "&7Fuel and crafting ingredient for the Rainbow Reactor",
                new ItemStack[] {
                    SlimefunItems.REDSTONE_ALLOY, SlimefunItems.COBALT_INGOT, SlimefunItems.CORINTHIAN_BRONZE_INGOT,
                    item(Material.RED_DYE), SlimefunItems.MAGIC_LUMP_3, item(Material.BLUE_DYE),
                    SlimefunItems.CORINTHIAN_BRONZE_INGOT, SlimefunItems.COBALT_INGOT, SlimefunItems.REDSTONE_ALLOY
                });
        SlimefunItemStack glass = new SlimefunItemStack(GLASS, Material.LIGHT_BLUE_STAINED_GLASS,
                "&bReinforced Rainbow Glass",
                "&7Protected by Slimefun's native wither and explosion handling",
                "&7Structural module for the Rainbow Reactor");
        ItemStack glassOutput = glass.clone();
        glassOutput.setAmount(8);
        new WitherProofBlock(groups.modular(), glass, RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                SlimefunItems.HARDENED_GLASS, alloy, SlimefunItems.HARDENED_GLASS,
                alloy, item(Material.LIGHT_BLUE_STAINED_GLASS), alloy,
                SlimefunItems.HARDENED_GLASS, alloy, SlimefunItems.HARDENED_GLASS
        }, glassOutput).register(addon);
        SlimefunItemStack rainbow = generator(RAINBOW, Material.MAGENTA_STAINED_GLASS,
                "&dRainbow Reactor", RAINBOW_SPEC, "Rainbow Alloy",
                "&7Structure: 5x5x5 cube, core and two top shaft cells excluded",
                "&7Requires 122 registered glass blocks within one chunk",
                "&7Thunder: up to 2304 J/s; redstone pauses operation",
                "&7Returns Magnesium Dust; no coolant required");
        new RainbowFuelGenerator(groups.modular(), rainbow, new ItemStack[] {
                alloy, glass, alloy,
                SlimefunItems.SOLAR_GENERATOR_4, SlimefunItems.ANDROID_MEMORY_CORE, SlimefunItems.SOLAR_GENERATOR_4,
                alloy, SlimefunItems.REINFORCED_PLATE, alloy
        }, RAINBOW_SPEC, alloy, SlimefunItems.MAGNESIUM_DUST).register(addon);
    }

    private static SlimefunItemStack component(UltimateGenerators addon, ItemGroup group, String id,
                                               Material material, String title, String description,
                                               ItemStack[] recipe) {
        SlimefunItemStack stack = new SlimefunItemStack(id, material, title, description);
        new SlimefunItem(group, stack, RecipeType.ENHANCED_CRAFTING_TABLE, recipe).register(addon);
        return stack;
    }

    private static SlimefunItemStack generator(String id, Material material, String title,
                                               GeneratorSpec spec, String fuel, String structure,
                                               String... notes) {
        java.util.List<String> lore = new java.util.ArrayList<>(java.util.List.of(
                "&7Energy buffer: &e" + spec.capacity() + " J",
                "&7Nominal generation: &e" + spec.nominalEnergyPerSecond() + " J/s",
                "&7Fuel: " + fuel + " (" + spec.fuelSeconds() + " seconds nominal)", structure));
        lore.addAll(java.util.List.of(notes));
        return new SlimefunItemStack(id, material, title, lore.toArray(String[]::new));
    }

    private static ItemStack item(Material material) {
        return new ItemStack(material);
    }
}
