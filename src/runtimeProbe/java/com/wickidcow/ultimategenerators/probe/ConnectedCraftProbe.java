package com.wickidcow.ultimategenerators.probe;

import io.github.thebusybiscuit.slimefun4.api.events.MultiBlockCraftEvent;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.player.PlayerProfile;
import io.github.thebusybiscuit.slimefun4.api.researches.Research;
import io.github.thebusybiscuit.slimefun4.core.guide.SlimefunGuide;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.items.multiblocks.EnhancedCraftingTable;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Dispenser;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Real connected player, server-invoked native guide and craft handler. CI only. */
final class ConnectedCraftProbe implements Listener {
    private static final String NAME = "SFUGCraftProbe";
    private static final int[] GRID = {3, 4, 5, 12, 13, 14, 21, 22, 23};
    private final JavaPlugin plugin;
    private boolean joined;
    private boolean passed;
    private SlimefunItem expected;
    private boolean cancelCraft;
    private int events;
    private int cancelled;

    ConnectedCraftProbe(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent event) {
        if (!NAME.equals(event.getPlayer().getName())) return;
        try {
            check(!joined && Bukkit.isPrimaryThread() && !Slimefun.getSchedulerService().isFolia()
                    && Bukkit.getOnlinePlayers().size() == 1, "Unexpected connected fixture context");
            joined = true;
            plugin.getLogger().info("SFUG_CONNECTED_JOIN " + event.getPlayer().getUniqueId());
            Bukkit.getScheduler().runTaskLater(plugin, () -> ready(event.getPlayer(), 0), 2L);
        } catch (Throwable failure) {
            fail(failure);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void quit(PlayerQuitEvent event) {
        if (NAME.equals(event.getPlayer().getName())) {
            if (passed) plugin.getLogger().info("SFUG_CONNECTED_QUIT " + event.getPlayer().getUniqueId());
            else fail(new IllegalStateException("Player disconnected before validation"));
        }
    }

    private void ready(Player player, int attempt) {
        try {
            check(player.isOnline() && player.isValid() && Bukkit.isPrimaryThread(), "Fixture lost live player");
            var profile = PlayerProfile.find(player);
            if (profile.isEmpty()) {
                check(attempt < 150, "Real player profile did not load");
                Bukkit.getScheduler().runTaskLater(plugin, () -> ready(player, attempt + 1), 2L);
                return;
            }
            player.setGameMode(GameMode.SURVIVAL);
            player.getInventory().clear();
            var attachment = player.addAttachment(plugin, "slimefun.cheat.items", true);
            try {
                verify(player, profile.get(), "SFUG_BIOFUEL_PELLET", 1);
                verify(player, profile.get(), "SFUG_GLASS_ELECTRICITY_TRANSMITTER", 4);
                ConnectedCrystalProbe.run(plugin, player);
            } finally {
                player.closeInventory();
                player.getInventory().clear();
                player.removeAttachment(attachment);
            }
            ConnectedReactorMenuProbe.run(plugin, player).whenComplete((ignored, failure) -> {
                if (failure != null) {
                    fail(failure);
                } else {
                    passed = true;
                    plugin.getLogger().info("SFUG_CONNECTED_CRAFT PASS");
                }
            });
        } catch (Throwable failure) {
            fail(failure);
        }
    }

    private void verify(Player player, PlayerProfile profile, String id, int quantity) {
        SlimefunItem target = SlimefunItem.getById(id);
        check(target != null && !target.isDisabled(), "Missing target " + id);
        byte[] template = target.getItem().serializeAsBytes();
        ItemStack[] recipe = target.getRecipe();
        byte[][] recipeBytes = snapshot(recipe);
        Set<Research> temporaryResearch = new HashSet<>();
        unlock(profile, target, temporaryResearch);
        for (ItemStack ingredient : recipe) {
            if (ingredient != null) unlock(profile, SlimefunItem.getByItem(ingredient), temporaryResearch);
        }
        var dispenser = player.getLocation().getBlock().getRelative(0, 4, 0);
        var tableBlock = dispenser.getRelative(0, 1, 0);
        try {
            check(dispenser.getType().isAir() && tableBlock.getType().isAir(), "Fixture blocks occupied");
            check(target.canUse(player, false), "Player cannot use unlocked target");
            SlimefunGuide.displayItem(profile, target, true);
            Inventory guide = player.getOpenInventory().getTopInventory();
            check(guide.getSize() >= 27, "Native guide did not open");
            ItemStack shown = guide.getItem(16);
            check(canonical(shown, target, quantity), "Guide output differs from registered recipe");
            for (int i = 0; i < GRID.length; i++) {
                ItemStack want = recipe[i], actual = guide.getItem(GRID[i]);
                if (empty(want)) check(empty(actual), "Guide filled empty recipe slot " + i);
                else {
                    SlimefunItem ingredient = SlimefunItem.getByItem(want);
                    check(actual != null && actual.getType() == want.getType()
                            && actual.getAmount() == want.getAmount()
                            && SlimefunItem.getByItem(actual) == ingredient,
                            "Native guide ingredient mismatch " + id + " slot " + i);
                }
            }
            check(player.getInventory().isEmpty(), "Guide rendering gave items");
            player.closeInventory();
            plugin.getLogger().info("SFUG_CONNECTED_GUIDE " + id + " PASS");

            dispenser.setType(Material.DISPENSER, false);
            tableBlock.setType(Material.CRAFTING_TABLE, false);
            Inventory inv = ((Dispenser) dispenser.getState(false)).getInventory();
            for (int i = 0; i < recipe.length; i++) inv.setItem(i, empty(recipe[i]) ? null : recipe[i].clone());
            var table = (EnhancedCraftingTable) SlimefunItem.getById("ENHANCED_CRAFTING_TABLE");
            expected = target;
            events = 0;
            cancelled = 0;
            cancelCraft = true;
            table.onInteract(player, tableBlock);
            check(events == 1 && cancelled == 1 && Arrays.deepEquals(recipeBytes, snapshot(inv.getContents())),
                    "Cancelled native craft consumed or changed inputs");
            cancelCraft = false;
            table.onInteract(player, tableBlock);
            check(events == 2 && cancelled == 1, "Native craft event count mismatch");
            var outputs = Arrays.stream(inv.getContents()).filter(stack -> !empty(stack)).toList();
            check(outputs.size() == 1 && canonical(outputs.getFirst(), target, quantity),
                    "Crafted output identity or amount mismatch " + id);
            check(player.getInventory().isEmpty(), "Unexpected output delivered to player");
            // Repeating the handler with only the output must not produce another item.
            table.onInteract(player, tableBlock);
            check(events == 2 && Arrays.stream(inv.getContents()).filter(stack -> !empty(stack)).count() == 1
                    && canonical(Arrays.stream(inv.getContents()).filter(stack -> !empty(stack)).findFirst().orElseThrow(),
                            target, quantity), "Craft duplicated output");
            check(Arrays.equals(template, target.getItem().serializeAsBytes())
                    && Arrays.deepEquals(recipeBytes, snapshot(recipe)), "Native guide/craft mutated catalogue");
            plugin.getLogger().info("SFUG_CONNECTED_RECIPE " + id + " amount=" + quantity + " PASS");
        } finally {
            expected = null;
            cancelCraft = false;
            player.closeInventory();
            if (dispenser.getState(false) instanceof Dispenser state) state.getInventory().clear();
            dispenser.setType(Material.AIR, false);
            tableBlock.setType(Material.AIR, false);
            for (Research research : temporaryResearch) profile.setResearched(research, false);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void cancel(MultiBlockCraftEvent event) {
        if (expected != null && NAME.equals(event.getPlayer().getName()) && cancelCraft) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void observe(MultiBlockCraftEvent event) {
        if (expected == null || !NAME.equals(event.getPlayer().getName())) return;
        try {
            check(Bukkit.isPrimaryThread() && event.getPlayer().isOnline()
                    && "ENHANCED_CRAFTING_TABLE".equals(event.getMachine().getId())
                    && canonical(event.getOutput(), expected, expected.getRecipeOutput().getAmount()),
                    "Unexpected native craft event identity");
            events++;
            if (event.isCancelled()) cancelled++;
        } catch (Throwable failure) {
            fail(failure);
            event.setCancelled(true);
        }
    }

    private static void unlock(PlayerProfile profile, SlimefunItem item, Set<Research> temporary) {
        if (item != null && item.getResearch() != null && !profile.hasUnlocked(item.getResearch())) {
            temporary.add(item.getResearch());
            profile.setResearched(item.getResearch(), true);
        }
    }

    private static boolean empty(ItemStack item) {
        return item == null || item.getType().isAir();
    }

    private static boolean canonical(ItemStack stack, SlimefunItem expected, int amount) {
        return !empty(stack) && stack.getAmount() == amount && SlimefunItem.getByItem(stack) == expected
                && stack.isSimilar(expected.getItem()) && expected.getItem().isSimilar(stack);
    }

    private static byte[][] snapshot(ItemStack[] items) {
        byte[][] result = new byte[items.length][];
        for (int i = 0; i < items.length; i++) if (!empty(items[i])) result[i] = items[i].serializeAsBytes();
        return result;
    }

    private void fail(Throwable failure) {
        plugin.getLogger().log(Level.SEVERE, "SFUG_CONNECTED_CRAFT FAIL", failure);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
