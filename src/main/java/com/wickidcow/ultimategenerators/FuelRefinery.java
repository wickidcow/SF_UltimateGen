package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.core.attributes.RecipeDisplayItem;
import io.github.thebusybiscuit.slimefun4.api.items.virtual.VirtualItemHandler.InventoryContext;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.operations.CraftingOperation;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.MachineRecipe;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AContainer;
import me.mrCookieSlime.Slimefun.Objects.handlers.BlockTicker;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

/**
 * Single-stage fuel processing backed by the core's machine operation, cargo,
 * inventory and energy implementation. No independent ticker or world scans.
 */
final class FuelRefinery extends AContainer implements RecipeDisplayItem {

    private final String identifier;
    private final int seconds;
    private final ItemStack input;
    private final ItemStack output;

    FuelRefinery(ItemGroup group, SlimefunItemStack item, ItemStack[] recipe,
                 int capacity, int consumption, int seconds, ItemStack input, ItemStack output) {
        super(group, item, RecipeType.ENHANCED_CRAFTING_TABLE, recipe);
        this.identifier = item.getItemId();
        this.seconds = seconds;
        this.input = input.clone();
        this.output = output.clone();
        setCapacity(capacity);
        setEnergyConsumption(consumption);
        setProcessingSpeed(1);
    }

    @Override
    public void preRegister() {
        super.preRegister();
        // Wrap the native ticker, retaining its operation context and scheduling
        // policy. The handler has the same identifier; no extra ticker is registered.
        BlockTicker nativeTicker = getBlockTicker();
        addItemHandler(new BlockTicker() {
            @Override
            public boolean isSynchronized() {
                return nativeTicker.isSynchronized();
            }

            @Override
            public void uniqueTick() {
                nativeTicker.uniqueTick();
            }

            @Override
            public void tick(Block block, SlimefunItem item, SlimefunBlockData data) {
                if (item != FuelRefinery.this || !isLiveTick(block, data)) {
                    return;
                }
                nativeTicker.tick(block, item, data);
            }
        });
    }

    private boolean isLiveTick(Block block, SlimefunBlockData data) {
        if (block == null || data == null || !data.isDataLoaded()
                || data.isPendingRemove() || !getId().equals(data.getSfId())
                || data.getBlockMenu() == null) {
            return false;
        }
        var location = data.getLocation();
        var scheduler = Slimefun.getSchedulerService();
        // Native AContainer ticks may run asynchronously on non-regionized
        // servers. Do not require the main thread there or add world-state reads.
        return (!scheduler.isFolia() || scheduler.isOwnedByCurrentRegion(location))
                && block.getWorld() == location.getWorld()
                && block.getX() == location.getBlockX()
                && block.getY() == location.getBlockY()
                && block.getZ() == location.getBlockZ()
                && StorageCacheUtils.getBlock(location) == data;
    }

    @Override
    public String getMachineIdentifier() {
        return identifier;
    }

    @Override
    public ItemStack getProgressBar() {
        return new ItemStack(Material.BLAZE_POWDER);
    }

    /**
     * Keep the ingredient in its native inventory until the result fits and can
     * be committed. Native operation progress is volatile; after restart the
     * intact ingredient can be processed again without inventing replacement items.
     */
    @Override
    protected MachineRecipe findNextRecipe(BlockMenu menu) {
        if (recipes.size() != 1) {
            return null;
        }
        MachineRecipe recipe = recipes.getFirst();
        ItemStack[] ingredients = recipe.getInput();
        if (ingredients.length != 1 || findInput(menu, ingredients[0]) < 0
                || !Slimefun.getItemStackService().fitAll(menu.toInventory(), recipe.getOutput(),
                        InventoryContext.MACHINE_OUTPUT, getOutputSlots())) {
            return null;
        }
        return recipe;
    }

    @Override
    protected boolean canProgressOperation(BlockMenu menu, CraftingOperation operation) {
        ItemStack[] ingredients = operation.getIngredients();
        return ingredients.length == 1 && findInput(menu, ingredients[0]) >= 0;
    }

    @Override
    protected boolean commitOperationInputs(BlockMenu menu, CraftingOperation operation) {
        ItemStack[] ingredients = operation.getIngredients();
        if (ingredients.length != 1) {
            return false;
        }
        int slot = findInput(menu, ingredients[0]);
        if (slot < 0) {
            return false;
        }
        // AContainer has already verified the output space. Both actions run
        // in its existing native tick; no queued work or separate inventory.
        menu.consumeItem(slot, ingredients[0].getAmount());
        return true;
    }

    private int findInput(BlockMenu menu, ItemStack expected) {
        if (expected == null || expected.getType().isAir() || expected.getAmount() < 1) {
            return -1;
        }
        for (int slot : getInputSlots()) {
            ItemStack current = menu.getItemInSlot(slot);
            if (current != null && current.getAmount() >= expected.getAmount()
                    && current.isSimilar(expected)) {
                return slot;
            }
        }
        return -1;
    }

    @Override
    protected void registerDefaultRecipes() {
        // The core may invoke this on registration and on re-enable.
        // Never append the same recipe twice to its mutable recipe list.
        if (recipes.isEmpty()) {
            registerRecipe(seconds, input.clone(), output.clone());
        }
    }
}
