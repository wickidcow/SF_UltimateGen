package com.wickidcow.ultimategenerators;

import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.libraries.dough.protection.Interaction;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import org.bukkit.Location;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** One explicit player interaction. Never spawns, moves, renames or scans entities. */
final class CrystalEnhancerListener implements Listener {
    static final String ID = "SFUG_ENDER_CRYSTAL_ENHANCER";

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void enhance(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !(event.getRightClicked() instanceof EnderCrystal crystal)) {
            return;
        }
        Player player = event.getPlayer();
        var scheduler = Slimefun.getSchedulerService();
        if (!scheduler.isOwnedByCurrentRegion(player) || !scheduler.isOwnedByCurrentRegion(crystal)) {
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        SlimefunItem enhancer = SlimefunItem.getByItem(held);
        if (enhancer == null || !ID.equals(enhancer.getId())) {
            return;
        }
        event.setCancelled(true);
        if (!enhancer.canUse(player, true)) {
            return;
        }
        Location location = CrystalBinding.generatorBelow(crystal.getLocation());
        if (!scheduler.isOwnedByCurrentRegion(location)) {
            return;
        }
        var data = StorageCacheUtils.getBlock(location);
        if (data == null || !data.isDataLoaded() || data.isPendingRemove()
                || !(SlimefunItem.getById(data.getSfId()) instanceof CrystalFuelGenerator generator)
                || !generator.canUse(player, false)) {
            player.sendMessage("Place the crystal on an obsidian block directly above a complete Ender Crystal Generator.");
            return;
        }
        // Fail closed if an installed protection provider cannot check either location.
        try {
            if (!Slimefun.getProtectionManager().hasPermission(player, crystal.getLocation(), Interaction.INTERACT_ENTITY)
                    || !Slimefun.getProtectionManager().hasPermission(player, location, Interaction.INTERACT_BLOCK)) {
                player.sendMessage("You do not have permission to link this crystal and generator.");
                return;
            }
        } catch (RuntimeException | LinkageError failure) {
            player.sendMessage("Crystal linking is unavailable because protection could not be checked.");
            return;
        }
        ItemStack current = player.getInventory().getItemInMainHand();
        if (SlimefunItem.getByItem(current) != enhancer || current.getAmount() < 1) {
            return;
        }
        switch (generator.bindCrystal(location, data, crystal)) {
            case BOUND -> {
                // No callback or asynchronous work between binding and consumption.
                if (current.getAmount() == 1) {
                    player.getInventory().setItemInMainHand(null);
                } else {
                    ItemStack remainder = current.clone();
                    remainder.setAmount(current.getAmount() - 1);
                    player.getInventory().setItemInMainHand(remainder);
                }
                player.sendMessage("Ender Crystal linked. Bonus generation: 512 J/s while fueled.");
            }
            case ALREADY_BOUND -> player.sendMessage("This crystal is already linked.");
            case OCCUPIED -> player.sendMessage("This generator already has an active crystal.");
            case INVALID -> player.sendMessage("Invalid crystal socket or generator structure. The End is not supported.");
        }
    }
}
