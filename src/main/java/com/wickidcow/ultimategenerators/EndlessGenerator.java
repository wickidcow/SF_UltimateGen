package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetProvider;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Admin-distributed creative generator, deliberately uncraftable and disabled by default. */
final class EndlessGenerator extends SlimefunItem implements EnergyNetProvider {
    static final String ITEM_ID = "SFUG_ENDLESS_GENERATOR";
    private final boolean productionEnabled;

    private EndlessGenerator(ItemGroup group, SlimefunItemStack item, boolean productionEnabled) {
        super(group, item, RecipeType.NULL, new ItemStack[9]);
        this.productionEnabled = productionEnabled;
        setHidden(true);
    }

    static void register(UltimateGenerators addon, ItemGroup group, boolean productionEnabled) {
        SlimefunItemStack item = new SlimefunItemStack(ITEM_ID, Material.OBSIDIAN,
                "&6Endless Generator", "&cCreative generator - no survival recipe",
                "&7Output: 512 J/s per redstone signal level",
                "&7Maximum nominal output: 7680 J/s",
                "&7Energy buffer: 3840 J",
                "&7Requires a server-owner configuration opt-in");
        new EndlessGenerator(group, item, productionEnabled).register(addon);
        addon.getLogger().info("Creative Endless Generator production: "
                + (productionEnabled ? "enabled" : "disabled"));
    }

    @Override
    public int getCapacity() {
        return RedstoneOutput.MAX_POWER * RedstoneOutput.ENERGY_PER_POWER;
    }

    @Override
    public int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
        if (!productionEnabled || data == null || !data.isDataLoaded() || data.isPendingRemove()
                || !Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)) {
            return 0;
        }
        var world = location.getWorld();
        if (world == null || !world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                || !ITEM_ID.equals(data.getSfId()) || StorageCacheUtils.getBlock(location) != data) {
            return 0;
        }
        var block = location.getBlock();
        // Use an inert shell: no own redstone source or self-powered feedback.
        if (block.getType() != Material.OBSIDIAN) {
            return 0;
        }
        return RedstoneOutput.energy(true, block.getBlockPower());
    }
}
