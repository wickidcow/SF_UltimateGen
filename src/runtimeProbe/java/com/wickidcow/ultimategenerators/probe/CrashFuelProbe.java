package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelOperation;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

/** Runs on a separate copy of the stopped first-boot world. Only real regulators may make progress. */
final class CrashFuelProbe extends BukkitRunnable {
    private static final String REGULATOR = "ENERGY_REGULATOR";
    private static final int[] HEIGHTS = {190, 210, 230, 250, 180, 200, 220, 240, 260, 280, 300, 310};
    private final RuntimeProbe plugin;
    private final World world;
    private final String phase;
    private final Runnable pass;
    private final Consumer<Throwable> fail;
    private final Map<Integer, Long> baseline = new HashMap<>();
    private final Map<Integer, Integer> last = new HashMap<>();
    private CompletableFuture<Void> bottleSave;
    private boolean opened;
    private boolean paused;
    private boolean starPaused;
    private boolean starRunning;
    private int quiet;
    private String dragonPayload;
    private String starPayload;
    private int age;
    private int stable;

    CrashFuelProbe(RuntimeProbe plugin, World world, String phase, Runnable pass, Consumer<Throwable> fail) {
        this.plugin = plugin;
        this.world = world;
        this.phase = phase;
        this.pass = pass;
        this.fail = fail;
    }

    private void require(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException(phase + " " + reason);
    }

    private Location at(int y, int offset) {
        return new Location(world, 4104 + offset, y, 4108);
    }

    private SlimefunBlockData source(int y) {
        return Objects.requireNonNull(StorageCacheUtils.getBlock(at(y, 1)));
    }

    private AGenerator generator(int y) {
        return (AGenerator) Objects.requireNonNull(SlimefunItem.getById(source(y).getSfId()));
    }

    private FuelOperation operation(int y) {
        return generator(y).getMachineProcessor().getOperation(at(y, 1));
    }

    private long balance(int y) {
        var phi = (EnergyNetComponent) SlimefunItem.getById("SFUG_PHI_ELECTRICITY_STORAGE");
        return phi.getChargeLong(at(y, -1), (ASlimefunDataContainer) StorageCacheUtils.getBlock(at(y, -1)))
                + generator(y).getChargeLong(at(y, 1), (ASlimefunDataContainer) source(y));
    }

    private int returns(int y, Material type) {
        int result = 0;
        for (int slot : generator(y).getOutputSlots()) {
            var item = source(y).getBlockMenu().getItemInSlot(slot);
            if (item != null && item.getType() == type) result += item.getAmount();
        }
        return result;
    }

    private boolean ready() {
        boolean ready = true;
        for (int y : HEIGHTS) {
            for (int dx = -1; dx <= 1; dx++) {
                var data = StorageCacheUtils.getBlock(at(y, dx));
                if (data == null || !data.isDataLoaded()) {
                    if (data != null) StorageCacheUtils.requestLoad(data);
                    ready = false;
                } else if (dx == 1 && data.getBlockMenu() == null) ready = false;
            }
        }
        return ready;
    }

    private void start() {
        var ticker = Slimefun.getTickerTask();
        dragonPayload = source(190).getData("live-fuel-checkpoint");
        starPayload = source(220).getData("live-fuel-checkpoint");
        for (int y : HEIGHTS) {
            baseline.put(y, balance(y));
            boolean enable = y == 190 || y == 220 || y == 230 || (phase.equals("crash-recover") && (y == 210 || y == 250))
                    || (phase.equals("crash-recheck") && y == 260);
            if (!enable) ticker.pauseMachineTicker(at(y, 0));
            require(operation(y) == null, "Unexpected initial operation " + y);
        }
        require(Slimefun.getDatabaseManager().wasPreviousShutdownClean() != phase.equals("crash-recover"),
                "Wrong prior shutdown marker");
        require(ticker.resumeItemTicker(REGULATOR), "Regulators were already running");
    }

    private int progress(int y, int initial, int rate) {
        var op = operation(y);
        int before = last.getOrDefault(y, initial);
        int now = op == null ? before : op.getProgress();
        require(now >= before && now <= before + 1, "Wrong progress " + y + "/" + now);
        require(balance(y) == baseline.get(y) + (long) (now - initial) * rate, "Wrong receiver delta " + y);
        last.put(y, now);
        return now;
    }

    private boolean releaseBlocked(int y, Material result) {
        var op = operation(y);
        if (op != null && !opened) {
            require(op.isFinished(), "Lost pending return " + y);
            source(y).getBlockMenu().replaceExistingItem(24, null);
            opened = true;
        }
        require(balance(y) == baseline.get(y), "Replayed a completed burn " + y);
        return opened && op == null && returns(y, result) == 1;
    }

    private boolean cut() {
        int now = progress(190, 13, 18);
        if (now == 18 && !paused) {
            require(Slimefun.getTickerTask().pauseMachineTicker(at(190, 0)), "Could not pause burn");
            paused = true;
        }
        if (releaseBlocked(230, Material.GLASS_BOTTLE) && bottleSave == null) {
            bottleSave = Slimefun.getDatabaseManager().getBlockDataController().saveBlockInventoryAsync(source(230));
        }
        int star = progress(220, 120, 64);
        if (star == 125 && !starPaused) {
            require(Slimefun.getTickerTask().pauseMachineTicker(at(220, 0)), "Could not pause star");
            starPaused = true;
        }
        if (!paused || !starPaused || bottleSave == null || !bottleSave.isDone()) return false;
        if (Objects.equals(dragonPayload, source(190).getData("live-fuel-checkpoint"))
                || Objects.equals(starPayload, source(220).getData("live-fuel-checkpoint"))) return false;
        if (!starRunning) {
            if (++quiet < 35) return false;
            require(Slimefun.getTickerTask().resumeMachineTicker(at(220, 0)), "Could not restart star");
            starRunning = true;
        }
        if (star <= 125) return false;
        require(star < 240, "Star burn not active at cut");
        bottleSave.join();
        require(now == 18 && returns(230, Material.GLASS_BOTTLE) == 1, "Wrong crash point");
        return true;
    }

    private boolean afterCrash() {
        for (int y : new int[] {220, 230}) {
            require(source(y).getData("live-fuel-checkpoint") != null, "Missing held checkpoint " + y);
            require(operation(y) == null && balance(y) == baseline.get(y), "Replayed claimed fuel " + y);
        }
        require(returns(230, Material.GLASS_BOTTLE) == 1, "Persisted bottle missing or duplicated");
        if (phase.equals("crash-recover")) {
            int dragon = progress(190, 18, 18);
            int lava = progress(210, 26, 10);
            return releaseBlocked(250, Material.BUCKET) && lava == 80 && operation(210) == null
                    && dragon == 40 && operation(190) == null && returns(190, Material.GLASS_BOTTLE) == 1
                    && returns(210, Material.BUCKET) == 1;
        }
        require(operation(190) == null && balance(190) == baseline.get(190)
                && returns(190, Material.GLASS_BOTTLE) == 1, "Dragon payment or bottle replay");
        require(returns(210, Material.BUCKET) == 1 && returns(250, Material.BUCKET) == 1,
                "Pending container changed on second restart");
        return progress(260, 2, 4) == 4 && operation(260) == null;
    }

    @Override public void run() {
        try {
            require(++age < 1500, "Timed out");
            if (baseline.isEmpty()) {
                if (!ready()) return;
                start();
                return;
            }
            boolean complete = phase.equals("crash-cut") ? cut() : afterCrash();
            if (!complete) {
                stable = 0;
                return;
            }
            if (!phase.equals("crash-cut")) {
                if (++stable < 35) return;
                Slimefun.getTickerTask().pauseItemTicker(REGULATOR);
            } else {
                plugin.getLogger().info("SFUG_ACTIVE_CUT star=" + last.get(220));
            }
            plugin.getLogger().info("SFUG_CRASH " + phase + " dragon=" + (balance(190) - baseline.get(190))
                    + " bottles=" + returns(230, Material.GLASS_BOTTLE) + " lava=" + (balance(210) - baseline.get(210))
                    + " bio=" + (balance(260) - baseline.get(260)));
            cancel();
            pass.run();
        } catch (Throwable failure) {
            cancel();
            fail.accept(failure);
        }
    }
}
