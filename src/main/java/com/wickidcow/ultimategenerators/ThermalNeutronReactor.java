package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.reactors.Reactor;
import java.util.Objects;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.MachineFuel;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Native reactor mechanics, including coolant consumption, access port and explosion checks. */
final class ThermalNeutronReactor extends Reactor {
    private final ItemStack coolant;

    ThermalNeutronReactor(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe, ItemStack coolant) {
        super(group, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        this.coolant = coolant;
    }

    @Override
    protected void registerDefaultFuelTypes() {
        registerFuel(new MachineFuel(ReactorBalance.THERMAL_FUEL_SECONDS,
                SlimefunItems.URANIUM, SlimefunItems.NEPTUNIUM));
    }

    @Override
    public ItemStack getCoolant() {
        // Reactor builds its menu inside super(); the canonical coolant is registered first.
        return coolant != null ? coolant : Objects.requireNonNull(
                SlimefunItem.getById(ReactorSetup.COOLANT), "Thermal coolant must be registered first").getItem();
    }

    @Override
    public ItemStack getFuelIcon() {
        return SlimefunItems.URANIUM;
    }

    @Override
    public ItemStack getProgressBar() {
        return new ItemStack(Material.FLINT_AND_STEEL);
    }

    @Override
    public int getCapacity() {
        return ReactorBalance.THERMAL_CAPACITY;
    }

    @Override
    public int getEnergyProduction() {
        return ReactorBalance.THERMAL_OUTPUT;
    }

    /**
     * Temporary fail-closed boundary for the inherited Legacy reactor lifecycle.
     * Keep the registered ID, menu and stored fuel intact on regionized servers.
     * Remove only after the exact core reactor fix passes native admission tests.
     */
    @Override
    public int getGeneratedOutput(Location location, ASlimefunDataContainer data) {
        return liveOwned(location, data) ? super.getGeneratedOutput(location, data) : 0;
    }

    @Override
    public boolean willExplode(Location location, ASlimefunDataContainer data) {
        return liveOwned(location, data) && super.willExplode(location, data);
    }

    private boolean liveOwned(Location location, ASlimefunDataContainer data) {
        var scheduler = Slimefun.getSchedulerService();
        if (scheduler.isFolia() || data == null || data.isPendingRemove() || !data.isDataLoaded()
                || !getId().equals(data.getSfId()) || !scheduler.isOwnedByCurrentRegion(location)) {
            return false;
        }
        var world = location.getWorld();
        return world != null && world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                && StorageCacheUtils.getBlock(location) == data
                && location.getBlock().getType() == getItem().getType();
    }

    @Override
    protected BlockMenu getAccessPort(BlockMenu menu, Location location) {
        var scheduler = Slimefun.getSchedulerService();
        if (scheduler.isFolia() || !scheduler.isOwnedByCurrentRegion(location)) {
            return null;
        }
        var world = location.getWorld();
        if (world == null || location.getBlockY() + 3 >= world.getMaxHeight()
                || !world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return null;
        }
        Location portLocation = location.clone().add(0, 3, 0);
        var port = StorageCacheUtils.getBlock(portLocation);
        if (port == null || port.isPendingRemove()
                || !SlimefunItems.REACTOR_ACCESS_PORT.getItemId().equals(port.getSfId())
                || !scheduler.isOwnedByCurrentRegion(portLocation)) {
            return null;
        }
        Material physical = portLocation.getBlock().getType();
        Material expected = SlimefunItems.REACTOR_ACCESS_PORT.getType();
        if (physical != expected && !(expected == Material.PLAYER_HEAD && physical == Material.PLAYER_WALL_HEAD)) {
            return null;
        }
        if (!port.isDataLoaded()) {
            // Request metadata only; never invoke updateInventory from a database callback.
            StorageCacheUtils.requestLoad(port);
            return null;
        }
        return port.getBlockMenu();
    }

    @Override
    public void extraTick(Location location) {
        // No additional effects, world scans or asynchronous tasks.
    }
}
