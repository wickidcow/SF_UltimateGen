package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import java.util.Objects;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Connected-player native listener controls. Synthetic interaction events, not wire mouse clicks. */
final class ConnectedCrystalProbe {
    private static final String ENHANCER = "SFUG_ENDER_CRYSTAL_ENHANCER";
    private static final String GENERATOR = "SFUG_ENDER_CRYSTAL_GENERATOR";
    private static final String BASE = "SFUG_ENDER_CRYSTAL_GENERATOR_BASE";
    private static final String STABILIZER = "SFUG_ENDER_CRYSTAL_GENERATOR_STABILIZER";
    private static final String RUNE = "SFUG_RUNE_COMPLEX_ENDER";
    private static final String LINK = "sfug-crystal-link";
    private static final NamespacedKey TOKEN = Objects.requireNonNull(
            NamespacedKey.fromString("ultimategenerators:crystal_binding_token"));

    private ConnectedCrystalProbe() {}

    static void run(JavaPlugin plugin, Player player) {
        check(Bukkit.isPrimaryThread() && player.isOnline() && player.isValid()
                && !Slimefun.getSchedulerService().isFolia(), "Invalid connected crystal context");
        var world = player.getWorld();
        // Same already loaded chunk as the real player. Use its centre to keep
        // the fixture separated from natural blocks and the crafting dispenser.
        int x = ((player.getLocation().getBlockX() >> 4) << 4) + 8;
        int z = ((player.getLocation().getBlockZ() >> 4) << 4) + 8;
        Location core = new Location(world, x, 100, z);
        Chunk chunk = core.getChunk();
        boolean ticket = chunk.addPluginChunkTicket(plugin);
        EnderCrystal first = null, second = null;
        SlimefunItem enhancer = item(ENHANCER);
        AGenerator generator = (AGenerator) item(GENERATOR);
        var permissions = Slimefun.getPermissionsService();
        String oldEnhancerPermission = permissions.getPermission(enhancer).orElse(null);
        String oldGeneratorPermission = permissions.getPermission(generator).orElse(null);
        var attachment = player.addAttachment(plugin);
        try {
            Slimefun.getDatabaseManager().getBlockDataController().getChunkData(chunk);
            SlimefunBlockData data = place(core, GENERATOR);
            Location base = core.clone().add(0, -1, 0);
            place(base, BASE);
            place(core.clone().add(0, -2, 0), STABILIZER);
            Location socket = core.clone().add(0, 1, 0);
            check(socket.getBlock().getType().isAir(), "Crystal socket occupied");
            socket.getBlock().setType(Material.OBSIDIAN, false);
            Location crystalAt = core.clone().add(0.5, 2, 0.5);
            first = world.spawn(crystalAt, EnderCrystal.class);
            second = world.spawn(crystalAt, EnderCrystal.class);
            check(first.isValid() && second.isValid(), "Native crystal entities not valid");
            ItemStack stack = enhancer.getItem().clone();
            stack.setAmount(2);
            player.getInventory().setItemInMainHand(stack);
            player.getInventory().setItemInOffHand(enhancer.getItem().clone());

            // Both real permissions are configurable in Legacy's existing
            // service. Restore their exact previous settings in finally.
            permissions.setPermission(enhancer, "sfug.fixture.enhance");
            permissions.setPermission(generator, "sfug.fixture.generator");
            attachment.setPermission("sfug.fixture.enhance", true);
            attachment.setPermission("sfug.fixture.generator", true);
            check(enhancer.canUse(player, false) && generator.canUse(player, false),
                    "Crystal fixture lacks positive permission baseline");

            interact(player, first, EquipmentSlot.HAND, true);
            untouched(player, data, first, second, enhancer, 2, null);
            interact(player, first, EquipmentSlot.OFF_HAND, false);
            untouched(player, data, first, second, enhancer, 2, null);
            check(player.getInventory().getItemInOffHand().isSimilar(enhancer.getItem())
                    && player.getInventory().getItemInOffHand().getAmount() == 1,
                    "Off-hand event consumed an enhancer");

            attachment.setPermission("sfug.fixture.enhance", false);
            check(!enhancer.canUse(player, false), "Enhancer denial control ineffective");
            check(interact(player, first, EquipmentSlot.HAND, false).isCancelled(),
                    "Denied enhancer interaction was not intercepted");
            untouched(player, data, first, second, enhancer, 2, null);
            attachment.setPermission("sfug.fixture.enhance", true);
            attachment.setPermission("sfug.fixture.generator", false);
            check(!generator.canUse(player, false), "Generator denial control ineffective");
            check(interact(player, first, EquipmentSlot.HAND, false).isCancelled(),
                    "Denied generator interaction was not intercepted");
            untouched(player, data, first, second, enhancer, 2, null);
            attachment.setPermission("sfug.fixture.generator", true);

            // Same material without the Slimefun ID must not act as an enhancer.
            player.getInventory().setItemInMainHand(new ItemStack(enhancer.getItem().getType(), 2));
            interact(player, first, EquipmentSlot.HAND, false);
            check(player.getInventory().getItemInMainHand().getAmount() == 2
                    && SlimefunItem.getByItem(player.getInventory().getItemInMainHand()) == null
                    && data.getData(LINK) == null && token(first) == null,
                    "Vanilla look-alike linked a crystal");
            player.getInventory().setItemInMainHand(stack.clone());

            socket.getBlock().setType(Material.STONE, false);
            interact(player, first, EquipmentSlot.HAND, false);
            untouched(player, data, first, second, enhancer, 2, null);
            socket.getBlock().setType(Material.OBSIDIAN, false);
            base.getBlock().setType(Material.STONE, false);
            interact(player, first, EquipmentSlot.HAND, false);
            untouched(player, data, first, second, enhancer, 2, null);
            base.getBlock().setType(item(BASE).getItem().getType(), false);

            // A successful main-hand event uses the real listener, not direct
            // calls to CrystalBinding. No mocked protection or fake player.
            check(interact(player, first, EquipmentSlot.HAND, false).isCancelled(),
                    "Valid enhancer interaction was not intercepted");
            String firstLink = data.getData(LINK);
            check(token(first) != null && (first.getUniqueId() + ";" + token(first)).equals(firstLink)
                    && token(second) == null && amount(player, enhancer) == 1,
                    "Successful link did not consume exactly one enhancer");
            interact(player, first, EquipmentSlot.HAND, false);
            interact(player, second, EquipmentSlot.HAND, false);
            untouched(player, data, first, second, enhancer, 1, firstLink);
            check(token(second) == null && firstLink.equals(first.getUniqueId() + ";" + token(first)),
                    "Duplicate or occupied interaction changed token");

            first.remove();
            first = null;
            check(interact(player, second, EquipmentSlot.HAND, false).isCancelled(),
                    "Replacement link was not intercepted");
            String replacement = data.getData(LINK);
            check(token(second) != null && (second.getUniqueId() + ";" + token(second)).equals(replacement)
                    && !replacement.equals(firstLink) && player.getInventory().getItemInMainHand().getType().isAir(),
                    "Replacement link did not consume exactly the last enhancer");
            check(player.getInventory().getItemInOffHand().isSimilar(enhancer.getItem())
                    && player.getInventory().getItemInOffHand().getAmount() == 1,
                    "Main-hand link changed off-hand inventory");

            // Native output is the proof that the listener-created link works.
            ASlimefunDataContainer nativeData = data;
            var menu = data.getBlockMenu();
            menu.replaceExistingItem(19, item(RUNE).getItem().clone());
            generator.setCharge(core, 0L, nativeData);
            check(generator.getGeneratedOutputLong(core, nativeData) == 0, "Native fuel start changed");
            var operation = generator.getMachineProcessor().getOperation(core);
            check(operation != null && operation.getTotalTicks() == 1200, "Native rune did not start");
            check(generator.getGeneratedOutputLong(core, nativeData) == 512
                    && operation.getProgress() == 1, "Listener-created link did not double native output");
            // Complete the actual paid operation without leaving volatile fuel at shutdown.
            long generated = 512;
            for (int tick = 1; tick < 1200; tick++) generated += generator.getGeneratedOutputLong(core, nativeData);
            check(generated == 614400L && operation.isFinished()
                    && generator.getGeneratedOutputLong(core, nativeData) == 0
                    && generator.getMachineProcessor().getOperation(core) == null
                    && RuntimeProbe.countCanonical(menu, "STONE_CHUNK", new int[] {24, 25}) == 1,
                    "Listener-linked fuel cycle did not conserve its output");
            plugin.getLogger().info("SFUG_CONNECTED_CRYSTAL PASS");
        } finally {
            permissions.setPermission(enhancer, oldEnhancerPermission);
            permissions.setPermission(generator, oldGeneratorPermission);
            player.removeAttachment(attachment);
            player.getInventory().clear();
            if (first != null) first.remove();
            // Keep the successfully bound crystal and native block data in
            // this disposable world. Do not trigger an unrelated delete race.
            if (ticket) chunk.removePluginChunkTicket(plugin);
        }
    }

    private static PlayerInteractEntityEvent interact(Player player, EnderCrystal crystal,
                                                       EquipmentSlot hand, boolean cancelled) {
        var event = new PlayerInteractEntityEvent(player, crystal, hand);
        event.setCancelled(cancelled);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    private static void untouched(Player player, SlimefunBlockData data, EnderCrystal first,
                                  EnderCrystal second, SlimefunItem enhancer, int quantity, String link) {
        check(Objects.equals(link, data.getData(LINK)) && amount(player, enhancer) == quantity
                && token(second) == null && (link != null || token(first) == null),
                "Rejected interaction changed link, token or enhancer quantity");
    }

    private static int amount(Player player, SlimefunItem enhancer) {
        ItemStack current = player.getInventory().getItemInMainHand();
        check(SlimefunItem.getByItem(current) == enhancer && current.isSimilar(enhancer.getItem()),
                "Enhancer identity changed");
        return current.getAmount();
    }

    private static String token(EnderCrystal crystal) {
        return crystal.getPersistentDataContainer().get(TOKEN, PersistentDataType.STRING);
    }

    private static SlimefunBlockData place(Location location, String id) {
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)
                && location.getBlock().getType().isAir() && StorageCacheUtils.getBlock(location) == null,
                "Crystal fixture occupied or not owned");
        location.getBlock().setType(item(id).getItem().getType(), false);
        return Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, id);
    }

    private static SlimefunItem item(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        check(item != null && !item.isDisabled(), "Missing " + id);
        return item;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
