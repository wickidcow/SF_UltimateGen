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
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.reactors.ReactorMode;
import java.util.Objects;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.MachineFuel;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Native reactor mechanics, including coolant consumption, access port and explosion checks. */
final class ThermalNeutronReactor extends Reactor {
    private static final String MODE_KEY = "reactor-mode";
    private static final int MODE_SLOT = 4;
    private static final int PORT_SLOT = 49;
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
        if (!liveOwned(location, data)) {
            return 0;
        }
        // Native Reactor burns its next fuel before checking buffer room.
        // Do not consume an idle Generator-mode ingredient that cannot
        // progress even one paid tick. Production mode deliberately works
        // with a full buffer, and existing operations/byproducts stay native.
        if (getMachineProcessor().getOperation(location) == null
                && getReactorMode(location) == ReactorMode.GENERATOR) {
            // The reactor has a fixed capacity. Use the published v4.1.83 API,
            // which does not yet expose the location-aware capacity overload.
            long capacity = getCapacityLong();
            long charge;
            try {
                charge = getChargeLong(location, data);
            } catch (NumberFormatException invalidCharge) {
                return 0;
            }
            if (charge < 0L || charge > capacity || capacity - charge < getEnergyProduction()) {
                return 0;
            }
        }
        return super.getGeneratedOutput(location, data);
    }

    @Override
    public boolean willExplode(Location location, ASlimefunDataContainer data) {
        return liveOwned(location, data) && super.willExplode(location, data);
    }

    private boolean liveOwned(Location location, ASlimefunDataContainer data) {
        return !Slimefun.getSchedulerService().isFolia() && liveReactor(location, data);
    }

    private boolean liveReactor(Location location, ASlimefunDataContainer data) {
        var scheduler = Slimefun.getSchedulerService();
        if (location == null || data == null || data.isPendingRemove() || !data.isDataLoaded()
                || !getId().equals(data.getSfId()) || !scheduler.isOwnedByCurrentRegion(location)) {
            return false;
        }
        var world = location.getWorld();
        return world != null && location.getBlockY() >= world.getMinHeight()
                && location.getBlockY() < world.getMaxHeight()
                && world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                && StorageCacheUtils.getBlock(location) == data
                && location.getBlock().getType() == getItem().getType();
    }

    @Override
    protected void updateInventory(BlockMenu menu, Block block) {
        // Retain native item rendering and mode descriptions. Replace its two
        // navigation callbacks, which otherwise capture an old Block/port menu.
        super.updateInventory(menu, block);
        Location location = block.getLocation();
        menu.addMenuClickHandler(MODE_SLOT, (player, slot, item, action) -> {
            if (!canUseLiveMenu(player, location, menu)) {
                return false;
            }
            var live = StorageCacheUtils.getBlock(location);
            if (!liveReactor(location, live) || live.getBlockMenu() != menu || menu.locked()) {
                return false;
            }
            ReactorMode next = getReactorMode(location) == ReactorMode.GENERATOR
                    ? ReactorMode.PRODUCTION : ReactorMode.GENERATOR;
            live.setData(MODE_KEY, next.toString());
            updateInventory(menu, location.getBlock());
            return false;
        });
        menu.addMenuClickHandler(PORT_SLOT, (player, slot, item, action) -> {
            if (!canUseLiveMenu(player, location, menu)) {
                return false;
            }
            // Resolve on each click. Even a previously disconnected button can
            // discover a newly placed port; an old menu is never opened.
            BlockMenu port = getAccessPort(menu, location);
            if (port != null && canOpenPort(player, port)
                    && getAccessPort(menu, location) == port && canUseLiveMenu(player, location, menu)) {
                port.open(player);
            }
            // A port-open callback may close or replace the source inventory.
            // Do not refresh an old reactor menu after a reentrant callback.
            var live = StorageCacheUtils.getBlock(location);
            if (liveReactor(location, live) && live.getBlockMenu() == menu && !menu.locked()) {
                updateInventory(menu, location.getBlock());
            }
            return false;
        });
    }

    private boolean canUseLiveMenu(Player player, Location location, BlockMenu menu) {
        var scheduler = Slimefun.getSchedulerService();
        if (player == null || !scheduler.isOwnedByCurrentRegion(player)
                || !player.isOnline() || !player.isValid() || !scheduler.isOwnedByCurrentRegion(location)
                || menu.locked()) {
            return false;
        }
        var live = StorageCacheUtils.getBlock(location);
        if (!liveReactor(location, live) || live.getBlockMenu() != menu) {
            return false;
        }
        try {
            return canUse(player, false) && menu.canOpen(location.getBlock(), player);
        } catch (RuntimeException | LinkageError failure) {
            return false;
        }
    }

    private boolean canOpenPort(Player player, BlockMenu port) {
        SlimefunItem item = SlimefunItem.getById(SlimefunItems.REACTOR_ACCESS_PORT.getItemId());
        if (item == null || item.isDisabled() || port.locked()) {
            return false;
        }
        try {
            return item.canUse(player, false) && port.canOpen(port.getBlock(), player);
        } catch (RuntimeException | LinkageError failure) {
            return false;
        }
    }

    @Override
    protected BlockMenu getAccessPort(BlockMenu menu, Location location) {
        var scheduler = Slimefun.getSchedulerService();
        if (location == null || scheduler.isFolia() || !scheduler.isOwnedByCurrentRegion(location)) {
            return null;
        }
        var world = location.getWorld();
        if (world == null || location.getBlockY() < world.getMinHeight()
                || (long) location.getBlockY() + 3 >= world.getMaxHeight()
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
        BlockMenu liveMenu = port.getBlockMenu();
        return liveMenu == null || liveMenu.locked() ? null : liveMenu;
    }

    @Override
    public void extraTick(Location location) {
        // No additional effects, world scans or asynchronous tasks.
    }
}
