package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.SlimefunAddon;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class UltimateGenerators extends JavaPlugin implements SlimefunAddon {

    private static final String BIOMASS = "SFUG_BIOMASS_BRIQUETTE";
    private static final String BIOMASS_EXTRACTOR = "SFUG_BIOMASS_EXTRACTOR";
    private static final String BIO_REFINERY = "SFUG_BIOFUEL_REFINERY";
    private static final String DIESEL = "SFUG_DIESEL_FUEL_CELL";
    private static final String DIESEL_REFINERY = "SFUG_DIESEL_REFINERY";
    private static final String DIESEL_GENERATOR = "SFUG_DIESEL_GENERATOR";
    private static final String BIOFUEL = "SFUG_BIOFUEL_PELLET";
    private static final String BIO_GENERATOR = "SFUG_BIOFUEL_GENERATOR";
    private static final String NETHER_STAR_GENERATOR = "SFUG_NETHER_STAR_GENERATOR";
    private static final GeneratorSpec NETHER_STAR_SPEC = new GeneratorSpec(64, 1024, 120);
    private static final String DRAGON_GENERATOR = "SFUG_DRAGON_BREATH_GENERATOR";
    private static final GeneratorSpec BIO_SPEC = new GeneratorSpec(12, 512, 40);
    private static final GeneratorSpec DIESEL_SPEC = new GeneratorSpec(24, 1024, 45);
    private static final GeneratorSpec DRAGON_SPEC = new GeneratorSpec(18, 512, 20);

    @Override
    public void onEnable() {
        // Reject known historical installations before writing defaults or registering
        // any items. This is a detection guard, not proof that an old world is absent.
        try {
            var historical = HistoricalInstallGuard.inspect(getDataFolder().toPath());
            var rewrite = getServer().getPluginManager().getPlugin("UltimateGenerators2");
            if (!historical.isEmpty() || rewrite != null) {
                for (String problem : historical) getLogger().severe(problem);
                if (rewrite != null) getLogger().severe("Historical UltimateGenerators2 plugin is installed.");
                getLogger().severe("Historical installation detected. UltimateGenerators 3.0.X is not a drop-in migration. "
                        + "Keep a full backup; no existing data was changed. See the historical compatibility documentation.");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
        } catch (java.io.IOException | SecurityException error) {
            getLogger().log(java.util.logging.Level.SEVERE,
                    "Could not safely identify existing UltimateGenerators configuration; refusing registration.", error);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Check the entire addon catalogue before registering any group or machine menu.
        java.util.List<String> ids = new java.util.ArrayList<>(java.util.List.of(
                BIOFUEL, BIO_GENERATOR, DRAGON_GENERATOR, NETHER_STAR_GENERATOR,
                BIOMASS, BIOMASS_EXTRACTOR, BIO_REFINERY, DIESEL, DIESEL_REFINERY, DIESEL_GENERATOR));
        ids.addAll(StorageSetup.itemIds());
        ids.addAll(ReactorSetup.itemIds());
        ids.addAll(ModularSetup.itemIds());
        ids.addAll(ExpandedGeneratorSetup.itemIds());
        ids.add(EndlessGenerator.ITEM_ID);
        if (new java.util.HashSet<>(ids).size() != ids.size()) {
            getLogger().severe("Duplicate item ID in UltimateGenerators catalogue. Addon disabled.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        for (String id : ids) {
            if (SlimefunItem.getById(id) != null) {
                getLogger().severe("Conflicting Slimefun item ID: " + id + ". Addon disabled.");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
        }

        saveDefaultConfig();
        GuideGroups groups = GuideGroups.create(this);

        SlimefunItemStack pellet = new SlimefunItemStack(BIOFUEL, Material.PAPER,
                "&aBiofuel Pellet", "&7Compressed plant-based generator fuel");
        new SlimefunItem(groups.components(), pellet, RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[] {
                item(Material.DRIED_KELP_BLOCK), item(Material.SUGAR), item(Material.DRIED_KELP_BLOCK),
                item(Material.SUGAR), item(Material.CHARCOAL), item(Material.SUGAR),
                item(Material.DRIED_KELP_BLOCK), item(Material.SUGAR), item(Material.DRIED_KELP_BLOCK)
        }).register(this);

        FuelGenerator.standard(groups.generators(),
                generatorItem(BIO_GENERATOR, Material.LIME_TERRACOTTA, "&aBiofuel Generator", BIO_SPEC,
                        "Biofuel Pellet", "None"),
                new ItemStack[] {
                        SlimefunItems.STEEL_PLATE, SlimefunItems.ELECTRIC_MOTOR, SlimefunItems.STEEL_PLATE,
                        SlimefunItems.BATTERY, item(Material.BLAST_FURNACE), SlimefunItems.BATTERY,
                        SlimefunItems.REINFORCED_PLATE, SlimefunItems.ADVANCED_CIRCUIT_BOARD,
                        SlimefunItems.REINFORCED_PLATE
                }, BIO_SPEC, pellet, null).register(this);

        FuelGenerator.standard(groups.generators(),
                generatorItem(DRAGON_GENERATOR, Material.MAGENTA_TERRACOTTA,
                        "&dDragon Breath Generator", DRAGON_SPEC, "Dragon Breath", "Glass Bottle"),
                new ItemStack[] {
                        SlimefunItems.REINFORCED_PLATE, item(Material.DRAGON_BREATH), SlimefunItems.REINFORCED_PLATE,
                        SlimefunItems.ELECTRIC_MOTOR, item(Material.END_CRYSTAL), SlimefunItems.ELECTRIC_MOTOR,
                        SlimefunItems.REINFORCED_PLATE, SlimefunItems.ADVANCED_CIRCUIT_BOARD,
                        SlimefunItems.REINFORCED_PLATE
                }, DRAGON_SPEC, item(Material.DRAGON_BREATH), item(Material.GLASS_BOTTLE)).register(this);

        FuelGenerator.standard(groups.generators(),
                generatorItem(NETHER_STAR_GENERATOR, Material.BLACK_TERRACOTTA,
                        "&dNether Star Generator", NETHER_STAR_SPEC, "Nether Star", "None"),
                new ItemStack[] {
                        SlimefunItems.REINFORCED_PLATE, SlimefunItems.CARBONADO, SlimefunItems.REINFORCED_PLATE,
                        SlimefunItems.HARDENED_GLASS, item(Material.NETHER_STAR), SlimefunItems.HARDENED_GLASS,
                        SlimefunItems.ADVANCED_CIRCUIT_BOARD, SlimefunItems.BIG_CAPACITOR,
                        SlimefunItems.ADVANCED_CIRCUIT_BOARD
                }, NETHER_STAR_SPEC, item(Material.NETHER_STAR), null).register(this);

        registerRefiningChain(groups, pellet);
        StorageSetup.register(this, groups);
        ReactorSetup.register(this, groups);
        ModularSetup.register(this, groups);
        ExpandedGeneratorSetup.register(this, groups);
        EndlessGenerator.register(this, groups.generators(), getConfig().getBoolean("creative-endless-generator"));
        reportRegistration(ids);
        CatalogueDoctor.register(this, ids);

        getLogger().info("⚙ UltimateGenerators | Maintained by wickidcow");
        getLogger().info("◆ Report issues: " + getBugTrackerURL());
    }

    private void reportRegistration(java.util.List<String> ids) {
        int registered = 0;
        int enabled = 0;
        for (String id : ids) {
            SlimefunItem item = SlimefunItem.getById(id);
            if (item != null && item.getAddon() == this) {
                registered++;
                if (!item.isDisabled()) {
                    enabled++;
                }
            } else {
                getLogger().warning("Missing or foreign item registration: " + id);
            }
        }
        getLogger().info("Catalogue registration: " + registered + "/" + ids.size()
                + " registered; " + enabled + "/" + ids.size() + " enabled");
    }

    private void registerRefiningChain(GuideGroups groups, SlimefunItemStack pellet) {
        SlimefunItemStack biomass = new SlimefunItemStack(BIOMASS, Material.CLAY_BALL,
                "&aBiomass Briquette", "&7Processed plant material");
        SlimefunItemStack extractor = machineItem(BIOMASS_EXTRACTOR, Material.GREEN_TERRACOTTA,
                "&aBiomass Extractor", 128, 4, "4 Dried Kelp Blocks", "Biomass Briquette");
        SlimefunItemStack bioRefinery = machineItem(BIO_REFINERY, Material.FURNACE,
                "&6Biofuel Refinery", 256, 8, "Biomass Briquette", "Biofuel Pellet");
        SlimefunItemStack dieselRefinery = machineItem(DIESEL_REFINERY, Material.BLAST_FURNACE,
                "&6Diesel Refinery", 256, 8, "Slimefun Oil Bucket", "Diesel Fuel Cell");
        SlimefunItemStack diesel = new SlimefunItemStack(DIESEL, Material.IRON_NUGGET,
                "&eDiesel Fuel Cell", "&7Refined petroleum fuel", "&7Returns an empty bucket after burning");

        ItemStack plantMaterial = new ItemStack(Material.DRIED_KELP_BLOCK, 4);
        RecipeType biomassRecipe = new RecipeType(new NamespacedKey(this, "biomass_extraction"), extractor);
        RecipeType dieselRecipe = new RecipeType(new NamespacedKey(this, "diesel_refining"), dieselRefinery);
        // These recipe types describe real machine recipes; they are not hand crafting callbacks.
        new SlimefunItem(groups.components(), biomass, biomassRecipe, centered(plantMaterial)).register(this);
        new SlimefunItem(groups.components(), diesel, dieselRecipe, centered(SlimefunItems.OIL_BUCKET)).register(this);

        new FuelRefinery(groups.machines(), extractor, machineRecipe(Material.COMPOSTER),
                128, 4, 10, plantMaterial, biomass).register(this);
        new FuelRefinery(groups.machines(), bioRefinery, machineRecipe(Material.FURNACE),
                256, 8, 10, biomass, pellet).register(this);
        new FuelRefinery(groups.machines(), dieselRefinery, machineRecipe(Material.BLAST_FURNACE),
                256, 8, 15, SlimefunItems.OIL_BUCKET, diesel).register(this);

        FuelGenerator.standard(groups.generators(),
                generatorItem(DIESEL_GENERATOR, Material.GRAY_TERRACOTTA, "&eDiesel Generator", DIESEL_SPEC,
                        "Diesel Fuel Cell", "Empty Bucket"),
                new ItemStack[] {
                        SlimefunItems.REINFORCED_PLATE, SlimefunItems.ELECTRIC_MOTOR, SlimefunItems.REINFORCED_PLATE,
                        SlimefunItems.BATTERY, item(Material.BLAST_FURNACE), SlimefunItems.BATTERY,
                        SlimefunItems.REINFORCED_PLATE, SlimefunItems.ADVANCED_CIRCUIT_BOARD,
                        SlimefunItems.REINFORCED_PLATE
                }, DIESEL_SPEC, diesel, item(Material.BUCKET)).register(this);
    }

    private static ItemStack[] centered(ItemStack input) {
        ItemStack[] recipe = new ItemStack[9];
        recipe[4] = input.clone();
        return recipe;
    }

    private static ItemStack[] machineRecipe(Material center) {
        return new ItemStack[] {
                SlimefunItems.STEEL_PLATE, SlimefunItems.ELECTRIC_MOTOR, SlimefunItems.STEEL_PLATE,
                SlimefunItems.HEATING_COIL, item(center), SlimefunItems.HEATING_COIL,
                SlimefunItems.STEEL_PLATE, SlimefunItems.ADVANCED_CIRCUIT_BOARD, SlimefunItems.STEEL_PLATE
        };
    }

    private static SlimefunItemStack machineItem(String id, Material material, String name, int capacity,
                                                int rate, String input, String output) {
        return new SlimefunItemStack(id, material, name,
                "&7Energy buffer: &e" + capacity + " J",
                "&7Nominal consumption: &e" + (2L * rate) + " J/s",
                "&7Input: &f" + input,
                "&7Output: &f" + output);
    }

    private static ItemStack item(Material material) {
        return new ItemStack(material);
    }

    private static SlimefunItemStack generatorItem(String id, Material material, String name,
                                                  GeneratorSpec spec, String fuel, String byproduct) {
        return new SlimefunItemStack(id, material, name,
                "&7Energy buffer: &e" + spec.capacity() + " J",
                "&7Nominal generation: &e" + spec.nominalEnergyPerSecond() + " J/s",
                "&7Fuel: &f" + fuel,
                "&7Nominal burn time: &f" + spec.fuelSeconds() + " seconds",
                "&7Fuel byproduct: &f" + byproduct);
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
