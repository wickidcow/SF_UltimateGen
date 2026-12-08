package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.player.PlayerProfile;
import io.github.thebusybiscuit.slimefun4.api.researches.Research;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.ChestMenu.MenuClickHandler;
import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.ClickAction;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Actual menu callbacks with a connected player; no packet-click/protection-plugin claim. */
final class ConnectedReactorMenuProbe {
    private static final String REACTOR = "SFUG_THERMAL_NEUTRON_REACTOR";
    private static final String PORT = "REACTOR_ACCESS_PORT";
    private static final String MODE = "reactor-mode";
    private static final int MODE_SLOT = 4;
    private static final int PORT_SLOT = 49;

    private ConnectedReactorMenuProbe() {}

    static CompletableFuture<Void> run(JavaPlugin plugin, Player player) {
        check(Bukkit.isPrimaryThread() && player.isOnline()
                && !Slimefun.getSchedulerService().isFolia(), "Invalid reactor menu fixture context");
        int x = ((player.getLocation().getBlockX() >> 4) << 4) + 4;
        int z = ((player.getLocation().getBlockZ() >> 4) << 4) + 4;
        var location = new Location(player.getWorld(), x, 120, z);
        var portLocation = location.clone().add(0, 3, 0);
        var chunk = location.getChunk();
        boolean ticket = chunk.addPluginChunkTicket(plugin);
        var reactor = item(REACTOR);
        var portItem = item(PORT);
        var permissions = Slimefun.getPermissionsService();
        String oldReactorPermission = permissions.getPermission(reactor).orElse(null);
        String oldPortPermission = permissions.getPermission(portItem).orElse(null);
        var attachment = player.addAttachment(plugin);
        PlayerProfile profile = PlayerProfile.find(player).orElseThrow();
        Map<Research, Boolean> originalResearch = new LinkedHashMap<>();
        CompletableFuture<Void> result;
        try {
            Slimefun.getDatabaseManager().getBlockDataController().getChunkData(chunk);
            permissions.setPermission(reactor, "sfug.fixture.reactor");
            permissions.setPermission(portItem, "sfug.fixture.port");
            attachment.setPermission("sfug.fixture.reactor", true);
            attachment.setPermission("sfug.fixture.port", true);
            // Native canUse also requires research. The core access port has
            // research in a fresh profile, unlike most addon-owned items.
            for (SlimefunItem target : new SlimefunItem[] {reactor, portItem}) {
                Research research = target.getResearch();
                if (research != null) {
                    originalResearch.putIfAbsent(research, profile.hasUnlocked(research));
                    profile.setResearched(research, true);
                }
                check(target.canUse(player, false), "Reactor menu positive control failed for "
                        + target.getId() + "; permission=" + permissions.hasPermission(player, target)
                        + "; researched=" + (research == null || profile.hasUnlocked(research)));
            }

            SlimefunBlockData data = place(location, reactor);
            BlockMenu menu = Objects.requireNonNull(data.getBlockMenu());
            // Native BlockMenuPreset.newInstance is scheduled, even on Paper.
            // Wait for the real initialized mode and disconnected status rather
            // than writing fixture defaults or invoking initialization by hand.
            result = awaitInitialized(plugin, player, location, data,
                    () -> "generator".equals(data.getData(MODE))
                            && shows(menu, PORT_SLOT, Material.RED_WOOL)
                            && menu.getMenuClickHandler(MODE_SLOT) != null)
                    .thenCompose(ignored -> {
                        menu.open(player);
                        check(viewing(player, menu), "Live reactor menu did not open");
                        check("generator".equals(data.getData(MODE)), "Unexpected initial reactor mode");
                        MenuClickHandler disconnected = handler(menu, PORT_SLOT);
                        click(disconnected, player, menu, PORT_SLOT);
                        check(viewing(player, menu), "Missing port opened another menu");

                        // Create the actual native access port after the disconnected button
                        // was rendered; invoking that old callback must resolve it afresh.
                        SlimefunBlockData portData = place(portLocation, portItem);
                        BlockMenu port = Objects.requireNonNull(portData.getBlockMenu());
                        return awaitInitialized(plugin, player, portLocation, portData,
                                () -> shows(port, PORT_SLOT, Material.GREEN_WOOL))
                                .thenRun(() -> {
                                    check(menu.canOpen(location.getBlock(), player) && port.canOpen(portLocation.getBlock(), player),
                                            "Reactor native menu protection positive control failed");
                                    click(disconnected, player, menu, PORT_SLOT);
                                    check(viewing(player, port), "Previously disconnected callback failed to discover the live port");

                                    menu.open(player);
                                    attachment.setPermission("sfug.fixture.port", false);
                                    check(!portItem.canUse(player, false), "Port permission denial control ineffective");
                                    click(handler(menu, PORT_SLOT), player, menu, PORT_SLOT);
                                    check(viewing(player, menu), "Port permission denial was bypassed");
                                    attachment.setPermission("sfug.fixture.port", true);

                                    Research portResearch = Objects.requireNonNull(portItem.getResearch(),
                                            "Native access port research fixture missing");
                                    profile.setResearched(portResearch, false);
                                    try {
                                        check(!portItem.canUse(player, false), "Port research denial control ineffective");
                                        click(handler(menu, PORT_SLOT), player, menu, PORT_SLOT);
                                        check(viewing(player, menu), "Unresearched port navigation was allowed");
                                    } finally {
                                        profile.setResearched(portResearch, true);
                                    }
                                    check(portItem.canUse(player, false), "Restored port research did not permit use");

                                    attachment.setPermission("sfug.fixture.reactor", false);
                                    check(!reactor.canUse(player, false), "Reactor permission denial control ineffective");
                                    click(handler(menu, MODE_SLOT), player, menu, MODE_SLOT);
                                    click(handler(menu, PORT_SLOT), player, menu, PORT_SLOT);
                                    check("generator".equals(data.getData(MODE)) && viewing(player, menu),
                                            "Reactor permission denial allowed a mode change or port navigation");
                                    attachment.setPermission("sfug.fixture.reactor", true);
                                    click(handler(menu, MODE_SLOT), player, menu, MODE_SLOT);
                                    check("production".equals(data.getData(MODE)), "Authorized mode change failed");
                                    click(handler(menu, MODE_SLOT), player, menu, MODE_SLOT);
                                    check("generator".equals(data.getData(MODE)), "Authorized mode reset failed");

                                    MenuClickHandler connected = handler(menu, PORT_SLOT);
                                    Material physical = portLocation.getBlock().getType();
                                    portLocation.getBlock().setType(Material.STONE, false);
                                    try {
                                        click(connected, player, menu, PORT_SLOT);
                                        check(viewing(player, menu), "Stale physical access port opened");
                                    } finally {
                                        portLocation.getBlock().setType(physical, false);
                                    }
                                    portData.setPendingRemove(true);
                                    try {
                                        click(connected, player, menu, PORT_SLOT);
                                        check(viewing(player, menu), "Pending-removal port opened");
                                    } finally {
                                        portData.setPendingRemove(false);
                                    }
                                    data.setPendingRemove(true);
                                    try {
                                        click(handler(menu, MODE_SLOT), player, menu, MODE_SLOT);
                                        click(connected, player, menu, PORT_SLOT);
                                        check("generator".equals(data.getData(MODE)) && viewing(player, menu),
                                                "Retiring reactor allowed a mode change or port navigation");
                                    } finally {
                                        data.setPendingRemove(false);
                                    }

                                    // The same captured callback is still safe once the actual port
                                    // becomes valid again; no new inventory or fuel is manufactured.
                                    click(connected, player, menu, PORT_SLOT);
                                    check(viewing(player, port) && StorageCacheUtils.getBlock(location) == data
                                            && StorageCacheUtils.getBlock(portLocation) == portData,
                                            "Valid port navigation or cache identity was lost");
                                    plugin.getLogger().info("SFUG_CONNECTED_REACTOR_MENU PASS");
                                });
                    });
        } catch (Throwable failure) {
            result = CompletableFuture.failedFuture(failure);
        }
        return result.whenComplete((ignored, failure) -> {
            originalResearch.forEach(profile::setResearched);
            permissions.setPermission(reactor, oldReactorPermission);
            permissions.setPermission(portItem, oldPortPermission);
            player.removeAttachment(attachment);
            player.closeInventory();
            // Retain the empty native fixtures in the disposable server; no
            // unrelated same-coordinate deletion race is introduced here.
            if (ticket) chunk.removePluginChunkTicket(plugin);
        });
    }

    private static boolean shows(BlockMenu menu, int slot, Material material) {
        var item = menu.getItemInSlot(slot);
        return item != null && item.getType() == material && menu.getMenuClickHandler(slot) != null;
    }

    private static CompletableFuture<Void> awaitInitialized(JavaPlugin plugin, Player player,
                                                             Location location, SlimefunBlockData data,
                                                             BooleanSupplier ready) {
        var result = new CompletableFuture<Void>();
        pollInitialization(plugin, player, location, data, ready, result, 0);
        return result;
    }

    private static void pollInitialization(JavaPlugin plugin, Player player, Location location,
                                           SlimefunBlockData data, BooleanSupplier ready,
                                           CompletableFuture<Void> result, int attempt) {
        try {
            check(Bukkit.isPrimaryThread() && player.isOnline() && player.isValid(),
                    "Connected fixture lost its player while waiting for native menu initialization");
            check(StorageCacheUtils.getBlock(location) == data && data.isDataLoaded()
                    && !data.isPendingRemove(), "Native menu fixture identity changed");
            if (ready.getAsBoolean()) {
                result.complete(null);
                return;
            }
            check(attempt < 40, "Native menu initializer did not run at " + location);
            Bukkit.getScheduler().runTaskLater(plugin,
                    () -> pollInitialization(plugin, player, location, data, ready, result, attempt + 1), 1L);
        } catch (Throwable failure) {
            result.completeExceptionally(failure);
        }
    }

    private static void click(MenuClickHandler handler, Player player, BlockMenu menu, int slot) {
        check(!handler.onClick(player, slot, menu.getItemInSlot(slot), new ClickAction(false, false)),
                "Control handler allowed its decorative item to be taken");
    }

    private static MenuClickHandler handler(BlockMenu menu, int slot) {
        return Objects.requireNonNull(menu.getMenuClickHandler(slot), "Missing reactor control " + slot);
    }

    private static boolean viewing(Player player, BlockMenu menu) {
        return player.getOpenInventory().getTopInventory().equals(menu.toInventory());
    }

    private static SlimefunBlockData place(Location location, SlimefunItem item) {
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)
                && location.getBlock().getType().isAir() && StorageCacheUtils.getBlock(location) == null,
                "Reactor menu fixture occupied or not owned");
        location.getBlock().setType(item.getItem().getType(), false);
        return Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, item.getId());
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
