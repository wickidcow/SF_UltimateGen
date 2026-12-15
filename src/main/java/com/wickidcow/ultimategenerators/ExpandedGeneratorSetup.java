package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.generators.BioGenerator;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.generators.CoalGenerator;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.generators.CombustionGenerator;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.generators.LavaGenerator;
import io.github.thebusybiscuit.slimefun4.utils.ChestMenuUtils;
import java.util.List;
import java.util.Objects;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Expanded native generators. Inherit core fuel rules, operation lifecycle, protection,
 * output click handlers, cargo slots and block-break cleanup rather than copying them.
 */
final class ExpandedGeneratorSetup {
    private static final String SOLID = "SFUG_SOLID_STORAGE_EXPANSION";
    private static final String LIQUID = "SFUG_LIQUID_STORAGE_EXPANSION";
    private static final String COAL = "SFUG_ENLARGED_COAL_GENERATOR";
    private static final String BIO = "SFUG_ENLARGED_BIO_REACTOR";
    private static final String LAVA = "SFUG_ENLARGED_LAVA_GENERATOR";
    private static final String COMBUSTION = "SFUG_ENLARGED_COMBUSTION_REACTOR";

    private ExpandedGeneratorSetup() {}

    static List<String> itemIds() {
        return List.of(SOLID, LIQUID, COAL, BIO, LAVA, COMBUSTION);
    }

    static void register(UltimateGenerators addon, GuideGroups groups) {
        SlimefunItemStack solid = expansion(addon, groups.components(), SOLID, Material.CHEST,
                "Solid Storage Expansion", SlimefunItems.ANDROID_INTERFACE_ITEMS);
        SlimefunItemStack liquid = expansion(addon, groups.components(), LIQUID, Material.CAULDRON,
                "Liquid Storage Expansion", SlimefunItems.ANDROID_INTERFACE_FUEL);

        // Keep the native output rates. Larger storage and buffers are the upgrade, not free fuel efficiency.
        register(addon, ExpandedCoal.create(groups.generators(),
                item(COAL, Material.BLACK_TERRACOTTA, "Enlarged Coal Generator", 8, 256),
                upgrade(SlimefunItems.COAL_GENERATOR, solid)), 8, 256);
        register(addon, ExpandedBio.create(groups.generators(),
                item(BIO, Material.GREEN_TERRACOTTA, "Enlarged Bio Reactor", 4, 512),
                upgrade(SlimefunItems.BIO_REACTOR, solid)), 4, 512);
        register(addon, ExpandedLava.create(groups.generators(),
                item(LAVA, Material.ORANGE_TERRACOTTA, "Enlarged Lava Generator", 10, 2048),
                upgrade(SlimefunItems.LAVA_GENERATOR, liquid)), 10, 2048);
        register(addon, ExpandedCombustion.create(groups.generators(),
                item(COMBUSTION, Material.BROWN_TERRACOTTA, "Enlarged Combustion Reactor", 12, 1024),
                upgrade(SlimefunItems.COMBUSTION_REACTOR, liquid)), 12, 1024);
    }

    private static SlimefunItemStack expansion(UltimateGenerators addon, ItemGroup group, String id,
                                               Material material, String title, ItemStack interfaceItem) {
        SlimefunItemStack stack = new SlimefunItemStack(id, material, "&6" + title,
                "&7Crafting component for enlarged generators",
                "&7Not a standalone storage block");
        new SlimefunItem(group, stack, RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                SlimefunItems.ALUMINUM_INGOT, new ItemStack(Material.HOPPER), SlimefunItems.ALUMINUM_INGOT,
                SlimefunItems.STEEL_PLATE, interfaceItem, SlimefunItems.STEEL_PLATE,
                SlimefunItems.ALUMINUM_INGOT, SlimefunItems.HARDENED_GLASS, SlimefunItems.ALUMINUM_INGOT
        }).register(addon);
        return stack;
    }

    private static SlimefunItemStack item(String id, Material material, String title, int output, int capacity) {
        return new SlimefunItemStack(id, material, "&6" + title,
                "&7Nominal generation: &e" + (2L * output) + " J/s",
                "&7Energy buffer: &e" + capacity + " J",
                "&7Expanded fuel and byproduct storage: 6 slots each",
                "&7Uses the standard Slimefun generator fuels");
    }

    private static ItemStack[] upgrade(ItemStack base, ItemStack expansion) {
        return new ItemStack[] {
                SlimefunItems.STEEL_PLATE, expansion, SlimefunItems.STEEL_PLATE,
                SlimefunItems.ALUMINUM_INGOT, base, SlimefunItems.ALUMINUM_INGOT,
                SlimefunItems.STEEL_PLATE, expansion, SlimefunItems.STEEL_PLATE
        };
    }

    private static void register(UltimateGenerators addon, AGenerator generator, int output, int capacity) {
        // The native constructor installs handlers for the overridden output slots.
        // Resize the preset before registration or any world instance can lock it.
        BlockMenuPreset preset = Objects.requireNonNull(BlockMenuPreset.getPreset(generator.getId()),
                "Native generator preset missing");
        preset.setSize(ExpandedSlots.SIZE);
        preset.drawBackground(ChestMenuUtils.getBackground(), new int[] {ExpandedSlots.DIVIDER});
        generator.setCapacity(capacity).setEnergyProduction(output).register(addon);
    }

    private static class ExpandedCoal extends CoalGenerator {
        private ExpandedCoal(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
            super(group, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        }

        private static ExpandedCoal create(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
            if (GeneratorGuard.NATIVE_ADMISSION) return new ExpandedCoal(group, item, recipe);
            return new ExpandedCoal(group, item, recipe) {
                @Override public int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
                    return permitsNativeFuelTick(location, data) ? super.getGeneratedOutput(location, data) : 0;
                }
            };
        }

        protected final boolean permitsNativeFuelTick(Location location, ASlimefunDataContainer data) {
            return GeneratorGuard.allows(this, location, data);
        }

        @Override public int[] getInputSlots() { return ExpandedSlots.inputs(); }
        @Override public int[] getOutputSlots() { return ExpandedSlots.outputs(); }
    }

    private static class ExpandedBio extends BioGenerator {
        private ExpandedBio(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
            super(group, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        }

        private static ExpandedBio create(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
            if (GeneratorGuard.NATIVE_ADMISSION) return new ExpandedBio(group, item, recipe);
            return new ExpandedBio(group, item, recipe) {
                @Override public int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
                    return permitsNativeFuelTick(location, data) ? super.getGeneratedOutput(location, data) : 0;
                }
            };
        }

        protected final boolean permitsNativeFuelTick(Location location, ASlimefunDataContainer data) {
            return GeneratorGuard.allows(this, location, data);
        }

        @Override public int[] getInputSlots() { return ExpandedSlots.inputs(); }
        @Override public int[] getOutputSlots() { return ExpandedSlots.outputs(); }
    }

    private static class ExpandedLava extends LavaGenerator {
        private ExpandedLava(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
            super(group, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        }

        private static ExpandedLava create(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
            if (GeneratorGuard.NATIVE_ADMISSION) return new ExpandedLava(group, item, recipe);
            return new ExpandedLava(group, item, recipe) {
                @Override public int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
                    return permitsNativeFuelTick(location, data) ? super.getGeneratedOutput(location, data) : 0;
                }
            };
        }

        protected final boolean permitsNativeFuelTick(Location location, ASlimefunDataContainer data) {
            return GeneratorGuard.allows(this, location, data);
        }

        @Override public int[] getInputSlots() { return ExpandedSlots.inputs(); }
        @Override public int[] getOutputSlots() { return ExpandedSlots.outputs(); }
    }

    private static class ExpandedCombustion extends CombustionGenerator {
        private ExpandedCombustion(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
            super(group, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        }

        private static ExpandedCombustion create(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe) {
            if (GeneratorGuard.NATIVE_ADMISSION) return new ExpandedCombustion(group, item, recipe);
            return new ExpandedCombustion(group, item, recipe) {
                @Override public int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
                    return permitsNativeFuelTick(location, data) ? super.getGeneratedOutput(location, data) : 0;
                }
            };
        }

        protected final boolean permitsNativeFuelTick(Location location, ASlimefunDataContainer data) {
            return GeneratorGuard.allows(this, location, data);
        }

        @Override public int[] getInputSlots() { return ExpandedSlots.inputs(); }
        @Override public int[] getOutputSlots() { return ExpandedSlots.outputs(); }
    }
}
