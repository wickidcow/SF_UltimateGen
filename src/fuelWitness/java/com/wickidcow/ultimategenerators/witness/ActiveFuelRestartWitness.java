package com.wickidcow.ultimategenerators.witness;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import java.util.List;
import java.util.Objects;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Disposable owner-thread diagnostic. Never install on a production server. */
public final class ActiveFuelRestartWitness extends JavaPlugin {
    private static final int ORIGIN = 12288;
    private static final long CHARGE = 73L;
    private static final String MARKER = "sfug-active-fuel-witness";
    private boolean started;

    private record Case(String name, String id, Material fuel, Material product, int fuelSlot,
                        int sentinelSlot, int ticks, int rate, int elapsed) {
        boolean finished() {
            return elapsed == ticks;
        }
    }

    private static final List<Case> CASES = List.of(
            new Case("dragon-partial", "SFUG_DRAGON_BREATH_GENERATOR", Material.DRAGON_BREATH,
                    Material.GLASS_BOTTLE, 19, 20, 40, 18, 13),
            new Case("dragon-finished", "SFUG_DRAGON_BREATH_GENERATOR", Material.DRAGON_BREATH,
                    Material.GLASS_BOTTLE, 19, 20, 40, 18, 40),
            new Case("lava-partial", "SFUG_ENLARGED_LAVA_GENERATOR", Material.LAVA_BUCKET,
                    Material.BUCKET, 47, 48, 80, 10, 26),
            new Case("lava-finished", "SFUG_ENLARGED_LAVA_GENERATOR", Material.LAVA_BUCKET,
                    Material.BUCKET, 47, 48, 80, 10, 80));

    @Override
    public void onEnable() {
        Objects.requireNonNull(getCommand("sfugfuelwitness")).setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof ConsoleCommandSender) || !Boolean.getBoolean("sfug.activeFuelWitness")
                    || started || args.length != 1 || !(args[0].equals("seed") || args[0].equals("restart"))) {
                return false;
            }
            started = true;
            String phase = args[0];
            try {
                check(Bukkit.isPrimaryThread() && Bukkit.getOnlinePlayers().isEmpty()
                        && !Slimefun.getSchedulerService().isFolia(), "Not an isolated Paper fixture");
                World world = Objects.requireNonNull(Bukkit.getWorld("smoke-world"));
                var chunk = world.getChunkAt(ORIGIN >> 4, ORIGIN >> 4);
                chunk.addPluginChunkTicket(this);
                Slimefun.getDatabaseManager().getBlockDataController().getChunkData(chunk);
                if (phase.equals("seed")) {
                    for (int i = 0; i < CASES.size(); i++) {
                        seed(world, i);
                    }
                    getLogger().info("SFUG_FUEL_WITNESS phase seed COMPLETE");
                } else {
                    observeWhenReady(world, 0);
                }
            } catch (Throwable failure) {
                fail(phase, failure);
            }
            return true;
        });
    }

    private void observeWhenReady(World world, int attempt) {
        try {
            check(Bukkit.isPrimaryThread() && Bukkit.getOnlinePlayers().isEmpty(), "Fixture owner changed");
            for (int i = 0; i < CASES.size(); i++) {
                var data = StorageCacheUtils.getBlock(at(world, i));
                if (data == null || data.isPendingRemove() || !data.isDataLoaded() || data.getBlockMenu() == null) {
                    if (data != null && !data.isPendingRemove() && !data.isDataLoaded()) {
                        StorageCacheUtils.requestLoad(data);
                    }
                    check(attempt < 100, "Persisted witness menu did not load");
                    Bukkit.getScheduler().runTaskLater(this, () -> observeWhenReady(world, attempt + 1), 2L);
                    return;
                }
            }
            for (int i = 0; i < CASES.size(); i++) {
                observe(world, i);
            }
            getLogger().info("SFUG_FUEL_WITNESS phase restart COMPLETE");
        } catch (Throwable failure) {
            fail("restart", failure);
        }
    }

    private void seed(World world, int index) {
        Case test = CASES.get(index);
        Location loc = at(world, index);
        AGenerator machine = machine(test);
        check(StorageCacheUtils.getBlock(loc) == null && loc.getBlock().getType().isAir()
                && Slimefun.getSchedulerService().isOwnedByCurrentRegion(loc), "Fixture occupied or foreign");
        loc.getBlock().setType(machine.getItem().getType(), false);
        SlimefunBlockData data = Slimefun.getDatabaseManager().getBlockDataController().createBlock(loc, test.id());
        BlockMenu menu = menu(data);
        data.setData(MARKER, test.name());
        machine.setCharge(loc, CHARGE, (ASlimefunDataContainer) data);
        check(machine.getChargeLong(loc, data) == CHARGE && machine.getCapacityLong() - CHARGE >= test.rate(),
                "Unexpected fixture energy capacity");
        menu.replaceExistingItem(test.sentinelSlot(), new ItemStack(Material.AMETHYST_SHARD, 3));
        menu.replaceExistingItem(test.fuelSlot(), new ItemStack(test.fuel()));
        check(machine.getGeneratedOutputLong(loc, data) == 0 && empty(menu.getItemInSlot(test.fuelSlot())),
                "Native fuel start did not consume exactly one ingredient");
        var operation = machine.getMachineProcessor().getOperation(loc);
        check(operation != null && operation.getTotalTicks() == test.ticks() && operation.getProgress() == 0
                && same(operation.getIngredient(), test.fuel(), 1)
                && same(operation.getResult(), test.product(), 1), "Native fuel operation differs from reviewed recipe");
        long returned = 0;
        // Direct provider ticks: count returned energy as an observed sink; do not
        // invent native network debits or alter stored charge to make the test pass.
        for (int i = 0; i < test.elapsed(); i++) {
            returned += machine.getGeneratedOutputLong(loc, data);
        }
        check(returned == (long) test.elapsed() * test.rate()
                && operation.getProgress() == test.elapsed() && operation.isFinished() == test.finished(),
                "Incorrect paid progress before restart");
        if (test.finished()) {
            setBlockers(machine, menu, true);
            check(machine.getGeneratedOutputLong(loc, data) == 0
                    && machine.getMachineProcessor().getOperation(loc) == operation,
                    "Finished operation did not wait for output space");
        }
        checkInputs(machine, menu, test);
        checkOutputs(machine, menu, test.finished());
        check(machine.getChargeLong(loc, data) == CHARGE, "Direct provider tick changed stored charge");
        getLogger().info("SFUG_FUEL_WITNESS seed " + test.name()
                + " total=" + test.ticks() + " elapsed=" + test.elapsed() + " rate=" + test.rate()
                + " returned=" + returned + " charge=" + CHARGE);
    }

    private void observe(World world, int index) {
        Case test = CASES.get(index);
        Location loc = at(world, index);
        AGenerator machine = machine(test);
        SlimefunBlockData data = StorageCacheUtils.getBlock(loc);
        BlockMenu menu = menu(data);
        check(test.id().equals(data.getSfId()) && test.name().equals(data.getData(MARKER))
                && loc.getBlock().getType() == machine.getItem().getType(), "Restart changed fixture identity");
        check(machine.getChargeLong(loc, data) == CHARGE, "Restart changed stored energy");
        checkInputs(machine, menu, test);
        checkOutputs(machine, menu, test.finished());
        var operation = machine.getMachineProcessor().getOperation(loc);
        long returned = 0;
        int byproducts = 0;
        String outcome;
        if (operation == null) {
            // A future lazy restore that first appears here is NOT classified as
            // missing; it must receive a reviewed integration-specific test.
            if (test.finished()) {
                setBlockers(machine, menu, false);
            }
            check(machine.getGeneratedOutputLong(loc, data) == 0
                    && machine.getMachineProcessor().getOperation(loc) == null,
                    "Unexpected late restore or new fuel operation");
            checkOutputs(machine, menu, false);
            if (test.finished()) {
                setBlockers(machine, menu, true);
            }
            outcome = "MISSING_OPERATION";
        } else {
            check(operation.getTotalTicks() == test.ticks() && operation.getProgress() == test.elapsed()
                    && same(operation.getIngredient(), test.fuel(), 1)
                    && same(operation.getResult(), test.product(), 1), "Restored operation identity/progress mismatch");
            if (test.finished()) {
                check(machine.getGeneratedOutputLong(loc, data) == 0
                        && machine.getMachineProcessor().getOperation(loc) == operation,
                        "Restored finished operation failed blocked-output hold");
                setBlockers(machine, menu, false);
            }
            for (int i = test.elapsed(); i < test.ticks(); i++) {
                returned += machine.getGeneratedOutputLong(loc, data);
            }
            check(returned == (long) (test.ticks() - test.elapsed()) * test.rate() && operation.isFinished(),
                    "Restoration lost or replayed paid ticks");
            check(machine.getGeneratedOutputLong(loc, data) == 0
                    && machine.getMachineProcessor().getOperation(loc) == null,
                    "Restored result did not complete once");
            byproducts = countProduct(machine, menu, test);
            check(byproducts == 1 && machine.getGeneratedOutputLong(loc, data) == 0
                    && machine.getMachineProcessor().getOperation(loc) == null
                    && countProduct(machine, menu, test) == 1, "Restored result duplicated or lost");
            outcome = "RESTORED_OPERATION";
        }
        checkInputs(machine, menu, test);
        check(machine.getChargeLong(loc, data) == CHARGE, "Observation changed stored charge");
        getLogger().info("SFUG_FUEL_WITNESS restart " + test.name() + " outcome=" + outcome
                + " remaining=" + (test.ticks() - test.elapsed()) + " returned=" + returned
                + " byproducts=" + byproducts + " charge=" + CHARGE);
    }

    private static Location at(World world, int index) {
        return new Location(world, ORIGIN + 2 + index * 3, 100, ORIGIN + 4);
    }

    private static AGenerator machine(Case test) {
        var item = SlimefunItem.getById(test.id());
        check(item instanceof AGenerator && !item.isDisabled(), "Missing registered generator " + test.id());
        return (AGenerator) item;
    }

    private static BlockMenu menu(SlimefunBlockData data) {
        check(data != null && data.isDataLoaded() && !data.isPendingRemove() && data.getBlockMenu() != null,
                "Witness menu unavailable");
        return data.getBlockMenu();
    }

    private static void checkInputs(AGenerator machine, BlockMenu menu, Case test) {
        for (int slot : machine.getInputSlots()) {
            ItemStack stack = menu.getItemInSlot(slot);
            check(slot == test.sentinelSlot() ? same(stack, Material.AMETHYST_SHARD, 3) : empty(stack),
                    "Fuel or unrelated input quantity changed");
        }
    }

    private static void checkOutputs(AGenerator machine, BlockMenu menu, boolean blocked) {
        for (int slot : machine.getOutputSlots()) {
            check(blocked ? same(menu.getItemInSlot(slot), Material.COBBLESTONE, 64)
                    : empty(menu.getItemInSlot(slot)), "Unexpected output inventory");
        }
    }

    private static void setBlockers(AGenerator machine, BlockMenu menu, boolean blocked) {
        for (int slot : machine.getOutputSlots()) {
            menu.replaceExistingItem(slot, blocked ? new ItemStack(Material.COBBLESTONE, 64) : null);
        }
    }

    private static int countProduct(AGenerator machine, BlockMenu menu, Case test) {
        int count = 0;
        for (int slot : machine.getOutputSlots()) {
            ItemStack stack = menu.getItemInSlot(slot);
            if (!empty(stack)) {
                check(same(stack, test.product(), 1), "Unexpected byproduct identity or amount");
                count += stack.getAmount();
            }
        }
        return count;
    }

    private static boolean empty(ItemStack stack) {
        return stack == null || stack.getType().isAir() || stack.getAmount() <= 0;
    }

    private static boolean same(ItemStack stack, Material material, int amount) {
        return !empty(stack) && stack.getAmount() == amount && stack.isSimilar(new ItemStack(material))
                && SlimefunItem.getByItem(stack) == null;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private void fail(String phase, Throwable failure) {
        getLogger().log(java.util.logging.Level.SEVERE, "SFUG_FUEL_WITNESS phase " + phase + " FAIL", failure);
    }
}
