package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelOperation;
import java.util.Objects;
import java.util.function.Consumer;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Complete both existing native modular fuel operations without editing their progress.
 * Small owner-scheduled batches deliberately accelerate test invocations, not production ticks.
 */
final class ModularCycleProbe {
    private static final String ENDER = "SFUG_ENDER_CRYSTAL_GENERATOR";
    private static final String RAINBOW = "SFUG_RAINBOW_REACTOR";
    private static final String RUNE = "SFUG_RUNE_COMPLEX_ENDER";
    private static final String ALLOY = "SFUG_RAINBOW_ALLOY";
    private static final String GLASS = "SFUG_REINFORCED_RAINBOW_GLASS";
    private static final int[] INPUT = {19, 20};
    private static final int[] OUTPUT = {24, 25};
    private static final int FUEL_TICKS = 1200;
    private static final int BATCH = 32;

    private final JavaPlugin plugin;
    private final Location ender;
    private final Location rainbow;
    private final Machine enderMachine;
    private final Machine rainbowMachine;
    private final Runnable complete;
    private final Consumer<Throwable> failure;
    private final boolean folia;
    private long enderEnergy;
    private long rainbowEnergy;
    private long expectedRainbowEnergy;
    private int enderTicks;
    private int rainbowTicks;

    private record Machine(Location location, SlimefunBlockData data, AGenerator provider,
                           BlockMenu menu, FuelOperation operation, String fuel, String product) {}

    private ModularCycleProbe(JavaPlugin plugin, Location ender, Location rainbow,
                              long foliaInitialRainbowOutput,
                              Runnable complete, Consumer<Throwable> failure) {
        this.plugin = plugin;
        this.ender = ender;
        this.rainbow = rainbow;
        this.complete = complete;
        this.failure = failure;
        this.folia = Slimefun.getSchedulerService().isFolia();
        this.enderMachine = machine(ender, ENDER, RUNE, "STONE_CHUNK");
        this.rainbowMachine = machine(rainbow, RAINBOW, ALLOY, "MAGNESIUM_DUST");
        // The preceding fixtures already asserted each of these progressing ticks.
        check(enderMachine.operation().getProgress() == (folia ? 2 : 8),
                "Unexpected Ender prefix progression");
        check(rainbowMachine.operation().getProgress() == (folia ? 1 : 3),
                "Unexpected Rainbow prefix progression");
        enderTicks = enderMachine.operation().getProgress();
        rainbowTicks = rainbowMachine.operation().getProgress();
        enderEnergy = folia ? 1024L : 2560L;
        // Retain the actual previously asserted initial Folia weather output.
        // Paper's three prefix ticks are explicitly asserted as 768, 1152 and 768 J.
        check(!folia || foliaInitialRainbowOutput == 768L || foliaInitialRainbowOutput == 1152L,
                "Missing independently verified initial Rainbow output");
        rainbowEnergy = folia ? foliaInitialRainbowOutput : 2688L;
        expectedRainbowEnergy = rainbowEnergy;
    }

    static void start(JavaPlugin plugin, Location ender, Location rainbow,
                      long foliaInitialRainbowOutput, Runnable complete, Consumer<Throwable> failure) {
        try {
            ModularCycleProbe fixture = new ModularCycleProbe(plugin, ender, rainbow,
                    foliaInitialRainbowOutput, complete, failure);
            fixture.prepare();
            fixture.schedule();
        } catch (Throwable error) {
            failure.accept(error);
        }
    }

    private static Machine machine(Location location, String id, String fuel, String product) {
        var data = StorageCacheUtils.getBlock(location);
        var item = SlimefunItem.getById(id);
        check(data != null && data.isDataLoaded() && !data.isPendingRemove() && id.equals(data.getSfId())
                && item instanceof AGenerator, "Missing live modular machine " + id);
        AGenerator provider = (AGenerator) item;
        FuelOperation operation = Objects.requireNonNull(provider.getMachineProcessor().getOperation(location),
                "Native modular operation missing");
        check(operation.getTotalTicks() == FUEL_TICKS && !operation.isFinished(),
                "Unexpected native modular fuel duration");
        return new Machine(location, data, provider, Objects.requireNonNull(data.getBlockMenu()),
                operation, fuel, product);
    }

    private void prepare() {
        requireOwner();
        for (Machine machine : new Machine[] {enderMachine, rainbowMachine}) {
            int count = RuntimeProbe.countCanonical(machine.menu(), machine.fuel(), INPUT);
            check(count == 0 || count == 1, "Unexpected modular spare-fuel quantity");
            if (count == 0) {
                machine.menu().replaceExistingItem(19, canonical(machine.fuel()));
            }
            check(RuntimeProbe.countCanonical(machine.menu(), machine.product(), OUTPUT) == 0,
                    "Unexpected existing modular byproduct");
            machine.provider().setCharge(machine.location(), 0L, (ASlimefunDataContainer) machine.data());
        }
        int before = rainbowMachine.operation().getProgress();
        Location power = rainbow.clone().add(0, 1, 0);
        check(power.getBlock().getType().isAir(), "Rainbow power fixture shaft is occupied");
        check(!rainbow.getBlock().isBlockIndirectlyPowered(),
                "Rainbow baseline unexpectedly has a neighbor signal");
        power.getBlock().setType(Material.REDSTONE_BLOCK, false);
        try {
            check(rainbow.getBlock().isBlockIndirectlyPowered(),
                    "Native neighboring redstone signal did not reach Rainbow core");
            for (int i = 0; i < 5; i++) {
                check(output(rainbowMachine) == 0 && rainbowMachine.operation().getProgress() == before,
                        "Powered Rainbow reactor advanced fuel");
            }
        } finally {
            power.getBlock().setType(Material.AIR, false);
        }
        check(!rainbow.getBlock().isBlockIndirectlyPowered(),
                "Rainbow remained powered after removing the test signal");
    }

    private void schedule() {
        if (folia) {
            Bukkit.getRegionScheduler().runDelayed(plugin, ender, task -> drive(), 1L);
        } else {
            Bukkit.getScheduler().runTaskLater(plugin, this::drive, 1L);
        }
    }

    private void requireOwner() {
        var scheduler = Slimefun.getSchedulerService();
        check(scheduler.isOwnedByCurrentRegion(ender) && scheduler.isOwnedByCurrentRegion(rainbow),
                "Modular cycle lost ownership");
    }

    private void drive() {
        try {
            requireOwner();
            for (int i = 0; i < BATCH && !enderMachine.operation().isFinished(); i++) {
                long value = output(enderMachine);
                check(value == 512L, "Linked Ender fuel tick generated incorrect energy");
                enderEnergy += value;
                enderTicks++;
                check(enderMachine.operation().getProgress() == enderTicks,
                        "Ender native fuel progression mismatch");
            }
            for (int i = 0; i < BATCH && !rainbowMachine.operation().isFinished(); i++) {
                long expected = rainbow.getWorld().isThundering() ? 1152L : 768L;
                long value = output(rainbowMachine);
                check(value == expected, "Rainbow fuel tick generated incorrect weather-dependent energy");
                rainbowEnergy += value;
                expectedRainbowEnergy += expected;
                rainbowTicks++;
                check(rainbowMachine.operation().getProgress() == rainbowTicks,
                        "Rainbow native fuel progression mismatch");
            }
            if (!enderMachine.operation().isFinished() || !rainbowMachine.operation().isFinished()) {
                schedule();
                return;
            }
            check(enderTicks == FUEL_TICKS && rainbowTicks == FUEL_TICKS,
                    "A complete native modular fuel cycle was not executed");
            long expectedEnder = folia ? 614_400L : 612_864L;
            check(enderEnergy == expectedEnder, "Complete Ender energy conservation mismatch");
            check(rainbowEnergy == expectedRainbowEnergy
                    && rainbowEnergy >= 768L * FUEL_TICKS
                    && rainbowEnergy <= 1152L * FUEL_TICKS,
                    "Complete Rainbow cycle energy conservation mismatch");
            finish(enderMachine);
            finish(rainbowMachine);
            verifyPersisted(ender, rainbow);
            plugin.getLogger().info("Modular native fuel cycles: Ender " + enderTicks + " ticks, " + enderEnergy
                    + " J; Rainbow " + rainbowTicks + " ticks, " + rainbowEnergy
                    + " J");
            complete.run();
        } catch (Throwable error) {
            failure.accept(error);
        }
    }

    private static long output(Machine machine) {
        return machine.provider().getGeneratedOutputLong(machine.location(), (ASlimefunDataContainer) machine.data());
    }

    private static void finish(Machine machine) {
        check(machine.operation().isFinished(), "Cannot test pending output before fuel is fully paid");
        boolean ender = RUNE.equals(machine.fuel());
        check(ender || ALLOY.equals(machine.fuel()), "Unrecognized modular completion fixture");
        // Remove only the physical material, not its persisted Slimefun data.
        // This tests the genuinely completed native operation under the same
        // owning region, without rewriting a player's or server's inventory.
        Location module = machine.location().clone().add(ender ? 0 : -1, ender ? -1 : 0, 0);
        Material original = module.getBlock().getType();
        Material required = canonical(ender ? "SFUG_ENDER_CRYSTAL_GENERATOR_BASE" : GLASS).getType();
        check(original == required, "Expected complete module before pending-result test");
        module.getBlock().setType(Material.STONE, false);
        try {
            for (int slot : OUTPUT) {
                machine.menu().replaceExistingItem(slot, new ItemStack(Material.COBBLESTONE, 64));
            }
            for (int attempt = 0; attempt < 3; attempt++) {
                check(output(machine) == 0
                        && machine.provider().getMachineProcessor().getOperation(machine.location()) == machine.operation()
                        && amount(machine.menu(), 24) == 64 && amount(machine.menu(), 25) == 64
                        && RuntimeProbe.countCanonical(machine.menu(), machine.fuel(), INPUT) == 1,
                        "Blocked modular completion lost output or consumed spare fuel");
            }
            for (int slot : OUTPUT) machine.menu().replaceExistingItem(slot, null);
            check(output(machine) == 0
                    && machine.provider().getMachineProcessor().getOperation(machine.location()) == null,
                    "Completed modular byproduct stranded by removed structure");
            check(RuntimeProbe.countCanonical(machine.menu(), machine.product(), OUTPUT) == 1,
                    "Modular byproduct quantity or identity mismatch");
            // With the structure still broken, no replacement operation may
            // consume the spare fuel or create another byproduct.
            check(output(machine) == 0
                    && machine.provider().getMachineProcessor().getOperation(machine.location()) == null
                    && RuntimeProbe.countCanonical(machine.menu(), machine.fuel(), INPUT) == 1
                    && RuntimeProbe.countCanonical(machine.menu(), machine.product(), OUTPUT) == 1,
                    "Broken structure restarted fuel or duplicated the finished byproduct");
        } finally {
            module.getBlock().setType(original, false);
        }
    }

    static boolean ready(Location ender, Location rainbow) {
        return ready(ender) && ready(rainbow);
    }

    private static boolean ready(Location location) {
        var data = StorageCacheUtils.getBlock(location);
        if (data == null || data.isPendingRemove()) return false;
        if (!data.isDataLoaded()) {
            StorageCacheUtils.requestLoad(data);
            return false;
        }
        return true;
    }

    static void verifyPersisted(Location ender, Location rainbow) {
        check(ready(ender, rainbow), "Completed modular state unavailable");
        verifyInventory(ender, ENDER, RUNE, "STONE_CHUNK");
        verifyInventory(rainbow, RAINBOW, ALLOY, "MAGNESIUM_DUST");
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    if (x == 0 && z == 0 && y >= 0) continue;
                    Location module = rainbow.clone().add(x, y, z);
                    var data = StorageCacheUtils.getBlock(module);
                    check(data != null && !data.isPendingRemove() && GLASS.equals(data.getSfId())
                            && module.getBlock().getType() == canonical(GLASS).getType(),
                            "Persisted Rainbow structure lost a registered glass module");
                }
            }
        }
    }

    private static void verifyInventory(Location location, String id, String fuel, String product) {
        var data = StorageCacheUtils.getBlock(location);
        check(data != null && id.equals(data.getSfId()), "Completed modular identity changed");
        BlockMenu menu = Objects.requireNonNull(data.getBlockMenu());
        check(RuntimeProbe.countCanonical(menu, fuel, INPUT) == 1
                && RuntimeProbe.countCanonical(menu, product, OUTPUT) == 1,
                "Completed modular inventory changed");
        var provider = (AGenerator) SlimefunItem.getById(id);
        check(provider.getMachineProcessor().getOperation(location) == null,
                "Completed modular fuel operation leaked");
    }

    private static ItemStack canonical(String id) {
        return Objects.requireNonNull(SlimefunItem.getById(id), "Missing " + id).getItem().clone();
    }

    private static int amount(BlockMenu menu, int slot) {
        ItemStack stack = menu.getItemInSlot(slot);
        return stack == null || stack.getType().isAir() ? 0 : stack.getAmount();
    }

    private static void check(boolean value, String message) {
        if (!value) throw new IllegalStateException(message);
    }
}
