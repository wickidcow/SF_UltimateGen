package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.SlimefunAddon;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

public final class UltimateGenerators extends JavaPlugin implements SlimefunAddon {

    private static final String BIOFUEL = "SFUG_BIOFUEL_PELLET";
    private static final String BIO_GENERATOR = "SFUG_BIOFUEL_GENERATOR";
    private static final String DRAGON_GENERATOR = "SFUG_DRAGON_BREATH_GENERATOR";
    private static final GeneratorSpec BIO_SPEC = new GeneratorSpec(12, 512, 40);
    private static final GeneratorSpec DRAGON_SPEC = new GeneratorSpec(18, 512, 20);

    @Override
    public void onEnable() {
        // Fail before registering any group or menu if another addon owns one of our IDs.
        for (String id : new String[] {BIOFUEL, BIO_GENERATOR, DRAGON_GENERATOR}) {
            if (SlimefunItem.getById(id) != null) {
                getLogger().severe("Conflicting Slimefun item ID: " + id + ". Addon disabled.");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
        }

        ItemStack icon = new ItemStack(Material.BLAST_FURNACE);
        ItemMeta meta = icon.getItemMeta();
        meta.displayName(Component.text("Ultimate Generators", NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        icon.setItemMeta(meta);
        ItemGroup group = new ItemGroup(new NamespacedKey(this, "generators"), icon);
        group.register(this);

        SlimefunItemStack pellet = new SlimefunItemStack(BIOFUEL, Material.PAPER,
                "&aBiofuel Pellet", "&7Compressed plant-based generator fuel");
        new SlimefunItem(group, pellet, RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                item(Material.DRIED_KELP_BLOCK), item(Material.SUGAR), item(Material.DRIED_KELP_BLOCK),
                item(Material.SUGAR), item(Material.CHARCOAL), item(Material.SUGAR),
                item(Material.DRIED_KELP_BLOCK), item(Material.SUGAR), item(Material.DRIED_KELP_BLOCK)
        }).register(this);

        new FuelGenerator(group,
                generatorItem(BIO_GENERATOR, Material.LIME_TERRACOTTA, "&aBiofuel Generator", BIO_SPEC),
                new ItemStack[] {
                        SlimefunItems.STEEL_PLATE, SlimefunItems.ELECTRIC_MOTOR, SlimefunItems.STEEL_PLATE,
                        SlimefunItems.BATTERY, item(Material.BLAST_FURNACE), SlimefunItems.BATTERY,
                        SlimefunItems.REINFORCED_PLATE, SlimefunItems.ADVANCED_CIRCUIT_BOARD,
                        SlimefunItems.REINFORCED_PLATE
                }, BIO_SPEC, pellet, null).register(this);

        new FuelGenerator(group,
                generatorItem(DRAGON_GENERATOR, Material.MAGENTA_TERRACOTTA,
                        "&dDragon Breath Generator", DRAGON_SPEC),
                new ItemStack[] {
                        SlimefunItems.REINFORCED_PLATE, item(Material.DRAGON_BREATH), SlimefunItems.REINFORCED_PLATE,
                        SlimefunItems.ELECTRIC_MOTOR, item(Material.END_CRYSTAL), SlimefunItems.ELECTRIC_MOTOR,
                        SlimefunItems.REINFORCED_PLATE, SlimefunItems.ADVANCED_CIRCUIT_BOARD,
                        SlimefunItems.REINFORCED_PLATE
                }, DRAGON_SPEC, item(Material.DRAGON_BREATH), item(Material.GLASS_BOTTLE)).register(this);

        getLogger().info("⚙ UltimateGenerators | Maintained by wickidcow");
        getLogger().info("◆ Report issues: " + getBugTrackerURL());
    }

    private static ItemStack item(Material material) {
        return new ItemStack(material);
    }

    private static SlimefunItemStack generatorItem(String id, Material material, String name, GeneratorSpec spec) {
        return new SlimefunItemStack(id, material, name,
                "&7Energy buffer: &e" + spec.capacity() + " J",
                "&7Nominal generation: &e" + spec.nominalEnergyPerSecond() + " J/s");
    }

    @Override
    public JavaPlugin getJavaPlugin() {
        return this;
    }

    @Override
    public String getBugTrackerURL() {
        return "https://github.com/wickidcow/SF_UltimateGen/issues";
    }
}
